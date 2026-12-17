package com.example.features.admin

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.domain.model.AccountAppealRecord
import com.example.domain.model.AdminAdCampaignRecord
import com.example.domain.model.AdminAdFormat
import com.example.domain.model.AdminBroadcastRecord
import com.example.domain.model.AdminBroadcastType
import com.example.domain.model.MAX_AD_DURATION_SECONDS
import com.example.domain.model.MIN_AD_DURATION_SECONDS
import com.example.domain.model.ModerationReportRecord
import com.example.domain.model.PublicUserProfile
import com.example.domain.model.VerificationRequestRecord
import com.example.domain.model.VideoPostRecord
import com.example.domain.repository.SocialRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AdminTab {
  VERIFICATIONS,
  REPORTS,
  APPEALS,
  VIDEOS,
  USERS,
  NOTIFICATIONS_TASKS,
  AD_CAMPAIGNS,
}

data class AdminDashboardUiState(
  val selectedTab: AdminTab = AdminTab.VERIFICATIONS,
  val verificationRequests: List<VerificationRequestRecord> = emptyList(),
  val reports: List<ModerationReportRecord> = emptyList(),
  val appeals: List<AccountAppealRecord> = emptyList(),
  val posts: List<VideoPostRecord> = emptyList(),
  val users: List<PublicUserProfile> = emptyList(),
  val broadcasts: List<AdminBroadcastRecord> = emptyList(),
  val adCampaigns: List<AdminAdCampaignRecord> = emptyList(),
  val isProcessingAction: Boolean = false,
  val noticeMessage: String? = null,
)

class AdminViewModel(
  private val socialRepository: SocialRepository,
  private val reviewerEmail: String,
  private val senderProfileProvider: () -> PublicUserProfile? = { null },
  initialTab: AdminTab = AdminTab.VERIFICATIONS,
) : ViewModel() {

  private val _uiState = MutableStateFlow(AdminDashboardUiState(selectedTab = initialTab))
  val uiState: StateFlow<AdminDashboardUiState> = _uiState.asStateFlow()

  init {
    viewModelScope.launch {
      socialRepository
        .observeAllVerificationRequestsForAdmin()
        .catch { err ->
          _uiState.update { it.copy(noticeMessage = err.message ?: "Unable to load verification requests.") }
        }
        .collect { list ->
          _uiState.update { it.copy(verificationRequests = list) }
        }
    }

    viewModelScope.launch {
      socialRepository
        .observeModerationReportsForAdmin()
        .catch { err ->
          _uiState.update { it.copy(noticeMessage = err.message ?: "Unable to load moderation reports.") }
        }
        .collect { list ->
          _uiState.update { it.copy(reports = list) }
        }
    }

    viewModelScope.launch {
      socialRepository
        .observeAllAppealsForAdmin()
        .catch { err ->
          _uiState.update { it.copy(noticeMessage = err.message ?: "Unable to load account appeals.") }
        }
        .collect { list ->
          _uiState.update { it.copy(appeals = list) }
        }
    }

    viewModelScope.launch {
      socialRepository
        .observeAllPostsForAdmin()
        .catch { err ->
          _uiState.update { it.copy(noticeMessage = err.message ?: "Unable to load published posts.") }
        }
        .collect { list ->
          _uiState.update { it.copy(posts = list) }
        }
    }

    viewModelScope.launch {
      socialRepository
        .observeAllUsersForAdmin()
        .catch { err ->
          _uiState.update { it.copy(noticeMessage = err.message ?: "Unable to load users.") }
        }
        .collect { list ->
          _uiState.update { it.copy(users = list) }
        }
    }

    viewModelScope.launch {
      socialRepository
        .observeAdminBroadcasts()
        .catch { err ->
          _uiState.update { it.copy(noticeMessage = err.message ?: "Unable to load admin broadcasts.") }
        }
        .collect { list ->
          _uiState.update { it.copy(broadcasts = list) }
        }
    }

    viewModelScope.launch {
      socialRepository
        .observeAdminAdCampaigns()
        .catch { err ->
          _uiState.update { it.copy(noticeMessage = err.message ?: "Unable to load ad campaigns.") }
        }
        .collect { list ->
          _uiState.update { it.copy(adCampaigns = list) }
        }
    }
  }

  fun selectTab(tab: AdminTab) {
    _uiState.update { it.copy(selectedTab = tab) }
  }

  fun publishBroadcast(
    type: AdminBroadcastType,
    title: String,
    message: String,
    accessKey: String = "",
    taskActionLabel: String = "",
    rewardPoints: Long = 0L,
    targetUsername: String = "",
  ) {
    if (_uiState.value.isProcessingAction) return
    val cleanTitle = title.trim()
    val cleanMessage = message.trim()
    if (cleanTitle.isBlank() && cleanMessage.isBlank()) {
      _uiState.update { it.copy(noticeMessage = "Enter a notification title or message.") }
      return
    }
    _uiState.update { it.copy(isProcessingAction = true, noticeMessage = null) }
    viewModelScope.launch {
      val record =
        AdminBroadcastRecord(
          type = type.wireValue,
          title = cleanTitle.ifBlank { type.label },
          message = cleanMessage.ifBlank { cleanTitle },
          accessKey = accessKey.trim(),
          taskActionLabel = taskActionLabel.trim(),
          rewardPoints = rewardPoints.coerceIn(0L, 100_000L),
          targetUsername = targetUsername.trim().removePrefix("@").lowercase(),
          createdByEmail = reviewerEmail,
        )
      socialRepository.publishAdminBroadcast(senderProfileProvider(), record).fold(
        onSuccess = { saved ->
          val targetLabel = if (saved.targetUsername.isBlank()) "all users" else "@${saved.targetUsername}"
          _uiState.update {
            it.copy(
              isProcessingAction = false,
              noticeMessage = "${type.label} sent to $targetLabel.",
            )
          }
        },
        onFailure = { err ->
          _uiState.update {
            it.copy(
              isProcessingAction = false,
              noticeMessage = err.message ?: "Unable to send broadcast.",
            )
          }
        },
      )
    }
  }

  fun deactivateBroadcast(broadcastId: String) {
    if (_uiState.value.isProcessingAction || broadcastId.isBlank()) return
    _uiState.update { it.copy(isProcessingAction = true, noticeMessage = null) }
    viewModelScope.launch {
      socialRepository.deactivateAdminBroadcast(broadcastId).fold(
        onSuccess = {
          _uiState.update {
            it.copy(isProcessingAction = false, noticeMessage = "Broadcast archived.")
          }
        },
        onFailure = { err ->
          _uiState.update {
            it.copy(isProcessingAction = false, noticeMessage = err.message ?: "Unable to deactivate broadcast.")
          }
        },
      )
    }
  }

  fun publishAdCampaign(
    title: String,
    headline: String,
    format: AdminAdFormat,
    mediaUrl: String,
    ctaLabel: String,
    ctaUrl: String,
    durationSeconds: Int,
  ) {
    if (_uiState.value.isProcessingAction) return
    val wasCapped = durationSeconds > MAX_AD_DURATION_SECONDS
    val safeDuration = durationSeconds.coerceIn(MIN_AD_DURATION_SECONDS, MAX_AD_DURATION_SECONDS)
    _uiState.update { it.copy(isProcessingAction = true, noticeMessage = null) }
    viewModelScope.launch {
      val campaign =
        AdminAdCampaignRecord(
          title = title.trim().ifBlank { "ZORVEX Featured Ad" },
          headline = headline.trim().ifBlank { "Sponsored showcase on ZORVEX" },
          adFormat = format.wireValue,
          mediaUrl = mediaUrl.trim(),
          ctaLabel = ctaLabel.trim().ifBlank { "Explore" },
          ctaUrl = ctaUrl.trim(),
          durationSeconds = safeDuration,
          createdByEmail = reviewerEmail,
        )
      socialRepository.publishAdminAdCampaign(campaign).fold(
        onSuccess = { saved ->
          val suffix = if (wasCapped) " (capped at 2:00 max limit)" else ""
          _uiState.update {
            it.copy(
              isProcessingAction = false,
              noticeMessage = "Live ${format.label} launched for ${saved.durationSeconds}s$suffix.",
            )
          }
        },
        onFailure = { err ->
          _uiState.update {
            it.copy(
              isProcessingAction = false,
              noticeMessage = err.message ?: "Unable to launch ad campaign.",
            )
          }
        },
      )
    }
  }

  fun toggleAdActive(adId: String, active: Boolean) {
    if (_uiState.value.isProcessingAction || adId.isBlank()) return
    _uiState.update { it.copy(isProcessingAction = true, noticeMessage = null) }
    viewModelScope.launch {
      socialRepository.toggleAdminAdActive(adId, active).fold(
        onSuccess = {
          _uiState.update {
            it.copy(
              isProcessingAction = false,
              noticeMessage = if (active) "Ad campaign resumed." else "Ad campaign paused.",
            )
          }
        },
        onFailure = { err ->
          _uiState.update {
            it.copy(isProcessingAction = false, noticeMessage = err.message ?: "Unable to update ad status.")
          }
        },
      )
    }
  }

  fun deleteAdCampaign(adId: String) {
    if (_uiState.value.isProcessingAction || adId.isBlank()) return
    _uiState.update { it.copy(isProcessingAction = true, noticeMessage = null) }
    viewModelScope.launch {
      socialRepository.deleteAdminAdCampaign(adId).fold(
        onSuccess = {
          _uiState.update {
            it.copy(isProcessingAction = false, noticeMessage = "Ad campaign removed.")
          }
        },
        onFailure = { err ->
          _uiState.update {
            it.copy(isProcessingAction = false, noticeMessage = err.message ?: "Unable to delete ad campaign.")
          }
        },
      )
    }
  }

  fun reviewVerification(
    request: VerificationRequestRecord,
    approved: Boolean,
    note: String = "",
  ) {
    if (_uiState.value.isProcessingAction) return
    _uiState.update { it.copy(isProcessingAction = true, noticeMessage = null) }
    viewModelScope.launch {
      socialRepository
        .reviewVerificationRequest(
          request = request,
          approved = approved,
          reviewerEmail = reviewerEmail,
          reviewNote = note.ifBlank { if (approved) "Approved by ZORVEX Owner" else "Rejected by ZORVEX Owner" },
        )
        .fold(
          onSuccess = {
            _uiState.update {
              it.copy(
                isProcessingAction = false,
                noticeMessage =
                  if (approved) {
                    "Verified badge granted to @${request.username}."
                  } else {
                    "Verification request for @${request.username} declined."
                  },
              )
            }
          },
          onFailure = { err ->
            _uiState.update {
              it.copy(
                isProcessingAction = false,
                noticeMessage = err.message ?: "Unable to update verification request.",
              )
            }
          },
        )
    }
  }

  fun resolveReport(
    report: ModerationReportRecord,
    dismiss: Boolean,
    deleteTargetPost: Boolean,
    suspendTargetUser: Boolean,
    note: String = "",
  ) {
    if (_uiState.value.isProcessingAction) return
    _uiState.update { it.copy(isProcessingAction = true, noticeMessage = null) }
    viewModelScope.launch {
      val resolvedNote =
        note.ifBlank {
          when {
            dismiss -> "Dismissed by ZORVEX Owner"
            deleteTargetPost && suspendTargetUser -> "Post deleted & user suspended"
            deleteTargetPost -> "Violating post removed"
            suspendTargetUser -> "Account suspended by ZORVEX Owner"
            else -> "Resolved"
          }
        }
      socialRepository
        .resolveModerationReport(
          report = report,
          dismiss = dismiss,
          deleteTargetPost = deleteTargetPost,
          suspendTargetUser = suspendTargetUser,
          reviewerEmail = reviewerEmail,
          resolutionNote = resolvedNote,
        )
        .fold(
          onSuccess = {
            _uiState.update {
              it.copy(
                isProcessingAction = false,
                noticeMessage = "Report on @${report.targetUsername.ifBlank { "post" }} resolved ($resolvedNote).",
              )
            }
          },
          onFailure = { err ->
            _uiState.update {
              it.copy(
                isProcessingAction = false,
                noticeMessage = err.message ?: "Unable to resolve report.",
              )
            }
          },
        )
    }
  }

  fun deletePost(post: VideoPostRecord) {
    if (_uiState.value.isProcessingAction) return
    _uiState.update { it.copy(isProcessingAction = true, noticeMessage = null) }
    viewModelScope.launch {
      socialRepository
        .adminDeletePost(post.postId)
        .fold(
          onSuccess = {
            _uiState.update {
              it.copy(
                isProcessingAction = false,
                noticeMessage = "Removed post by @${post.creatorUsername}.",
              )
            }
          },
          onFailure = { err ->
            _uiState.update {
              it.copy(
                isProcessingAction = false,
                noticeMessage = err.message ?: "Unable to delete post.",
              )
            }
          },
        )
    }
  }

  fun reviewAppeal(
    appeal: AccountAppealRecord,
    approved: Boolean,
    note: String = "",
  ) {
    if (_uiState.value.isProcessingAction) return
    _uiState.update { it.copy(isProcessingAction = true, noticeMessage = null) }
    viewModelScope.launch {
      socialRepository
        .reviewAccountAppeal(
          appeal = appeal,
          approved = approved,
          reviewerEmail = reviewerEmail,
          decisionNote = note.ifBlank { if (approved) "Account reinstated" else "Suspension upheld" },
        )
        .fold(
          onSuccess = {
            _uiState.update {
              it.copy(
                isProcessingAction = false,
                noticeMessage =
                  if (approved) {
                    "@${appeal.username} reinstated to active."
                  } else {
                    "Appeal for @${appeal.username} rejected."
                  },
              )
            }
          },
          onFailure = { err ->
            _uiState.update {
              it.copy(
                isProcessingAction = false,
                noticeMessage = err.message ?: "Unable to review appeal.",
              )
            }
          },
        )
    }
  }

  fun toggleUserVerified(user: PublicUserProfile) {
    if (_uiState.value.isProcessingAction) return
    val nextVerified = !user.verified
    _uiState.update { it.copy(isProcessingAction = true, noticeMessage = null) }
    viewModelScope.launch {
      socialRepository
        .moderateUserAccount(
          targetUid = user.uid,
          verified = nextVerified,
          accountStatus = null,
          reviewerEmail = reviewerEmail,
        )
        .fold(
          onSuccess = {
            _uiState.update {
              it.copy(
                isProcessingAction = false,
                noticeMessage =
                  if (nextVerified) {
                    "Granted verified badge to @${user.username}."
                  } else {
                    "Revoked verified badge from @${user.username}."
                  },
              )
            }
          },
          onFailure = { err ->
            _uiState.update {
              it.copy(
                isProcessingAction = false,
                noticeMessage = err.message ?: "Unable to update verification status.",
              )
            }
          },
        )
    }
  }

  fun toggleUserSuspended(user: PublicUserProfile) {
    if (_uiState.value.isProcessingAction) return
    val nextStatus = if (user.accountStatus.equals("suspended", ignoreCase = true)) "active" else "suspended"
    _uiState.update { it.copy(isProcessingAction = true, noticeMessage = null) }
    viewModelScope.launch {
      socialRepository
        .moderateUserAccount(
          targetUid = user.uid,
          verified = null,
          accountStatus = nextStatus,
          reviewerEmail = reviewerEmail,
        )
        .fold(
          onSuccess = {
            _uiState.update {
              it.copy(
                isProcessingAction = false,
                noticeMessage = "@${user.username} status updated to $nextStatus.",
              )
            }
          },
          onFailure = { err ->
            _uiState.update {
              it.copy(
                isProcessingAction = false,
                noticeMessage = err.message ?: "Unable to update account status.",
              )
            }
          },
        )
    }
  }

  fun dismissNotice() {
    _uiState.update { it.copy(noticeMessage = null) }
  }

  class Factory(
    private val socialRepository: SocialRepository,
    private val reviewerEmail: String,
    private val senderProfileProvider: () -> PublicUserProfile? = { null },
    private val initialTab: AdminTab = AdminTab.VERIFICATIONS,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return AdminViewModel(
        socialRepository = socialRepository,
        reviewerEmail = reviewerEmail,
        senderProfileProvider = senderProfileProvider,
        initialTab = initialTab,
      ) as T
    }
  }
}
