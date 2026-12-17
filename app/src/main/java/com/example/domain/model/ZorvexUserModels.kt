package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ProfileVisibility(val wireValue: String) {
  PUBLIC("public"),
  PRIVATE("private");

  companion object {
    fun fromWire(raw: String?): ProfileVisibility =
      entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: PUBLIC
  }
}

enum class FollowerListVisibility(val wireValue: String) {
  PUBLIC("public"),
  FOLLOWERS("followers"),
  PRIVATE("private");

  companion object {
    fun fromWire(raw: String?): FollowerListVisibility =
      entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: PUBLIC
  }
}

enum class CollectionVisibility(val wireValue: String) {
  PRIVATE("private"),
  PUBLIC("public");

  companion object {
    fun fromWire(raw: String?): CollectionVisibility =
      entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: PRIVATE
  }
}

enum class RelationshipStatusKind(
  val wireValue: String,
  val label: String,
  val emoji: String,
) {
  NONE("", "Not set", "✦"),
  SINGLE("single", "Single", "✨"),
  COUPLE("couple", "Couple", "💞"),
  ENGAGED("engaged", "Engaged", "💍"),
  MARRIED("married", "Married", "👑"),
  BEST_FRIENDS("best_friends", "Best Friends", "♾️"),
  COMPLICATED("complicated", "It's Complicated", "⚡");

  companion object {
    fun fromWire(raw: String?): RelationshipStatusKind =
      entries.firstOrNull { it.wireValue.equals(raw?.trim(), ignoreCase = true) } ?: NONE
  }
}

@Keep
@IgnoreExtraProperties
data class PublicUserProfile(
  @DocumentId val documentId: String = "",
  val uid: String = "",
  val displayName: String = "",
  val username: String = "",
  val profileImageUrl: String = "",
  val coverImageUrl: String = "",
  val bio: String = "",
  val countryCode: String = "",
  val followersCount: Long = 0L,
  val followingCount: Long = 0L,
  val likesCount: Long = 0L,
  val accountStatus: String = "active",
  val verified: Boolean = false,
  val profileVisibility: String = ProfileVisibility.PUBLIC.wireValue,
  val followerListVisibility: String = FollowerListVisibility.PUBLIC.wireValue,
  val savedContentVisibility: String = CollectionVisibility.PRIVATE.wireValue,
  val likedContentVisibility: String = CollectionVisibility.PRIVATE.wireValue,
  val relationshipStatus: String = "",
  val relationshipPartnerUid: String = "",
  val relationshipPartnerName: String = "",
  val relationshipPartnerUsername: String = "",
  val relationshipPartnerAvatarUrl: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun resolvedProfileVisibility(): ProfileVisibility = ProfileVisibility.fromWire(profileVisibility)

  fun resolvedFollowerListVisibility(): FollowerListVisibility =
    FollowerListVisibility.fromWire(followerListVisibility)

  fun resolvedSavedContentVisibility(): CollectionVisibility =
    CollectionVisibility.fromWire(savedContentVisibility)

  fun resolvedLikedContentVisibility(): CollectionVisibility =
    CollectionVisibility.fromWire(likedContentVisibility)

  fun resolvedRelationshipStatus(): RelationshipStatusKind =
    RelationshipStatusKind.fromWire(relationshipStatus)

  fun toCreateMap(): Map<String, Any> =
    mapOf(
      "uid" to uid,
      "displayName" to displayName,
      "username" to username,
      "profileImageUrl" to profileImageUrl,
      "coverImageUrl" to coverImageUrl,
      "bio" to bio,
      "countryCode" to countryCode,
      "followersCount" to 0L,
      "followingCount" to 0L,
      "likesCount" to 0L,
      "accountStatus" to "active",
      "verified" to false,
      "profileVisibility" to profileVisibility,
      "followerListVisibility" to followerListVisibility,
      "savedContentVisibility" to savedContentVisibility,
      "likedContentVisibility" to likedContentVisibility,
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class PrivateUserAccount(
  @DocumentId val documentId: String = "",
  val uid: String = "",
  val email: String = "",
  val countryCode: String = "",
  val authProvider: String = "google",
  val accountStatus: String = "active",
  val role: String = "member",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> =
    mapOf(
      "uid" to uid,
      "email" to email,
      "countryCode" to countryCode,
      "authProvider" to "google",
      "accountStatus" to "active",
      "role" to "member",
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
}

data class AuthAccountSnapshot(
  val uid: String,
  val email: String,
  val displayName: String,
  val photoUrl: String,
  val isEmailVerified: Boolean,
)

const val OWNER_ADMIN_EMAIL = "zorvexapk407@gmail.com"

fun isOwnerAdminEmail(email: String?): Boolean =
  email?.trim()?.equals(OWNER_ADMIN_EMAIL, ignoreCase = true) == true

@Keep
@IgnoreExtraProperties
data class VerificationRequestRecord(
  @DocumentId val requestId: String = "",
  val uid: String = "",
  val username: String = "",
  val displayName: String = "",
  val reason: String = "",
  val category: String = "Creator",
  val status: String = "pending",
  val reviewedBy: String = "",
  val reviewNote: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> =
    mapOf(
      "uid" to uid,
      "username" to username.trim().lowercase().take(24),
      "displayName" to displayName.trim().take(50).ifBlank { "Creator" },
      "reason" to reason.trim().take(300),
      "category" to category.trim().take(40).ifBlank { "Creator" },
      "status" to "pending",
      "reviewedBy" to "",
      "reviewNote" to "",
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class AccountAppealRecord(
  @DocumentId val appealId: String = "",
  val uid: String = "",
  val username: String = "",
  val email: String = "",
  val reason: String = "",
  val status: String = "pending",
  val reviewedBy: String = "",
  val decisionNote: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> =
    mapOf(
      "uid" to uid,
      "username" to username.trim().lowercase().take(24),
      "email" to email.trim().take(254),
      "reason" to reason.trim().take(400),
      "status" to "pending",
      "reviewedBy" to "",
      "decisionNote" to "",
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
}

