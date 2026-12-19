package com.example.features.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.demo.DemoFeedPost
import com.example.data.demo.DemoSocialCatalog
import com.example.data.demo.toDemoFeedPost
import com.example.domain.model.PostCommentRecord
import com.example.domain.model.PublicUserProfile
import com.example.domain.model.VideoReactionKind
import com.example.domain.repository.SocialRepository
import com.example.features.profile.ProfileLevelCalculator
import com.google.firebase.Timestamp
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class FeedStreamTab {
  FOR_YOU,
  FOLLOWING,
  FOLLOWERS,
}

data class HomeFeedUiState(
  val activeTab: FeedStreamTab = FeedStreamTab.FOR_YOU,
  val posts: List<DemoFeedPost> = DemoSocialCatalog.initialFeedPosts,
  val currentPageIndex: Int = 0,
  val activeCommentPostId: String? = null,
  val activePostComments: List<PostCommentRecord> = emptyList(),
  val commentDraftText: String = "",
  val commentVoiceUri: String = "",
  val commentVoiceDurationMs: Long = 0L,
  val commentImageUri: String = "",
  val mentionCandidates: List<String> = emptyList(),
  val replyToCommentId: String = "",
  val replyToUsername: String = "",
  val isPostingComment: Boolean = false,
  val transientNotice: String? = null,
) {
  val visiblePosts: List<DemoFeedPost>
    get() =
      when (activeTab) {
        FeedStreamTab.FOR_YOU -> posts
        FeedStreamTab.FOLLOWING -> posts.filter { it.isFollowingCreator }
        FeedStreamTab.FOLLOWERS -> posts.filter { it.isFollowerOfViewer }
      }

  val savedPostsCount: Int
    get() = posts.count { it.isSaved }

  val likedPosts: List<DemoFeedPost>
    get() = posts.filter { it.isLiked }

  val savedPosts: List<DemoFeedPost>
    get() = posts.filter { it.isSaved }
}

class HomeFeedViewModel(
  initialPosts: List<DemoFeedPost> = DemoSocialCatalog.initialFeedPosts,
  private val socialRepository: SocialRepository? = null,
  private val viewerProfileProvider: () -> PublicUserProfile? = { null },
) : ViewModel() {

  private val catalogPosts = initialPosts
  private val _uiState = MutableStateFlow(HomeFeedUiState(posts = initialPosts))
  val uiState: StateFlow<HomeFeedUiState> = _uiState.asStateFlow()

  private val localCommentsByPost = MutableStateFlow<Map<String, List<PostCommentRecord>>>(emptyMap())
  private val localRepostedIds = MutableStateFlow<Set<String>>(emptySet())
  private val localReactionsByPost = MutableStateFlow<Map<String, VideoReactionKind>>(emptyMap())
  private val localCatalogFollowOverrides = MutableStateFlow<Map<String, Boolean>>(emptyMap())
  private val publicCreatorsByUid = MutableStateFlow<Map<String, PublicUserProfile>>(emptyMap())

  private var commentsJob: Job? = null

  init {
    if (socialRepository != null) {
      startObservingSocialStreams(socialRepository)
    }
  }

  private fun startObservingSocialStreams(repo: SocialRepository) {
    val viewerUid = viewerProfileProvider()?.uid.orEmpty()
    viewModelScope.launch {
      repo.observePublicCreators().collect { creators ->
        publicCreatorsByUid.value = creators.associateBy { it.uid }
        _uiState.update { state ->
          state.copy(mentionCandidates = creators.map { it.username }.filter { it.isNotBlank() }.distinct().take(12))
        }
      }
    }
    if (viewerUid.isBlank()) return

    viewModelScope.launch {
      combine(
        combine(
          repo.observePublicPosts(),
          repo.observeUserPosts(viewerUid, viewerUid),
          repo.observeLikedPostIds(viewerUid),
          repo.observeLikedReactions(viewerUid),
          repo.observeSavedPostIds(viewerUid),
        ) { publicPosts, ownPosts, likedIds, likedReactions, savedIds ->
          FeedStreamBundle(publicPosts, ownPosts, likedIds, likedReactions, savedIds)
        },
        combine(
          repo.observeFollowingEdges(viewerUid, viewerUid),
          repo.observeFollowerEdges(viewerUid, viewerUid),
          publicCreatorsByUid,
          localCatalogFollowOverrides,
        ) { followingEdges, followerEdges, creatorsMap, catalogFollowOverrides ->
          SocialGraphBundle(followingEdges, followerEdges, creatorsMap, catalogFollowOverrides)
        },
      ) { bundle, graph ->
        val followedUids = graph.followingEdges.map { it.targetUid }.toSet()
        val followedUsernames = graph.followingEdges.map { it.targetUsername.lowercase() }.toSet()
        val followerUids = graph.followerEdges.map { it.followerUid }.toSet()
        val followerUsernames = graph.followerEdges.map { it.followerUsername.lowercase() }.toSet()
        val combinedFirestorePosts =
          (bundle.ownPosts + bundle.publicPosts)
            .distinctBy { it.postId }
            .sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
            .map { record ->
              val creator = graph.creatorsMap[record.ownerUid]
              val reaction = bundle.likedReactions[record.postId]
              val isLiked = record.postId in bundle.likedIds || reaction != null
              val creatorLevel =
                creator?.let { ProfileLevelCalculator.evaluate(it).currentLevel } ?: 1
              record.toDemoFeedPost(
                isLiked = isLiked,
                activeReaction = reaction,
                isSaved = record.postId in bundle.savedIds,
                isFollowingCreator =
                  record.ownerUid in followedUids ||
                    record.creatorUsername.lowercase() in followedUsernames,
                isFollowerOfViewer =
                  record.ownerUid in followerUids ||
                    record.creatorUsername.lowercase() in followerUsernames,
                creatorFollowersCount = creator?.followersCount ?: 0L,
                creatorVerified = creator?.verified == true,
                creatorLevel = creatorLevel,
              )
            }

        val firestoreIds = combinedFirestorePosts.map { it.id }.toSet()
        val localCatalogState =
          catalogPosts
            .filterNot { it.id in firestoreIds }
            .map { item ->
              val reaction = bundle.likedReactions[item.id] ?: localReactionsByPost.value[item.id]
              val isLiked = item.id in bundle.likedIds || reaction != null
              val isSaved = item.id in bundle.savedIds
              val isReposted = item.id in localRepostedIds.value
              val normalizedCreator = item.creatorUsername.lowercase()
              val isFollowed =
                graph.catalogFollowOverrides[normalizedCreator]
                  ?: ((normalizedCreator in followedUsernames) || item.isFollowingCreator)
              val isFollower = item.isFollowerOfViewer || normalizedCreator in followerUsernames
              val followerDelta =
                when {
                  isFollowed && !item.isFollowingCreator -> 1L
                  !isFollowed && item.isFollowingCreator -> -1L
                  else -> 0L
                }
              item.copy(
                isLiked = isLiked,
                activeReaction = reaction,
                likeCount = if (isLiked && !item.isLiked) item.likeCount + 1 else item.likeCount,
                isSaved = isSaved,
                saveCount = if (isSaved && !item.isSaved) item.saveCount + 1 else item.saveCount,
                isReposted = isReposted,
                repostCount = if (isReposted && !item.isReposted) item.repostCount + 1 else item.repostCount,
                isFollowingCreator = isFollowed,
                isFollowerOfViewer = isFollower,
                creatorFollowersCount = (item.creatorFollowersCount + followerDelta).coerceAtLeast(0L),
              )
            }
        combinedFirestorePosts + localCatalogState
      }.collect { merged ->
        _uiState.update { state ->
          val nextState = state.copy(posts = merged)
          val maxIdx = (nextState.visiblePosts.size - 1).coerceAtLeast(0)
          nextState.copy(currentPageIndex = state.currentPageIndex.coerceIn(0, maxIdx))
        }
      }
    }
  }

  private data class FeedStreamBundle(
    val publicPosts: List<com.example.domain.model.VideoPostRecord>,
    val ownPosts: List<com.example.domain.model.VideoPostRecord>,
    val likedIds: Set<String>,
    val likedReactions: Map<String, VideoReactionKind>,
    val savedIds: Set<String>,
  )

  private data class SocialGraphBundle(
    val followingEdges: List<com.example.domain.model.FollowEdgeRecord>,
    val followerEdges: List<com.example.domain.model.FollowEdgeRecord>,
    val creatorsMap: Map<String, PublicUserProfile>,
    val catalogFollowOverrides: Map<String, Boolean>,
  )

  fun selectTab(tab: FeedStreamTab) {
    _uiState.update { state ->
      state.copy(activeTab = tab, currentPageIndex = 0)
    }
  }

  fun setCurrentPage(index: Int) {
    _uiState.update { state ->
      val maxIdx = (state.visiblePosts.size - 1).coerceAtLeast(0)
      state.copy(currentPageIndex = index.coerceIn(0, maxIdx))
    }
  }

  fun toggleLike(postId: String) {
    val targetPost = _uiState.value.posts.firstOrNull { it.id == postId } ?: return
    val nextLiked = !targetPost.isLiked
    val nextReaction = if (nextLiked) VideoReactionKind.LIKE else null
    if (nextReaction == null) {
      localReactionsByPost.update { it - postId }
    } else {
      localReactionsByPost.update { it + (postId to nextReaction) }
    }
    _uiState.update { state ->
      state.copy(
        posts =
          state.posts.map { post ->
            if (post.id == postId) {
              post.copy(
                isLiked = nextLiked,
                activeReaction = nextReaction,
                likeCount = (post.likeCount + if (nextLiked) 1 else -1).coerceAtLeast(0),
              )
            } else {
              post
            }
          },
      )
    }
    val repo = socialRepository ?: return
    val actor = viewerProfileProvider() ?: return
    viewModelScope.launch {
      val result =
        repo.toggleLikePost(
          actor = actor,
          postId = postId,
          postOwnerUid = targetPost.ownerUid,
          isCurrentlyLiked = targetPost.isLiked,
          isFirestorePost = targetPost.isFirestoreBacked,
        )
      result.onFailure { err ->
        val prevReaction = targetPost.activeReaction ?: if (targetPost.isLiked) VideoReactionKind.LIKE else null
        if (prevReaction == null) {
          localReactionsByPost.update { it - postId }
        } else {
          localReactionsByPost.update { it + (postId to prevReaction) }
        }
        _uiState.update { state ->
          state.copy(
            posts =
              state.posts.map { post ->
                if (post.id == postId) {
                  post.copy(
                    isLiked = targetPost.isLiked,
                    activeReaction = targetPost.activeReaction,
                    likeCount = targetPost.likeCount,
                  )
                } else {
                  post
                }
              },
            transientNotice = err.message ?: "Unable to sync like.",
          )
        }
      }
    }
  }

  fun selectReaction(postId: String, reaction: VideoReactionKind) {
    val targetPost = _uiState.value.posts.firstOrNull { it.id == postId } ?: return
    val prevReaction = targetPost.activeReaction ?: if (targetPost.isLiked) VideoReactionKind.LIKE else null
    val nextReaction = if (prevReaction == reaction) null else reaction
    val nextLiked = nextReaction != null
    val countDelta =
      when {
        prevReaction == null && nextReaction != null -> 1
        prevReaction != null && nextReaction == null -> -1
        else -> 0
      }

    if (nextReaction == null) {
      localReactionsByPost.update { it - postId }
    } else {
      localReactionsByPost.update { it + (postId to nextReaction) }
    }

    _uiState.update { state ->
      state.copy(
        posts =
          state.posts.map { post ->
            if (post.id == postId) {
              val updatedCounts = post.reactionCounts.toMutableMap()
              if (prevReaction != null) {
                updatedCounts[prevReaction.wireValue] =
                  ((updatedCounts[prevReaction.wireValue] ?: 1) - 1).coerceAtLeast(0)
              }
              if (nextReaction != null) {
                updatedCounts[nextReaction.wireValue] = (updatedCounts[nextReaction.wireValue] ?: 0) + 1
              }
              post.copy(
                isLiked = nextLiked,
                activeReaction = nextReaction,
                likeCount = (post.likeCount + countDelta).coerceAtLeast(0),
                reactionCounts = updatedCounts,
              )
            } else {
              post
            }
          },
      )
    }

    val repo = socialRepository ?: return
    val actor = viewerProfileProvider() ?: return
    viewModelScope.launch {
      val result =
        repo.reactToPost(
          actor = actor,
          postId = postId,
          postOwnerUid = targetPost.ownerUid,
          reaction = reaction,
          previousReaction = prevReaction,
          isFirestorePost = targetPost.isFirestoreBacked,
        )
      result.onFailure { err ->
        if (targetPost.activeReaction == null && !targetPost.isLiked) {
          localReactionsByPost.update { it - postId }
        } else {
          localReactionsByPost.update {
            it + (postId to (targetPost.activeReaction ?: VideoReactionKind.LIKE))
          }
        }
        _uiState.update { state ->
          state.copy(
            posts =
              state.posts.map { post ->
                if (post.id == postId) {
                  post.copy(
                    isLiked = targetPost.isLiked,
                    activeReaction = targetPost.activeReaction,
                    likeCount = targetPost.likeCount,
                    reactionCounts = targetPost.reactionCounts,
                  )
                } else {
                  post
                }
              },
            transientNotice = err.message ?: "Unable to sync reaction.",
          )
        }
      }
    }
  }

  fun toggleRepost(postId: String) {
    val wasReposted = localRepostedIds.value.contains(postId)
    if (wasReposted) {
      localRepostedIds.update { it - postId }
    } else {
      localRepostedIds.update { it + postId }
    }
    _uiState.update { state ->
      state.copy(
        posts =
          state.posts.map { post ->
            if (post.id == postId) {
              val nextReposted = !post.isReposted
              post.copy(
                isReposted = nextReposted,
                repostCount = (post.repostCount + if (nextReposted) 1 else -1).coerceAtLeast(0),
              )
            } else {
              post
            }
          },
      )
    }
  }

  fun toggleSave(postId: String) {
    val targetPost = _uiState.value.posts.firstOrNull { it.id == postId } ?: return
    val nextSaved = !targetPost.isSaved
    _uiState.update { state ->
      state.copy(
        posts =
          state.posts.map { post ->
            if (post.id == postId) {
              post.copy(
                isSaved = nextSaved,
                saveCount = (post.saveCount + if (nextSaved) 1 else -1).coerceAtLeast(0),
              )
            } else {
              post
            }
          },
      )
    }
    val repo = socialRepository ?: return
    val actorUid = viewerProfileProvider()?.uid ?: return
    viewModelScope.launch {
      val result =
        repo.toggleSavePost(
          actorUid = actorUid,
          postId = postId,
          isCurrentlySaved = targetPost.isSaved,
          isFirestorePost = targetPost.isFirestoreBacked,
        )
      result.onFailure { err ->
        _uiState.update { state ->
          state.copy(
            posts =
              state.posts.map { post ->
                if (post.id == postId) {
                  post.copy(isSaved = targetPost.isSaved, saveCount = targetPost.saveCount)
                } else {
                  post
                }
              },
            transientNotice = err.message ?: "Unable to sync bookmark.",
          )
        }
      }
    }
  }

  fun toggleFollowCreator(creatorUsername: String) {
    val normalized = creatorUsername.trim().lowercase()
    val matchingPost = _uiState.value.posts.firstOrNull { it.creatorUsername.lowercase() == normalized } ?: return
    val actorUid = viewerProfileProvider()?.uid.orEmpty()
    if (actorUid.isNotBlank() && matchingPost.ownerUid == actorUid) return

    val currentlyFollowing = matchingPost.isFollowingCreator
    val nextFollowing = !currentlyFollowing
    val countDelta = if (nextFollowing) 1L else -1L

    if (!matchingPost.isFirestoreBacked || socialRepository == null) {
      localCatalogFollowOverrides.update { it + (normalized to nextFollowing) }
    }

    _uiState.update { state ->
      val nextPosts =
        state.posts.map { post ->
          if (post.creatorUsername.lowercase() == normalized) {
            post.copy(
              isFollowingCreator = nextFollowing,
              creatorFollowersCount = (post.creatorFollowersCount + countDelta).coerceAtLeast(0L),
            )
          } else {
            post
          }
        }
      val nextState = state.copy(posts = nextPosts)
      val maxIdx = (nextState.visiblePosts.size - 1).coerceAtLeast(0)
      nextState.copy(currentPageIndex = state.currentPageIndex.coerceIn(0, maxIdx))
    }

    val repo = socialRepository ?: return
    val actor = viewerProfileProvider() ?: return
    val targetUid = matchingPost.ownerUid
    if (targetUid.isNotBlank() && targetUid != actor.uid) {
      val targetProfile =
        publicCreatorsByUid.value[targetUid]
          ?: PublicUserProfile(
            documentId = targetUid,
            uid = targetUid,
            displayName = matchingPost.creatorDisplayName,
            username = normalized,
          )
      viewModelScope.launch {
        val result =
          repo.toggleFollow(
            follower = actor,
            target = targetProfile,
            currentlyFollowing = currentlyFollowing,
          )
        result.onFailure { err ->
          _uiState.update { state ->
            val revertedPosts =
              state.posts.map { post ->
                if (post.creatorUsername.lowercase() == normalized) {
                  post.copy(
                    isFollowingCreator = currentlyFollowing,
                    creatorFollowersCount = (post.creatorFollowersCount - countDelta).coerceAtLeast(0L),
                  )
                } else {
                  post
                }
              }
            val nextState = state.copy(posts = revertedPosts, transientNotice = err.message ?: "Unable to update follow status.")
            val maxIdx = (nextState.visiblePosts.size - 1).coerceAtLeast(0)
            nextState.copy(currentPageIndex = state.currentPageIndex.coerceIn(0, maxIdx))
          }
        }
      }
    }
  }

  fun recordShare(postId: String) {
    val target = _uiState.value.posts.firstOrNull { it.id == postId } ?: return
    _uiState.update { state ->
      state.copy(
        posts =
          state.posts.map { post ->
            if (post.id == postId) post.copy(shareCount = post.shareCount + 1) else post
          },
      )
    }
    val repo = socialRepository ?: return
    if (target.isFirestoreBacked) {
      viewModelScope.launch {
        repo.recordSharePost(postId = postId, isFirestorePost = true)
      }
    }
  }

  private val viewedPostIds = mutableSetOf<String>()

  fun recordView(postId: String) {
    if (!viewedPostIds.add(postId)) return
    val target = _uiState.value.posts.firstOrNull { it.id == postId } ?: return
    if (!target.isFirestoreBacked) return
    val repo = socialRepository ?: return
    viewModelScope.launch { repo.recordViewPost(postId = postId, isFirestorePost = true) }
  }

  fun openComments(postId: String) {
    val post = _uiState.value.posts.firstOrNull { it.id == postId }
    commentsJob?.cancel()
    val defaultMentions =
      (listOfNotNull(post?.creatorUsername) +
        publicCreatorsByUid.value.values.map { it.username } +
        DemoSocialCatalog.suggestedCreators.map { it.username })
        .filter { it.isNotBlank() }
        .distinct()
        .take(10)

    _uiState.update {
      it.copy(
        activeCommentPostId = postId,
        activePostComments = localCommentsByPost.value[postId].orEmpty(),
        commentDraftText = "",
        commentVoiceUri = "",
        commentVoiceDurationMs = 0L,
        commentImageUri = "",
        mentionCandidates = defaultMentions,
        replyToCommentId = "",
        replyToUsername = "",
      )
    }
    val repo = socialRepository ?: return
    val viewerUid = viewerProfileProvider()?.uid.orEmpty()
    if (post != null && post.isFirestoreBacked) {
      commentsJob =
        viewModelScope.launch {
          repo.observeComments(
            postId = post.id,
            postAudience = post.audience,
            postOwnerUid = post.ownerUid,
            viewerUid = viewerUid,
          ).collect { comments ->
            _uiState.update { state ->
              if (state.activeCommentPostId == postId) {
                state.copy(activePostComments = comments)
              } else {
                state
              }
            }
          }
        }
    }
  }

  fun onCommentDraftChanged(text: String) {
    _uiState.update { it.copy(commentDraftText = text.take(300)) }
  }

  fun onCommentVoiceRecorded(uriString: String, durationMs: Long) {
    _uiState.update { it.copy(commentVoiceUri = uriString, commentVoiceDurationMs = durationMs) }
  }

  fun clearCommentVoice() {
    _uiState.update { it.copy(commentVoiceUri = "", commentVoiceDurationMs = 0L) }
  }

  fun onCommentImagePicked(uriString: String) {
    _uiState.update { it.copy(commentImageUri = uriString) }
  }

  fun clearCommentImage() {
    _uiState.update { it.copy(commentImageUri = "") }
  }

  fun insertMentionInComment(username: String) {
    val clean = username.trim().removePrefix("@")
    if (clean.isBlank()) return
    _uiState.update { state ->
      val current = state.commentDraftText
      val prefix = if (current.isBlank() || current.endsWith(" ")) "" else " "
      val next = "$current$prefix@$clean ".take(300)
      state.copy(commentDraftText = next)
    }
  }

  fun setReplyTarget(comment: PostCommentRecord) {
    _uiState.update {
      it.copy(
        replyToCommentId = comment.commentId,
        replyToUsername = comment.authorUsername,
      )
    }
  }

  fun clearReplyTarget() {
    _uiState.update { it.copy(replyToCommentId = "", replyToUsername = "") }
  }

  fun toggleCommentLike(commentId: String) {
    val state = _uiState.value
    val postId = state.activeCommentPostId ?: return
    val post = state.posts.firstOrNull { it.id == postId } ?: return
    val comment = state.activePostComments.firstOrNull { it.commentId == commentId } ?: return
    val viewerUid = viewerProfileProvider()?.uid.orEmpty().ifBlank { "local_user" }
    val currentlyLiked = viewerUid in comment.likedByUids
    val nextLikedBy =
      if (currentlyLiked) comment.likedByUids - viewerUid else (comment.likedByUids + viewerUid).distinct()
    val nextLikeCount = (comment.likeCount + if (currentlyLiked) -1 else 1).coerceAtLeast(0L)

    if (!post.isFirestoreBacked || socialRepository == null) {
      val updatedList =
        (localCommentsByPost.value[postId] ?: emptyList()).map { item ->
          if (item.commentId == commentId) item.copy(likeCount = nextLikeCount, likedByUids = nextLikedBy)
          else item
        }
      localCommentsByPost.update { it + (postId to updatedList) }
      _uiState.update { it.copy(activePostComments = updatedList) }
      return
    }

    // Optimistic update + Firestore sync
    _uiState.update { cur ->
      cur.copy(
        activePostComments =
          cur.activePostComments.map { item ->
            if (item.commentId == commentId) item.copy(likeCount = nextLikeCount, likedByUids = nextLikedBy)
            else item
          },
      )
    }
    viewModelScope.launch {
      val result =
        socialRepository.toggleCommentLike(
          actorUid = viewerUid,
          postId = postId,
          commentId = commentId,
          isCurrentlyLiked = currentlyLiked,
          isFirestorePost = true,
        )
      result.onFailure { err ->
        _uiState.update { cur ->
          cur.copy(
            activePostComments =
              cur.activePostComments.map { item ->
                if (item.commentId == commentId) comment else item
              },
            transientNotice = err.message ?: "Unable to sync comment like.",
          )
        }
      }
    }
  }

  fun submitComment() {
    val state = _uiState.value
    val postId = state.activeCommentPostId ?: return
    val post = state.posts.firstOrNull { it.id == postId } ?: return
    val text = state.commentDraftText.trim()
    val voiceUri = state.commentVoiceUri
    val imageUri = state.commentImageUri
    if ((text.isBlank() && voiceUri.isBlank() && imageUri.isBlank()) ||
      !post.allowComments ||
      state.isPostingComment
    ) {
      return
    }

    val mentions =
      MENTION_REGEX
        .findAll(text)
        .map { it.groupValues[1].lowercase() }
        .distinct()
        .take(5)
        .toList()

    val actor =
      viewerProfileProvider()
        ?: PublicUserProfile(
          documentId = "local_user",
          uid = "local_user",
          displayName = "You",
          username = "you",
        )

    if (post.isFirestoreBacked && socialRepository != null) {
      _uiState.update { it.copy(isPostingComment = true) }
      viewModelScope.launch {
        val result =
          socialRepository.addComment(
            author = actor,
            postId = postId,
            postOwnerUid = post.ownerUid,
            postAudience = post.audience,
            text = text,
            replyToCommentId = state.replyToCommentId,
            replyToUsername = state.replyToUsername,
            voiceUri = voiceUri,
            voiceDurationMs = state.commentVoiceDurationMs,
            imageUri = imageUri,
            mentions = mentions,
          )
        result.fold(
          onSuccess = {
            _uiState.update {
              it.copy(
                isPostingComment = false,
                commentDraftText = "",
                commentVoiceUri = "",
                commentVoiceDurationMs = 0L,
                commentImageUri = "",
                replyToCommentId = "",
                replyToUsername = "",
              )
            }
          },
          onFailure = { err ->
            _uiState.update {
              it.copy(
                isPostingComment = false,
                transientNotice = err.message ?: "Failed to post comment.",
              )
            }
          },
        )
      }
    } else {
      val localComment =
        PostCommentRecord(
          commentId = "c_${UUID.randomUUID().toString().take(10)}",
          authorUid = actor.uid,
          authorDisplayName = actor.displayName.ifBlank { actor.username },
          authorUsername = actor.username,
          postOwnerUid = post.ownerUid,
          postAudience = post.audience,
          text = text,
          replyToCommentId = state.replyToCommentId,
          replyToUsername = state.replyToUsername,
          voiceUri = voiceUri,
          voiceDurationMs = state.commentVoiceDurationMs,
          imageUri = imageUri,
          mentions = mentions,
          createdAt = Timestamp.now(),
        )
      val updatedList = (localCommentsByPost.value[postId] ?: emptyList()) + localComment
      localCommentsByPost.update { it + (postId to updatedList) }
      _uiState.update { cur ->
        cur.copy(
          activePostComments = updatedList,
          commentDraftText = "",
          commentVoiceUri = "",
          commentVoiceDurationMs = 0L,
          commentImageUri = "",
          replyToCommentId = "",
          replyToUsername = "",
          posts =
            cur.posts.map {
              if (it.id == postId) it.copy(commentCount = it.commentCount + 1) else it
            },
        )
      }
    }
  }

  fun deleteComment(commentId: String) {
    val postId = _uiState.value.activeCommentPostId ?: return
    val post = _uiState.value.posts.firstOrNull { it.id == postId } ?: return
    if (post.isFirestoreBacked && socialRepository != null) {
      viewModelScope.launch {
        val result = socialRepository.deleteComment(postId = postId, commentId = commentId, isFirestorePost = true)
        result.onFailure { err ->
          _uiState.update { it.copy(transientNotice = err.message ?: "Unable to delete comment.") }
        }
      }
    } else {
      val updatedList =
        (localCommentsByPost.value[postId] ?: emptyList()).filterNot { it.commentId == commentId }
      localCommentsByPost.update { it + (postId to updatedList) }
      _uiState.update { cur ->
        cur.copy(
          activePostComments = updatedList,
          posts =
            cur.posts.map {
              if (it.id == postId) it.copy(commentCount = (it.commentCount - 1).coerceAtLeast(0))
              else it
            },
        )
      }
    }
  }

  fun closeComments() {
    commentsJob?.cancel()
    _uiState.update {
      it.copy(
        activeCommentPostId = null,
        activePostComments = emptyList(),
        commentDraftText = "",
        commentVoiceUri = "",
        commentVoiceDurationMs = 0L,
        commentImageUri = "",
        replyToCommentId = "",
        replyToUsername = "",
      )
    }
  }

  fun showTransientNotice(message: String) {
    _uiState.update { it.copy(transientNotice = message) }
  }

  fun dismissTransientNotice() {
    _uiState.update { it.copy(transientNotice = null) }
  }

  class Factory(
    private val socialRepository: SocialRepository? = null,
    private val viewerProfileProvider: () -> PublicUserProfile? = { null },
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
      HomeFeedViewModel(
        socialRepository = socialRepository,
        viewerProfileProvider = viewerProfileProvider,
      ) as T
  }

  private companion object {
    val MENTION_REGEX = Regex("@([a-zA-Z0-9_.]+)")
  }
}
