package com.example.prediction

import com.example.keyboard.EthiopicPhoneticEngine
import java.util.concurrent.ConcurrentHashMap

data class WordPrediction(
  val word: String,
  val isUserLearned: Boolean,
  val userFrequency: Int,
  val isNextWord: Boolean = false,
)

data class WordStats(
  val word: String,
  val language: String,
  val userFrequency: Int,
  val baseFrequency: Int,
  val lastUsedMs: Long,
  val isUserLearned: Boolean,
)

class WordPredictionEngine {

  private val wordsByLang = mapOf(
    LANG_AMHARIC to ConcurrentHashMap<String, WordStats>(),
    LANG_ENGLISH to ConcurrentHashMap<String, WordStats>(),
  )

  // Map<language, Map<prevWord, Map<nextWord, count>>>
  private val bigramsByLang = mapOf(
    LANG_AMHARIC to ConcurrentHashMap<String, ConcurrentHashMap<String, Int>>(),
    LANG_ENGLISH to ConcurrentHashMap<String, ConcurrentHashMap<String, Int>>(),
  )

  fun loadSnapshot(
    words: List<LearnedWordEntity>,
    bigrams: List<WordBigramEntity>,
  ) {
    wordsByLang.values.forEach { it.clear() }
    bigramsByLang.values.forEach { it.clear() }

    words.forEach { entity ->
      val langMap = wordsByLang[entity.language] ?: return@forEach
      val key = normalizeKey(entity.word, entity.language)
      langMap[key] = WordStats(
        word = entity.word,
        language = entity.language,
        userFrequency = entity.userFrequency,
        baseFrequency = entity.baseFrequency,
        lastUsedMs = entity.lastUsedMs,
        isUserLearned = entity.isUserLearned,
      )
    }

    bigrams.forEach { bg ->
      val langBigrams = bigramsByLang[bg.language] ?: return@forEach
      val prevKey = normalizeKey(bg.prevWord, bg.language)
      val nextMap = langBigrams.getOrPut(prevKey) { ConcurrentHashMap() }
      nextMap[bg.nextWord] = bg.count
    }
  }

  fun loadStarterDefaultsIfEmpty() {
    if (wordsByLang[LANG_AMHARIC]?.isEmpty() == true) {
      StarterDictionaries.amharicSeedWords.forEach { (word, base) ->
        wordsByLang[LANG_AMHARIC]?.put(
          word,
          WordStats(
            word = word,
            language = LANG_AMHARIC,
            userFrequency = 0,
            baseFrequency = base,
            lastUsedMs = 0L,
            isUserLearned = false,
          ),
        )
      }
      StarterDictionaries.amharicSeedBigrams.forEach { (prev, next, count) ->
        bigramsByLang[LANG_AMHARIC]
          ?.getOrPut(prev) { ConcurrentHashMap() }
          ?.put(next, count)
      }
    }
    if (wordsByLang[LANG_ENGLISH]?.isEmpty() == true) {
      StarterDictionaries.englishSeedWords.forEach { (word, base) ->
        wordsByLang[LANG_ENGLISH]?.put(
          word.lowercase(),
          WordStats(
            word = word,
            language = LANG_ENGLISH,
            userFrequency = 0,
            baseFrequency = base,
            lastUsedMs = 0L,
            isUserLearned = false,
          ),
        )
      }
      StarterDictionaries.englishSeedBigrams.forEach { (prev, next, count) ->
        bigramsByLang[LANG_ENGLISH]
          ?.getOrPut(prev.lowercase()) { ConcurrentHashMap() }
          ?.put(next, count)
      }
    }
  }

  fun recordUsageInMemory(
    rawWord: String,
    previousWord: String?,
    language: String,
    nowMs: Long = System.currentTimeMillis(),
  ): Pair<WordStats?, WordBigramEntity?> {
    val clean = cleanWord(rawWord)
    if (!isLearnableWord(clean, language)) return null to null

    val langMap = wordsByLang[language] ?: return null to null
    val key = normalizeKey(clean, language)
    val existing = langMap[key]
    val updated = if (existing != null) {
      existing.copy(
        userFrequency = existing.userFrequency + 1,
        lastUsedMs = nowMs,
        isUserLearned = true,
      )
    } else {
      WordStats(
        word = clean,
        language = language,
        userFrequency = 1,
        baseFrequency = 0,
        lastUsedMs = nowMs,
        isUserLearned = true,
      )
    }
    langMap[key] = updated

    val cleanPrev = previousWord?.let(::cleanWord)?.takeIf { isLearnableWord(it, language) }
    val bigramEntity = if (cleanPrev != null && cleanPrev != clean) {
      val langBigrams = bigramsByLang[language]
      val prevKey = normalizeKey(cleanPrev, language)
      val nextMap = langBigrams?.getOrPut(prevKey) { ConcurrentHashMap() }
      val newCount = (nextMap?.get(updated.word) ?: 0) + 1
      nextMap?.put(updated.word, newCount)
      WordBigramEntity(
        prevWord = cleanPrev,
        nextWord = updated.word,
        language = language,
        count = newCount,
        lastUsedMs = nowMs,
      )
    } else {
      null
    }

    return updated to bigramEntity
  }

  fun removeOrClearUserWordInMemory(word: String, language: String) {
    val langMap = wordsByLang[language] ?: return
    val key = normalizeKey(word, language)
    val existing = langMap[key] ?: return
    if (existing.baseFrequency == 0) {
      langMap.remove(key)
    } else {
      langMap[key] = existing.copy(userFrequency = 0, isUserLearned = false, lastUsedMs = 0L)
    }
  }

  fun resetUserLearningInMemory() {
    wordsByLang.values.forEach { map ->
      val iterator = map.entries.iterator()
      while (iterator.hasNext()) {
        val entry = iterator.next()
        if (entry.value.baseFrequency == 0) {
          iterator.remove()
        } else {
          entry.setValue(
            entry.value.copy(
              userFrequency = 0,
              isUserLearned = false,
              lastUsedMs = 0L,
            ),
          )
        }
      }
    }
    bigramsByLang.values.forEach { it.clear() }
    StarterDictionaries.amharicSeedBigrams.forEach { (prev, next, count) ->
      bigramsByLang[LANG_AMHARIC]
        ?.getOrPut(prev) { ConcurrentHashMap() }
        ?.put(next, count)
    }
    StarterDictionaries.englishSeedBigrams.forEach { (prev, next, count) ->
      bigramsByLang[LANG_ENGLISH]
        ?.getOrPut(prev.lowercase()) { ConcurrentHashMap() }
        ?.put(next, count)
    }
  }

  fun predict(
    prefix: String,
    previousWord: String?,
    language: String,
    limit: Int = 6,
    nowMs: Long = System.currentTimeMillis(),
  ): List<WordPrediction> {
    val langMap = wordsByLang[language] ?: return emptyList()
    val cleanPrev = previousWord?.let(::cleanWord)?.takeIf { it.isNotEmpty() }
    val bigramNextCounts = if (cleanPrev != null) {
      bigramsByLang[language]?.get(normalizeKey(cleanPrev, language))
    } else {
      null
    }

    if (prefix.isEmpty()) {
      val results = LinkedHashMap<String, WordPrediction>()

      // 1. Next-word bigram suggestions first
      bigramNextCounts?.entries
        ?.sortedByDescending { it.value }
        ?.take(limit)
        ?.forEach { (nextWord, _) ->
          val stats = langMap[normalizeKey(nextWord, language)]
          results[nextWord] = WordPrediction(
            word = nextWord,
            isUserLearned = stats?.isUserLearned == true,
            userFrequency = stats?.userFrequency ?: 0,
            isNextWord = true,
          )
        }

      // 2. Fill remaining slots with most frequently used learned words, then high-frequency starter words
      if (results.size < limit) {
        langMap.values
          .asSequence()
          .sortedByDescending { scoreStats(it, bigramBoost = 0L, nowMs = nowMs) }
          .forEach { stats ->
            if (results.size >= limit) return@forEach
            if (!results.containsKey(stats.word)) {
              results[stats.word] = WordPrediction(
                word = stats.word,
                isUserLearned = stats.isUserLearned,
                userFrequency = stats.userFrequency,
                isNextWord = false,
              )
            }
          }
      }

      return results.values.take(limit)
    }

    val normalizedPrefix = normalizeKey(prefix, language)

    // Tier 1: Exact prefix match
    val exactMatches = langMap.values
      .asSequence()
      .filter { stats ->
        val candidateKey = normalizeKey(stats.word, language)
        candidateKey.startsWith(normalizedPrefix)
      }
      .sortedWith(
        compareByDescending<WordStats> { stats ->
          val bgCount = bigramNextCounts?.get(stats.word) ?: 0
          val exactBonus = if (normalizeKey(stats.word, language) == normalizedPrefix) 400L else 0L
          scoreStats(stats, bigramBoost = bgCount * 3_500L + exactBonus, nowMs = nowMs)
        }.thenBy { it.word.length },
      )
      .take(limit)
      .toList()

    val collected = LinkedHashMap<String, WordPrediction>()
    exactMatches.forEach { stats ->
      collected[stats.word] = WordPrediction(
        word = stats.word,
        isUserLearned = stats.isUserLearned,
        userFrequency = stats.userFrequency,
        isNextWord = (bigramNextCounts?.get(stats.word) ?: 0) > 0,
      )
    }

    // Tier 2: Smart Fidel-family expansion on the trailing consonant for Amharic
    if (language == LANG_AMHARIC && collected.size < limit && prefix.isNotEmpty()) {
      val lastCharStart = Character.offsetByCodePoints(prefix, prefix.length, -1)
      val head = prefix.substring(0, lastCharStart)
      val tailChar = prefix.substring(lastCharStart)
      val tailFamily = EthiopicPhoneticEngine.findFamilyByGlyph(tailChar)
      if (tailFamily != null) {
        val altPrefixes = tailFamily.orders.map { head + it }.toSet()
        langMap.values
          .asSequence()
          .filter { stats ->
            !collected.containsKey(stats.word) &&
              altPrefixes.any { alt -> stats.word.startsWith(alt) }
          }
          .sortedWith(
            compareByDescending<WordStats> { stats ->
              val bgCount = bigramNextCounts?.get(stats.word) ?: 0
              scoreStats(stats, bigramBoost = bgCount * 3_500L, nowMs = nowMs)
            }.thenBy { it.word.length },
          )
          .take(limit - collected.size)
          .forEach { stats ->
            collected[stats.word] = WordPrediction(
              word = stats.word,
              isUserLearned = stats.isUserLearned,
              userFrequency = stats.userFrequency,
              isNextWord = false,
            )
          }
      }
    }

    return collected.values.take(limit)
  }

  private fun scoreStats(stats: WordStats, bigramBoost: Long, nowMs: Long): Long {
    val freqScore = stats.userFrequency.toLong() * 10_000L
    val recencyBonus = if (stats.lastUsedMs > 0L && nowMs >= stats.lastUsedMs) {
      val ageHours = ((nowMs - stats.lastUsedMs) / 3_600_000L).coerceAtLeast(0L)
      (1_500L - ageHours * 20L).coerceAtLeast(0L)
    } else {
      0L
    }
    return freqScore + recencyBonus + bigramBoost + stats.baseFrequency.toLong()
  }

  private fun normalizeKey(word: String, language: String): String =
    if (language == LANG_ENGLISH) word.lowercase() else word

  private fun cleanWord(raw: String): String =
    raw.trim { ch ->
      ch.isWhitespace() || ch in setOf('.', ',', '!', '?', '።', '፣', '፤', '፥', '፦', '፧', ':', ';', '"', '\'', '(', ')')
    }

  private fun isLearnableWord(word: String, language: String): Boolean {
    if (word.codePointCount(0, word.length) < 2) return false
    if (word.all { it.isDigit() }) return false
    return if (language == LANG_AMHARIC) {
      word.any { ch -> ch in '\u1200'..'\u137F' }
    } else {
      word.any { ch -> ch in 'a'..'z' || ch in 'A'..'Z' }
    }
  }

  companion object {
    const val LANG_AMHARIC = "am"
    const val LANG_ENGLISH = "en"
  }
}
