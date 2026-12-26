package com.example.prediction

import com.example.keyboard.EthiopicPhoneticEngine
import java.util.concurrent.ConcurrentHashMap

data class WordPrediction(
  val word: String,
  val isUserLearned: Boolean,
  val userFrequency: Int,
  val isNextWord: Boolean = false,
  val isAutoCorrection: Boolean = false,
  val isDictionaryMatch: Boolean = false,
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

  fun hasExactWord(word: String, language: String): Boolean {
    val langMap = wordsByLang[language] ?: return false
    val clean = cleanWord(word)
    if (clean.isEmpty()) return false
    return langMap.containsKey(normalizeKey(clean, language))
  }

  fun findBestAutoCorrection(
    word: String,
    previousWord: String?,
    language: String,
    nowMs: Long = System.currentTimeMillis(),
  ): WordPrediction? {
    val clean = cleanWord(word)
    if (clean.codePointCount(0, clean.length) < 2) return null
    if (hasExactWord(clean, language)) return null
    return predict(
      prefix = clean,
      previousWord = previousWord,
      language = language,
      limit = 6,
      autoCorrectEnabled = true,
      nowMs = nowMs,
    ).firstOrNull { it.isAutoCorrection }
  }

  fun predict(
    prefix: String,
    previousWord: String?,
    language: String,
    limit: Int = 6,
    autoCorrectEnabled: Boolean = true,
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
    val isExactDictionaryWord = langMap.containsKey(normalizedPrefix)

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
        isDictionaryMatch = stats.baseFrequency > 0,
      )
    }

    // Tier 2: Amharic Fidel-family consonant-skeleton lookup (handles wrong vowel orders & homophones)
    if (language == LANG_AMHARIC && collected.size < limit && prefix.isNotEmpty()) {
      val prefixSkeleton = buildFidelSkeleton(prefix)
      if (prefixSkeleton.isNotEmpty()) {
        langMap.values
          .asSequence()
          .filter { stats ->
            if (collected.containsKey(stats.word)) return@filter false
            val candSkeleton = buildFidelSkeleton(stats.word)
            candSkeleton.size >= prefixSkeleton.size &&
              prefixSkeleton.indices.all { idx -> candSkeleton[idx] == prefixSkeleton[idx] }
          }
          .sortedWith(
            compareByDescending<WordStats> { stats ->
              val bgCount = bigramNextCounts?.get(stats.word) ?: 0
              val sameLenBonus = if (buildFidelSkeleton(stats.word).size == prefixSkeleton.size) 1_800L else 0L
              scoreStats(stats, bigramBoost = bgCount * 3_500L + sameLenBonus, nowMs = nowMs)
            }.thenBy { it.word.length },
          )
          .take(limit - collected.size)
          .forEach { stats ->
            collected[stats.word] = WordPrediction(
              word = stats.word,
              isUserLearned = stats.isUserLearned,
              userFrequency = stats.userFrequency,
              isNextWord = false,
              isDictionaryMatch = stats.baseFrequency > 0,
            )
          }
      }
    }

    // Tier 3: Dictionary-backed fuzzy auto-correction when current buffer is not an exact dictionary word
    val prefixCodePoints = prefix.codePointCount(0, prefix.length)
    if (autoCorrectEnabled && !isExactDictionaryWord && prefixCodePoints >= 2) {
      val fuzzyCandidates = findFuzzyCorrectionCandidates(
        input = normalizedPrefix,
        language = language,
        langMap = langMap,
        bigramNextCounts = bigramNextCounts,
        nowMs = nowMs,
        maxResults = 3,
      )

      if (fuzzyCandidates.isNotEmpty()) {
        val prioritized = LinkedHashMap<String, WordPrediction>()

        if (exactMatches.isEmpty()) {
          fuzzyCandidates.forEachIndexed { idx, candidate ->
            val casedWord = matchInputCase(prefix, candidate.stats.word, language)
            prioritized[casedWord] = WordPrediction(
              word = casedWord,
              isUserLearned = candidate.stats.isUserLearned,
              userFrequency = candidate.stats.userFrequency,
              isNextWord = (bigramNextCounts?.get(candidate.stats.word) ?: 0) > 0,
              isAutoCorrection = idx == 0,
              isDictionaryMatch = candidate.stats.baseFrequency > 0,
            )
          }
          collected.values.forEach { existing ->
            if (!prioritized.containsKey(existing.word)) {
              prioritized[existing.word] = existing
            }
          }
        } else {
          collected.values.forEach { existing ->
            prioritized[existing.word] = existing
          }
          fuzzyCandidates.forEach { candidate ->
            val casedWord = matchInputCase(prefix, candidate.stats.word, language)
            if (!prioritized.containsKey(casedWord)) {
              prioritized[casedWord] = WordPrediction(
                word = casedWord,
                isUserLearned = candidate.stats.isUserLearned,
                userFrequency = candidate.stats.userFrequency,
                isNextWord = (bigramNextCounts?.get(candidate.stats.word) ?: 0) > 0,
                isAutoCorrection = false,
                isDictionaryMatch = candidate.stats.baseFrequency > 0,
              )
            }
          }
        }

        return prioritized.values.take(limit)
      }
    }

    return collected.values.take(limit)
  }

  private fun matchInputCase(input: String, suggestion: String, language: String): String {
    if (language != LANG_ENGLISH || input.isEmpty() || suggestion.isEmpty()) return suggestion
    val letters = input.filter { it.isLetter() }
    if (letters.isEmpty()) return suggestion
    return when {
      letters.length >= 2 && letters.all { it.isUpperCase() } -> suggestion.uppercase()
      input.first().isUpperCase() ->
        suggestion.replaceFirstChar { ch -> if (ch.isLowerCase()) ch.titlecase() else ch.toString() }
      else -> suggestion
    }
  }

  private data class FuzzyCandidate(
    val stats: WordStats,
    val distance: Float,
    val rankScore: Float,
  )

  private fun findFuzzyCorrectionCandidates(
    input: String,
    language: String,
    langMap: ConcurrentHashMap<String, WordStats>,
    bigramNextCounts: ConcurrentHashMap<String, Int>?,
    nowMs: Long,
    maxResults: Int,
  ): List<FuzzyCandidate> {
    val inputPoints = toCodePointList(input)
    val inputLen = inputPoints.size
    val maxDistance = when {
      language == LANG_AMHARIC && inputLen <= 3 -> 1.15f
      language == LANG_AMHARIC -> 1.9f
      inputLen <= 4 -> 1.05f
      else -> 2.05f
    }

    val candidates = mutableListOf<FuzzyCandidate>()
    for (stats in langMap.values) {
      val candidateKey = normalizeKey(stats.word, language)
      if (candidateKey == input) continue
      val candPoints = toCodePointList(candidateKey)
      if (kotlin.math.abs(candPoints.size - inputLen) > 2) continue

      val dist = if (language == LANG_AMHARIC) {
        amharicWeightedDistance(inputPoints, candPoints)
      } else {
        damerauLevenshteinDistance(inputPoints, candPoints).toFloat()
      }

      if (dist <= maxDistance) {
        val bgCount = bigramNextCounts?.get(stats.word) ?: 0
        val basePlusUser = scoreStats(stats, bigramBoost = bgCount * 3_500L, nowMs = nowMs).toFloat()
        val sameFirstCharBonus = if (candPoints.firstOrNull() == inputPoints.firstOrNull()) 600f else 0f
        val distancePenalty = dist * 4_200f
        val rankScore = basePlusUser + sameFirstCharBonus - distancePenalty
        candidates += FuzzyCandidate(stats = stats, distance = dist, rankScore = rankScore)
      }
    }

    return candidates
      .sortedWith(compareBy<FuzzyCandidate> { it.distance }.thenByDescending { it.rankScore })
      .take(maxResults)
  }

  private fun toCodePointList(text: String): List<Int> {
    val list = ArrayList<Int>(text.length)
    var i = 0
    while (i < text.length) {
      val cp = text.codePointAt(i)
      list.add(cp)
      i += Character.charCount(cp)
    }
    return list
  }

  private fun damerauLevenshteinDistance(a: List<Int>, b: List<Int>): Int {
    val n = a.size
    val m = b.size
    if (n == 0) return m
    if (m == 0) return n

    val dp = Array(n + 1) { IntArray(m + 1) }
    for (i in 0..n) dp[i][0] = i
    for (j in 0..m) dp[0][j] = j

    for (i in 1..n) {
      for (j in 1..m) {
        val cost = if (a[i - 1] == b[j - 1]) 0 else 1
        var best = minOf(
          dp[i - 1][j] + 1,
          dp[i][j - 1] + 1,
          dp[i - 1][j - 1] + cost,
        )
        if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
          best = minOf(best, dp[i - 2][j - 2] + 1)
        }
        dp[i][j] = best
      }
    }
    return dp[n][m]
  }

  private fun amharicWeightedDistance(a: List<Int>, b: List<Int>): Float {
    val n = a.size
    val m = b.size
    if (n == 0) return m.toFloat()
    if (m == 0) return n.toFloat()

    val dp = Array(n + 1) { FloatArray(m + 1) }
    for (i in 0..n) dp[i][0] = i.toFloat()
    for (j in 0..m) dp[0][j] = j.toFloat()

    for (i in 1..n) {
      for (j in 1..m) {
        val subCost = when {
          a[i - 1] == b[j - 1] -> 0f
          sameHomophoneFidelOrder(a[i - 1], b[j - 1]) -> 0.25f
          sameFidelFamily(a[i - 1], b[j - 1]) -> 0.35f
          sameHomophoneGroup(a[i - 1], b[j - 1]) -> 0.45f
          else -> 1f
        }
        var best = minOf(
          dp[i - 1][j] + 1f,
          dp[i][j - 1] + 1f,
          dp[i - 1][j - 1] + subCost,
        )
        if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) {
          best = minOf(best, dp[i - 2][j - 2] + 1f)
        }
        dp[i][j] = best
      }
    }
    return dp[n][m]
  }

  private fun buildFidelSkeleton(word: String): List<String> {
    val result = ArrayList<String>(word.length)
    var i = 0
    while (i < word.length) {
      val cp = word.codePointAt(i)
      result.add(canonicalFidelKey(cp))
      i += Character.charCount(cp)
    }
    return result
  }

  private fun canonicalFidelKey(cp: Int): String {
    val glyph = String(Character.toChars(cp))
    val fam = EthiopicPhoneticEngine.findFamilyByGlyph(glyph) ?: return glyph
    return when (fam.id) {
      "h", "H", "hh" -> "fam_h"
      "s", "ss" -> "fam_s"
      "x", "X", "aleph" -> "fam_a"
      "S", "SS" -> "fam_ts"
      else -> fam.id
    }
  }

  private fun fidelOrderIndex(cp: Int): Int? {
    val glyph = String(Character.toChars(cp))
    val fam = EthiopicPhoneticEngine.findFamilyByGlyph(glyph) ?: return null
    val idx = fam.orders.indexOf(glyph)
    return if (idx >= 0) idx else null
  }

  private fun sameHomophoneGroup(cpA: Int, cpB: Int): Boolean {
    return canonicalFidelKey(cpA) == canonicalFidelKey(cpB)
  }

  private fun sameHomophoneFidelOrder(cpA: Int, cpB: Int): Boolean {
    if (!sameHomophoneGroup(cpA, cpB)) return false
    val ordA = fidelOrderIndex(cpA) ?: return false
    val ordB = fidelOrderIndex(cpB) ?: return false
    return ordA == ordB
  }

  private fun sameFidelFamily(cpA: Int, cpB: Int): Boolean {
    val famA = EthiopicPhoneticEngine.findFamilyByGlyph(String(Character.toChars(cpA)))
    val famB = EthiopicPhoneticEngine.findFamilyByGlyph(String(Character.toChars(cpB)))
    return famA != null && famB != null && famA.id == famB.id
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
