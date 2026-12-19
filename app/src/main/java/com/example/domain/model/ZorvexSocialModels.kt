package com.example.domain.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class VideoReactionKind(
  val wireValue: String,
  val emoji: String,
  val label: String,
) {
  LIKE("like", "❤️", "Like"),
  FIRE("fire", "🔥", "Fire"),
  HAHA("haha", "😂", "Haha"),
  WOW("wow", "😮", "Wow"),
  LOVE("love", "💜", "Love"),
  CLAP("clap", "👏", "Clap");

  companion object {
    fun fromWire(raw: String?): VideoReactionKind =
      entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: LIKE
  }
}

enum class MessageMediaType(val wireValue: String) {
  TEXT("text"),
  VOICE("voice"),
  IMAGE("image"),
  DOCUMENT("document"),
  CALL("call");

  companion object {
    fun fromWire(raw: String?): MessageMediaType =
      entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: TEXT
  }
}

@Keep
@IgnoreExtraProperties
data class VideoPostRecord(
  @DocumentId val postId: String = "",
  val ownerUid: String = "",
  val creatorDisplayName: String = "",
  val creatorUsername: String = "",
  val title: String = "",
  val caption: String = "",
  val hashtags: List<String> = emptyList(),
  val audience: String = PublishAudience.PUBLIC.wireValue,
  val videoUri: String = "",
  val coverImageUrl: String = "",
  val soundTitle: String = "Original Sound",
  val durationMs: Long = 5_000L,
  val allowComments: Boolean = true,
  val allowDuetRemix: Boolean = true,
  val aiGenerated: Boolean = false,
  val mediaType: String = "video",
  val locationName: String = "",
  val videoLanguage: String = "English",
  val contentDisclosure: Boolean = false,
  val autoCheckCopyright: Boolean = false,
  val allowVisualSearch: Boolean = true,
  val allowHighQualityUpload: Boolean = true,
  val postAsTemplate: Boolean = false,
  val ageRestricted: Boolean = false,
  val likeCount: Long = 0L,
  val commentCount: Long = 0L,
  val shareCount: Long = 0L,
  val saveCount: Long = 0L,
  val viewCount: Long = 0L,
  val reactionCounts: Map<String, Long> = emptyMap(),
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> =
    mapOf(
      "ownerUid" to ownerUid,
      "creatorDisplayName" to creatorDisplayName.trim().take(50).ifBlank { "Creator" },
      "creatorUsername" to creatorUsername.trim().lowercase().take(24),
      "title" to title.trim().take(100),
      "caption" to caption.trim().take(500),
      "hashtags" to hashtags.take(6).map { it.trim().removePrefix("#").lowercase().take(32) }.filter { it.isNotBlank() },
      "audience" to audience.ifBlank { PublishAudience.PUBLIC.wireValue },
      "videoUri" to videoUri.trim().take(500),
      "coverImageUrl" to coverImageUrl.trim().take(500),
      "soundTitle" to soundTitle.trim().take(80).ifBlank { "Original Sound" },
      "durationMs" to durationMs.coerceAtLeast(500L),
      "allowComments" to allowComments,
      "allowDuetRemix" to allowDuetRemix,
      "aiGenerated" to aiGenerated,
      "mediaType" to mediaType.ifBlank { "video" },
      "locationName" to locationName.trim().take(80),
      "videoLanguage" to videoLanguage.trim().take(40).ifBlank { "English" },
      "contentDisclosure" to contentDisclosure,
      "autoCheckCopyright" to autoCheckCopyright,
      "allowVisualSearch" to allowVisualSearch,
      "allowHighQualityUpload" to allowHighQualityUpload,
      "postAsTemplate" to postAsTemplate,
      "ageRestricted" to ageRestricted,
      "likeCount" to 0L,
      "commentCount" to 0L,
      "shareCount" to 0L,
      "saveCount" to 0L,
      "reactionCounts" to emptyMap<String, Long>(),
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
}

data class HashtagStatItem(
  val tag: String,
  val videoCount: Long,
  val creatorCount: Long,
)

@Keep
@IgnoreExtraProperties
data class ModerationReportRecord(
  @DocumentId val reportId: String = "",
  val reporterUid: String = "",
  val reporterUsername: String = "",
  val targetType: String = "post",
  val targetPostId: String = "",
  val targetUserUid: String = "",
  val targetUsername: String = "",
  val reason: String = "",
  val details: String = "",
  val status: String = "pending",
  val reviewedBy: String = "",
  val resolutionNote: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> =
    mapOf(
      "reporterUid" to reporterUid,
      "reporterUsername" to reporterUsername.trim().lowercase().take(24),
      "targetType" to if (targetType == "user") "user" else "post",
      "targetPostId" to targetPostId.take(128),
      "targetUserUid" to targetUserUid.take(128),
      "targetUsername" to targetUsername.trim().lowercase().take(24),
      "reason" to reason.trim().take(80).ifBlank { "Community Guidelines Violation" },
      "details" to details.trim().take(300),
      "status" to "pending",
      "reviewedBy" to "",
      "resolutionNote" to "",
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class PostCommentRecord(
  @DocumentId val commentId: String = "",
  val authorUid: String = "",
  val authorDisplayName: String = "",
  val authorUsername: String = "",
  val postOwnerUid: String = "",
  val postAudience: String = PublishAudience.PUBLIC.wireValue,
  val text: String = "",
  val replyToCommentId: String = "",
  val replyToUsername: String = "",
  val voiceUri: String = "",
  val voiceDurationMs: Long = 0L,
  val imageUri: String = "",
  val mentions: List<String> = emptyList(),
  val likeCount: Long = 0L,
  val likedByUids: List<String> = emptyList(),
  @ServerTimestamp val createdAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> =
    mapOf(
      "authorUid" to authorUid,
      "authorDisplayName" to authorDisplayName.trim().take(50).ifBlank { "Creator" },
      "authorUsername" to authorUsername.trim().lowercase().take(24),
      "postOwnerUid" to postOwnerUid,
      "postAudience" to postAudience,
      "text" to text.trim().take(300),
      "replyToCommentId" to replyToCommentId.take(128),
      "replyToUsername" to replyToUsername.trim().lowercase().take(24),
      "voiceUri" to voiceUri.trim().take(500),
      "voiceDurationMs" to voiceDurationMs.coerceAtLeast(0L),
      "imageUri" to imageUri.trim().take(500),
      "mentions" to mentions.take(5).map { it.trim().removePrefix("@").lowercase().take(24) }.filter { it.isNotBlank() },
      "likeCount" to 0L,
      "likedByUids" to emptyList<String>(),
      "createdAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class FollowEdgeRecord(
  @DocumentId val followId: String = "",
  val followerUid: String = "",
  val followerDisplayName: String = "",
  val followerUsername: String = "",
  val targetUid: String = "",
  val targetDisplayName: String = "",
  val targetUsername: String = "",
  val publicEdge: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> =
    mapOf(
      "followerUid" to followerUid,
      "followerDisplayName" to followerDisplayName.trim().take(50).ifBlank { "Creator" },
      "followerUsername" to followerUsername.trim().lowercase().take(24),
      "targetUid" to targetUid,
      "targetDisplayName" to targetDisplayName.trim().take(50).ifBlank { "Creator" },
      "targetUsername" to targetUsername.trim().lowercase().take(24),
      "publicEdge" to publicEdge,
      "createdAt" to FieldValue.serverTimestamp(),
    )
}

enum class NotificationKind(val wireValue: String) {
  LIKE("like"),
  COMMENT("comment"),
  FOLLOW("follow"),
  MESSAGE("message"),
  MENTION("mention"),
  SYSTEM("system"),
}

@Keep
@IgnoreExtraProperties
data class UserNotificationRecord(
  @DocumentId val notifId: String = "",
  val recipientUid: String = "",
  val actorUid: String = "",
  val actorDisplayName: String = "",
  val actorUsername: String = "",
  val type: String = NotificationKind.SYSTEM.wireValue,
  val title: String = "",
  val body: String = "",
  val targetPostId: String = "",
  val read: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> =
    mapOf(
      "recipientUid" to recipientUid,
      "actorUid" to actorUid,
      "actorDisplayName" to actorDisplayName.trim().take(50).ifBlank { "Creator" },
      "actorUsername" to actorUsername.trim().lowercase().take(24),
      "type" to type,
      "title" to title.trim().take(80).ifBlank { "Activity" },
      "body" to body.trim().take(240).ifBlank { "New update on ZORVEX" },
      "targetPostId" to targetPostId.take(128),
      "read" to false,
      "createdAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class ConversationThreadRecord(
  @DocumentId val convId: String = "",
  val participantUids: List<String> = emptyList(),
  val participantNames: List<String> = emptyList(),
  val participantUsernames: List<String> = emptyList(),
  val isGroup: Boolean = false,
  val groupName: String = "",
  val adminUid: String = "",
  val lastMessage: String = "",
  val lastSenderUid: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class DirectMessageRecord(
  @DocumentId val messageId: String = "",
  val senderUid: String = "",
  val senderDisplayName: String = "",
  val senderUsername: String = "",
  val participantUids: List<String> = emptyList(),
  val text: String = "",
  val messageType: String = MessageMediaType.TEXT.wireValue,
  val attachmentUri: String = "",
  val attachmentName: String = "",
  val voiceDurationMs: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> =
    mapOf(
      "senderUid" to senderUid,
      "senderDisplayName" to senderDisplayName.trim().take(50).ifBlank { "Creator" },
      "senderUsername" to senderUsername.trim().lowercase().take(24),
      "participantUids" to participantUids,
      "text" to text.trim().take(500).ifBlank { "Attachment" },
      "messageType" to messageType.ifBlank { MessageMediaType.TEXT.wireValue },
      "attachmentUri" to attachmentUri.trim().take(500),
      "attachmentName" to attachmentName.trim().take(120),
      "voiceDurationMs" to voiceDurationMs.coerceAtLeast(0L),
      "createdAt" to FieldValue.serverTimestamp(),
    )
}

fun buildCanonicalConversationId(uidA: String, uidB: String): String =
  if (uidA <= uidB) "${uidA}__${uidB}" else "${uidB}__${uidA}"

const val MIN_AD_DURATION_SECONDS = 5
const val MAX_AD_DURATION_SECONDS = 120

enum class AdminBroadcastType(
  val wireValue: String,
  val label: String,
) {
  ANNOUNCEMENT("announcement", "App Notice"),
  KEY_DROP("key_drop", "Message & Key"),
  USER_TASK("user_task", "User Task");

  companion object {
    fun fromWire(raw: String?): AdminBroadcastType =
      entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: ANNOUNCEMENT
  }
}

@Keep
@IgnoreExtraProperties
data class AdminBroadcastRecord(
  @DocumentId val broadcastId: String = "",
  val type: String = AdminBroadcastType.ANNOUNCEMENT.wireValue,
  val title: String = "",
  val message: String = "",
  val accessKey: String = "",
  val taskActionLabel: String = "",
  val rewardPoints: Long = 0L,
  val targetUsername: String = "",
  val createdByEmail: String = "",
  val active: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  fun toCreateMap(): Map<String, Any> =
    mapOf(
      "type" to AdminBroadcastType.fromWire(type).wireValue,
      "title" to title.trim().take(80).ifBlank { "ZORVEX Notice" },
      "message" to message.trim().take(400).ifBlank { "Update from ZORVEX Owner" },
      "accessKey" to accessKey.trim().take(64),
      "taskActionLabel" to taskActionLabel.trim().take(48),
      "rewardPoints" to rewardPoints.coerceIn(0L, 100_000L),
      "targetUsername" to targetUsername.trim().removePrefix("@").lowercase().take(24),
      "createdByEmail" to createdByEmail.trim().take(128),
      "active" to active,
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
}

enum class AdminAdFormat(
  val wireValue: String,
  val label: String,
) {
  VIDEO_REEL("video_reel", "Video Reel Ad"),
  INTERSTITIAL("interstitial", "Interstitial Ad"),
  BANNER("banner", "Banner Ad"),
  REWARDED("rewarded", "Rewarded Ad"),
  SPONSORED_CARD("sponsored_card", "Sponsored Card");

  companion object {
    fun fromWire(raw: String?): AdminAdFormat =
      entries.firstOrNull { it.wireValue.equals(raw, ignoreCase = true) } ?: VIDEO_REEL
  }
}

@Keep
@IgnoreExtraProperties
data class AdminAdCampaignRecord(
  @DocumentId val adId: String = "",
  val title: String = "",
  val headline: String = "",
  val adFormat: String = AdminAdFormat.VIDEO_REEL.wireValue,
  val mediaUrl: String = "",
  val ctaLabel: String = "Explore Now",
  val ctaUrl: String = "",
  val durationSeconds: Int = 30,
  val active: Boolean = true,
  val impressions: Long = 0L,
  val createdByEmail: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val clampedDurationSeconds: Int
    get() = durationSeconds.coerceIn(MIN_AD_DURATION_SECONDS, MAX_AD_DURATION_SECONDS)

  fun toCreateMap(): Map<String, Any> =
    mapOf(
      "title" to title.trim().take(80).ifBlank { "ZORVEX Sponsored" },
      "headline" to headline.trim().take(220).ifBlank { "Discover featured creator campaign" },
      "adFormat" to AdminAdFormat.fromWire(adFormat).wireValue,
      "mediaUrl" to mediaUrl.trim().take(500),
      "ctaLabel" to ctaLabel.trim().take(36).ifBlank { "Learn More" },
      "ctaUrl" to ctaUrl.trim().take(300),
      "durationSeconds" to clampedDurationSeconds,
      "active" to active,
      "impressions" to 0L,
      "createdByEmail" to createdByEmail.trim().take(128),
      "createdAt" to FieldValue.serverTimestamp(),
      "updatedAt" to FieldValue.serverTimestamp(),
    )
}

