package com.example.domain.repository

import com.example.core.common.AppResult
import com.example.domain.model.AuthAccountSnapshot
import com.example.domain.model.CollectionVisibility
import com.example.domain.model.FollowerListVisibility
import com.example.domain.model.PrivateUserAccount
import com.example.domain.model.ProfileVisibility
import com.example.domain.model.PublicUserProfile
import kotlinx.coroutines.flow.Flow

data class ProfileUpdateRequest(
  val displayName: String,
  val rawUsername: String,
  val bio: String,
  val countryCode: String,
  val profileImageUrl: String,
  val coverImageUrl: String,
  val profileVisibility: ProfileVisibility,
  val followerListVisibility: FollowerListVisibility,
  val savedContentVisibility: CollectionVisibility,
  val likedContentVisibility: CollectionVisibility,
  val relationshipStatus: String = "",
  val relationshipPartnerUid: String = "",
  val relationshipPartnerName: String = "",
  val relationshipPartnerUsername: String = "",
  val relationshipPartnerAvatarUrl: String = "",
)

/**
 * Authentication contract isolating Firebase Authentication from UI and ViewModels.
 */
interface AuthRepository {
  fun observeAuthAccount(): Flow<AuthAccountSnapshot?>

  fun currentAccount(): AuthAccountSnapshot?

  suspend fun signInWithGoogleIdToken(idToken: String): Result<AuthAccountSnapshot>

  suspend fun signOut()

  fun emailAuthConsoleInstruction(): String
}

/**
 * Firestore user profile & private PII repository contract.
 */
interface UserProfileRepository {
  fun observePublicProfile(userId: String): Flow<PublicUserProfile?>

  fun observePrivateAccount(userId: String): Flow<PrivateUserAccount?>

  suspend fun isUsernameAvailable(rawUsername: String): Result<Boolean>

  suspend fun createUserProfileAtomically(
    userId: String,
    email: String,
    displayName: String,
    rawUsername: String,
    bio: String,
    countryCode: String,
    profileImageUrl: String,
  ): Result<PublicUserProfile>

  suspend fun updatePublicProfile(
    userId: String,
    displayName: String,
    bio: String,
    profileImageUrl: String,
  ): Result<Unit>

  suspend fun updateFullProfile(
    userId: String,
    existingProfile: PublicUserProfile,
    currentPrivateCountryCode: String,
    request: ProfileUpdateRequest,
  ): Result<PublicUserProfile>
}

interface FeedRepository {
  suspend fun healthCheck(): AppResult<Unit>
}

interface ProfileRepository {
  suspend fun healthCheck(): AppResult<Unit>
}

interface MediaUploadRepository {
  suspend fun healthCheck(): AppResult<Unit>
}

interface InboxRepository {
  suspend fun healthCheck(): AppResult<Unit>
}

interface SettingsRepository {
  suspend fun healthCheck(): AppResult<Unit>
}
