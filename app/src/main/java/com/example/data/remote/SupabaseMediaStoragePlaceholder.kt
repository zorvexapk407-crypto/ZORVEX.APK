package com.example.data.remote

import com.example.domain.repository.MediaStorageAvailability
import com.example.domain.repository.MediaStorageRepository
import com.example.domain.repository.MediaUploadKind
import com.example.domain.repository.UploadProgressEvent
import com.example.domain.repository.VideoUploadRequest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow

/**
 * Honest unconfigured placeholder for Supabase Storage prior to backend credential wiring.
 * Never fabricates upload completion URLs or exposes public access by default.
 */
class SupabaseMediaStoragePlaceholder : MediaStorageRepository {

  private val cancelledIds = MutableStateFlow<Set<String>>(emptySet())

  override fun availability(): MediaStorageAvailability = MediaStorageAvailability.NotConfigured

  override suspend fun uploadProfileMedia(
    userId: String,
    kind: MediaUploadKind,
    localUri: String,
  ): Result<String> =
    Result.failure(
      UnsupportedOperationException(
        "Supabase media storage is not configured yet. Image uploads activate in a future stage.",
      ),
    )

  override fun uploadEditedVideo(request: VideoUploadRequest): Flow<UploadProgressEvent> = flow {
    emit(UploadProgressEvent.Preparing)
    if (request.uploadId in cancelledIds.value) {
      emit(UploadProgressEvent.Cancelled)
      return@flow
    }
    if (request.ownerUid.isBlank()) {
      emit(UploadProgressEvent.Failed("Authenticated creator UID is required for upload.", retryable = false))
      return@flow
    }
    if (request.localFilePath.isBlank()) {
      emit(UploadProgressEvent.Failed("Exported video file path is missing.", retryable = true))
      return@flow
    }
    emit(
      UploadProgressEvent.PendingBackend(
        "Supabase Storage credentials are not configured yet. Your edited clip & metadata are safely saved locally as a draft (access policy: ${request.accessPolicy.name}).",
      ),
    )
  }

  override suspend fun cancelUpload(uploadId: String) {
    cancelledIds.value = cancelledIds.value + uploadId
  }
}
