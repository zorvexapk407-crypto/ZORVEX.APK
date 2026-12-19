package com.example.domain.repository

import com.example.domain.model.AccountAppealRecord
import com.example.domain.model.AdminAdCampaignRecord
import com.example.domain.model.AdminBroadcastRecord
import com.example.domain.model.ConversationThreadRecord
import com.example.domain.model.DirectMessageRecord
import com.example.domain.model.FollowEdgeRecord
import com.example.domain.model.HashtagStatItem
import com.example.domain.model.MessageMediaType
import com.example.domain.model.ModerationReportRecord
import com.example.domain.model.PostCommentRecord
import com.example.domain.model.PublicUserProfile
import com.example.domain.model.PublishAudience
import com.example.domain.model.UserNotificationRecord
import com.example.domain.model.VerificationRequestRecord
import com.example.domain.model.VideoPostRecord
import com.example.domain.model.VideoReactionKind
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

data class PublishVideoPostInput(
  val postId: String = "",
  val ownerProfile: PublicUserProfile,
  val title: String,
  val caption: String,
  val hashtags: List<String>,
  val audience: PublishAudience,
  val videoUri: String,
  val coverImageUrl: String = "",
  val soundTitle: String = "Original Sound",
  val durationMs: Long,
  val allowComments: Boolean,
  val allowDuetRemix: Boolean,
  val aiGenerated: Boolean,
  val mediaType: String = "video",
  val locationName: String = "",
  val videoLanguage: String = "English",
  val contentDisclosure: Boolean = false,
  val autoCheckCopyright: Boolean = false,
  val allowVisualSearch: Boolean = true,
  val allowHighQualityUpload: Boolean = true,
  val postAsTemplate: Boolean = false,
  val ageRestricted: Boolean = false,
)

interface SocialRepository {
  // Feed & Posts
  fun observePublicPosts(): Flow<List<VideoPostRecord>>

  fun observeUserPosts(targetUid: String, viewerUid: String): Flow<List<VideoPostRecord>>

  suspend fun publishVideoPost(input: PublishVideoPostInput): Result<VideoPostRecord>

  suspend fun deleteVideoPost(postId: String): Result<Unit>

  // Post Interactions (Liked / Reactions / Saved / Share)
  fun observeLikedPostIds(userUid: String): Flow<Set<String>>

  fun observeLikedReactions(userUid: String): Flow<Map<String, VideoReactionKind>> = flowOf(emptyMap())

  fun observeSavedPostIds(userUid: String): Flow<Set<String>>

  suspend fun toggleLikePost(
    actor: PublicUserProfile,
    postId: String,
    postOwnerUid: String,
    isCurrentlyLiked: Boolean,
    isFirestorePost: Boolean,
  ): Result<Boolean>

  suspend fun reactToPost(
    actor: PublicUserProfile,
    postId: String,
    postOwnerUid: String,
    reaction: VideoReactionKind,
    previousReaction: VideoReactionKind?,
    isFirestorePost: Boolean,
  ): Result<VideoReactionKind?> =
    toggleLikePost(
      actor = actor,
      postId = postId,
      postOwnerUid = postOwnerUid,
      isCurrentlyLiked = previousReaction == reaction,
      isFirestorePost = isFirestorePost,
    ).map { liked -> if (liked) reaction else null }

  suspend fun toggleSavePost(
    actorUid: String,
    postId: String,
    isCurrentlySaved: Boolean,
    isFirestorePost: Boolean,
  ): Result<Boolean>

  suspend fun recordSharePost(postId: String, isFirestorePost: Boolean): Result<Unit>
  suspend fun recordViewPost(postId: String, isFirestorePost: Boolean): Result<Unit> = Result.success(Unit)

  // Comments
  fun observeComments(
    postId: String,
    postAudience: String,
    postOwnerUid: String,
    viewerUid: String,
  ): Flow<List<PostCommentRecord>>

  suspend fun addComment(
    author: PublicUserProfile,
    postId: String,
    postOwnerUid: String,
    postAudience: String,
    text: String,
    replyToCommentId: String = "",
    replyToUsername: String = "",
    voiceUri: String = "",
    voiceDurationMs: Long = 0L,
    imageUri: String = "",
    mentions: List<String> = emptyList(),
  ): Result<PostCommentRecord>

  suspend fun toggleCommentLike(
    actorUid: String,
    postId: String,
    commentId: String,
    isCurrentlyLiked: Boolean,
    isFirestorePost: Boolean,
  ): Result<Boolean> = Result.success(!isCurrentlyLiked)

  suspend fun deleteComment(postId: String, commentId: String, isFirestorePost: Boolean): Result<Unit>

  // Creator Discovery & Follow Graph
  fun observePublicCreators(): Flow<List<PublicUserProfile>>

  fun observeFollowingEdges(targetUid: String, viewerUid: String): Flow<List<FollowEdgeRecord>>

  fun observeFollowerEdges(targetUid: String, viewerUid: String): Flow<List<FollowEdgeRecord>>

  suspend fun toggleFollow(
    follower: PublicUserProfile,
    target: PublicUserProfile,
    currentlyFollowing: Boolean,
  ): Result<Boolean>

  // Notifications
  fun observeNotifications(userUid: String): Flow<List<UserNotificationRecord>>

  suspend fun markNotificationRead(userUid: String, notifId: String): Result<Unit>

  suspend fun markAllNotificationsRead(userUid: String): Result<Unit>

  // Direct & Group Messaging
  fun observeConversations(userUid: String): Flow<List<ConversationThreadRecord>>

  fun observeMessages(convId: String, viewerUid: String): Flow<List<DirectMessageRecord>>

  suspend fun sendDirectMessage(
    sender: PublicUserProfile,
    recipient: PublicUserProfile,
    text: String,
  ): Result<DirectMessageRecord>

  suspend fun createGroupConversation(
    creator: PublicUserProfile,
    members: List<PublicUserProfile>,
    groupName: String,
  ): Result<ConversationThreadRecord> =
    Result.failure(UnsupportedOperationException("Group chats unavailable"))

  suspend fun renameGroupConversation(
    convId: String,
    newName: String,
  ): Result<Unit> = Result.success(Unit)

  suspend fun sendConversationMessage(
    sender: PublicUserProfile,
    conversation: ConversationThreadRecord,
    text: String,
    messageType: MessageMediaType = MessageMediaType.TEXT,
    attachmentUri: String = "",
    attachmentName: String = "",
    voiceDurationMs: Long = 0L,
  ): Result<DirectMessageRecord> =
    Result.failure(UnsupportedOperationException("Rich messages unavailable"))

  // Verification Requests, Appeals, Moderation Reports & Admin Moderation
  suspend fun submitVerificationRequest(
    profile: PublicUserProfile,
    category: String,
    reason: String,
  ): Result<VerificationRequestRecord> =
    Result.failure(UnsupportedOperationException("Verification submission unavailable"))

  fun observeMyVerificationRequests(uid: String): Flow<List<VerificationRequestRecord>> =
    flowOf(emptyList())

  fun observeAllVerificationRequestsForAdmin(): Flow<List<VerificationRequestRecord>> =
    flowOf(emptyList())

  suspend fun reviewVerificationRequest(
    request: VerificationRequestRecord,
    approved: Boolean,
    reviewerEmail: String,
    reviewNote: String,
  ): Result<Unit> = Result.success(Unit)

  suspend fun submitAccountAppeal(
    uid: String,
    username: String,
    email: String,
    reason: String,
  ): Result<AccountAppealRecord> =
    Result.failure(UnsupportedOperationException("Appeal submission unavailable"))

  fun observeMyAppeals(uid: String): Flow<List<AccountAppealRecord>> = flowOf(emptyList())

  fun observeAllAppealsForAdmin(): Flow<List<AccountAppealRecord>> = flowOf(emptyList())

  suspend fun reviewAccountAppeal(
    appeal: AccountAppealRecord,
    approved: Boolean,
    reviewerEmail: String,
    decisionNote: String,
  ): Result<Unit> = Result.success(Unit)

  fun observeAllUsersForAdmin(): Flow<List<PublicUserProfile>> = flowOf(emptyList())

  suspend fun moderateUserAccount(
    targetUid: String,
    verified: Boolean? = null,
    accountStatus: String? = null,
    reviewerEmail: String,
  ): Result<Unit> = Result.success(Unit)

  fun observeAllPostsForAdmin(): Flow<List<VideoPostRecord>> = flowOf(emptyList())

  suspend fun adminDeletePost(postId: String): Result<Unit> = deleteVideoPost(postId)

  suspend fun submitModerationReport(
    reporter: PublicUserProfile,
    targetType: String,
    targetPostId: String,
    targetUserUid: String,
    targetUsername: String,
    reason: String,
    details: String,
  ): Result<ModerationReportRecord> =
    Result.failure(UnsupportedOperationException("Moderation reporting unavailable"))

  fun observeModerationReportsForAdmin(): Flow<List<ModerationReportRecord>> = flowOf(emptyList())

  suspend fun resolveModerationReport(
    report: ModerationReportRecord,
    dismiss: Boolean,
    deleteTargetPost: Boolean,
    suspendTargetUser: Boolean,
    reviewerEmail: String,
    resolutionNote: String,
  ): Result<Unit> = Result.success(Unit)

  fun observeHashtagStats(): Flow<List<HashtagStatItem>> = flowOf(emptyList())

  // Admin App Notifications, Keys, Tasks & Multi-Format Ads (Max 2 Minutes = 120s)
  fun observeAdminBroadcasts(): Flow<List<AdminBroadcastRecord>> = flowOf(emptyList())

  suspend fun publishAdminBroadcast(
    senderProfile: PublicUserProfile?,
    record: AdminBroadcastRecord,
  ): Result<AdminBroadcastRecord> =
    Result.failure(UnsupportedOperationException("Admin broadcasts unavailable"))

  suspend fun deactivateAdminBroadcast(broadcastId: String): Result<Unit> = Result.success(Unit)

  fun observeAdminAdCampaigns(): Flow<List<AdminAdCampaignRecord>> = flowOf(emptyList())

  suspend fun publishAdminAdCampaign(
    campaign: AdminAdCampaignRecord,
  ): Result<AdminAdCampaignRecord> =
    Result.failure(UnsupportedOperationException("Admin ad runner unavailable"))

  suspend fun toggleAdminAdActive(adId: String, active: Boolean): Result<Unit> = Result.success(Unit)

  suspend fun deleteAdminAdCampaign(adId: String): Result<Unit> = Result.success(Unit)

  suspend fun recordAdImpression(adId: String): Result<Unit> = Result.success(Unit)
}
