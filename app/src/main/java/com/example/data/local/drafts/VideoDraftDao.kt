package com.example.data.local.drafts

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoDraftDao {
  @Query("SELECT * FROM video_drafts WHERE ownerUid = :ownerUid ORDER BY updatedAtEpochMs DESC")
  fun observeDraftsByOwner(ownerUid: String): Flow<List<VideoDraftEntity>>

  @Query("SELECT * FROM video_drafts WHERE draftId = :draftId LIMIT 1")
  suspend fun getDraftById(draftId: String): VideoDraftEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertDraft(entity: VideoDraftEntity)

  @Query("SELECT COUNT(*) FROM video_drafts WHERE sourceUri = :sourceUri")
  suspend fun countDraftsBySourceUri(sourceUri: String): Int

  @Query("DELETE FROM video_drafts WHERE draftId = :draftId")
  suspend fun deleteDraftById(draftId: String)
}
