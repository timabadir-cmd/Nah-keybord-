package com.example.prediction

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PredictionDao {

  @Query(
    """
    SELECT * FROM learned_words
    WHERE userFrequency > 0
    ORDER BY userFrequency DESC, lastUsedMs DESC
    LIMIT :limit
    """,
  )
  fun observeTopLearnedWords(limit: Int = 30): Flow<List<LearnedWordEntity>>

  @Query("SELECT COUNT(*) FROM learned_words WHERE userFrequency > 0")
  fun observeLearnedWordCount(): Flow<Int>

  @Query("SELECT * FROM learned_words")
  suspend fun getAllWords(): List<LearnedWordEntity>

  @Query("SELECT * FROM word_bigrams")
  suspend fun getAllBigrams(): List<WordBigramEntity>

  @Query("SELECT * FROM learned_words WHERE word = :word LIMIT 1")
  suspend fun getWord(word: String): LearnedWordEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertWord(entity: LearnedWordEntity)

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertSeedWords(entities: List<LearnedWordEntity>)

  @Query(
    """
    SELECT * FROM word_bigrams
    WHERE prevWord = :prevWord AND nextWord = :nextWord AND language = :language
    LIMIT 1
    """,
  )
  suspend fun getBigram(prevWord: String, nextWord: String, language: String): WordBigramEntity?

  @Insert(onConflict = OnConflictStrategy.REPLACE)
  suspend fun upsertBigram(entity: WordBigramEntity)

  @Insert(onConflict = OnConflictStrategy.IGNORE)
  suspend fun insertSeedBigrams(entities: List<WordBigramEntity>)

  @Query("DELETE FROM learned_words WHERE word = :word AND baseFrequency = 0")
  suspend fun deleteCustomWord(word: String)

  @Query("UPDATE learned_words SET userFrequency = 0, isUserLearned = 0 WHERE word = :word AND baseFrequency > 0")
  suspend fun clearWordUserFrequency(word: String)

  @Query("DELETE FROM learned_words WHERE baseFrequency = 0")
  suspend fun deleteAllCustomWords()

  @Query("UPDATE learned_words SET userFrequency = 0, isUserLearned = 0, lastUsedMs = 0 WHERE baseFrequency > 0")
  suspend fun resetSeededFrequencies()

  @Query("DELETE FROM word_bigrams")
  suspend fun deleteAllBigrams()
}
