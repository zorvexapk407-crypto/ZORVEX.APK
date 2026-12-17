package com.example.features.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.demo.DemoFeedPost
import com.example.data.demo.toDemoFeedPost
import com.example.domain.model.FollowEdgeRecord
import com.example.domain.model.FollowerListVisibility
import com.example.domain.model.ProfileVisibility
import com.example.domain.model.PublicUserProfile
import com.example.domain.repository.SocialRepository
import com.example.domain.repository.UserProfileRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class FollowListMode {
  FOLLOWERS,
  FOLLOWING,
}

data class CreatorProfileUiState(
  val isLoading: Boolean = false,
  val profile: PublicUserProfile? = null,
  val videos: List<DemoFeedPost> = emptyList(),
  val activeTab: ProfileTab = ProfileTab.VIDEOS,
  val followers: List<FollowEdgeRecord> = emptyList(),
  val following: List<FollowEdgeRecord> = emptyList(),
  val isFollowingCreator: Boolean = false,
  val isFollowActionPending: Boolean = false,
  val errorMessage: String? = null,
)

data class FollowListUiState(
  val targetUid: String = "",
  val targetUsername: String = "",
  val targetProfile: PublicUserProfile? = null,
  val activeMode: FollowListMode = FollowListMode.FOLLOWERS,
  val followers: List<FollowEdgeRecord> = emptyList(),
  val following: List<FollowEdgeRecord> = emptyList(),
  val myFollowingUids: Set<String> = emptySet(),
  val isRestricted: Boolean = false,
  val restrictedMessage: String? = null,
)

class CreatorSocialViewModel(
  private val userProfileRepository: UserProfileRepository,
  private val socialRepository: SocialRepository,
  private val viewerProfileProvider: () -> PublicUserProfile?,
) : ViewModel() {

  private val _creatorState = MutableStateFlow(CreatorProfileUiState())
  val creatorState: StateFlow<CreatorProfileUiState> = _creatorState.asStateFlow()

  private val _followListState = MutableStateFlow(FollowListUiState())
  val followListState: StateFlow<FollowListUiState> = _followListState.asStateFlow()

  private var creatorJob: Job? = null
  private var followListJob: Job? = null

  fun openCreator(targetUid: String) {
    val viewerUid = viewerProfileProvider()?.uid.orEmpty()
    if (targetUid.isBlank()) return
    creatorJob?.cancel()
    _creatorState.value = CreatorProfileUiState(isLoading = true)
    creatorJob =
      viewModelScope.launch {
        combine(
          userProfileRepository.observePublicProfile(targetUid).catch { err ->
            if (err is CancellationException && err.cause == null) throw err
            emit(null)
          },
          socialRepository.observeUserPosts(targetUid, viewerUid).catch { err ->
            if (err is CancellationException && err.cause == null) throw err
            emit(emptyList())
          },
          socialRepository.observeFollowerEdges(targetUid, viewerUid).catch { err ->
            if (err is CancellationException && err.cause == null) throw err
            emit(emptyList())
          },
          socialRepository.observeFollowingEdges(targetUid, viewerUid).catch { err ->
            if (err is CancellationException && err.cause == null) throw err
            emit(emptyList())
          },
          socialRepository.observeFollowingEdges(viewerUid, viewerUid).catch { err ->
            if (err is CancellationException && err.cause == null) throw err
            emit(emptyList())
          },
        ) { profile, posts, followers, following, myFollowing ->
          val isFollowing = myFollowing.any { it.targetUid == targetUid }
          val mappedPosts = posts.map { it.toDemoFeedPost(isFollowingCreator = isFollowing) }
          when {
            profile == null ->
              CreatorProfileUiState(
                isLoading = false,
                profile = null,
                errorMessage = "This creator profile is private or unavailable.",
              )
            profile.resolvedProfileVisibility() == ProfileVisibility.PRIVATE && profile.uid != viewerUid ->
              CreatorProfileUiState(
                isLoading = false,
                profile = null,
                errorMessage = "This account is set to private.",
              )
            else ->
              CreatorProfileUiState(
                isLoading = false,
                profile = profile,
                videos = mappedPosts,
                activeTab = _creatorState.value.activeTab,
                followers = followers,
                following = following,
                isFollowingCreator = isFollowing,
              )
          }
        }.collect { next ->
          _creatorState.value = next
        }
      }
  }

  fun selectCreatorTab(tab: ProfileTab) {
    _creatorState.update { it.copy(activeTab = tab) }
  }

  fun toggleFollowViewedCreator() {
    val viewer = viewerProfileProvider() ?: return
    val current = _creatorState.value
    val target = current.profile ?: return
    if (current.isFollowActionPending || viewer.uid == target.uid) return

    _creatorState.update { it.copy(isFollowActionPending = true) }
    viewModelScope.launch {
      socialRepository.toggleFollow(
        follower = viewer,
        target = target,
        currentlyFollowing = current.isFollowingCreator,
      )
      _creatorState.update { it.copy(isFollowActionPending = false) }
    }
  }

  fun openFollowList(targetProfile: PublicUserProfile, mode: FollowListMode) {
    val viewerUid = viewerProfileProvider()?.uid.orEmpty()
    followListJob?.cancel()
    _followListState.value =
      FollowListUiState(
        targetUid = targetProfile.uid,
        targetUsername = targetProfile.username,
        targetProfile = targetProfile,
        activeMode = mode,
      )
    followListJob =
      viewModelScope.launch {
        combine(
          userProfileRepository.observePublicProfile(targetProfile.uid).catch { err ->
            if (err is CancellationException && err.cause == null) throw err
            emit(null)
          },
          socialRepository.observeFollowerEdges(targetProfile.uid, viewerUid).catch { err ->
            if (err is CancellationException && err.cause == null) throw err
            emit(emptyList())
          },
          socialRepository.observeFollowingEdges(targetProfile.uid, viewerUid).catch { err ->
            if (err is CancellationException && err.cause == null) throw err
            emit(emptyList())
          },
          socialRepository.observeFollowingEdges(viewerUid, viewerUid).catch { err ->
            if (err is CancellationException && err.cause == null) throw err
            emit(emptyList())
          },
        ) { liveProfile, followers, following, myFollowing ->
          val resolved = liveProfile ?: targetProfile
          val myFollowingUids = myFollowing.map { it.targetUid }.toSet()
          val isOwner = viewerUid.isNotBlank() && viewerUid == resolved.uid
          val isFollowingTarget = resolved.uid in myFollowingUids
          val allowed =
            when {
              isOwner -> true
              resolved.resolvedFollowerListVisibility() == FollowerListVisibility.PUBLIC -> true
              resolved.resolvedFollowerListVisibility() == FollowerListVisibility.FOLLOWERS -> isFollowingTarget
              else -> false
            }
          val restrictedReason =
            if (allowed) {
              null
            } else if (resolved.resolvedFollowerListVisibility() == FollowerListVisibility.FOLLOWERS) {
              "Only followers of @${resolved.username} can inspect this list."
            } else {
              "@${resolved.username}'s followers and following lists are private."
            }
          FollowListUiState(
            targetUid = resolved.uid,
            targetUsername = resolved.username,
            targetProfile = resolved,
            activeMode = _followListState.value.activeMode,
            followers = if (allowed) followers else emptyList(),
            following = if (allowed) following else emptyList(),
            myFollowingUids = myFollowingUids,
            isRestricted = !allowed,
            restrictedMessage = restrictedReason,
          )
        }.collect { next ->
          _followListState.value = next
        }
      }
  }

  fun selectFollowListMode(mode: FollowListMode) {
    _followListState.update { it.copy(activeMode = mode) }
  }

  fun toggleFollowEdgeUser(targetUid: String, displayName: String, username: String) {
    val viewer = viewerProfileProvider() ?: return
    if (targetUid.isBlank() || targetUid == viewer.uid) return
    val currentlyFollowing = targetUid in _followListState.value.myFollowingUids
    viewModelScope.launch {
      socialRepository.toggleFollow(
        follower = viewer,
        target =
          PublicUserProfile(
            documentId = targetUid,
            uid = targetUid,
            displayName = displayName,
            username = username,
          ),
        currentlyFollowing = currentlyFollowing,
      )
    }
  }

  companion object {
    fun evaluateFollowListAccess(
      targetProfile: PublicUserProfile,
      viewerUid: String,
      isViewerFollowingTarget: Boolean,
    ): Boolean {
      if (viewerUid.isNotBlank() && viewerUid == targetProfile.uid) return true
      return when (targetProfile.resolvedFollowerListVisibility()) {
        FollowerListVisibility.PUBLIC -> true
        FollowerListVisibility.FOLLOWERS -> isViewerFollowingTarget
        FollowerListVisibility.PRIVATE -> false
      }
    }
  }

  class Factory(
    private val userProfileRepository: UserProfileRepository,
    private val socialRepository: SocialRepository,
    private val viewerProfileProvider: () -> PublicUserProfile?,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T =
      CreatorSocialViewModel(
        userProfileRepository = userProfileRepository,
        socialRepository = socialRepository,
        viewerProfileProvider = viewerProfileProvider,
      ) as T
  }
}
