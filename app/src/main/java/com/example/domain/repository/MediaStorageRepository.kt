package com.example.domain.repository

import com.example.domain.model.PublishAudience
import kotlinx.coroutines.flow.Flow

enum class MediaUploadKind {
  PROFILE_AVATAR,
  PROFILE_COVER,
  EDITED_VIDEO,
}

enum class MediaAccessPolicy {
  PRIVATE_SIGNED_URL,
}

sealed interface MediaStorageAvailability {
  data object NotConfigured : MediaStorageAvailability

  data object Ready : MediaStorageAvailability
}

data class VideoUploadRequest(
  val uploadId: String,
  val ownerUid: String,
  val localFilePath: String,
  val mimeType: String = "video/mp4",
  val accessPolicy: MediaAccessPolicy = MediaAccessPolicy.PRIVATE_SIGNED_URL,
  val durationMs: Long,
  val caption: String,
  val hashtags: List<String>,
  val audience: PublishAudience,
  val isAiGenerated: Boolean,
)

sealed interface UploadProgressEvent {
  data object Preparing : UploadProgressEvent

  data class Progress(
    val fraction: Float,
    val bytesUploaded: Long,
    val totalBytes: Long,
  ) : UploadProgressEvent

  data class Completed(
    val remoteObjectKey: String,
    val accessPolicy: MediaAccessPolicy,
  ) : UploadProgressEvent

  data class PendingBackend(val reason: String) : UploadProgressEvent

  data object Cancelled : UploadProgressEvent

  data class Failed(val message: String, val retryable: Boolean = true) : UploadProgressEvent
}

/**
 * Clean storage contract prepared for future Supabase media integration.
 * Enforces non-public default access policies and avoids uploading raw media to Firestore.
 */
interface MediaStorageRepository {
  fun availability(): MediaStorageAvailability

  suspend fun uploadProfileMedia(
    userId: String,
    kind: MediaUploadKind,
    localUri: String,
  ): Result<String>

  fun uploadEditedVideo(request: VideoUploadRequest): Flow<UploadProgressEvent>

  suspend fun cancelUpload(uploadId: String)

  suspend fun uploadPostMedia(
    localPath: String,
    isVideo: Boolean,
    onProgress: (Float) -> Unit,
  ): Result<String> =
    Result.failure(UnsupportedOperationException("Storage configure nahi hai."))

  fun retryUpload(request: VideoUploadRequest): Flow<UploadProgressEvent> =
    uploadEditedVideo(request)
}
