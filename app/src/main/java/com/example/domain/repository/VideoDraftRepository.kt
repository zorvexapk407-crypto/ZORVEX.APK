package com.example.domain.repository

import com.example.domain.model.VideoDraft
import kotlinx.coroutines.flow.Flow

/**
 * Local-only draft persistence repository. Keeps media references and editing progress safely on
 * device without storing huge video files in Firestore or mutating original gallery files.
 */
interface VideoDraftRepository {
  fun observeDraftsForOwner(ownerUid: String): Flow<List<VideoDraft>>

  suspend fun getDraftById(draftId: String): VideoDraft?

  suspend fun saveDraft(draft: VideoDraft): Result<VideoDraft>

  suspend fun deleteDraft(draftId: String): Result<Unit>

  fun isMediaUriReadable(uriString: String): Boolean
}
