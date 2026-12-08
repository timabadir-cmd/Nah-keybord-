package com.example.prediction

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PredictionRepository private constructor(
  private val dao: PredictionDao,
) {

  val engine = WordPredictionEngine()
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val _dictionaryVersion = MutableStateFlow(0)
  val dictionaryVersion: StateFlow<Int> = _dictionaryVersion.asStateFlow()

  @Volatile
  private var initialized = false

  init {
    engine.loadStarterDefaultsIfEmpty()
  }

  fun ensureLoaded() {
    if (initialized) return
    scope.launch {
      synchronized(this@PredictionRepository) {
        if (initialized) return@launch
      }
      seedStarterDictionariesIfNeeded()
      val words = dao.getAllWords()
      val bigrams = dao.getAllBigrams()
      engine.loadSnapshot(words, bigrams)
      initialized = true
      _dictionaryVersion.value = _dictionaryVersion.value + 1
    }
  }

  fun observeTopLearnedWords(limit: Int = 30): Flow<List<LearnedWordEntity>> =
    dao.observeTopLearnedWords(limit)

  fun observeLearnedWordCount(): Flow<Int> =
    dao.observeLearnedWordCount()

  fun predict(
    prefix: String,
    previousWord: String?,
    language: String,
    limit: Int = 6,
    autoCorrectEnabled: Boolean = true,
  ): List<WordPrediction> {
    return engine.predict(
      prefix = prefix,
      previousWord = previousWord,
      language = language,
      limit = limit,
      autoCorrectEnabled = autoCorrectEnabled,
    )
  }

  fun findBestAutoCorrection(
    word: String,
    previousWord: String?,
    language: String,
  ): WordPrediction? {
    return engine.findBestAutoCorrection(
      word = word,
      previousWord = previousWord,
      language = language,
    )
  }

  fun learnWord(
    word: String,
    previousWord: String?,
    language: String,
    learnEnabled: Boolean,
  ) {
    if (!learnEnabled) return
    val (updatedStats, updatedBigram) = engine.recordUsageInMemory(
      rawWord = word,
      previousWord = previousWord,
      language = language,
    )
    if (updatedStats == null && updatedBigram == null) return

    _dictionaryVersion.value = _dictionaryVersion.value + 1

    scope.launch {
      if (updatedStats != null) {
        val existingDb = dao.getWord(updatedStats.word)
        val merged = if (existingDb != null) {
          existingDb.copy(
            userFrequency = maxOf(existingDb.userFrequency + 1, updatedStats.userFrequency),
            lastUsedMs = updatedStats.lastUsedMs,
            isUserLearned = true,
          )
        } else {
          LearnedWordEntity(
            word = updatedStats.word,
            language = updatedStats.language,
            userFrequency = updatedStats.userFrequency,
            baseFrequency = updatedStats.baseFrequency,
            lastUsedMs = updatedStats.lastUsedMs,
            isUserLearned = true,
          )
        }
        dao.upsertWord(merged)
      }

      if (updatedBigram != null) {
        val existingBg = dao.getBigram(
          prevWord = updatedBigram.prevWord,
          nextWord = updatedBigram.nextWord,
          language = updatedBigram.language,
        )
        val mergedBg = if (existingBg != null) {
          existingBg.copy(
            count = maxOf(existingBg.count + 1, updatedBigram.count),
            lastUsedMs = updatedBigram.lastUsedMs,
          )
        } else {
          updatedBigram
        }
        dao.upsertBigram(mergedBg)
      }
    }
  }

  suspend fun removeOrForgetWord(word: String, language: String) {
    engine.removeOrClearUserWordInMemory(word, language)
    dao.deleteCustomWord(word)
    dao.clearWordUserFrequency(word)
    _dictionaryVersion.value = _dictionaryVersion.value + 1
  }

  suspend fun resetAllLearnedWords() {
    engine.resetUserLearningInMemory()
    dao.deleteAllCustomWords()
    dao.resetSeededFrequencies()
    dao.deleteAllBigrams()
    seedBigramsOnly()
    _dictionaryVersion.value = _dictionaryVersion.value + 1
  }

  private suspend fun seedStarterDictionariesIfNeeded() {
    val amSeeds = StarterDictionaries.amharicSeedWords.map { (word, base) ->
      LearnedWordEntity(
        word = word,
        language = WordPredictionEngine.LANG_AMHARIC,
        userFrequency = 0,
        baseFrequency = base,
        lastUsedMs = 0L,
        isUserLearned = false,
      )
    }
    val enSeeds = StarterDictionaries.englishSeedWords.map { (word, base) ->
      LearnedWordEntity(
        word = word,
        language = WordPredictionEngine.LANG_ENGLISH,
        userFrequency = 0,
        baseFrequency = base,
        lastUsedMs = 0L,
        isUserLearned = false,
      )
    }
    val existingWords = dao.getAllWords()
    val allSeeds = amSeeds + enSeeds
    if (existingWords.isEmpty()) {
      dao.insertSeedWords(allSeeds)
      seedBigramsOnly()
    } else if (existingWords.size < allSeeds.size) {
      dao.insertSeedWords(allSeeds)
      seedBigramsOnly()
    }
  }

  private suspend fun seedBigramsOnly() {
    val amBigrams = StarterDictionaries.amharicSeedBigrams.map { (prev, next, count) ->
      WordBigramEntity(prevWord = prev, nextWord = next, language = WordPredictionEngine.LANG_AMHARIC, count = count)
    }
    val enBigrams = StarterDictionaries.englishSeedBigrams.map { (prev, next, count) ->
      WordBigramEntity(prevWord = prev, nextWord = next, language = WordPredictionEngine.LANG_ENGLISH, count = count)
    }
    dao.insertSeedBigrams(amBigrams + enBigrams)
  }

  companion object {
    @Volatile
    private var instance: PredictionRepository? = null

    fun getInstance(context: Context): PredictionRepository {
      return instance ?: synchronized(this) {
        instance ?: PredictionRepository(
          NuhPredictionDatabase.getInstance(context).predictionDao(),
        ).also {
          it.ensureLoaded()
          instance = it
        }
      }
    }
  }
}
