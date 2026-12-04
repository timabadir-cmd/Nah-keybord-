package com.example.prediction

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
  entities = [LearnedWordEntity::class, WordBigramEntity::class],
  version = 1,
  exportSchema = false,
)
abstract class NuhPredictionDatabase : RoomDatabase() {
  abstract fun predictionDao(): PredictionDao

  companion object {
    @Volatile
    private var instance: NuhPredictionDatabase? = null

    fun getInstance(context: Context): NuhPredictionDatabase {
      return instance ?: synchronized(this) {
        instance ?: Room.databaseBuilder(
          context.applicationContext,
          NuhPredictionDatabase::class.java,
          "nuh_prediction.db",
        ).build().also { instance = it }
      }
    }
  }
}
