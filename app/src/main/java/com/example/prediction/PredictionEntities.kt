package com.example.prediction

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "learned_words")
data class LearnedWordEntity(
  @PrimaryKey val word: String,
  val language: String,
  val userFrequency: Int = 0,
  val baseFrequency: Int = 0,
  val lastUsedMs: Long = 0L,
  val isUserLearned: Boolean = false,
)

@Entity(
  tableName = "word_bigrams",
  primaryKeys = ["prevWord", "nextWord", "language"],
)
data class WordBigramEntity(
  val prevWord: String,
  val nextWord: String,
  val language: String,
  val count: Int = 1,
  val lastUsedMs: Long = 0L,
)

@Entity(tableName = "clipboard_items")
data class ClipboardItemEntity(
  @PrimaryKey(autoGenerate = true) val id: Long = 0L,
  val content: String,
  val timestampMs: Long = 0L,
  val isPinned: Boolean = false,
)
