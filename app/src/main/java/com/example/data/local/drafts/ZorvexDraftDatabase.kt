package com.example.data.local.drafts

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [VideoDraftEntity::class], version = 1, exportSchema = false)
abstract class ZorvexDraftDatabase : RoomDatabase() {
  abstract fun videoDraftDao(): VideoDraftDao

  companion object {
    @Volatile private var instance: ZorvexDraftDatabase? = null

    fun getInstance(context: Context): ZorvexDraftDatabase {
      return instance
        ?: synchronized(this) {
          instance
            ?: Room.databaseBuilder(
              context.applicationContext,
              ZorvexDraftDatabase::class.java,
              "zorvex_video_drafts.db",
            )
              .fallbackToDestructiveMigration(dropAllTables = true)
              .build()
              .also { instance = it }
        }
    }
  }
}
