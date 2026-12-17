package com.example.features.profile

import com.example.domain.model.CollectionVisibility
import com.example.domain.model.FollowerListVisibility
import com.example.domain.model.ProfileVisibility
import com.example.domain.model.PublicUserProfile
import com.example.domain.model.RelationshipStatusKind
import com.example.domain.repository.MediaStorageAvailability
import com.example.features.auth.UsernameAvailabilityState

enum class ProfileTab {
  VIDEOS,
  SAVED,
  LIKED,
}

sealed interface ProfileLoadState {
  data object Loading : ProfileLoadState

  data object Empty : ProfileLoadState

  data class Ready(val profile: PublicUserProfile) : ProfileLoadState

  data class Error(val message: String) : ProfileLoadState
}

data class ProfileEditorUiState(
  val displayName: String = "",
  val username: String = "",
  val bio: String = "",
  val countryCode: String = "",
  val profileImageUrl: String = "",
  val coverImageUrl: String = "",
  val profileVisibility: ProfileVisibility = ProfileVisibility.PUBLIC,
  val followerListVisibility: FollowerListVisibility = FollowerListVisibility.PUBLIC,
  val savedContentVisibility: CollectionVisibility = CollectionVisibility.PRIVATE,
  val likedContentVisibility: CollectionVisibility = CollectionVisibility.PRIVATE,
  val relationshipStatus: RelationshipStatusKind = RelationshipStatusKind.NONE,
  val relationshipPartnerUid: String = "",
  val relationshipPartnerName: String = "",
  val relationshipPartnerUsername: String = "",
  val relationshipPartnerAvatarUrl: String = "",
  val usernameAvailability: UsernameAvailabilityState = UsernameAvailabilityState.IDLE,
  val displayNameError: String? = null,
  val usernameError: String? = null,
  val bioError: String? = null,
  val countryCodeError: String? = null,
  val profileImageUrlError: String? = null,
  val coverImageUrlError: String? = null,
  val isSaving: Boolean = false,
  val saveError: String? = null,
  val saveSuccessMessage: String? = null,
  val mediaStorageAvailability: MediaStorageAvailability = MediaStorageAvailability.NotConfigured,
) {
  /**
   * Computes a live preview model while editing without mutating backend-protected fields
   * (`followersCount`, `followingCount`, `likesCount`, `verified`, `uid`, `createdAt`).
   */
  fun toPreviewProfile(baseProfile: PublicUserProfile): PublicUserProfile {
    val cleanHandle = username.trim().lowercase().removePrefix("@").ifBlank { baseProfile.username }
    return baseProfile.copy(
      displayName = displayName.trim().ifBlank { baseProfile.displayName },
      username = cleanHandle,
      bio = bio.trim(),
      countryCode = countryCode.trim().uppercase(),
      profileImageUrl = profileImageUrl.trim(),
      coverImageUrl = coverImageUrl.trim(),
      profileVisibility = profileVisibility.wireValue,
      followerListVisibility = followerListVisibility.wireValue,
      savedContentVisibility = savedContentVisibility.wireValue,
      likedContentVisibility = likedContentVisibility.wireValue,
      relationshipStatus = relationshipStatus.wireValue,
      relationshipPartnerUid = relationshipPartnerUid.trim(),
      relationshipPartnerName = relationshipPartnerName.trim(),
      relationshipPartnerUsername = relationshipPartnerUsername.trim().lowercase().removePrefix("@"),
      relationshipPartnerAvatarUrl = relationshipPartnerAvatarUrl.trim(),
    )
  }
}

data class ProfileScreenUiState(
  val activeTab: ProfileTab = ProfileTab.VIDEOS,
  val editor: ProfileEditorUiState = ProfileEditorUiState(),
)
