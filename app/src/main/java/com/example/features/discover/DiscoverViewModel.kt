package com.example.features.discover

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.demo.DemoCreator
import com.example.data.demo.DemoFeedPost
import com.example.data.demo.DemoHashtag
import com.example.data.demo.DemoSocialCatalog
import com.example.data.demo.DemoTopic
import com.example.data.demo.toDemoFeedPost
import com.example.domain.model.PublicUserProfile
import com.example.domain.repository.SocialRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DiscoverUiState(
  val query: String = "",
  val selectedCategory: String = "All",
  val categories: List<String> = DemoSocialCatalog.categories,
  val allHashtags: List<DemoHashtag> = DemoSocialCatalog.trendingHashtags,
  val allTopics: List<DemoTopic> = DemoSocialCatalog.popularTopics,
  val allCreators: List<DemoCreator> = DemoSocialCatalog.suggestedCreators,
  val allPosts: List<DemoFeedPost> = DemoSocialCatalog.initialFeedPosts,
) {
  val isSearchActive: Boolean
    get() = query.isNotBlank()

  private val normalizedQuery: String
    get() = query.trim().lowercase()

  private val normalizedHandleQuery: String
    get() = normalizedQuery.removePrefix("@")

  val filteredHashtags: List<DemoHashtag>
    get() =
      allHashtags.filter { item ->
        val matchesCategory =
          selectedCategory == "All" || item.category.equals(selectedCategory, ignoreCase = true)
        val matchesQuery =
          normalizedQuery.isEmpty() ||
            item.tag.lowercase().contains(normalizedQuery) ||
            item.previewSummary.lowercase().contains(normalizedQuery)
        matchesCategory && matchesQuery
      }

  val filteredTopics: List<DemoTopic>
    get() =
      allTopics.filter { item ->
        val matchesCategory =
          selectedCategory == "All" || item.category.equals(selectedCategory, ignoreCase = true)
        val matchesQuery =
          normalizedQuery.isEmpty() ||
            item.title.lowercase().contains(normalizedQuery) ||
            item.subtitle.lowercase().contains(normalizedQuery)
        matchesCategory && matchesQuery
      }

  val filteredCreators: List<DemoCreator>
    get() =
      allCreators.filter { creator ->
        val matchesCategory =
          selectedCategory == "All" || creator.category.equals(selectedCategory, ignoreCase = true)
        val matchesQuery =
          normalizedQuery.isEmpty() ||
            creator.displayName.lowercase().contains(normalizedQuery) ||
            creator.username.lowercase().contains(normalizedHandleQuery) ||
            creator.specialty.lowercase().contains(normalizedQuery)
        matchesCategory && matchesQuery
      }

  val filteredPosts: List<DemoFeedPost>
    get() =
      if (normalizedQuery.isEmpty()) {
        emptyList()
      } else {
        allPosts.filter { post ->
          val matchesCategory =
            selectedCategory == "All" || post.category.equals(selectedCategory, ignoreCase = true)
          val matchesQuery =
            post.caption.lowercase().contains(normalizedQuery) ||
              post.creatorDisplayName.lowercase().contains(normalizedQuery) ||
              post.creatorUsername.lowercase().contains(normalizedHandleQuery) ||
              post.hashtags.any { it.lowercase().contains(normalizedQuery) }
          matchesCategory && matchesQuery
        }
      }

  val hasAnyMatches: Boolean
    get() =
      filteredCreators.isNotEmpty() ||
        filteredHashtags.isNotEmpty() ||
        filteredTopics.isNotEmpty() ||
        filteredPosts.isNotEmpty()
}

class DiscoverViewModel(
  private val socialRepository: SocialRepository? = null,
  private val viewerProfileProvider: () -> PublicUserProfile? = { null },
) : ViewModel() {

  private val _uiState = MutableStateFlow(DiscoverUiState())
  val uiState: StateFlow<DiscoverUiState> = _uiState.asStateFlow()

  private val localCatalogFollowOverrides = MutableStateFlow<Map<String, Boolean>>(emptyMap())
  private val firestoreCreatorsByUid = MutableStateFlow<Map<String, PublicUserProfile>>(emptyMap())

  init {
    if (socialRepository != null) {
      startObserving(socialRepository)
    }
  }

  private fun startObserving(repo: SocialRepository) {
    val viewerUid = viewerProfileProvider()?.uid.orEmpty()
    viewModelScope.launch {
      combine(
        repo.observePublicCreators(),
        repo.observePublicPosts(),
        repo.observeFollowingEdges(viewerUid, viewerUid),
        localCatalogFollowOverrides,
      ) { publicCreators, publicPosts, followingEdges, catalogOverrides ->
        firestoreCreatorsByUid.value = publicCreators.associateBy { it.uid }
        val followedUids = followingEdges.map { it.targetUid }.toSet()

        val realCreators =
          publicCreators
            .filter { it.uid != viewerUid }
            .map { profile ->
              DemoCreator(
                id = profile.uid,
                displayName = profile.displayName.ifBlank { profile.username },
                username = profile.username,
                specialty = profile.bio.ifBlank { "ZORVEX Creator" },
                category = "Creator",
                previewLabel = if (profile.verified) "VERIFIED" else "CREATOR",
                isFollowing = profile.uid in followedUids,
                uid = profile.uid,
                profileImageUrl = profile.profileImageUrl,
                verified = profile.verified,
                followersCount = profile.followersCount,
              )
            }
        val realUsernames = realCreators.map { it.username.lowercase() }.toSet()
        val mergedCreators =
          realCreators +
            DemoSocialCatalog.suggestedCreators
              .filterNot { it.username.lowercase() in realUsernames }
              .map { demo ->
                val isFollowed = catalogOverrides[demo.id] ?: demo.isFollowing
                val delta =
                  when {
                    isFollowed && !demo.isFollowing -> 1L
                    !isFollowed && demo.isFollowing -> -1L
                    else -> 0L
                  }
                demo.copy(
                  isFollowing = isFollowed,
                  followersCount = (demo.followersCount + delta).coerceAtLeast(0L),
                )
              }

        val realPosts =
          publicPosts.map { record ->
            record.toDemoFeedPost(isFollowingCreator = record.ownerUid in followedUids)
          }
        val mergedPosts = realPosts + DemoSocialCatalog.initialFeedPosts

        val liveTags =
          publicPosts
            .flatMap { post -> post.hashtags }
            .map { tag ->
              val clean = if (tag.startsWith("#")) tag else "#$tag"
              DemoHashtag(
                tag = clean,
                category = "All",
                previewSummary = "Recent live creator reels tagged $clean",
              )
            }
            .distinctBy { it.tag.lowercase() }
        val curatedLower = DemoSocialCatalog.trendingHashtags.map { it.tag.lowercase() }.toSet()
        val mergedHashtags =
          liveTags.filterNot { it.tag.lowercase() in curatedLower } + DemoSocialCatalog.trendingHashtags

        Triple(mergedCreators, mergedPosts, mergedHashtags)
      }.collect { (mergedCreators, mergedPosts, mergedHashtags) ->
        _uiState.update { state ->
          state.copy(
            allCreators = mergedCreators,
            allPosts = mergedPosts,
            allHashtags = mergedHashtags,
          )
        }
      }
    }
  }

  fun updateQuery(newQuery: String) {
    _uiState.update { it.copy(query = newQuery) }
  }

  fun selectCategory(category: String) {
    _uiState.update { it.copy(selectedCategory = category) }
  }

  fun toggleFollowCreator(creatorId: String) {
    val currentCreator = _uiState.value.allCreators.firstOrNull { it.id == creatorId } ?: return
    val currentlyFollowing = currentCreator.isFollowing
    val nextFollowing = !currentlyFollowing
    val delta = if (nextFollowing) 1L else -1L

    if (currentCreator.uid.isBlank()) {
      localCatalogFollowOverrides.update { it + (creatorId to nextFollowing) }
    }

    _uiState.update { state ->
      state.copy(
        allCreators =
          state.allCreators.map { creator ->
            if (creator.id == creatorId) {
              creator.copy(
                isFollowing = nextFollowing,
                followersCount = (creator.followersCount + delta).coerceAtLeast(0L),
              )
            } else {
              creator
            }
          },
      )
    }

    val repo = socialRepository ?: return
    val actor = viewerProfileProvider() ?: return
    val targetUid = currentCreator.uid
    if (targetUid.isBlank() || targetUid == actor.uid) return
    val targetProfile =
      firestoreCreatorsByUid.value[targetUid]
        ?: PublicUserProfile(
          documentId = targetUid,
          uid = targetUid,
          displayName = currentCreator.displayName,
          username = currentCreator.username.lowercase(),
          profileImageUrl = currentCreator.profileImageUrl,
          verified = currentCreator.verified,
        )
    viewModelScope.launch {
      val result =
        repo.toggleFollow(
          follower = actor,
          target = targetProfile,
          currentlyFollowing = currentlyFollowing,
        )
      result.onFailure {
        _uiState.update { state ->
          state.copy(
            allCreators =
              state.allCreators.map { creator ->
                if (creator.id == creatorId) {
                  creator.copy(
                    isFollowing = currentlyFollowing,
                    followersCount = (creator.followersCount - delta).coerceAtLeast(0L),
                  )
                } else {
                  creator
                }
              },
          )
        }
      }
    }
  }

  class Factory(
    private val socialRepository: SocialRepository? = null,
    private val viewerProfileProvider: () -> PublicUserProfile? = { null },
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
      DiscoverViewModel(
        socialRepository = socialRepository,
        viewerProfileProvider = viewerProfileProvider,
      ) as T
  }
}
