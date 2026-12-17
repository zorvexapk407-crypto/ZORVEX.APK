package com.example.data.social

import com.example.core.validation.HashtagAnalytics
import com.example.domain.model.AccountAppealRecord
import com.example.domain.model.AdminAdCampaignRecord
import com.example.domain.model.AdminAdFormat
import com.example.domain.model.AdminBroadcastRecord
import com.example.domain.model.AdminBroadcastType
import com.example.domain.model.ConversationThreadRecord
import com.example.domain.model.DirectMessageRecord
import com.example.domain.model.FollowEdgeRecord
import com.example.domain.model.HashtagStatItem
import com.example.domain.model.MAX_AD_DURATION_SECONDS
import com.example.domain.model.MIN_AD_DURATION_SECONDS
import com.example.domain.model.MessageMediaType
import com.example.domain.model.ModerationReportRecord
import com.example.domain.model.NotificationKind
import com.example.domain.model.PostCommentRecord
import com.example.domain.model.ProfileVisibility
import com.example.domain.model.PublicUserProfile
import com.example.domain.model.PublishAudience
import com.example.domain.model.UserNotificationRecord
import com.example.domain.model.VerificationRequestRecord
import com.example.domain.model.VideoPostRecord
import com.example.domain.model.VideoReactionKind
import com.example.domain.model.buildCanonicalConversationId
import com.example.domain.repository.PublishVideoPostInput
import com.example.domain.repository.SocialRepository
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.util.UUID

/**
 * Deterministic in-memory SocialRepository used for unit/UI/Robolectric integration tests and
 * fallback environments where Firebase Play Services are unavailable.
 */
class InMemorySocialRepository(
  initialCreators: List<PublicUserProfile> = emptyList(),
  initialPosts: List<VideoPostRecord> = emptyList(),
) : SocialRepository {

  private val posts = MutableStateFlow(initialPosts)
  private val creators = MutableStateFlow(initialCreators)
  private val likedReactionsByUser = MutableStateFlow<Map<String, Map<String, VideoReactionKind>>>(emptyMap())
  private val savedByUser = MutableStateFlow<Map<String, Set<String>>>(emptyMap())
  private val commentsByPost = MutableStateFlow<Map<String, List<PostCommentRecord>>>(emptyMap())
  private val followEdges = MutableStateFlow<List<FollowEdgeRecord>>(emptyList())
  private val notificationsByUser = MutableStateFlow<Map<String, List<UserNotificationRecord>>>(emptyMap())
  private val conversations = MutableStateFlow<List<ConversationThreadRecord>>(emptyList())
  private val messagesByConv = MutableStateFlow<Map<String, List<DirectMessageRecord>>>(emptyMap())
  private val verificationRequests = MutableStateFlow<List<VerificationRequestRecord>>(emptyList())
  private val appeals = MutableStateFlow<List<AccountAppealRecord>>(emptyList())
  private val moderationReports = MutableStateFlow<List<ModerationReportRecord>>(emptyList())
  private val adminBroadcasts = MutableStateFlow<List<AdminBroadcastRecord>>(emptyList())
  private val adminAdCampaigns = MutableStateFlow<List<AdminAdCampaignRecord>>(emptyList())

  fun seedCreators(list: List<PublicUserProfile>) {
    creators.value = list
  }

  override fun observePublicPosts(): Flow<List<VideoPostRecord>> =
    posts.map { list -> list.filter { it.audience == PublishAudience.PUBLIC.wireValue } }

  override fun observeUserPosts(targetUid: String, viewerUid: String): Flow<List<VideoPostRecord>> =
    posts.map { list ->
      list.filter {
        it.ownerUid == targetUid &&
          (targetUid == viewerUid || it.audience == PublishAudience.PUBLIC.wireValue)
      }
    }

  override suspend fun publishVideoPost(input: PublishVideoPostInput): Result<VideoPostRecord> {
    val postId = input.postId.ifBlank { "post_${UUID.randomUUID().toString().take(12)}" }
    val now = Timestamp.now()
    val created =
      VideoPostRecord(
        postId = postId,
        ownerUid = input.ownerProfile.uid,
        creatorDisplayName = input.ownerProfile.displayName.ifBlank { input.ownerProfile.username },
        creatorUsername = input.ownerProfile.username.lowercase(),
        title = input.title.trim(),
        caption = input.caption.trim(),
        hashtags = input.hashtags.take(6),
        audience = input.audience.wireValue,
        videoUri = input.videoUri,
        coverImageUrl = input.coverImageUrl,
        soundTitle = input.soundTitle,
        durationMs = input.durationMs.coerceAtLeast(500L),
        allowComments = input.allowComments,
        allowDuetRemix = input.allowDuetRemix,
        aiGenerated = input.aiGenerated,
        mediaType = input.mediaType,
        locationName = input.locationName,
        videoLanguage = input.videoLanguage,
        contentDisclosure = input.contentDisclosure,
        autoCheckCopyright = input.autoCheckCopyright,
        allowVisualSearch = input.allowVisualSearch,
        allowHighQualityUpload = input.allowHighQualityUpload,
        postAsTemplate = input.postAsTemplate,
        ageRestricted = input.ageRestricted,
        createdAt = now,
        updatedAt = now,
      )
    posts.update { listOf(created) + it.filterNot { existing -> existing.postId == postId } }
    return Result.success(created)
  }

  override suspend fun deleteVideoPost(postId: String): Result<Unit> {
    posts.update { it.filterNot { post -> post.postId == postId } }
    return Result.success(Unit)
  }

  override fun observeLikedPostIds(userUid: String): Flow<Set<String>> =
    likedReactionsByUser.map { it[userUid]?.keys ?: emptySet() }

  override fun observeLikedReactions(userUid: String): Flow<Map<String, VideoReactionKind>> =
    likedReactionsByUser.map { it[userUid] ?: emptyMap() }

  override fun observeSavedPostIds(userUid: String): Flow<Set<String>> =
    savedByUser.map { it[userUid] ?: emptySet() }

  override suspend fun toggleLikePost(
    actor: PublicUserProfile,
    postId: String,
    postOwnerUid: String,
    isCurrentlyLiked: Boolean,
    isFirestorePost: Boolean,
  ): Result<Boolean> {
    val currentReaction = likedReactionsByUser.value[actor.uid]?.get(postId)
    val result =
      reactToPost(
        actor = actor,
        postId = postId,
        postOwnerUid = postOwnerUid,
        reaction = VideoReactionKind.LIKE,
        previousReaction = if (isCurrentlyLiked) currentReaction ?: VideoReactionKind.LIKE else null,
        isFirestorePost = isFirestorePost,
      )
    return result.map { it != null }
  }

  override suspend fun reactToPost(
    actor: PublicUserProfile,
    postId: String,
    postOwnerUid: String,
    reaction: VideoReactionKind,
    previousReaction: VideoReactionKind?,
    isFirestorePost: Boolean,
  ): Result<VideoReactionKind?> {
    val nextReaction: VideoReactionKind? = if (previousReaction == reaction) null else reaction
    likedReactionsByUser.update { current ->
      val userMap = (current[actor.uid] ?: emptyMap()).toMutableMap()
      if (nextReaction == null) userMap.remove(postId) else userMap[postId] = nextReaction
      current + (actor.uid to userMap)
    }
    posts.update { list ->
      list.map { p ->
        if (p.postId == postId) {
          val counts = p.reactionCounts.toMutableMap()
          if (previousReaction != null) {
            counts[previousReaction.wireValue] =
              ((counts[previousReaction.wireValue] ?: 0L) - 1L).coerceAtLeast(0L)
          }
          if (nextReaction != null) {
            counts[nextReaction.wireValue] = (counts[nextReaction.wireValue] ?: 0L) + 1L
          }
          val deltaLike =
            when {
              previousReaction == null && nextReaction != null -> 1L
              previousReaction != null && nextReaction == null -> -1L
              else -> 0L
            }
          p.copy(
            likeCount = (p.likeCount + deltaLike).coerceAtLeast(0L),
            reactionCounts = counts,
          )
        } else {
          p
        }
      }
    }
    if (previousReaction == null && nextReaction != null && postOwnerUid.isNotBlank() && postOwnerUid != actor.uid) {
      addNotification(
        recipientUid = postOwnerUid,
        actor = actor,
        kind = NotificationKind.LIKE,
        title = "New Reaction ${nextReaction.emoji}",
        body = "@${actor.username} reacted ${nextReaction.emoji} to your video.",
        targetPostId = postId,
      )
    }
    return Result.success(nextReaction)
  }

  override suspend fun toggleSavePost(
    actorUid: String,
    postId: String,
    isCurrentlySaved: Boolean,
    isFirestorePost: Boolean,
  ): Result<Boolean> {
    val nextSaved = !isCurrentlySaved
    savedByUser.update { current ->
      val prevSet = current[actorUid] ?: emptySet()
      current + (actorUid to if (nextSaved) prevSet + postId else prevSet - postId)
    }
    posts.update { list ->
      list.map { p ->
        if (p.postId == postId) {
          p.copy(saveCount = (p.saveCount + if (nextSaved) 1 else -1).coerceAtLeast(0L))
        } else {
          p
        }
      }
    }
    return Result.success(nextSaved)
  }

  override suspend fun recordSharePost(postId: String, isFirestorePost: Boolean): Result<Unit> {
    posts.update { list ->
      list.map { if (it.postId == postId) it.copy(shareCount = it.shareCount + 1L) else it }
    }
    return Result.success(Unit)
  }

  override fun observeComments(
    postId: String,
    postAudience: String,
    postOwnerUid: String,
    viewerUid: String,
  ): Flow<List<PostCommentRecord>> = commentsByPost.map { it[postId] ?: emptyList() }

  override suspend fun addComment(
    author: PublicUserProfile,
    postId: String,
    postOwnerUid: String,
    postAudience: String,
    text: String,
    replyToCommentId: String,
    replyToUsername: String,
    voiceUri: String,
    voiceDurationMs: Long,
    imageUri: String,
    mentions: List<String>,
  ): Result<PostCommentRecord> {
    val trimmed = text.trim()
    if (trimmed.isBlank() && voiceUri.isBlank() && imageUri.isBlank()) {
      return Result.failure(IllegalArgumentException("Comment cannot be empty."))
    }
    val existingPost = posts.value.firstOrNull { it.postId == postId }
    if (existingPost != null && !existingPost.allowComments) {
      return Result.failure(IllegalStateException("Comments are disabled for this post."))
    }
    val normalizedMentions =
      mentions
        .ifEmpty {
          Regex("@([a-zA-Z0-9_]{3,24})").findAll(trimmed).map { it.groupValues[1] }.toList()
        }
        .map { it.trim().removePrefix("@").lowercase() }
        .distinct()
        .take(5)
    val record =
      PostCommentRecord(
        commentId = "c_${UUID.randomUUID().toString().take(12)}",
        authorUid = author.uid,
        authorDisplayName = author.displayName.ifBlank { author.username },
        authorUsername = author.username.lowercase(),
        postOwnerUid = postOwnerUid,
        postAudience = postAudience,
        text = trimmed,
        replyToCommentId = replyToCommentId,
        replyToUsername = replyToUsername,
        voiceUri = voiceUri,
        voiceDurationMs = voiceDurationMs,
        imageUri = imageUri,
        mentions = normalizedMentions,
        likeCount = 0L,
        likedByUids = emptyList(),
        createdAt = Timestamp.now(),
      )
    commentsByPost.update { map ->
      val updated = (map[postId] ?: emptyList()) + record
      map + (postId to updated)
    }
    posts.update { list ->
      list.map { if (it.postId == postId) it.copy(commentCount = it.commentCount + 1L) else it }
    }
    if (postOwnerUid.isNotBlank() && postOwnerUid != author.uid) {
      addNotification(
        recipientUid = postOwnerUid,
        actor = author,
        kind = NotificationKind.COMMENT,
        title = "New Comment",
        body = "@${author.username}: ${trimmed.ifBlank { if (voiceUri.isNotBlank()) "Voice comment" else "Photo comment" }}",
        targetPostId = postId,
      )
    }
    return Result.success(record)
  }

  override suspend fun toggleCommentLike(
    actorUid: String,
    postId: String,
    commentId: String,
    isCurrentlyLiked: Boolean,
    isFirestorePost: Boolean,
  ): Result<Boolean> {
    val nextLiked = !isCurrentlyLiked
    commentsByPost.update { map ->
      val updated =
        (map[postId] ?: emptyList()).map { comment ->
          if (comment.commentId == commentId) {
            val nextSet =
              if (nextLiked) (comment.likedByUids + actorUid).distinct()
              else comment.likedByUids.filterNot { it == actorUid }
            comment.copy(
              likeCount = nextSet.size.toLong(),
              likedByUids = nextSet,
            )
          } else {
            comment
          }
        }
      map + (postId to updated)
    }
    return Result.success(nextLiked)
  }

  override suspend fun deleteComment(
    postId: String,
    commentId: String,
    isFirestorePost: Boolean,
  ): Result<Unit> {
    commentsByPost.update { map ->
      val updated = (map[postId] ?: emptyList()).filterNot { it.commentId == commentId }
      map + (postId to updated)
    }
    posts.update { list ->
      list.map {
        if (it.postId == postId) it.copy(commentCount = (it.commentCount - 1L).coerceAtLeast(0L)) else it
      }
    }
    return Result.success(Unit)
  }

  override fun observePublicCreators(): Flow<List<PublicUserProfile>> =
    creators.map { list ->
      list.filter { it.profileVisibility == ProfileVisibility.PUBLIC.wireValue }
    }

  override fun observeFollowingEdges(targetUid: String, viewerUid: String): Flow<List<FollowEdgeRecord>> =
    followEdges.map { edges ->
      edges.filter { it.followerUid == targetUid && (targetUid == viewerUid || it.publicEdge) }
    }

  override fun observeFollowerEdges(targetUid: String, viewerUid: String): Flow<List<FollowEdgeRecord>> =
    followEdges.map { edges ->
      edges.filter { it.targetUid == targetUid && (targetUid == viewerUid || it.publicEdge) }
    }

  override suspend fun toggleFollow(
    follower: PublicUserProfile,
    target: PublicUserProfile,
    currentlyFollowing: Boolean,
  ): Result<Boolean> {
    if (follower.uid == target.uid) return Result.failure(IllegalArgumentException("Cannot follow self."))
    val followId = "${follower.uid}_${target.uid}"
    val nextFollowing = !currentlyFollowing
    followEdges.update { edges ->
      if (nextFollowing) {
        val edge =
          FollowEdgeRecord(
            followId = followId,
            followerUid = follower.uid,
            followerDisplayName = follower.displayName.ifBlank { follower.username },
            followerUsername = follower.username.lowercase(),
            targetUid = target.uid,
            targetDisplayName = target.displayName.ifBlank { target.username },
            targetUsername = target.username.lowercase(),
            publicEdge = target.followerListVisibility != "private",
            createdAt = Timestamp.now(),
          )
        listOf(edge) + edges.filterNot { it.followId == followId }
      } else {
        edges.filterNot { it.followId == followId }
      }
    }
    if (nextFollowing) {
      addNotification(
        recipientUid = target.uid,
        actor = follower,
        kind = NotificationKind.FOLLOW,
        title = "New Follower",
        body = "@${follower.username} started following you.",
        targetPostId = "",
      )
    }
    return Result.success(nextFollowing)
  }

  override fun observeNotifications(userUid: String): Flow<List<UserNotificationRecord>> =
    notificationsByUser.map { it[userUid] ?: emptyList() }

  override suspend fun markNotificationRead(userUid: String, notifId: String): Result<Unit> {
    notificationsByUser.update { map ->
      val list = (map[userUid] ?: emptyList()).map { if (it.notifId == notifId) it.copy(read = true) else it }
      map + (userUid to list)
    }
    return Result.success(Unit)
  }

  override suspend fun markAllNotificationsRead(userUid: String): Result<Unit> {
    notificationsByUser.update { map ->
      val list = (map[userUid] ?: emptyList()).map { it.copy(read = true) }
      map + (userUid to list)
    }
    return Result.success(Unit)
  }

  override fun observeConversations(userUid: String): Flow<List<ConversationThreadRecord>> =
    conversations.map { list -> list.filter { userUid in it.participantUids } }

  override fun observeMessages(convId: String, viewerUid: String): Flow<List<DirectMessageRecord>> =
    messagesByConv.map { it[convId] ?: emptyList() }

  override suspend fun sendDirectMessage(
    sender: PublicUserProfile,
    recipient: PublicUserProfile,
    text: String,
  ): Result<DirectMessageRecord> {
    val trimmed = text.trim()
    if (trimmed.isBlank() || sender.uid == recipient.uid) {
      return Result.failure(IllegalArgumentException("Invalid direct message."))
    }
    val convId = buildCanonicalConversationId(sender.uid, recipient.uid)
    val ordered = if (sender.uid <= recipient.uid) listOf(sender, recipient) else listOf(recipient, sender)
    val now = Timestamp.now()
    val thread =
      ConversationThreadRecord(
        convId = convId,
        participantUids = ordered.map { it.uid },
        participantNames = ordered.map { it.displayName.ifBlank { it.username } },
        participantUsernames = ordered.map { it.username.lowercase() },
        lastMessage = trimmed,
        lastSenderUid = sender.uid,
        createdAt = now,
        updatedAt = now,
      )
    conversations.update { list -> listOf(thread) + list.filterNot { it.convId == convId } }

    val msg =
      DirectMessageRecord(
        messageId = "m_${UUID.randomUUID().toString().take(12)}",
        senderUid = sender.uid,
        senderDisplayName = sender.displayName.ifBlank { sender.username },
        senderUsername = sender.username.lowercase(),
        participantUids = thread.participantUids,
        text = trimmed,
        messageType = MessageMediaType.TEXT.wireValue,
        createdAt = now,
      )
    messagesByConv.update { map ->
      map + (convId to ((map[convId] ?: emptyList()) + msg))
    }
    addNotification(
      recipientUid = recipient.uid,
      actor = sender,
      kind = NotificationKind.MESSAGE,
      title = "Message from ${sender.displayName.ifBlank { sender.username }}",
      body = trimmed,
      targetPostId = "",
    )
    return Result.success(msg)
  }

  override suspend fun createGroupConversation(
    creator: PublicUserProfile,
    members: List<PublicUserProfile>,
    groupName: String,
  ): Result<ConversationThreadRecord> {
    val distinctMembers = (listOf(creator) + members).distinctBy { it.uid }
    if (distinctMembers.size < 2) {
      return Result.failure(IllegalArgumentException("Select at least 1 other member for a group."))
    }
    val convId = "grp_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val now = Timestamp.now()
    val safeName = groupName.trim().take(60).ifBlank { "ZORVEX Group" }
    val thread =
      ConversationThreadRecord(
        convId = convId,
        participantUids = distinctMembers.map { it.uid },
        participantNames = distinctMembers.map { it.displayName.ifBlank { it.username } },
        participantUsernames = distinctMembers.map { it.username.lowercase() },
        isGroup = true,
        groupName = safeName,
        adminUid = creator.uid,
        lastMessage = "Group \"$safeName\" created",
        lastSenderUid = creator.uid,
        createdAt = now,
        updatedAt = now,
      )
    conversations.update { list -> listOf(thread) + list }
    val msg =
      DirectMessageRecord(
        messageId = "m_${UUID.randomUUID().toString().take(12)}",
        senderUid = creator.uid,
        senderDisplayName = creator.displayName.ifBlank { creator.username },
        senderUsername = creator.username.lowercase(),
        participantUids = thread.participantUids,
        text = "Created group \"$safeName\"",
        messageType = MessageMediaType.TEXT.wireValue,
        createdAt = now,
      )
    messagesByConv.update { it + (convId to listOf(msg)) }
    return Result.success(thread)
  }

  override suspend fun renameGroupConversation(convId: String, newName: String): Result<Unit> {
    val clean = newName.trim().take(60)
    if (clean.isBlank()) return Result.failure(IllegalArgumentException("Group name required."))
    conversations.update { list ->
      list.map { if (it.convId == convId) it.copy(groupName = clean, updatedAt = Timestamp.now()) else it }
    }
    return Result.success(Unit)
  }

  override suspend fun sendConversationMessage(
    sender: PublicUserProfile,
    conversation: ConversationThreadRecord,
    text: String,
    messageType: MessageMediaType,
    attachmentUri: String,
    attachmentName: String,
    voiceDurationMs: Long,
  ): Result<DirectMessageRecord> {
    val cleanText =
      text.trim().ifBlank {
        when (messageType) {
          MessageMediaType.VOICE -> "Voice message"
          MessageMediaType.IMAGE -> "Photo/Video shared"
          MessageMediaType.DOCUMENT -> attachmentName.ifBlank { "Shared document" }
          MessageMediaType.CALL -> "Call ended"
          MessageMediaType.TEXT -> ""
        }
      }
    if (cleanText.isBlank()) return Result.failure(IllegalArgumentException("Message required."))
    val now = Timestamp.now()
    val updatedThread =
      conversation.copy(
        lastMessage = cleanText,
        lastSenderUid = sender.uid,
        updatedAt = now,
      )
    conversations.update { list -> listOf(updatedThread) + list.filterNot { it.convId == conversation.convId } }
    val msg =
      DirectMessageRecord(
        messageId = "m_${UUID.randomUUID().toString().take(12)}",
        senderUid = sender.uid,
        senderDisplayName = sender.displayName.ifBlank { sender.username },
        senderUsername = sender.username.lowercase(),
        participantUids = conversation.participantUids,
        text = cleanText,
        messageType = messageType.wireValue,
        attachmentUri = attachmentUri,
        attachmentName = attachmentName,
        voiceDurationMs = voiceDurationMs,
        createdAt = now,
      )
    messagesByConv.update { map ->
      map + (conversation.convId to ((map[conversation.convId] ?: emptyList()) + msg))
    }
    return Result.success(msg)
  }

  override suspend fun submitVerificationRequest(
    profile: PublicUserProfile,
    category: String,
    reason: String,
  ): Result<VerificationRequestRecord> {
    if (reason.trim().length < 3) {
      return Result.failure(IllegalArgumentException("Provide a brief verification reason."))
    }
    val req =
      VerificationRequestRecord(
        requestId = "vr_${UUID.randomUUID().toString().take(12)}",
        uid = profile.uid,
        username = profile.username,
        displayName = profile.displayName.ifBlank { profile.username },
        reason = reason.trim(),
        category = category.trim().ifBlank { "Creator" },
        status = "pending",
        createdAt = Timestamp.now(),
        updatedAt = Timestamp.now(),
      )
    verificationRequests.update { listOf(req) + it }
    return Result.success(req)
  }

  override fun observeMyVerificationRequests(uid: String): Flow<List<VerificationRequestRecord>> =
    verificationRequests.map { list -> list.filter { it.uid == uid } }

  override fun observeAllVerificationRequestsForAdmin(): Flow<List<VerificationRequestRecord>> =
    verificationRequests

  override suspend fun reviewVerificationRequest(
    request: VerificationRequestRecord,
    approved: Boolean,
    reviewerEmail: String,
    reviewNote: String,
  ): Result<Unit> {
    val nextStatus = if (approved) "approved" else "rejected"
    verificationRequests.update { list ->
      list.map {
        if (it.requestId == request.requestId) {
          it.copy(
            status = nextStatus,
            reviewedBy = reviewerEmail,
            reviewNote = reviewNote,
            updatedAt = Timestamp.now(),
          )
        } else {
          it
        }
      }
    }
    if (approved) {
      creators.update { list ->
        list.map { if (it.uid == request.uid) it.copy(verified = true) else it }
      }
    }
    return Result.success(Unit)
  }

  override suspend fun submitAccountAppeal(
    uid: String,
    username: String,
    email: String,
    reason: String,
  ): Result<AccountAppealRecord> {
    if (reason.trim().length < 3) {
      return Result.failure(IllegalArgumentException("Please explain why your account should be restored."))
    }
    val appeal =
      AccountAppealRecord(
        appealId = "ap_${UUID.randomUUID().toString().take(12)}",
        uid = uid,
        username = username.lowercase(),
        email = email,
        reason = reason.trim(),
        status = "pending",
        createdAt = Timestamp.now(),
        updatedAt = Timestamp.now(),
      )
    appeals.update { listOf(appeal) + it }
    return Result.success(appeal)
  }

  override fun observeMyAppeals(uid: String): Flow<List<AccountAppealRecord>> =
    appeals.map { list -> list.filter { it.uid == uid } }

  override fun observeAllAppealsForAdmin(): Flow<List<AccountAppealRecord>> = appeals

  override suspend fun reviewAccountAppeal(
    appeal: AccountAppealRecord,
    approved: Boolean,
    reviewerEmail: String,
    decisionNote: String,
  ): Result<Unit> {
    val nextStatus = if (approved) "approved" else "rejected"
    appeals.update { list ->
      list.map {
        if (it.appealId == appeal.appealId) {
          it.copy(
            status = nextStatus,
            reviewedBy = reviewerEmail,
            decisionNote = decisionNote,
            updatedAt = Timestamp.now(),
          )
        } else {
          it
        }
      }
    }
    if (approved) {
      creators.update { list ->
        list.map { if (it.uid == appeal.uid) it.copy(accountStatus = "active") else it }
      }
    }
    return Result.success(Unit)
  }

  override fun observeAllUsersForAdmin(): Flow<List<PublicUserProfile>> = creators

  override suspend fun moderateUserAccount(
    targetUid: String,
    verified: Boolean?,
    accountStatus: String?,
    reviewerEmail: String,
  ): Result<Unit> {
    creators.update { list ->
      list.map { user ->
        if (user.uid == targetUid) {
          user.copy(
            verified = verified ?: user.verified,
            accountStatus = accountStatus ?: user.accountStatus,
          )
        } else {
          user
        }
      }
    }
    return Result.success(Unit)
  }

  override fun observeAllPostsForAdmin(): Flow<List<VideoPostRecord>> = posts

  override suspend fun adminDeletePost(postId: String): Result<Unit> = deleteVideoPost(postId)

  override suspend fun submitModerationReport(
    reporter: PublicUserProfile,
    targetType: String,
    targetPostId: String,
    targetUserUid: String,
    targetUsername: String,
    reason: String,
    details: String,
  ): Result<ModerationReportRecord> {
    val report =
      ModerationReportRecord(
        reportId = "rep_${UUID.randomUUID().toString().take(12)}",
        reporterUid = reporter.uid,
        reporterUsername = reporter.username.lowercase(),
        targetType = if (targetType == "user") "user" else "post",
        targetPostId = targetPostId,
        targetUserUid = targetUserUid,
        targetUsername = targetUsername.lowercase(),
        reason = reason.trim().ifBlank { "Community Guidelines Violation" },
        details = details.trim(),
        status = "pending",
        createdAt = Timestamp.now(),
        updatedAt = Timestamp.now(),
      )
    moderationReports.update { listOf(report) + it }
    return Result.success(report)
  }

  override fun observeModerationReportsForAdmin(): Flow<List<ModerationReportRecord>> = moderationReports

  override suspend fun resolveModerationReport(
    report: ModerationReportRecord,
    dismiss: Boolean,
    deleteTargetPost: Boolean,
    suspendTargetUser: Boolean,
    reviewerEmail: String,
    resolutionNote: String,
  ): Result<Unit> {
    if (!dismiss && deleteTargetPost && report.targetPostId.isNotBlank()) {
      deleteVideoPost(report.targetPostId)
    }
    if (!dismiss && suspendTargetUser && report.targetUserUid.isNotBlank()) {
      moderateUserAccount(
        targetUid = report.targetUserUid,
        accountStatus = "suspended",
        reviewerEmail = reviewerEmail,
      )
    }
    val nextStatus = if (dismiss) "dismissed" else "resolved"
    moderationReports.update { list ->
      list.map {
        if (it.reportId == report.reportId) {
          it.copy(
            status = nextStatus,
            reviewedBy = reviewerEmail,
            resolutionNote = resolutionNote,
            updatedAt = Timestamp.now(),
          )
        } else {
          it
        }
      }
    }
    return Result.success(Unit)
  }

  override fun observeHashtagStats(): Flow<List<HashtagStatItem>> =
    posts.map { HashtagAnalytics.computeStats(it) }

  override fun observeAdminBroadcasts(): Flow<List<AdminBroadcastRecord>> = adminBroadcasts

  override suspend fun publishAdminBroadcast(
    senderProfile: PublicUserProfile?,
    record: AdminBroadcastRecord,
  ): Result<AdminBroadcastRecord> {
    val cleanTitle = record.title.trim().take(80)
    val cleanMsg = record.message.trim().take(400)
    if (cleanTitle.isBlank() && cleanMsg.isBlank()) {
      return Result.failure(IllegalArgumentException("Provide a notification title or message."))
    }
    val broadcastId = record.broadcastId.ifBlank { "bc_${UUID.randomUUID().toString().take(12)}" }
    val targetUser = record.targetUsername.trim().removePrefix("@").lowercase().take(24)
    val saved =
      record.copy(
        broadcastId = broadcastId,
        type = AdminBroadcastType.fromWire(record.type).wireValue,
        title = cleanTitle.ifBlank { "ZORVEX Owner Update" },
        message = cleanMsg.ifBlank { cleanTitle },
        accessKey = record.accessKey.trim().take(64),
        taskActionLabel = record.taskActionLabel.trim().take(48),
        rewardPoints = record.rewardPoints.coerceIn(0L, 100_000L),
        targetUsername = targetUser,
        active = true,
        createdAt = Timestamp.now(),
        updatedAt = Timestamp.now(),
      )
    adminBroadcasts.update { listOf(saved) + it.filterNot { item -> item.broadcastId == broadcastId } }

    // Fan-out system notification to matching creators in Inbox Notifications
    val actor =
      senderProfile
        ?: PublicUserProfile(
          documentId = "zorvex_admin",
          uid = "zorvex_admin",
          displayName = "ZORVEX Official",
          username = "zorvex_admin",
          verified = true,
        )
    val summaryBody =
      buildString {
        append(saved.message)
        if (saved.accessKey.isNotBlank()) append(" • Key: ${saved.accessKey}")
        if (saved.rewardPoints > 0L) append(" • +${saved.rewardPoints} pts")
      }.take(240)
    val recipients =
      creators.value.filter { user ->
        targetUser.isBlank() || user.username.equals(targetUser, ignoreCase = true)
      }
    recipients.forEach { recipient ->
      addNotification(
        recipientUid = recipient.uid,
        actor = actor,
        kind = NotificationKind.SYSTEM,
        title = saved.title,
        body = summaryBody,
        targetPostId = broadcastId,
      )
    }
    return Result.success(saved)
  }

  override suspend fun deactivateAdminBroadcast(broadcastId: String): Result<Unit> {
    adminBroadcasts.update { list ->
      list.map { if (it.broadcastId == broadcastId) it.copy(active = false, updatedAt = Timestamp.now()) else it }
    }
    return Result.success(Unit)
  }

  override fun observeAdminAdCampaigns(): Flow<List<AdminAdCampaignRecord>> = adminAdCampaigns

  override suspend fun publishAdminAdCampaign(
    campaign: AdminAdCampaignRecord,
  ): Result<AdminAdCampaignRecord> {
    if (campaign.durationSeconds > MAX_AD_DURATION_SECONDS) {
      return Result.failure(IllegalArgumentException("Ad duration cannot exceed 2 minutes ($MAX_AD_DURATION_SECONDS seconds)."))
    }
    val adId = campaign.adId.ifBlank { "ad_${UUID.randomUUID().toString().take(12)}" }
    val clamped = campaign.durationSeconds.coerceIn(MIN_AD_DURATION_SECONDS, MAX_AD_DURATION_SECONDS)
    val saved =
      campaign.copy(
        adId = adId,
        title = campaign.title.trim().take(80).ifBlank { "ZORVEX Sponsored" },
        headline = campaign.headline.trim().take(220).ifBlank { "Featured creator highlight" },
        adFormat = AdminAdFormat.fromWire(campaign.adFormat).wireValue,
        mediaUrl = campaign.mediaUrl.trim().take(500),
        ctaLabel = campaign.ctaLabel.trim().take(36).ifBlank { "Explore Now" },
        ctaUrl = campaign.ctaUrl.trim().take(300),
        durationSeconds = clamped,
        active = true,
        createdAt = Timestamp.now(),
        updatedAt = Timestamp.now(),
      )
    adminAdCampaigns.update { listOf(saved) + it.filterNot { item -> item.adId == adId } }
    return Result.success(saved)
  }

  override suspend fun toggleAdminAdActive(adId: String, active: Boolean): Result<Unit> {
    adminAdCampaigns.update { list ->
      list.map { if (it.adId == adId) it.copy(active = active, updatedAt = Timestamp.now()) else it }
    }
    return Result.success(Unit)
  }

  override suspend fun deleteAdminAdCampaign(adId: String): Result<Unit> {
    adminAdCampaigns.update { list -> list.filterNot { it.adId == adId } }
    return Result.success(Unit)
  }

  override suspend fun recordAdImpression(adId: String): Result<Unit> {
    adminAdCampaigns.update { list ->
      list.map { if (it.adId == adId) it.copy(impressions = it.impressions + 1L) else it }
    }
    return Result.success(Unit)
  }

  private fun addNotification(
    recipientUid: String,
    actor: PublicUserProfile,
    kind: NotificationKind,
    title: String,
    body: String,
    targetPostId: String,
  ) {
    val item =
      UserNotificationRecord(
        notifId = "n_${UUID.randomUUID().toString().take(12)}",
        recipientUid = recipientUid,
        actorUid = actor.uid,
        actorDisplayName = actor.displayName.ifBlank { actor.username },
        actorUsername = actor.username.lowercase(),
        type = kind.wireValue,
        title = title,
        body = body,
        targetPostId = targetPostId,
        read = false,
        createdAt = Timestamp.now(),
      )
    notificationsByUser.update { map ->
      map + (recipientUid to (listOf(item) + (map[recipientUid] ?: emptyList())))
    }
  }
}
