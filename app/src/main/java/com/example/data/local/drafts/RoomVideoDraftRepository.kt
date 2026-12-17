package com.example.data.local.drafts

import android.content.Context
import android.net.Uri
import com.example.domain.model.VideoDraft
import com.example.domain.repository.VideoDraftRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File

class RoomVideoDraftRepository(
  private val appContext: Context,
  private val draftDao: VideoDraftDao,
) : VideoDraftRepository {

  override fun observeDraftsForOwner(ownerUid: String): Flow<List<VideoDraft>> =
    draftDao.observeDraftsByOwner(ownerUid).map { entities ->
      entities.map { entity ->
        VideoDraftMapper.toDomain(
          entity = entity,
          isMediaMissing = !isMediaUriReadable(entity.sourceUri),
        )
      }
    }

  override suspend fun getDraftById(draftId: String): VideoDraft? =
    withContext(Dispatchers.IO) {
      draftDao.getDraftById(draftId)?.let { entity ->
        VideoDraftMapper.toDomain(
          entity = entity,
          isMediaMissing = !isMediaUriReadable(entity.sourceUri),
        )
      }
    }

  override suspend fun saveDraft(draft: VideoDraft): Result<VideoDraft> =
    withContext(Dispatchers.IO) {
      runCatching {
        val now = System.currentTimeMillis()
        val updated = draft.copy(updatedAtEpochMs = now)
        draftDao.upsertDraft(VideoDraftMapper.toEntity(updated))
        updated
      }
    }

  override suspend fun deleteDraft(draftId: String): Result<Unit> =
    withContext(Dispatchers.IO) {
      runCatching {
        val existing = draftDao.getDraftById(draftId)
        draftDao.deleteDraftById(draftId)
        // Clean up app-owned exported/imported temp copies if present; NEVER touch original gallery files.
        if (existing != null) {
          if (existing.exportedOutputPath.isNotBlank()) {
            val exportDir = File(appContext.filesDir, "zorvex_exports").canonicalPath
            val exportFile = File(existing.exportedOutputPath)
            if (exportFile.canonicalPath.startsWith(exportDir) && exportFile.exists()) {
              exportFile.delete()
            }
          }
          if (existing.sourceUri.isNotBlank() && draftDao.countDraftsBySourceUri(existing.sourceUri) == 0) {
            val importDir = File(appContext.filesDir, "zorvex_imports").canonicalPath
            val parsed = runCatching { Uri.parse(existing.sourceUri) }.getOrNull()
            val path = parsed?.path
            if (parsed?.scheme == "file" && !path.isNullOrBlank()) {
              val importFile = File(path)
              if (importFile.canonicalPath.startsWith(importDir) && importFile.exists()) {
                importFile.delete()
              }
            }
          }
        }
      }
    }

  override fun isMediaUriReadable(uriString: String): Boolean {
    if (uriString.isBlank()) return false
    return runCatching {
      val uri = Uri.parse(uriString)
      when (uri.scheme?.lowercase()) {
        "file", null -> {
          val path = uri.path ?: uriString
          val file = File(path)
          file.exists() && file.canRead() && file.length() > 0L
        }
        "content" -> {
          appContext.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
            afd.length != 0L
          } ?: false
        }
        else -> false
      }
    }.getOrDefault(false)
  }
}
