package com.example.data.firestore

import com.example.core.validation.HashtagAnalytics
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.data.remote.mapFirebaseErrorToUserMessage
import com.example.domain.model.AccountAppealRecord
import com.example.domain.model.AdminAdCampaignRecord
import com.example.domain.model.AdminBroadcastRecord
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
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirestoreSocialRepository(
  private val firestore: FirebaseFirestore,
  private val firebaseAuth: FirebaseAuth,
) : SocialRepository {

  private fun requireSignedInUid(): String? = firebaseAuth.currentUser?.uid

  override fun observePublicPosts(): Flow<List<VideoPostRecord>> = callbackFlow {
    if (requireSignedInUid() == null) {
      trySend(emptyList())
      close()
      return@callbackFlow
    }
    val reg =
      firestore
        .collection("posts")
        .whereEqualTo("audience", PublishAudience.PUBLIC.wireValue)
        .limit(50)
        .addSnapshotListener { snap, err ->
          if (err != null) {
            handleFirestoreError(err, OperationType.LIST, "posts")
            trySend(emptyList())
            return@addSnapshotListener
          }
          val list =
            snap?.documents
              ?.mapNotNull { doc ->
                doc.toObject(VideoPostRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                  ?.copy(postId = doc.id)
              }
              ?.sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
              ?: emptyList()
          trySend(list)
        }
    awaitClose { reg.remove() }
  }

  override fun observeUserPosts(targetUid: String, viewerUid: String): Flow<List<VideoPostRecord>> =
    callbackFlow {
      if (requireSignedInUid() == null || targetUid.isBlank()) {
        trySend(emptyList())
        close()
        return@callbackFlow
      }
      val query =
        if (targetUid == viewerUid) {
          firestore.collection("posts").whereEqualTo("ownerUid", targetUid).limit(50)
        } else {
          // Single-field equality query on audience satisfies security rules without requiring manual composite indexes
          firestore
            .collection("posts")
            .whereEqualTo("audience", PublishAudience.PUBLIC.wireValue)
            .limit(80)
        }
      val reg =
        query.addSnapshotListener { snap, err ->
          if (err != null) {
            handleFirestoreError(err, OperationType.LIST, "posts")
            trySend(emptyList())
            return@addSnapshotListener
          }
          val list =
            snap?.documents
              ?.mapNotNull { doc ->
                doc.toObject(VideoPostRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                  ?.copy(postId = doc.id)
              }
              ?.filter { it.ownerUid == targetUid }
              ?.sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
              ?: emptyList()
          trySend(list)
        }
      awaitClose { reg.remove() }
    }

  override suspend fun publishVideoPost(input: PublishVideoPostInput): Result<VideoPostRecord> {
    val activeUid = requireSignedInUid()
    if (activeUid == null || activeUid != input.ownerProfile.uid) {
      return Result.failure(IllegalStateException("Authenticated user required to publish video post."))
    }
    val resolvedId = input.postId.ifBlank { "post_${UUID.randomUUID().toString().replace("-", "").take(20)}" }
    val record =
      VideoPostRecord(
        postId = resolvedId,
        ownerUid = activeUid,
        creatorDisplayName = input.ownerProfile.displayName.ifBlank { input.ownerProfile.username },
        creatorUsername = input.ownerProfile.username.lowercase(),
        title = input.title.trim().take(100),
        caption = input.caption.trim().take(500),
        hashtags = input.hashtags.take(6),
        audience = input.audience.wireValue,
        videoUri = input.videoUri.trim().take(500),
        coverImageUrl = input.coverImageUrl.trim().take(500),
        soundTitle = input.soundTitle.trim().take(80).ifBlank { "Original Sound" },
        durationMs = input.durationMs.coerceAtLeast(500L),
        allowComments = input.allowComments,
        allowDuetRemix = input.allowDuetRemix,
        aiGenerated = input.aiGenerated,
        mediaType = input.mediaType.ifBlank { "video" },
        locationName = input.locationName.trim().take(80),
        videoLanguage = input.videoLanguage.trim().take(40).ifBlank { "English" },
        contentDisclosure = input.contentDisclosure,
        autoCheckCopyright = input.autoCheckCopyright,
        allowVisualSearch = input.allowVisualSearch,
        allowHighQualityUpload = input.allowHighQualityUpload,
        postAsTemplate = input.postAsTemplate,
        ageRestricted = input.ageRestricted,
      )
    return try {
      firestore.collection("posts").document(resolvedId).set(record.toCreateMap()).await()
      Result.success(record)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, "posts/$resolvedId")
      Result.failure(IllegalStateException(mapFirebaseErrorToUserMessage(e, "Failed to publish post."), e))
    }
  }

  override suspend fun deleteVideoPost(postId: String): Result<Unit> {
    if (requireSignedInUid() == null || postId.isBlank()) {
      return Result.failure(IllegalStateException("Signed-in session required."))
    }
    return try {
      firestore.collection("posts").document(postId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, "posts/$postId")
      Result.failure(IllegalStateException(mapFirebaseErrorToUserMessage(e), e))
    }
  }

  override fun observeLikedPostIds(userUid: String): Flow<Set<String>> =
    observeIdSubcollection(userUid, "liked")

  override fun observeLikedReactions(userUid: String): Flow<Map<String, VideoReactionKind>> =
    callbackFlow {
      if (requireSignedInUid() != userUid || userUid.isBlank()) {
        trySend(emptyMap())
        close()
        return@callbackFlow
      }
      val reg =
        firestore
          .collection("users")
          .document(userUid)
          .collection("liked")
          .addSnapshotListener { snap, err ->
            if (err != null) {
              handleFirestoreError(err, OperationType.LIST, "users/$userUid/liked")
              trySend(emptyMap())
              return@addSnapshotListener
            }
            val map =
              snap?.documents?.associate { doc ->
                doc.id to VideoReactionKind.fromWire(doc.getString("reactionType"))
              } ?: emptyMap()
            trySend(map)
          }
      awaitClose { reg.remove() }
    }

  override fun observeSavedPostIds(userUid: String): Flow<Set<String>> =
    observeIdSubcollection(userUid, "saved")

  private fun observeIdSubcollection(userUid: String, subcollection: String): Flow<Set<String>> =
    callbackFlow {
      if (requireSignedInUid() != userUid || userUid.isBlank()) {
        trySend(emptySet())
        close()
        return@callbackFlow
      }
      val reg =
        firestore
          .collection("users")
          .document(userUid)
          .collection(subcollection)
          .addSnapshotListener { snap, err ->
            if (err != null) {
              handleFirestoreError(err, OperationType.LIST, "users/$userUid/$subcollection")
              trySend(emptySet())
              return@addSnapshotListener
            }
            val ids = snap?.documents?.map { it.id }?.toSet() ?: emptySet()
            trySend(ids)
          }
      awaitClose { reg.remove() }
    }

  override suspend fun toggleLikePost(
    actor: PublicUserProfile,
    postId: String,
    postOwnerUid: String,
    isCurrentlyLiked: Boolean,
    isFirestorePost: Boolean,
  ): Result<Boolean> {
    val activeUid = requireSignedInUid()
    if (activeUid == null || activeUid != actor.uid || postId.isBlank()) {
      return Result.failure(IllegalStateException("Authenticated user required."))
    }
    val nextLiked = !isCurrentlyLiked
    val likeDocRef = firestore.collection("users").document(activeUid).collection("liked").document(postId)
    val postRef = firestore.collection("posts").document(postId)
    return try {
      firestore.runTransaction { tx ->
        val postSnap: DocumentSnapshot? = if (isFirestorePost) tx.get(postRef) else null
        if (nextLiked) {
          tx.set(
            likeDocRef,
            mapOf(
              "postId" to postId,
              "reactionType" to VideoReactionKind.LIKE.wireValue,
              "createdAt" to FieldValue.serverTimestamp(),
            ),
          )
          if (postSnap != null && postSnap.exists()) {
            val cur = postSnap.getLong("likeCount") ?: 0L
            tx.update(
              postRef,
              mapOf("likeCount" to (cur + 1L), "updatedAt" to FieldValue.serverTimestamp()),
            )
          }
        } else {
          tx.delete(likeDocRef)
          if (postSnap != null && postSnap.exists()) {
            val cur = postSnap.getLong("likeCount") ?: 0L
            if (cur > 0L) {
              tx.update(
                postRef,
                mapOf("likeCount" to (cur - 1L), "updatedAt" to FieldValue.serverTimestamp()),
              )
            }
          }
        }
        null
      }.await()

      if (nextLiked && isFirestorePost && postOwnerUid.isNotBlank() && postOwnerUid != activeUid) {
        sendNotificationQuietly(
          recipientUid = postOwnerUid,
          actor = actor,
          kind = NotificationKind.LIKE,
          title = "New Like",
          body = "@${actor.username} liked your video.",
          targetPostId = postId,
        )
      }
      Result.success(nextLiked)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "users/$activeUid/liked/$postId")
      Result.failure(IllegalStateException(mapFirebaseErrorToUserMessage(e), e))
    }
  }

  override suspend fun reactToPost(
    actor: PublicUserProfile,
    postId: String,
    postOwnerUid: String,
    reaction: VideoReactionKind,
    previousReaction: VideoReactionKind?,
    isFirestorePost: Boolean,
  ): Result<VideoReactionKind?> {
    val activeUid = requireSignedInUid()
    if (activeUid == null || activeUid != actor.uid || postId.isBlank()) {
      return Result.failure(IllegalStateException("Authenticated user required."))
    }
    val nextReaction: VideoReactionKind? = if (previousReaction == reaction) null else reaction
    val likeDocRef = firestore.collection("users").document(activeUid).collection("liked").document(postId)
    val postRef = firestore.collection("posts").document(postId)
    return try {
      firestore.runTransaction { tx ->
        val likeSnap = tx.get(likeDocRef)
        val postSnap = if (isFirestorePost) tx.get(postRef) else null
        if (nextReaction == null) {
          if (likeSnap.exists()) tx.delete(likeDocRef)
        } else if (likeSnap.exists()) {
          tx.update(likeDocRef, "reactionType", nextReaction.wireValue)
        } else {
          tx.set(
            likeDocRef,
            mapOf(
              "postId" to postId,
              "reactionType" to nextReaction.wireValue,
              "createdAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        if (postSnap != null && postSnap.exists()) {
          val curLikeCount = postSnap.getLong("likeCount") ?: 0L
          val rawMap = postSnap.get("reactionCounts") as? Map<*, *>
          val counts =
            rawMap?.entries?.associate { (k, v) ->
              k.toString() to ((v as? Number)?.toLong() ?: 0L)
            }?.toMutableMap() ?: mutableMapOf()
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
          val nextLikeCount = (curLikeCount + deltaLike).coerceAtLeast(0L)
          tx.update(
            postRef,
            mapOf(
              "likeCount" to nextLikeCount,
              "reactionCounts" to counts,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        null
      }.await()

      if (previousReaction == null && nextReaction != null && isFirestorePost && postOwnerUid.isNotBlank() && postOwnerUid != activeUid) {
        sendNotificationQuietly(
          recipientUid = postOwnerUid,
          actor = actor,
          kind = NotificationKind.LIKE,
          title = "New Reaction ${nextReaction.emoji}",
          body = "@${actor.username} reacted ${nextReaction.emoji} to your video.",
          targetPostId = postId,
        )
      }
      Result.success(nextReaction)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "users/$activeUid/liked/$postId")
      Result.failure(IllegalStateException(mapFirebaseErrorToUserMessage(e), e))
    }
  }

  override suspend fun toggleSavePost(
    actorUid: String,
    postId: String,
    isCurrentlySaved: Boolean,
    isFirestorePost: Boolean,
  ): Result<Boolean> {
    val activeUid = requireSignedInUid()
    if (activeUid == null || activeUid != actorUid || postId.isBlank()) {
      return Result.failure(IllegalStateException("Authenticated user required."))
    }
    val nextSaved = !isCurrentlySaved
    val saveRef = firestore.collection("users").document(activeUid).collection("saved").document(postId)
    val postRef = firestore.collection("posts").document(postId)
    return try {
      firestore.runTransaction { tx ->
        val postSnap = if (isFirestorePost) tx.get(postRef) else null
        if (nextSaved) {
          tx.set(
            saveRef,
            mapOf("postId" to postId, "createdAt" to FieldValue.serverTimestamp()),
          )
          if (postSnap != null && postSnap.exists()) {
            val cur = postSnap.getLong("saveCount") ?: 0L
            tx.update(
              postRef,
              mapOf("saveCount" to (cur + 1L), "updatedAt" to FieldValue.serverTimestamp()),
            )
          }
        } else {
          tx.delete(saveRef)
          if (postSnap != null && postSnap.exists()) {
            val cur = postSnap.getLong("saveCount") ?: 0L
            if (cur > 0L) {
              tx.update(
                postRef,
                mapOf("saveCount" to (cur - 1L), "updatedAt" to FieldValue.serverTimestamp()),
              )
            }
          }
        }
        null
      }.await()
      Result.success(nextSaved)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "users/$activeUid/saved/$postId")
      Result.failure(IllegalStateException(mapFirebaseErrorToUserMessage(e), e))
    }
  }

  override suspend fun recordSharePost(postId: String, isFirestorePost: Boolean): Result<Unit> {
    if (!isFirestorePost || requireSignedInUid() == null || postId.isBlank()) {
      return Result.success(Unit)
    }
    val postRef = firestore.collection("posts").document(postId)
    return try {
      firestore.runTransaction { tx ->
        val snap = tx.get(postRef)
        if (snap.exists()) {
          val cur = snap.getLong("shareCount") ?: 0L
          tx.update(
            postRef,
            mapOf("shareCount" to (cur + 1L), "updatedAt" to FieldValue.serverTimestamp()),
          )
        }
        null
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "posts/$postId")
      Result.failure(IllegalStateException(mapFirebaseErrorToUserMessage(e), e))
    }
  }

  override suspend fun recordViewPost(postId: String, isFirestorePost: Boolean): Result<Unit> {
    if (!isFirestorePost || requireSignedInUid() == null || postId.isBlank()) {
      return Result.success(Unit)
    }
    val postRef = firestore.collection("posts").document(postId)
    return try {
      firestore.runTransaction { tx ->
        val snap = tx.get(postRef)
        if (snap.exists()) {
          val cur = snap.getLong("viewCount") ?: 0L
          tx.update(
            postRef,
            mapOf("viewCount" to (cur + 1L), "updatedAt" to FieldValue.serverTimestamp()),
          )
        }
        null
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Result.failure(e)
    }
  }

  override fun observeComments(
    postId: String,
    postAudience: String,
    postOwnerUid: String,
    viewerUid: String,
  ): Flow<List<PostCommentRecord>> = callbackFlow {
    if (requireSignedInUid() == null || postId.isBlank() || postOwnerUid.isBlank()) {
      trySend(emptyList())
      close()
      return@callbackFlow
    }
    val col = firestore.collection("posts").document(postId).collection("comments")
    val query =
      when {
        viewerUid == postOwnerUid -> col.whereEqualTo("postOwnerUid", viewerUid).limit(100)
        postAudience == PublishAudience.PUBLIC.wireValue ->
          col.whereEqualTo("postAudience", PublishAudience.PUBLIC.wireValue).limit(100)
        else -> null
      }
    if (query == null) {
      trySend(emptyList())
      close()
      return@callbackFlow
    }
    val reg =
      query.addSnapshotListener { snap, err ->
        if (err != null) {
          handleFirestoreError(err, OperationType.LIST, "posts/$postId/comments")
          trySend(emptyList())
          return@addSnapshotListener
        }
        val comments =
          snap?.documents
            ?.mapNotNull { doc ->
              doc.toObject(PostCommentRecord::class.java)?.copy(commentId = doc.id)
            }
            ?.sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
            ?: emptyList()
        trySend(comments)
      }
    awaitClose { reg.remove() }
  }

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
    val activeUid = requireSignedInUid()
    val trimmed = text.trim()
    if (activeUid == null || activeUid != author.uid || (trimmed.isBlank() && voiceUri.isBlank() && imageUri.isBlank())) {
      return Result.failure(IllegalArgumentException("Comment text or media cannot be empty."))
    }
    val extractedMentions =
      mentions
        .ifEmpty {
          Regex("@([a-zA-Z0-9_]{3,24})").findAll(trimmed).map { it.groupValues[1] }.toList()
        }
        .map { it.trim().removePrefix("@").lowercase().take(24) }
        .filter { it.isNotBlank() }
        .distinct()
        .take(5)
    val commentId = "c_${UUID.randomUUID().toString().replace("-", "").take(18)}"
    val record =
      PostCommentRecord(
        commentId = commentId,
        authorUid = activeUid,
        authorDisplayName = author.displayName.ifBlank { author.username },
        authorUsername = author.username.lowercase(),
        postOwnerUid = postOwnerUid,
        postAudience = postAudience.ifBlank { PublishAudience.PUBLIC.wireValue },
        text = trimmed.take(300),
        replyToCommentId = replyToCommentId.take(128),
        replyToUsername = replyToUsername.trim().lowercase().take(24),
        voiceUri = voiceUri.trim().take(500),
        voiceDurationMs = voiceDurationMs.coerceAtLeast(0L),
        imageUri = imageUri.trim().take(500),
        mentions = extractedMentions,
        likeCount = 0L,
        likedByUids = emptyList(),
      )
    val postRef = firestore.collection("posts").document(postId)
    val commentRef = postRef.collection("comments").document(commentId)
    return try {
      firestore.runTransaction { tx ->
        val postSnap = tx.get(postRef)
        tx.set(commentRef, record.toCreateMap())
        if (postSnap.exists()) {
          val cur = postSnap.getLong("commentCount") ?: 0L
          tx.update(
            postRef,
            mapOf("commentCount" to (cur + 1L), "updatedAt" to FieldValue.serverTimestamp()),
          )
        }
        null
      }.await()

      if (postOwnerUid.isNotBlank() && postOwnerUid != activeUid) {
        val preview = trimmed.ifBlank { if (voiceUri.isNotBlank()) "Voice comment" else "Photo comment" }
        sendNotificationQuietly(
          recipientUid = postOwnerUid,
          actor = author,
          kind = if (extractedMentions.isNotEmpty()) NotificationKind.MENTION else NotificationKind.COMMENT,
          title = if (extractedMentions.isNotEmpty()) "Mentioned in Comment" else "New Comment",
          body = "@${author.username}: ${preview.take(120)}",
          targetPostId = postId,
        )
      }
      Result.success(record)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, "posts/$postId/comments/$commentId")
      Result.failure(IllegalStateException(mapFirebaseErrorToUserMessage(e, "Failed to post comment."), e))
    }
  }

  override suspend fun toggleCommentLike(
    actorUid: String,
    postId: String,
    commentId: String,
    isCurrentlyLiked: Boolean,
    isFirestorePost: Boolean,
  ): Result<Boolean> {
    if (!isFirestorePost || requireSignedInUid() != actorUid || postId.isBlank() || commentId.isBlank()) {
      return Result.success(!isCurrentlyLiked)
    }
    val commentRef = firestore.collection("posts").document(postId).collection("comments").document(commentId)
    return try {
      var nextLiked = !isCurrentlyLiked
      firestore.runTransaction { tx ->
        val snap = tx.get(commentRef)
        if (snap.exists()) {
          val currentUids =
            (snap.get("likedByUids") as? List<*>)?.mapNotNull { it?.toString() }?.toMutableList()
              ?: mutableListOf()
          val wasLiked = actorUid in currentUids
          if (wasLiked) {
            currentUids.removeAll { it == actorUid }
            nextLiked = false
          } else {
            currentUids.add(actorUid)
            nextLiked = true
          }
          val baseCount = snap.getLong("likeCount") ?: 0L
          val nextCount = if (nextLiked) baseCount + 1L else (baseCount - 1L).coerceAtLeast(0L)
          tx.update(
            commentRef,
            mapOf(
              "likeCount" to nextCount,
              "likedByUids" to currentUids.take(500),
            ),
          )
        }
        null
      }.await()
      Result.success(nextLiked)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "posts/$postId/comments/$commentId")
      Result.failure(IllegalStateException(mapFirebaseErrorToUserMessage(e), e))
    }
  }

  override suspend fun deleteComment(
    postId: String,
    commentId: String,
    isFirestorePost: Boolean,
  ): Result<Unit> {
    if (!isFirestorePost || requireSignedInUid() == null || postId.isBlank() || commentId.isBlank()) {
      return Result.success(Unit)
    }
    val postRef = firestore.collection("posts").document(postId)
    val commentRef = postRef.collection("comments").document(commentId)
    return try {
      firestore.runTransaction { tx ->
        val postSnap = tx.get(postRef)
        tx.delete(commentRef)
        if (postSnap.exists()) {
          val cur = postSnap.getLong("commentCount") ?: 0L
          if (cur > 0L) {
            tx.update(
              postRef,
              mapOf("commentCount" to (cur - 1L), "updatedAt" to FieldValue.serverTimestamp()),
            )
          }
        }
        null
      }.await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, "posts/$postId/comments/$commentId")
      Result.failure(IllegalStateException(mapFirebaseErrorToUserMessage(e), e))
    }
  }

  override fun observePublicCreators(): Flow<List<PublicUserProfile>> = callbackFlow {
    if (requireSignedInUid() == null) {
      trySend(emptyList())
      close()
      return@callbackFlow
    }
    val reg =
      firestore
        .collection("users")
        .whereEqualTo("profileVisibility", ProfileVisibility.PUBLIC.wireValue)
        .limit(50)
        .addSnapshotListener { snap, err ->
          if (err != null) {
            handleFirestoreError(err, OperationType.LIST, "users")
            trySend(emptyList())
            return@addSnapshotListener
          }
          val creators =
            snap?.documents
              ?.mapNotNull { doc ->
                doc.toObject(PublicUserProfile::class.java)?.copy(documentId = doc.id)
              }
              ?.sortedByDescending { it.followersCount }
              ?: emptyList()
          trySend(creators)
        }
    awaitClose { reg.remove() }
  }

  override fun observeFollowingEdges(targetUid: String, viewerUid: String): Flow<List<FollowEdgeRecord>> =
    callbackFlow {
      if (requireSignedInUid() == null || targetUid.isBlank()) {
        trySend(emptyList())
        close()
        return@callbackFlow
      }
      val query =
        if (targetUid == viewerUid) {
          firestore.collection("follows").whereEqualTo("followerUid", targetUid).limit(200)
        } else {
          firestore.collection("follows").whereEqualTo("publicEdge", true).limit(200)
        }
      val reg =
        query.addSnapshotListener { snap, err ->
          if (err != null) {
            handleFirestoreError(err, OperationType.LIST, "follows")
            trySend(emptyList())
            return@addSnapshotListener
          }
          val edges =
            snap?.documents
              ?.mapNotNull { doc ->
                doc.toObject(FollowEdgeRecord::class.java)?.copy(followId = doc.id)
              }
              ?.filter { it.followerUid == targetUid }
              ?: emptyList()
          trySend(edges)
        }
      awaitClose { reg.remove() }
    }

  override fun observeFollowerEdges(targetUid: String, viewerUid: String): Flow<List<FollowEdgeRecord>> =
    callbackFlow {
      if (requireSignedInUid() == null || targetUid.isBlank()) {
        trySend(emptyList())
        close()
        return@callbackFlow
      }
      val query =
        if (targetUid == viewerUid) {
          firestore.collection("follows").whereEqualTo("targetUid", targetUid).limit(200)
        } else {
          firestore.collection("follows").whereEqualTo("publicEdge", true).limit(200)
        }
      val reg =
        query.addSnapshotListener { snap, err ->
          if (err != null) {
            handleFirestoreError(err, OperationType.LIST, "follows")
            trySend(emptyList())
            return@addSnapshotListener
          }
          val edges =
            snap?.documents
              ?.mapNotNull { doc ->
                doc.toObject(FollowEdgeRecord::class.java)?.copy(followId = doc.id)
              }
              ?.filter { it.targetUid == targetUid }
              ?: emptyList()
          trySend(edges)
        }
      awaitClose { reg.remove() }
    }

  override suspend fun toggleFollow(
    follower: PublicUserProfile,
    target: PublicUserProfile,
    currentlyFollowing: Boolean,
  ): Result<Boolean> {
    val activeUid = requireSignedInUid()
    if (activeUid == null || activeUid != follower.uid || target.uid.isBlank() || target.uid == follower.uid) {
      return Result.failure(IllegalArgumentException("Cannot follow invalid or own account."))
    }
    val followId = "${follower.uid}_${target.uid}"
    val nextFollowing = !currentlyFollowing
    val docRef = firestore.collection("follows").document(followId)
    return try {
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
          )
        docRef.set(edge.toCreateMap()).await()
        sendNotificationQuietly(
          recipientUid = target.uid,
          actor = follower,
          kind = NotificationKind.FOLLOW,
          title = "New Follower",
          body = "@${follower.username} started following you.",
          targetPostId = "",
        )
      } else {
        docRef.delete().await()
      }
      Result.success(nextFollowing)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "follows/$followId")
      Result.failure(IllegalStateException(mapFirebaseErrorToUserMessage(e), e))
    }
  }

  override fun observeNotifications(userUid: String): Flow<List<UserNotificationRecord>> = callbackFlow {
    if (requireSignedInUid() != userUid || userUid.isBlank()) {
      trySend(emptyList())
      close()
      return@callbackFlow
    }
    val reg =
      firestore
        .collection("users")
        .document(userUid)
        .collection("notifications")
        .limit(60)
        .addSnapshotListener { snap, err ->
          if (err != null) {
            handleFirestoreError(err, OperationType.LIST, "users/$userUid/notifications")
            trySend(emptyList())
            return@addSnapshotListener
          }
          val items =
            snap?.documents
              ?.mapNotNull { doc ->
                doc.toObject(UserNotificationRecord::class.java)?.copy(notifId = doc.id)
              }
              ?.sortedByDescending { it.createdAt?.seconds ?: 0L }
              ?: emptyList()
          trySend(items)
        }
    awaitClose { reg.remove() }
  }

  override suspend fun markNotificationRead(userUid: String, notifId: String): Result<Unit> {
    if (requireSignedInUid() != userUid || notifId.isBlank()) return Result.success(Unit)
    return try {
      firestore
        .collection("users")
        .document(userUid)
        .collection("notifications")
        .document(notifId)
        .update("read", true)
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "users/$userUid/notifications/$notifId")
      Result.failure(IllegalStateException(mapFirebaseErrorToUserMessage(e), e))
    }
  }

  override suspend fun markAllNotificationsRead(userUid: String): Result<Unit> {
    if (requireSignedInUid() != userUid || userUid.isBlank()) return Result.success(Unit)
    return try {
      val unreadSnap =
        firestore
          .collection("users")
          .document(userUid)
          .collection("notifications")
          .whereEqualTo("read", false)
          .limit(100)
          .get()
          .await()
      if (!unreadSnap.isEmpty) {
        val batch = firestore.batch()
        unreadSnap.documents.forEach { doc -> batch.update(doc.reference, "read", true) }
        batch.commit().await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "users/$userUid/notifications")
      Result.failure(IllegalStateException(mapFirebaseErrorToUserMessage(e), e))
    }
  }

  override fun observeConversations(userUid: String): Flow<List<ConversationThreadRecord>> = callbackFlow {
    if (requireSignedInUid() != userUid || userUid.isBlank()) {
      trySend(emptyList())
      close()
      return@callbackFlow
    }
    val reg =
      firestore
        .collection("conversations")
        .whereArrayContains("participantUids", userUid)
        .limit(40)
        .addSnapshotListener { snap, err ->
          if (err != null) {
            handleFirestoreError(err, OperationType.LIST, "conversations")
            trySend(emptyList())
            return@addSnapshotListener
          }
          val threads =
            snap?.documents
              ?.mapNotNull { doc ->
                doc.toObject(ConversationThreadRecord::class.java)?.copy(convId = doc.id)
              }
              ?.sortedByDescending { it.updatedAt?.seconds ?: 0L }
              ?: emptyList()
          trySend(threads)
        }
    awaitClose { reg.remove() }
  }

  override fun observeMessages(convId: String, viewerUid: String): Flow<List<DirectMessageRecord>> =
    callbackFlow {
      if (requireSignedInUid() != viewerUid || convId.isBlank() || viewerUid.isBlank()) {
        trySend(emptyList())
        close()
        return@callbackFlow
      }
      val reg =
        firestore
          .collection("conversations")
          .document(convId)
          .collection("messages")
          .whereArrayContains("participantUids", viewerUid)
          .limit(120)
          .addSnapshotListener { snap, err ->
            if (err != null) {
              handleFirestoreError(err, OperationType.LIST, "conversations/$convId/messages")
              trySend(emptyList())
              return@addSnapshotListener
            }
            val messages =
              snap?.documents
                ?.mapNotNull { doc ->
                  doc.toObject(DirectMessageRecord::class.java)?.copy(messageId = doc.id)
                }
                ?.sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                ?: emptyList()
            trySend(messages)
          }
      awaitClose { reg.remove() }
    }

  override suspend fun sendDirectMessage(
    sender: PublicUserProfile,
    recipient: PublicUserProfile,
    text: String,
  ): Result<DirectMessageRecord> {
    val activeUid = requireSignedInUid()
    val trimmed = text.trim()
    if (activeUid == null || activeUid != sender.uid || recipient.uid.isBlank() || recipient.uid == sender.uid || trimmed.isBlank()) {
      return Result.failure(IllegalArgumentException("Valid recipient and non-empty message required."))
    }
    val convId = buildCanonicalConversationId(sender.uid, recipient.uid)
    val orderedPair =
      if (sender.uid <= recipient.uid) listOf(sender, recipient) else listOf(recipient, sender)
    val participantUids = orderedPair.map { it.uid }
    val participantNames = orderedPair.map { it.displayName.ifBlank { it.username }.take(50) }
    val participantUsernames = orderedPair.map { it.username.trim().lowercase().take(24) }

    val msgId = "m_${UUID.randomUUID().toString().replace("-", "").take(18)}"
    val messageRecord =
      DirectMessageRecord(
        messageId = msgId,
        senderUid = sender.uid,
        senderDisplayName = sender.displayName.ifBlank { sender.username },
        senderUsername = sender.username.lowercase(),
        participantUids = participantUids,
        text = trimmed.take(500),
      )

    val convRef = firestore.collection("conversations").document(convId)
    val msgRef = convRef.collection("messages").document(msgId)
    return try {
      firestore.runTransaction { tx ->
        val convSnap = tx.get(convRef)
        if (convSnap.exists()) {
          tx.update(
            convRef,
            mapOf(
              "lastMessage" to trimmed.take(300),
              "lastSenderUid" to sender.uid,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        } else {
          tx.set(
            convRef,
            mapOf(
              "participantUids" to participantUids,
              "participantNames" to participantNames,
              "participantUsernames" to participantUsernames,
              "lastMessage" to trimmed.take(300),
              "lastSenderUid" to sender.uid,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        tx.set(msgRef, messageRecord.toCreateMap())
        null
      }.await()

      sendNotificationQuietly(
        recipientUid = recipient.uid,
        actor = sender,
        kind = NotificationKind.MESSAGE,
        title = "Message from ${sender.displayName.ifBlank { sender.username }}",
        body = trimmed.take(140),
        targetPostId = "",
      )
      Result.success(messageRecord)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, "conversations/$convId/messages/$msgId")
      Result.failure(IllegalStateException(mapFirebaseErrorToUserMessage(e, "Failed to send message."), e))
    }
  }

  override suspend fun createGroupConversation(
    creator: PublicUserProfile,
    members: List<PublicUserProfile>,
    groupName: String,
  ): Result<ConversationThreadRecord> {
    val activeUid = requireSignedInUid()
    if (activeUid == null || activeUid != creator.uid) {
      return Result.failure(IllegalStateException("Authenticated user required."))
    }
    val allMembers = (listOf(creator) + members).distinctBy { it.uid }.take(25)
    if (allMembers.size < 2) {
      return Result.failure(IllegalArgumentException("Select at least 1 other creator."))
    }
    val convId = "grp_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val msgId = "m_${UUID.randomUUID().toString().replace("-", "").take(18)}"
    val cleanName = groupName.trim().take(60).ifBlank { "ZORVEX Group" }
    val participantUids = allMembers.map { it.uid }
    val participantNames = allMembers.map { it.displayName.ifBlank { it.username }.take(50) }
    val participantUsernames = allMembers.map { it.username.trim().lowercase().take(24) }
    val initialText = "Created group \"$cleanName\""
    val messageRecord =
      DirectMessageRecord(
        messageId = msgId,
        senderUid = creator.uid,
        senderDisplayName = creator.displayName.ifBlank { creator.username },
        senderUsername = creator.username.lowercase(),
        participantUids = participantUids,
        text = initialText,
        messageType = MessageMediaType.TEXT.wireValue,
      )
    val convRef = firestore.collection("conversations").document(convId)
    val msgRef = convRef.collection("messages").document(msgId)
    return try {
      val batch = firestore.batch()
      batch.set(
        convRef,
        mapOf(
          "participantUids" to participantUids,
          "participantNames" to participantNames,
          "participantUsernames" to participantUsernames,
          "isGroup" to true,
          "groupName" to cleanName,
          "adminUid" to creator.uid,
          "lastMessage" to initialText,
          "lastSenderUid" to creator.uid,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      batch.set(msgRef, messageRecord.toCreateMap())
      batch.commit().await()
      Result.success(
        ConversationThreadRecord(
          convId = convId,
          participantUids = participantUids,
          participantNames = participantNames,
          participantUsernames = participantUsernames,
          isGroup = true,
          groupName = cleanName,
          adminUid = creator.uid,
          lastMessage = initialText,
          lastSenderUid = creator.uid,
        ),
      )
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, "conversations/$convId")
      Result.failure(IllegalStateException(mapFirebaseErrorToUserMessage(e, "Failed to create group."), e))
    }
  }

  override suspend fun renameGroupConversation(convId: String, newName: String): Result<Unit> {
    if (requireSignedInUid() == null || convId.isBlank() || newName.isBlank()) {
      return Result.failure(IllegalArgumentException("Valid group name required."))
    }
    return try {
      firestore.collection("conversations").document(convId).update(
        mapOf(
          "groupName" to newName.trim().take(60),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "conversations/$convId")
      Result.failure(IllegalStateException(mapFirebaseErrorToUserMessage(e), e))
    }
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
    val activeUid = requireSignedInUid()
    if (activeUid == null || activeUid != sender.uid || conversation.convId.isBlank()) {
      return Result.failure(IllegalStateException("Authenticated participant required."))
    }
    val resolvedText =
      text.trim().ifBlank {
        when (messageType) {
          MessageMediaType.VOICE -> "Voice message"
          MessageMediaType.IMAGE -> "Photo/Video shared"
          MessageMediaType.DOCUMENT -> attachmentName.ifBlank { "Shared file" }
          MessageMediaType.CALL -> "Call ended"
          MessageMediaType.TEXT -> ""
        }
      }.take(500)
    if (resolvedText.isBlank()) {
      return Result.failure(IllegalArgumentException("Message text required."))
    }
    val msgId = "m_${UUID.randomUUID().toString().replace("-", "").take(18)}"
    val messageRecord =
      DirectMessageRecord(
        messageId = msgId,
        senderUid = sender.uid,
        senderDisplayName = sender.displayName.ifBlank { sender.username },
        senderUsername = sender.username.lowercase(),
        participantUids = conversation.participantUids,
        text = resolvedText,
        messageType = messageType.wireValue,
        attachmentUri = attachmentUri.trim().take(500),
        attachmentName = attachmentName.trim().take(120),
        voiceDurationMs = voiceDurationMs.coerceAtLeast(0L),
      )
    val convRef = firestore.collection("conversations").document(conversation.convId)
    val msgRef = convRef.collection("messages").document(msgId)
    return try {
      firestore.runTransaction { tx ->
        val snap = tx.get(convRef)
        if (snap.exists()) {
          tx.update(
            convRef,
            mapOf(
              "lastMessage" to resolvedText.take(300),
              "lastSenderUid" to sender.uid,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        } else {
          tx.set(
            convRef,
            mapOf(
              "participantUids" to conversation.participantUids,
              "participantNames" to conversation.participantNames.map { it.trim().take(50).ifBlank { "Creator" } },
              "participantUsernames" to
                conversation.participantUsernames.map { raw ->
                  val clean = raw.trim().removePrefix("@").lowercase().replace(Regex("[^a-z0-9_]"), "_").take(24)
                  if (clean.length >= 3) clean else clean.padEnd(3, '_')
                },
              "isGroup" to conversation.isGroup,
              "groupName" to conversation.groupName,
              "adminUid" to conversation.adminUid,
              "lastMessage" to resolvedText.take(300),
              "lastSenderUid" to sender.uid,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        tx.set(msgRef, messageRecord.toCreateMap())
        null
      }.await()

      conversation.participantUids.filter { it != sender.uid }.forEach { peerUid ->
        sendNotificationQuietly(
          recipientUid = peerUid,
          actor = sender,
          kind = NotificationKind.MESSAGE,
          title =
            if (conversation.isGroup) "${conversation.groupName}: ${sender.displayName}"
            else "Message from ${sender.displayName.ifBlank { sender.username }}",
          body = resolvedText.take(140),
          targetPostId = "",
        )
      }
      Result.success(messageRecord)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, "conversations/${conversation.convId}/messages/$msgId")
      Result.failure(IllegalStateException(mapFirebaseErrorToUserMessage(e, "Failed to send message."), e))
    }
  }

  override suspend fun submitVerificationRequest(
    profile: PublicUserProfile,
    category: String,
    reason: String,
  ): Result<VerificationRequestRecord> {
    val activeUid = requireSignedInUid()
    val cleanReason = reason.trim()
    if (activeUid == null || activeUid != profile.uid || cleanReason.length < 3) {
      return Result.failure(IllegalArgumentException("Provide at least 3 characters explaining why you qualify."))
    }
    val requestId = "vr_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val record =
      VerificationRequestRecord(
        requestId = requestId,
        uid = activeUid,
        username = profile.username.lowercase(),
        displayName = profile.displayName.ifBlank { profile.username },
        reason = cleanReason.take(300),
        category = category.trim().take(40).ifBlank { "Creator" },
      )
    return try {
      firestore.collection("verification_requests").document(requestId).set(record.toCreateMap()).await()
      Result.success(record)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, "verification_requests/$requestId")
      Result.failure(IllegalStateException(mapFirebaseErrorToUserMessage(e), e))
    }
  }

  override fun observeMyVerificationRequests(uid: String): Flow<List<VerificationRequestRecord>> =
    callbackFlow {
      if (requireSignedInUid() != uid || uid.isBlank()) {
        trySend(emptyList())
        close()
        return@callbackFlow
      }
      val reg =
        firestore
          .collection("verification_requests")
          .whereEqualTo("uid", uid)
          .limit(20)
          .addSnapshotListener { snap, err ->
            if (err != null) {
              handleFirestoreError(err, OperationType.LIST, "verification_requests")
              trySend(emptyList())
              return@addSnapshotListener
            }
            val list =
              snap?.documents
                ?.mapNotNull { it.toObject(VerificationRequestRecord::class.java)?.copy(requestId = it.id) }
                ?.sortedByDescending { it.createdAt?.seconds ?: 0L }
                ?: emptyList()
            trySend(list)
          }
      awaitClose { reg.remove() }
    }

  override fun observeAllVerificationRequestsForAdmin(): Flow<List<VerificationRequestRecord>> =
    callbackFlow {
      if (requireSignedInUid() == null) {
        trySend(emptyList())
        close()
        return@callbackFlow
      }
      val reg =
        firestore
          .collection("verification_requests")
          .limit(100)
          .addSnapshotListener { snap, err ->
            if (err != null) {
              handleFirestoreError(err, OperationType.LIST, "verification_requests")
              trySend(emptyList())
              return@addSnapshotListener
            }
            val list =
              snap?.documents
                ?.mapNotNull { it.toObject(VerificationRequestRecord::class.java)?.copy(requestId = it.id) }
                ?.sortedByDescending { it.createdAt?.seconds ?: 0L }
                ?: emptyList()
            trySend(list)
          }
      awaitClose { reg.remove() }
    }

  override suspend fun reviewVerificationRequest(
    request: VerificationRequestRecord,
    approved: Boolean,
    reviewerEmail: String,
    reviewNote: String,
  ): Result<Unit> {
    if (requireSignedInUid() == null || request.requestId.isBlank()) {
      return Result.failure(IllegalStateException("Admin session required."))
    }
    val nextStatus = if (approved) "approved" else "rejected"
    return try {
      val userRef = firestore.collection("users").document(request.uid)
      val userSnap = if (request.uid.isNotBlank()) userRef.get().await() else null
      val batch = firestore.batch()
      batch.update(
        firestore.collection("verification_requests").document(request.requestId),
        mapOf(
          "status" to nextStatus,
          "reviewedBy" to reviewerEmail.take(128),
          "reviewNote" to reviewNote.trim().take(200),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      if (userSnap != null && userSnap.exists()) {
        batch.update(
          userRef,
          mapOf(
            "verified" to approved,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "verification_requests/${request.requestId}")
      Result.failure(IllegalStateException(mapFirebaseErrorToUserMessage(e), e))
    }
  }

  override suspend fun submitAccountAppeal(
    uid: String,
    username: String,
    email: String,
    reason: String,
  ): Result<AccountAppealRecord> {
    val activeUid = requireSignedInUid()
    val cleanReason = reason.trim()
    if (activeUid == null || activeUid != uid || cleanReason.length < 3) {
      return Result.failure(IllegalArgumentException("Provide at least 3 characters explaining your appeal."))
    }
    val appealId = "ap_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val record =
      AccountAppealRecord(
        appealId = appealId,
        uid = uid,
        username = username.lowercase(),
        email = email,
        reason = cleanReason.take(400),
      )
    return try {
      firestore.collection("appeals").document(appealId).set(record.toCreateMap()).await()
      Result.success(record)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, "appeals/$appealId")
      Result.failure(IllegalStateException(mapFirebaseErrorToUserMessage(e), e))
    }
  }

  override fun observeMyAppeals(uid: String): Flow<List<AccountAppealRecord>> = callbackFlow {
    if (requireSignedInUid() != uid || uid.isBlank()) {
      trySend(emptyList())
      close()
      return@callbackFlow
    }
    val reg =
      firestore
        .collection("appeals")
        .whereEqualTo("uid", uid)
        .limit(20)
        .addSnapshotListener { snap, err ->
          if (err != null) {
            handleFirestoreError(err, OperationType.LIST, "appeals")
            trySend(emptyList())
            return@addSnapshotListener
          }
          val list =
            snap?.documents
              ?.mapNotNull { it.toObject(AccountAppealRecord::class.java)?.copy(appealId = it.id) }
              ?.sortedByDescending { it.createdAt?.seconds ?: 0L }
              ?: emptyList()
          trySend(list)
        }
    awaitClose { reg.remove() }
  }

  override fun observeAllAppealsForAdmin(): Flow<List<AccountAppealRecord>> = callbackFlow {
    if (requireSignedInUid() == null) {
      trySend(emptyList())
      close()
      return@callbackFlow
    }
    val reg =
      firestore
        .collection("appeals")
        .limit(100)
        .addSnapshotListener { snap, err ->
          if (err != null) {
            handleFirestoreError(err, OperationType.LIST, "appeals")
            trySend(emptyList())
            return@addSnapshotListener
          }
          val list =
            snap?.documents
              ?.mapNotNull { it.toObject(AccountAppealRecord::class.java)?.copy(appealId = it.id) }
              ?.sortedByDescending { it.createdAt?.seconds ?: 0L }
              ?: emptyList()
          trySend(list)
        }
    awaitClose { reg.remove() }
  }

  override suspend fun reviewAccountAppeal(
    appeal: AccountAppealRecord,
    approved: Boolean,
    reviewerEmail: String,
    decisionNote: String,
  ): Result<Unit> {
    if (requireSignedInUid() == null || appeal.appealId.isBlank()) {
      return Result.failure(IllegalStateException("Admin session required."))
    }
    val nextStatus = if (approved) "approved" else "rejected"
    return try {
      val userRef = firestore.collection("users").document(appeal.uid)
      val userSnap = if (approved && appeal.uid.isNotBlank()) userRef.get().await() else null
      val batch = firestore.batch()
      batch.update(
        firestore.collection("appeals").document(appeal.appealId),
        mapOf(
          "status" to nextStatus,
          "reviewedBy" to reviewerEmail.take(128),
          "decisionNote" to decisionNote.trim().take(200),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      if (approved && userSnap != null && userSnap.exists()) {
        batch.update(
          userRef,
          mapOf(
            "accountStatus" to "active",
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "appeals/${appeal.appealId}")
      Result.failure(IllegalStateException(mapFirebaseErrorToUserMessage(e), e))
    }
  }

  override fun observeAllUsersForAdmin(): Flow<List<PublicUserProfile>> = callbackFlow {
    if (requireSignedInUid() == null) {
      trySend(emptyList())
      close()
      return@callbackFlow
    }
    val reg =
      firestore
        .collection("users")
        .limit(100)
        .addSnapshotListener { snap, err ->
          if (err != null) {
            handleFirestoreError(err, OperationType.LIST, "users")
            trySend(emptyList())
            return@addSnapshotListener
          }
          val list =
            snap?.documents
              ?.mapNotNull { it.toObject(PublicUserProfile::class.java)?.copy(documentId = it.id) }
              ?.sortedByDescending { it.followersCount }
              ?: emptyList()
          trySend(list)
        }
    awaitClose { reg.remove() }
  }

  override suspend fun moderateUserAccount(
    targetUid: String,
    verified: Boolean?,
    accountStatus: String?,
    reviewerEmail: String,
  ): Result<Unit> {
    if (requireSignedInUid() == null || targetUid.isBlank()) {
      return Result.failure(IllegalStateException("Admin session required."))
    }
    val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
    verified?.let { updates["verified"] = it }
    accountStatus?.let { updates["accountStatus"] = it }
    return try {
      firestore.collection("users").document(targetUid).update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "users/$targetUid")
      Result.failure(IllegalStateException(mapFirebaseErrorToUserMessage(e), e))
    }
  }

  override fun observeAllPostsForAdmin(): Flow<List<VideoPostRecord>> = callbackFlow {
    if (requireSignedInUid() == null) {
      trySend(emptyList())
      close()
      return@callbackFlow
    }
    val reg =
      firestore
        .collection("posts")
        .limit(100)
        .addSnapshotListener { snap, err ->
          if (err != null) {
            handleFirestoreError(err, OperationType.LIST, "posts")
            trySend(emptyList())
            return@addSnapshotListener
          }
          val list =
            snap?.documents
              ?.mapNotNull { doc -> doc.toObject(VideoPostRecord::class.java)?.copy(postId = doc.id) }
              ?.sortedByDescending { it.createdAt?.seconds ?: 0L }
              ?: emptyList()
          trySend(list)
        }
    awaitClose { reg.remove() }
  }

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
    val activeUid = requireSignedInUid()
    if (activeUid == null || activeUid != reporter.uid) {
      return Result.failure(IllegalStateException("Authenticated user required to submit report."))
    }
    val reportId = "rep_${UUID.randomUUID().toString().replace("-", "").take(16)}"
    val record =
      ModerationReportRecord(
        reportId = reportId,
        reporterUid = activeUid,
        reporterUsername = reporter.username.lowercase(),
        targetType = if (targetType == "user") "user" else "post",
        targetPostId = targetPostId.trim().take(128),
        targetUserUid = targetUserUid.trim().take(128),
        targetUsername = targetUsername.trim().removePrefix("@").lowercase().take(24),
        reason = reason.trim().take(80).let { if (it.length < 2) "Community Guidelines Violation" else it },
        details = details.trim().take(300),
      )
    return try {
      firestore.collection("moderation_reports").document(reportId).set(record.toCreateMap()).await()
      Result.success(record)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, "moderation_reports/$reportId")
      Result.failure(IllegalStateException(mapFirebaseErrorToUserMessage(e), e))
    }
  }

  override fun observeModerationReportsForAdmin(): Flow<List<ModerationReportRecord>> = callbackFlow {
    if (requireSignedInUid() == null) {
      trySend(emptyList())
      close()
      return@callbackFlow
    }
    val reg =
      firestore
        .collection("moderation_reports")
        .limit(100)
        .addSnapshotListener { snap, err ->
          if (err != null) {
            handleFirestoreError(err, OperationType.LIST, "moderation_reports")
            trySend(emptyList())
            return@addSnapshotListener
          }
          val list =
            snap?.documents
              ?.mapNotNull { it.toObject(ModerationReportRecord::class.java)?.copy(reportId = it.id) }
              ?.sortedByDescending { it.createdAt?.seconds ?: 0L }
              ?: emptyList()
          trySend(list)
        }
    awaitClose { reg.remove() }
  }

  override suspend fun resolveModerationReport(
    report: ModerationReportRecord,
    dismiss: Boolean,
    deleteTargetPost: Boolean,
    suspendTargetUser: Boolean,
    reviewerEmail: String,
    resolutionNote: String,
  ): Result<Unit> {
    if (requireSignedInUid() == null || report.reportId.isBlank()) {
      return Result.failure(IllegalStateException("Admin session required."))
    }
    return try {
      val postRef =
        if (!dismiss && deleteTargetPost && report.targetPostId.isNotBlank()) {
          firestore.collection("posts").document(report.targetPostId)
        } else {
          null
        }
      val userRef =
        if (!dismiss && suspendTargetUser && report.targetUserUid.isNotBlank()) {
          firestore.collection("users").document(report.targetUserUid)
        } else {
          null
        }
      val postExists = postRef?.get()?.await()?.exists() == true
      val userExists = userRef?.get()?.await()?.exists() == true

      val batch = firestore.batch()
      batch.update(
        firestore.collection("moderation_reports").document(report.reportId),
        mapOf(
          "status" to if (dismiss) "dismissed" else "resolved",
          "reviewedBy" to reviewerEmail.take(128),
          "resolutionNote" to resolutionNote.trim().take(200),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )
      if (postRef != null && postExists) {
        batch.delete(postRef)
      }
      if (userRef != null && userExists) {
        batch.update(
          userRef,
          mapOf(
            "accountStatus" to "suspended",
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "moderation_reports/${report.reportId}")
      Result.failure(IllegalStateException(mapFirebaseErrorToUserMessage(e), e))
    }
  }

  override fun observeHashtagStats(): Flow<List<HashtagStatItem>> = callbackFlow {
    if (requireSignedInUid() == null) {
      trySend(HashtagAnalytics.computeStats(emptyList()))
      close()
      return@callbackFlow
    }
    val reg =
      firestore
        .collection("posts")
        .whereEqualTo("audience", PublishAudience.PUBLIC.wireValue)
        .limit(100)
        .addSnapshotListener { snap, _ ->
          val posts =
            snap?.documents?.mapNotNull { doc ->
              doc.toObject(VideoPostRecord::class.java)?.copy(postId = doc.id)
            } ?: emptyList()
          trySend(HashtagAnalytics.computeStats(posts))
        }
    awaitClose { reg.remove() }
  }

  private suspend fun sendNotificationQuietly(
    recipientUid: String,
    actor: PublicUserProfile,
    kind: NotificationKind,
    title: String,
    body: String,
    targetPostId: String,
  ) {
    if (recipientUid.isBlank() || actor.uid.isBlank() || recipientUid == actor.uid) return
    val notifId = "n_${UUID.randomUUID().toString().replace("-", "").take(18)}"
    val record =
      UserNotificationRecord(
        notifId = notifId,
        recipientUid = recipientUid,
        actorUid = actor.uid,
        actorDisplayName = actor.displayName.ifBlank { actor.username },
        actorUsername = actor.username.lowercase(),
        type = kind.wireValue,
        title = title,
        body = body,
        targetPostId = targetPostId,
      )
    try {
      firestore
        .collection("users")
        .document(recipientUid)
        .collection("notifications")
        .document(notifId)
        .set(record.toCreateMap())
        .await()
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, "users/$recipientUid/notifications/$notifId")
    }
  }

  override fun observeAdminBroadcasts(): Flow<List<AdminBroadcastRecord>> = callbackFlow {
    if (requireSignedInUid() == null) {
      trySend(emptyList())
      close()
      return@callbackFlow
    }
    val reg =
      firestore
        .collection("admin_broadcasts")
        .limit(60)
        .addSnapshotListener { snap, err ->
          if (err != null) {
            handleFirestoreError(err, OperationType.LIST, "admin_broadcasts")
            trySend(emptyList())
            return@addSnapshotListener
          }
          val list =
            snap?.documents
              ?.mapNotNull { doc ->
                doc.toObject(AdminBroadcastRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                  ?.copy(broadcastId = doc.id)
              }
              ?.sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
              ?: emptyList()
          trySend(list)
        }
    awaitClose { reg.remove() }
  }

  override suspend fun publishAdminBroadcast(
    senderProfile: PublicUserProfile?,
    record: AdminBroadcastRecord,
  ): Result<AdminBroadcastRecord> {
    val activeUid = requireSignedInUid() ?: return Result.failure(IllegalStateException("Admin session required."))
    val broadcastId = record.broadcastId.ifBlank { "bc_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
    val prepared =
      record.copy(
        broadcastId = broadcastId,
        targetUsername = record.targetUsername.trim().removePrefix("@").lowercase().take(24),
        rewardPoints = record.rewardPoints.coerceIn(0L, 100_000L),
        active = true,
      )
    return try {
      firestore.collection("admin_broadcasts").document(broadcastId).set(prepared.toCreateMap()).await()
      if (senderProfile != null && senderProfile.uid == activeUid) {
        val targetUsername = prepared.targetUsername
        val usersSnap =
          if (targetUsername.isNotBlank()) {
            firestore.collection("users").whereEqualTo("username", targetUsername).limit(5).get().await()
          } else {
            firestore.collection("users").limit(35).get().await()
          }
        val body =
          buildString {
            append(prepared.message.trim())
            if (prepared.accessKey.isNotBlank()) append(" • Key: ${prepared.accessKey.trim()}")
            if (prepared.rewardPoints > 0L) append(" • +${prepared.rewardPoints} pts")
          }.take(240)
        usersSnap.documents.forEach { doc ->
          val recipientUid = doc.id
          if (recipientUid.isNotBlank()) {
            val notifId = "n_${UUID.randomUUID().toString().replace("-", "").take(18)}"
            val notif =
              UserNotificationRecord(
                notifId = notifId,
                recipientUid = recipientUid,
                actorUid = senderProfile.uid,
                actorDisplayName = senderProfile.displayName.ifBlank { "ZORVEX Official" },
                actorUsername = senderProfile.username.lowercase(),
                type = NotificationKind.SYSTEM.wireValue,
                title = prepared.title.ifBlank { "ZORVEX Notice" },
                body = body.ifBlank { prepared.title },
                targetPostId = broadcastId,
              )
            runCatching {
              firestore
                .collection("users")
                .document(recipientUid)
                .collection("notifications")
                .document(notifId)
                .set(notif.toCreateMap())
                .await()
            }
          }
        }
      }
      Result.success(prepared)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, "admin_broadcasts/$broadcastId")
      Result.failure(IllegalStateException(mapFirebaseErrorToUserMessage(e), e))
    }
  }

  override suspend fun deactivateAdminBroadcast(broadcastId: String): Result<Unit> {
    if (requireSignedInUid() == null || broadcastId.isBlank()) {
      return Result.failure(IllegalStateException("Admin session required."))
    }
    return try {
      firestore
        .collection("admin_broadcasts")
        .document(broadcastId)
        .update(
          mapOf(
            "active" to false,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "admin_broadcasts/$broadcastId")
      Result.failure(IllegalStateException(mapFirebaseErrorToUserMessage(e), e))
    }
  }

  override fun observeAdminAdCampaigns(): Flow<List<AdminAdCampaignRecord>> = callbackFlow {
    if (requireSignedInUid() == null) {
      trySend(emptyList())
      close()
      return@callbackFlow
    }
    val reg =
      firestore
        .collection("admin_ads")
        .limit(40)
        .addSnapshotListener { snap, err ->
          if (err != null) {
            handleFirestoreError(err, OperationType.LIST, "admin_ads")
            trySend(emptyList())
            return@addSnapshotListener
          }
          val list =
            snap?.documents
              ?.mapNotNull { doc ->
                doc.toObject(AdminAdCampaignRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                  ?.copy(adId = doc.id)
              }
              ?.sortedByDescending { it.createdAt?.seconds ?: Long.MAX_VALUE }
              ?: emptyList()
          trySend(list)
        }
    awaitClose { reg.remove() }
  }

  override suspend fun publishAdminAdCampaign(
    campaign: AdminAdCampaignRecord,
  ): Result<AdminAdCampaignRecord> {
    if (requireSignedInUid() == null) {
      return Result.failure(IllegalStateException("Admin session required."))
    }
    if (campaign.durationSeconds > MAX_AD_DURATION_SECONDS) {
      return Result.failure(IllegalArgumentException("Maximum ad duration is 2 minutes ($MAX_AD_DURATION_SECONDS seconds)."))
    }
    val adId = campaign.adId.ifBlank { "ad_${UUID.randomUUID().toString().replace("-", "").take(16)}" }
    val prepared =
      campaign.copy(
        adId = adId,
        durationSeconds = campaign.durationSeconds.coerceIn(MIN_AD_DURATION_SECONDS, MAX_AD_DURATION_SECONDS),
        active = true,
      )
    return try {
      firestore.collection("admin_ads").document(adId).set(prepared.toCreateMap()).await()
      Result.success(prepared)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, "admin_ads/$adId")
      Result.failure(IllegalStateException(mapFirebaseErrorToUserMessage(e), e))
    }
  }

  override suspend fun toggleAdminAdActive(adId: String, active: Boolean): Result<Unit> {
    if (requireSignedInUid() == null || adId.isBlank()) {
      return Result.failure(IllegalStateException("Admin session required."))
    }
    return try {
      firestore
        .collection("admin_ads")
        .document(adId)
        .update(
          mapOf(
            "active" to active,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, "admin_ads/$adId")
      Result.failure(IllegalStateException(mapFirebaseErrorToUserMessage(e), e))
    }
  }

  override suspend fun deleteAdminAdCampaign(adId: String): Result<Unit> {
    if (requireSignedInUid() == null || adId.isBlank()) {
      return Result.failure(IllegalStateException("Admin session required."))
    }
    return try {
      firestore.collection("admin_ads").document(adId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, "admin_ads/$adId")
      Result.failure(IllegalStateException(mapFirebaseErrorToUserMessage(e), e))
    }
  }

  override suspend fun recordAdImpression(adId: String): Result<Unit> {
    if (requireSignedInUid() == null || adId.isBlank()) return Result.success(Unit)
    return try {
      firestore
        .collection("admin_ads")
        .document(adId)
        .update(
          mapOf(
            "impressions" to FieldValue.increment(1L),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      Result.success(Unit)
    }
  }
}
