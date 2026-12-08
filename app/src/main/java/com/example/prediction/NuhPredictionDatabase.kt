package com.example.prediction

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
  entities = [LearnedWordEntity::class, WordBigramEntity::class, ClipboardItemEntity::class],
  version = 2,
  exportSchema = false,
)
abstract class NuhPredictionDatabase : RoomDatabase() {
  abstract fun predictionDao(): PredictionDao
  abstract fun clipboardDao(): ClipboardDao

  companion object {
    @Volatile
    private var instance: NuhPredictionDatabase? = null

    private val MIGRATION_1_2 = object : Migration(1, 2) {
      override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
          """
          CREATE TABLE IF NOT EXISTS clipboard_items (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            content TEXT NOT NULL,
            timestampMs INTEGER NOT NULL,
            isPinned INTEGER NOT NULL
          )
          """.trimIndent(),
        )
      }
    }

    fun getInstance(context: Context): NuhPredictionDatabase {
      return instance ?: synchronized(this) {
        instance ?: Room.databaseBuilder(
          context.applicationContext,
          NuhPredictionDatabase::class.java,
          "nuh_prediction.db",
        )
          .addMigrations(MIGRATION_1_2)
          .build()
          .also { instance = it }
      }
    }
  }
}
