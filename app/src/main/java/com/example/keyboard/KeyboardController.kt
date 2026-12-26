package com.example.keyboard

import com.example.prediction.PredictionRepository
import com.example.prediction.WordPrediction
import com.example.prediction.WordPredictionEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

interface KeyboardTextTarget {
  fun commitText(text: String)
  fun replaceLastChar(newText: String)
  fun replaceCurrentWord(prefixUtf16Length: Int, replacementWithSpace: String)
  fun deleteBackward()
  fun sendEnter()
  fun onOpenSettings()
  fun onSwitchSystemInputMethod()
}

interface PredictionStore {
  fun predict(
    prefix: String,
    previousWord: String?,
    language: String,
    limit: Int = 6,
    autoCorrectEnabled: Boolean = true,
  ): List<WordPrediction>

  fun findBestAutoCorrection(
    word: String,
    previousWord: String?,
    language: String,
  ): WordPrediction?

  fun learnWord(word: String, previousWord: String?, language: String, learnEnabled: Boolean)
}

class RepositoryPredictionStore(
  private val repository: PredictionRepository,
) : PredictionStore {
  override fun predict(
    prefix: String,
    previousWord: String?,
    language: String,
    limit: Int,
    autoCorrectEnabled: Boolean,
  ): List<WordPrediction> =
    repository.predict(prefix, previousWord, language, limit, autoCorrectEnabled)

  override fun findBestAutoCorrection(
    word: String,
    previousWord: String?,
    language: String,
  ): WordPrediction? = repository.findBestAutoCorrection(word, previousWord, language)

  override fun learnWord(
    word: String,
    previousWord: String?,
    language: String,
    learnEnabled: Boolean,
  ) {
    repository.learnWord(word, previousWord, language, learnEnabled)
  }
}

class EnginePredictionStore(
  private val engine: WordPredictionEngine = WordPredictionEngine().apply { loadStarterDefaultsIfEmpty() },
) : PredictionStore {
  override fun predict(
    prefix: String,
    previousWord: String?,
    language: String,
    limit: Int,
    autoCorrectEnabled: Boolean,
  ): List<WordPrediction> =
    engine.predict(prefix, previousWord, language, limit, autoCorrectEnabled)

  override fun findBestAutoCorrection(
    word: String,
    previousWord: String?,
    language: String,
  ): WordPrediction? = engine.findBestAutoCorrection(word, previousWord, language)

  override fun learnWord(
    word: String,
    previousWord: String?,
    language: String,
    learnEnabled: Boolean,
  ) {
    if (learnEnabled) {
      engine.recordUsageInMemory(word, previousWord, language)
    }
  }
}

data class AutoCorrectionRecord(
  val originalWord: String,
  val committedText: String,
)

data class KeyboardUiState(
  val mode: KeyboardMode = KeyboardMode.AMHARIC,
  val shifted: Boolean = false,
  val activeFamily: FidelFamily? = null,
  val activeGlyph: String? = null,
  val longPressKey: KeyboardKey? = null,
  val currentWord: String = "",
  val previousWord: String? = null,
  val predictions: List<WordPrediction> = emptyList(),
  val lastAutoCorrection: AutoCorrectionRecord? = null,
) {
  val rows: List<SplitKeyboardRow>
    get() = when (mode) {
      KeyboardMode.AMHARIC -> KeyboardLayouts.buildAmharicRows(shifted, activeFamily, mode)
      KeyboardMode.ENGLISH -> KeyboardLayouts.buildEnglishRows(shifted, mode)
      KeyboardMode.SYMBOLS_PRIMARY -> KeyboardLayouts.buildSymbolRows(secondary = false, currentMode = mode)
      KeyboardMode.SYMBOLS_SECONDARY -> KeyboardLayouts.buildSymbolRows(secondary = true, currentMode = mode)
    }

  val activeOrders: List<String>
    get() = activeFamily?.orders ?: emptyList()

  val activeLanguageCode: String
    get() = if (mode == KeyboardMode.ENGLISH) {
      WordPredictionEngine.LANG_ENGLISH
    } else {
      WordPredictionEngine.LANG_AMHARIC
    }
}

class KeyboardController(
  private val target: KeyboardTextTarget,
  private val predictionStore: PredictionStore = EnginePredictionStore(),
) {
  private val _uiState = MutableStateFlow(KeyboardUiState())
  val uiState: StateFlow<KeyboardUiState> = _uiState.asStateFlow()

  @Volatile
  var learnWordsEnabled: Boolean = true

  @Volatile
  var wordPredictionsEnabled: Boolean = true

  @Volatile
  var autoCorrectionEnabled: Boolean = true

  init {
    refreshPredictions()
  }

  fun updatePredictionSettings(
    predictionsEnabled: Boolean,
    learnEnabled: Boolean,
    autoCorrectEnabled: Boolean = autoCorrectionEnabled,
  ) {
    wordPredictionsEnabled = predictionsEnabled
    learnWordsEnabled = learnEnabled
    autoCorrectionEnabled = autoCorrectEnabled
    refreshPredictions()
  }

  fun refreshPredictions() {
    _uiState.update { state ->
      val updatedPredictions = if (wordPredictionsEnabled || (autoCorrectionEnabled && state.currentWord.isNotEmpty())) {
        val raw = predictionStore.predict(
          prefix = state.currentWord,
          previousWord = state.previousWord,
          language = state.activeLanguageCode,
          limit = 7,
          autoCorrectEnabled = autoCorrectionEnabled,
        )
        if (wordPredictionsEnabled) raw else raw.filter { it.isAutoCorrection }
      } else {
        emptyList()
      }
      state.copy(predictions = updatedPredictions)
    }
  }

  fun onKeyPressed(key: KeyboardKey) {
    dismissLongPress()
    val current = _uiState.value

    when (key.kind) {
      KeyKind.CONSONANT -> {
        val family = EthiopicPhoneticEngine.findFamily(key.familyId ?: return)
        target.commitText(family.baseGlyph)
        _uiState.update {
          it.copy(
            activeFamily = family,
            activeGlyph = family.baseGlyph,
            shifted = false,
            currentWord = it.currentWord + family.baseGlyph,
            lastAutoCorrection = null,
          )
        }
        refreshPredictions()
      }

      KeyKind.VOWEL_MODIFIER -> {
        val slot = key.vowelSlot ?: return
        val (outputGlyph, replaced) = EthiopicPhoneticEngine.resolveVowelOutput(
          activeFamily = current.activeFamily,
          currentGlyph = current.activeGlyph,
          slot = slot,
        )
        if (replaced) {
          target.replaceLastChar(outputGlyph)
          _uiState.update { state ->
            val updatedWord = if (state.currentWord.isNotEmpty()) {
              val start = Character.offsetByCodePoints(state.currentWord, state.currentWord.length, -1)
              state.currentWord.substring(0, start) + outputGlyph
            } else {
              outputGlyph
            }
            state.copy(
              activeGlyph = outputGlyph,
              currentWord = updatedWord,
              lastAutoCorrection = null,
            )
          }
        } else {
          target.commitText(outputGlyph)
          _uiState.update {
            it.copy(
              activeFamily = EthiopicPhoneticEngine.defaultVowelFamily,
              activeGlyph = outputGlyph,
              currentWord = it.currentWord + outputGlyph,
              lastAutoCorrection = null,
            )
          }
        }
        refreshPredictions()
      }

      KeyKind.CHARACTER -> {
        val label = key.primaryLabel
        val isWordChar = label.all { ch ->
          ch.isLetter() || ch == '\'' || ch in '\u1200'..'\u135A'
        }
        if (isWordChar) {
          target.commitText(label)
          _uiState.update {
            it.copy(
              activeFamily = null,
              activeGlyph = null,
              shifted = if (current.mode == KeyboardMode.ENGLISH && current.shifted) false else it.shifted,
              currentWord = it.currentWord + label,
              lastAutoCorrection = null,
            )
          }
        } else {
          val isSentenceEnd = label in setOf(".", "?", "!", "።", "፧")
          commitDelimiterWithAutoCorrection(
            delimiter = label,
            resetPrevious = isSentenceEnd,
          )
        }
        refreshPredictions()
      }

      KeyKind.PUNCTUATION_BLUE -> {
        val isSentenceEnd = key.primaryLabel in setOf(".", "?", "!", "።", "፧")
        commitDelimiterWithAutoCorrection(
          delimiter = key.primaryLabel,
          resetPrevious = isSentenceEnd,
        )
        refreshPredictions()
      }

      KeyKind.SHIFT -> {
        _uiState.update { it.copy(shifted = !it.shifted, lastAutoCorrection = null) }
      }

      KeyKind.BACKSPACE -> {
        val undoRecord = current.lastAutoCorrection
        if (undoRecord != null && current.currentWord.isEmpty()) {
          target.replaceCurrentWord(undoRecord.committedText.length, undoRecord.originalWord)
          _uiState.update { state ->
            val lastCharFam = undoRecord.originalWord.takeLast(1)
              .let { EthiopicPhoneticEngine.findFamilyByGlyph(it) }
            state.copy(
              activeFamily = lastCharFam,
              activeGlyph = undoRecord.originalWord.takeLast(1).ifEmpty { null },
              currentWord = undoRecord.originalWord,
              lastAutoCorrection = null,
            )
          }
        } else {
          target.deleteBackward()
          _uiState.update { state ->
            val updatedWord = if (state.currentWord.isNotEmpty()) {
              val start = Character.offsetByCodePoints(state.currentWord, state.currentWord.length, -1)
              state.currentWord.substring(0, start)
            } else {
              ""
            }
            state.copy(
              activeFamily = null,
              activeGlyph = null,
              currentWord = updatedWord,
              previousWord = if (state.currentWord.isEmpty()) null else state.previousWord,
              lastAutoCorrection = null,
            )
          }
        }
        refreshPredictions()
      }

      KeyKind.SYMBOLS_TOGGLE -> {
        val nextMode = when (current.mode) {
          KeyboardMode.AMHARIC, KeyboardMode.ENGLISH -> KeyboardMode.SYMBOLS_PRIMARY
          KeyboardMode.SYMBOLS_PRIMARY ->
            if (key.id == "sym_page_toggle") KeyboardMode.SYMBOLS_SECONDARY else KeyboardMode.AMHARIC
          KeyboardMode.SYMBOLS_SECONDARY ->
            if (key.id == "sym_page_toggle") KeyboardMode.SYMBOLS_PRIMARY else KeyboardMode.AMHARIC
        }
        _uiState.update {
          it.copy(
            mode = nextMode,
            shifted = false,
            activeFamily = null,
            activeGlyph = null,
          )
        }
        refreshPredictions()
      }

      KeyKind.LANGUAGE_SWITCH -> {
        toggleLanguage()
      }

      KeyKind.SPACE -> {
        commitDelimiterWithAutoCorrection(
          delimiter = " ",
          resetPrevious = false,
        )
        refreshPredictions()
      }

      KeyKind.ENTER -> {
        target.sendEnter()
        finalizeWordBoundary(resetPrevious = true)
        refreshPredictions()
      }
    }
  }

  fun onPredictionSelected(prediction: WordPrediction) {
    val current = _uiState.value
    val prefixLen = current.currentWord.length
    target.replaceCurrentWord(prefixLen, "${prediction.word} ")
    predictionStore.learnWord(
      word = prediction.word,
      previousWord = current.previousWord,
      language = current.activeLanguageCode,
      learnEnabled = learnWordsEnabled,
    )
    _uiState.update {
      it.copy(
        activeFamily = null,
        activeGlyph = null,
        longPressKey = null,
        currentWord = "",
        previousWord = prediction.word,
        shifted = false,
        lastAutoCorrection = null,
      )
    }
    refreshPredictions()
  }

  fun undoLastAutoCorrection(): Boolean {
    val current = _uiState.value
    val undoRecord = current.lastAutoCorrection ?: return false
    target.replaceCurrentWord(undoRecord.committedText.length, undoRecord.originalWord)
    _uiState.update { state ->
      val lastChar = undoRecord.originalWord.takeLast(1)
      val lastCharFam = lastChar.ifEmpty { null }?.let { EthiopicPhoneticEngine.findFamilyByGlyph(it) }
      state.copy(
        activeFamily = lastCharFam,
        activeGlyph = lastChar.ifEmpty { null },
        currentWord = undoRecord.originalWord,
        lastAutoCorrection = null,
      )
    }
    refreshPredictions()
    return true
  }

  fun onOrderSelectedFromStrip(glyph: String) {
    if (_uiState.value.activeFamily != null) {
      target.replaceLastChar(glyph)
      _uiState.update { state ->
        val updatedWord = if (state.currentWord.isNotEmpty()) {
          val start = Character.offsetByCodePoints(state.currentWord, state.currentWord.length, -1)
          state.currentWord.substring(0, start) + glyph
        } else {
          glyph
        }
        state.copy(activeGlyph = glyph, currentWord = updatedWord)
      }
    } else {
      target.commitText(glyph)
      _uiState.update { it.copy(currentWord = it.currentWord + glyph) }
    }
    refreshPredictions()
  }

  fun onQuickPhraseSelected(phrase: String) {
    target.commitText("$phrase ")
    predictionStore.learnWord(
      word = phrase,
      previousWord = _uiState.value.previousWord,
      language = _uiState.value.activeLanguageCode,
      learnEnabled = learnWordsEnabled,
    )
    _uiState.update {
      it.copy(
        activeFamily = null,
        activeGlyph = null,
        currentWord = "",
        previousWord = phrase,
        lastAutoCorrection = null,
      )
    }
    refreshPredictions()
  }

  fun pasteClipboardText(text: String) {
    if (text.isBlank()) return
    target.commitText(text)
    val trimmedEnd = text.trimEnd()
    val rawTokens = trimmedEnd.split(Regex("\\s+")).filter { it.isNotEmpty() }
    val startsWithWhitespace = text.first().isWhitespace()
    val endsWithWhitespace = text.last().isWhitespace()
    _uiState.update { state ->
      val tokens = if (!startsWithWhitespace && state.currentWord.isNotEmpty() && rawTokens.isNotEmpty()) {
        listOf(state.currentWord + rawTokens.first()) + rawTokens.drop(1)
      } else {
        rawTokens
      }
      val nextCurrent: String
      val nextPrev: String?
      if (endsWithWhitespace || tokens.isEmpty()) {
        nextCurrent = ""
        nextPrev = tokens.lastOrNull() ?: state.previousWord
      } else if (tokens.size == 1) {
        nextCurrent = tokens.first()
        nextPrev = if (!startsWithWhitespace && state.currentWord.isNotEmpty()) {
          state.previousWord
        } else {
          state.currentWord.ifEmpty { state.previousWord }
        }
      } else {
        nextCurrent = tokens.last()
        nextPrev = tokens[tokens.size - 2]
      }
      state.copy(
        activeFamily = null,
        activeGlyph = null,
        longPressKey = null,
        currentWord = nextCurrent,
        previousWord = nextPrev,
        lastAutoCorrection = null,
      )
    }
    refreshPredictions()
  }

  fun commitVoiceText(transcript: String) {
    val clean = transcript.trim()
    if (clean.isEmpty()) return
    val current = _uiState.value
    val prefixSpace = if (current.currentWord.isNotEmpty()) " " else ""
    val committed = "$prefixSpace$clean "
    target.commitText(committed)

    val tokens = clean.split(Regex("\\s+")).filter { it.isNotEmpty() }
    var prev = current.previousWord ?: current.currentWord.ifEmpty { null }
    tokens.forEach { token ->
      predictionStore.learnWord(
        word = token,
        previousWord = prev,
        language = current.activeLanguageCode,
        learnEnabled = learnWordsEnabled,
      )
      prev = token
    }

    _uiState.update { state ->
      state.copy(
        activeFamily = null,
        activeGlyph = null,
        longPressKey = null,
        currentWord = "",
        previousWord = tokens.lastOrNull() ?: state.previousWord,
        lastAutoCorrection = null,
      )
    }
    refreshPredictions()
  }

  fun onLongPressKey(key: KeyboardKey) {
    if (key.longPressOptions.isNotEmpty()) {
      _uiState.update { it.copy(longPressKey = key) }
    } else if (key.kind == KeyKind.LANGUAGE_SWITCH) {
      target.onSwitchSystemInputMethod()
    }
  }

  fun onLongPressOptionSelected(option: String) {
    val pressedKey = _uiState.value.longPressKey
    if (pressedKey?.kind == KeyKind.VOWEL_MODIFIER && _uiState.value.activeFamily != null) {
      target.replaceLastChar(option)
      _uiState.update { state ->
        val updatedWord = if (state.currentWord.isNotEmpty()) {
          val start = Character.offsetByCodePoints(state.currentWord, state.currentWord.length, -1)
          state.currentWord.substring(0, start) + option
        } else {
          option
        }
        state.copy(activeGlyph = option, longPressKey = null, currentWord = updatedWord)
      }
    } else {
      target.commitText(option)
      val fam = EthiopicPhoneticEngine.findFamilyByGlyph(option)
      val isPunct = pressedKey?.kind == KeyKind.PUNCTUATION_BLUE
      if (isPunct) {
        _uiState.update { it.copy(longPressKey = null) }
        finalizeWordBoundary(resetPrevious = option in setOf(".", "?", "!", "።", "፧"))
      } else {
        _uiState.update {
          it.copy(
            activeFamily = fam,
            activeGlyph = option,
            longPressKey = null,
            currentWord = it.currentWord + option,
          )
        }
      }
    }
    refreshPredictions()
  }

  fun dismissLongPress() {
    if (_uiState.value.longPressKey != null) {
      _uiState.update { it.copy(longPressKey = null) }
    }
  }

  fun toggleLanguage() {
    _uiState.update { current ->
      val next = when (current.mode) {
        KeyboardMode.AMHARIC -> KeyboardMode.ENGLISH
        KeyboardMode.ENGLISH -> KeyboardMode.AMHARIC
        KeyboardMode.SYMBOLS_PRIMARY, KeyboardMode.SYMBOLS_SECONDARY -> KeyboardMode.AMHARIC
      }
      current.copy(
        mode = next,
        shifted = false,
        activeFamily = null,
        activeGlyph = null,
        longPressKey = null,
        currentWord = "",
        previousWord = null,
      )
    }
    refreshPredictions()
  }

  fun syncContextFromTextBeforeCursor(textBeforeCursor: String) {
    val trimmedEnd = textBeforeCursor.trimEnd()
    val endedWithWhitespace = textBeforeCursor.isNotEmpty() && textBeforeCursor.last().isWhitespace()

    if (textBeforeCursor.isEmpty()) {
      _uiState.update {
        it.copy(currentWord = "", previousWord = null, activeFamily = null, activeGlyph = null)
      }
      refreshPredictions()
      return
    }

    val tokens = trimmedEnd.split(Regex("\\s+")).filter { it.isNotEmpty() }
    val curWord: String
    val prevWord: String?

    if (endedWithWhitespace) {
      curWord = ""
      prevWord = tokens.lastOrNull()
    } else {
      curWord = tokens.lastOrNull().orEmpty()
      prevWord = if (tokens.size >= 2) tokens[tokens.size - 2] else null
    }

    _uiState.update {
      it.copy(
        currentWord = curWord,
        previousWord = prevWord,
        activeFamily = null,
        activeGlyph = null,
      )
    }
    refreshPredictions()
  }

  fun resetComposition() {
    _uiState.update {
      it.copy(
        activeFamily = null,
        activeGlyph = null,
        longPressKey = null,
        currentWord = "",
        previousWord = null,
      )
    }
    refreshPredictions()
  }

  fun openSettings() {
    target.onOpenSettings()
  }

  private fun commitDelimiterWithAutoCorrection(
    delimiter: String,
    resetPrevious: Boolean,
  ) {
    val current = _uiState.value
    val typedWord = current.currentWord
    val correction = if (autoCorrectionEnabled && typedWord.isNotEmpty()) {
      predictionStore.findBestAutoCorrection(
        word = typedWord,
        previousWord = current.previousWord,
        language = current.activeLanguageCode,
      )
    } else {
      null
    }

    if (correction != null) {
      val committed = "${correction.word}$delimiter"
      target.replaceCurrentWord(typedWord.length, committed)
      predictionStore.learnWord(
        word = correction.word,
        previousWord = current.previousWord,
        language = current.activeLanguageCode,
        learnEnabled = learnWordsEnabled,
      )
      _uiState.update { state ->
        state.copy(
          activeFamily = null,
          activeGlyph = null,
          currentWord = "",
          previousWord = if (resetPrevious) null else correction.word,
          lastAutoCorrection = AutoCorrectionRecord(
            originalWord = typedWord,
            committedText = committed,
          ),
        )
      }
    } else {
      target.commitText(delimiter)
      finalizeWordBoundary(resetPrevious = resetPrevious)
    }
  }

  private fun finalizeWordBoundary(resetPrevious: Boolean) {
    val current = _uiState.value
    val word = current.currentWord
    if (word.isNotEmpty()) {
      predictionStore.learnWord(
        word = word,
        previousWord = current.previousWord,
        language = current.activeLanguageCode,
        learnEnabled = learnWordsEnabled,
      )
    }
    _uiState.update { state ->
      state.copy(
        activeFamily = null,
        activeGlyph = null,
        currentWord = "",
        previousWord = when {
          resetPrevious -> null
          word.isNotEmpty() -> word
          else -> state.previousWord
        },
        lastAutoCorrection = null,
      )
    }
  }
}
