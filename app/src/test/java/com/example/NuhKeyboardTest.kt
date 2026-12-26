package com.example

import android.speech.SpeechRecognizer
import androidx.compose.ui.graphics.Color
import com.example.clipboard.ClipboardHistoryBuffer
import com.example.ime.ImeBottomInsetCalculator
import com.example.keyboard.EnginePredictionStore
import com.example.keyboard.EthiopicPhoneticEngine
import com.example.keyboard.HapticStrength
import com.example.keyboard.KeyKind
import com.example.keyboard.KeyboardController
import com.example.keyboard.KeyboardKey
import com.example.keyboard.KeyboardLayouts
import com.example.keyboard.KeyboardMode
import com.example.keyboard.KeyboardPreferencesState
import com.example.keyboard.KeyboardTextTarget
import com.example.keyboard.ResponsiveKeyboardLayoutManager
import com.example.keyboard.SplitModePreference
import com.example.keyboard.TextSizePreset
import com.example.keyboard.VowelSlot
import com.example.prediction.WordPredictionEngine
import com.example.speech.SpeechLanguageOption
import com.example.speech.SpeechRecognitionSupport
import com.example.ui.theme.KeyboardThemeEngine
import com.example.ui.theme.KeyboardThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NuhKeyboardTest {

  private class FakeTextTarget : KeyboardTextTarget {
    val buffer = StringBuilder()

    override fun commitText(text: String) {
      buffer.append(text)
    }

    override fun replaceLastChar(newText: String) {
      if (buffer.isNotEmpty()) {
        val lastCodePointStart = buffer.offsetByCodePoints(buffer.length, -1)
        buffer.replace(lastCodePointStart, buffer.length, newText)
      } else {
        buffer.append(newText)
      }
    }

    override fun replaceCurrentWord(prefixUtf16Length: Int, replacementWithSpace: String) {
      val start = (buffer.length - prefixUtf16Length).coerceAtLeast(0)
      buffer.replace(start, buffer.length, replacementWithSpace)
    }

    override fun deleteBackward() {
      if (buffer.isNotEmpty()) {
        val lastCodePointStart = buffer.offsetByCodePoints(buffer.length, -1)
        buffer.delete(lastCodePointStart, buffer.length)
      }
    }

    override fun sendEnter() {
      buffer.append("\n")
    }

    override fun onOpenSettings() {}

    override fun onSwitchSystemInputMethod() {}
  }

  @Test
  fun phoneticConsonantPlusVowelTransformsInPlace() {
    val target = FakeTextTarget()
    val controller = KeyboardController(target)

    val rows = KeyboardLayouts.buildAmharicRows(
      shifted = false,
      activeFamily = null,
      currentMode = KeyboardMode.AMHARIC,
    )
    val hKey = rows.flatMap { it.combinedKeys }.first { it.id == "key_h" }
    controller.onKeyPressed(hKey)
    assertEquals("ሀ", target.buffer.toString())

    val activeRows = controller.uiState.value.rows
    val uKey = activeRows.flatMap { it.combinedKeys }.first { it.vowelSlot == VowelSlot.SECOND }
    assertEquals("ሁ", uKey.primaryLabel)

    controller.onKeyPressed(uKey)
    assertEquals("ሁ", target.buffer.toString())

    val eKey = controller.uiState.value.rows.flatMap { it.combinedKeys }.first { it.vowelSlot == VowelSlot.SIXTH }
    assertEquals("ህ", eKey.primaryLabel)
    controller.onKeyPressed(eKey)
    assertEquals("ህ", target.buffer.toString())

    controller.onKeyPressed(eKey)
    assertEquals("ሀ", target.buffer.toString())
  }

  @Test
  fun idleVowelKeysMatchDefaultAlephOrders() {
    val rows = KeyboardLayouts.buildAmharicRows(
      shifted = false,
      activeFamily = null,
      currentMode = KeyboardMode.AMHARIC,
    )
    val vowelLabels = rows.flatMap { it.combinedKeys }
      .filter { it.vowelSlot != null }
      .associate { it.vowelSlot!! to it.primaryLabel }

    assertEquals("እ", vowelLabels[VowelSlot.SIXTH])
    assertEquals("ኡ", vowelLabels[VowelSlot.SECOND])
    assertEquals("ኢ", vowelLabels[VowelSlot.THIRD])
    assertEquals("ኦ", vowelLabels[VowelSlot.SEVENTH])
    assertEquals("ኣ", vowelLabels[VowelSlot.FOURTH])
    assertEquals("ኤ", vowelLabels[VowelSlot.FIFTH])
    assertEquals("ኧ", vowelLabels[VowelSlot.EIGHTH])
  }

  @Test
  fun responsiveLayoutSplitsWhenUnfoldedOrForced() {
    val compactAuto = ResponsiveKeyboardLayoutManager.computeMetrics(
      availableWidthDp = 412f,
      hasFoldingFeature = false,
      detectedHingeWidthDp = 0f,
      preferences = KeyboardPreferencesState(splitPreference = SplitModePreference.AUTO),
    )
    assertFalse(compactAuto.isSplitMode)

    val unfoldedAuto = ResponsiveKeyboardLayoutManager.computeMetrics(
      availableWidthDp = 820f,
      hasFoldingFeature = true,
      detectedHingeWidthDp = 32f,
      preferences = KeyboardPreferencesState(splitPreference = SplitModePreference.AUTO),
    )
    assertTrue(unfoldedAuto.isSplitMode)
    assertTrue(unfoldedAuto.hingeGapDp.value >= 28f)

    val forcedSplit = ResponsiveKeyboardLayoutManager.computeMetrics(
      availableWidthDp = 412f,
      hasFoldingFeature = false,
      detectedHingeWidthDp = 0f,
      preferences = KeyboardPreferencesState(splitPreference = SplitModePreference.ALWAYS_SPLIT),
    )
    assertTrue(forcedSplit.isSplitMode)
    assertTrue(forcedSplit.hingeGapDp.value >= 20f)
  }

  @Test
  fun ethiopicEngineFindsFamilyByAnyOrder() {
    val fam = EthiopicPhoneticEngine.findFamilyByGlyph("ኋ")
    assertEquals("ሀ", fam?.baseGlyph)
  }

  @Test
  fun wordPredictionMatchesAmharicPrefixAndLearnsFrequentWords() {
    val engine = WordPredictionEngine().apply { loadStarterDefaultsIfEmpty() }

    val initial = engine.predict(
      prefix = "ሰላ",
      previousWord = null,
      language = WordPredictionEngine.LANG_AMHARIC,
    )
    assertTrue(initial.any { it.word == "ሰላም" })

    // Learn a custom frequent word and verify it rises to #1
    repeat(3) {
      engine.recordUsageInMemory(
        rawWord = "የሰራህልኝ",
        previousWord = "ወዳጄ",
        language = WordPredictionEngine.LANG_AMHARIC,
      )
    }

    val afterLearning = engine.predict(
      prefix = "የሰ",
      previousWord = null,
      language = WordPredictionEngine.LANG_AMHARIC,
    )
    assertEquals("የሰራህልኝ", afterLearning.first().word)
    assertTrue(afterLearning.first().isUserLearned)
    assertEquals(3, afterLearning.first().userFrequency)

    // Bigram next-word prediction after "ወዳጄ" should suggest "የሰራህልኝ"
    val nextWord = engine.predict(
      prefix = "",
      previousWord = "ወዳጄ",
      language = WordPredictionEngine.LANG_AMHARIC,
    )
    assertEquals("የሰራህልኝ", nextWord.first().word)
    assertTrue(nextWord.first().isNextWord)
  }

  @Test
  fun tappingPredictionReplacesCurrentWordAndLearnsWord() {
    val target = FakeTextTarget()
    val engine = WordPredictionEngine().apply { loadStarterDefaultsIfEmpty() }
    val controller = KeyboardController(
      target = target,
      predictionStore = EnginePredictionStore(engine),
    )

    val rows = KeyboardLayouts.buildAmharicRows(false, null, KeyboardMode.AMHARIC)
    val sKey = rows.flatMap { it.combinedKeys }.first { it.id == "key_s" }
    controller.onKeyPressed(sKey)
    assertEquals("ሰ", target.buffer.toString())

    val prediction = controller.uiState.value.predictions.first { it.word == "ሰላም" }
    controller.onPredictionSelected(prediction)

    assertEquals("ሰላም ", target.buffer.toString())
    assertEquals("", controller.uiState.value.currentWord)
    assertEquals("ሰላም", controller.uiState.value.previousWord)

    // Verify "ሰላም" now has userFrequency == 1
    val refreshed = engine.predict("ሰ", null, WordPredictionEngine.LANG_AMHARIC)
    assertEquals("ሰላም", refreshed.first().word)
    assertEquals(1, refreshed.first().userFrequency)
  }

  @Test
  fun fidelFamilyExpansionMatchesPartialUnvoweledAmharic() {
    val engine = WordPredictionEngine().apply { loadStarterDefaultsIfEmpty() }
    // Typing "ሰለ" (before turning ለ into ላ) still predicts "ሰላም"
    val predictions = engine.predict(
      prefix = "ሰለ",
      previousWord = null,
      language = WordPredictionEngine.LANG_AMHARIC,
    )
    assertTrue(predictions.any { it.word == "ሰላም" })
  }

  @Test
  fun textSizePresetScalesKeyboardMetrics() {
    val small = ResponsiveKeyboardLayoutManager.computeMetrics(
      availableWidthDp = 412f,
      hasFoldingFeature = false,
      detectedHingeWidthDp = 0f,
      preferences = KeyboardPreferencesState(textSizePreset = TextSizePreset.SMALL),
    )
    val normal = ResponsiveKeyboardLayoutManager.computeMetrics(
      availableWidthDp = 412f,
      hasFoldingFeature = false,
      detectedHingeWidthDp = 0f,
      preferences = KeyboardPreferencesState(textSizePreset = TextSizePreset.NORMAL),
    )
    val extraLarge = ResponsiveKeyboardLayoutManager.computeMetrics(
      availableWidthDp = 412f,
      hasFoldingFeature = false,
      detectedHingeWidthDp = 0f,
      preferences = KeyboardPreferencesState(textSizePreset = TextSizePreset.EXTRA_LARGE),
    )

    assertTrue(small.primaryTextSizeSp.value < normal.primaryTextSizeSp.value)
    assertTrue(normal.primaryTextSizeSp.value < extraLarge.primaryTextSizeSp.value)
    assertTrue(small.hintTextSizeSp.value < extraLarge.hintTextSizeSp.value)
    assertTrue(small.predictionTextSizeSp.value < extraLarge.predictionTextSizeSp.value)
    assertTrue(small.keyHeightDp.value < extraLarge.keyHeightDp.value)
  }

  @Test
  fun englishDictionaryAutoCorrectionSuggestsAndCommitsOnSpaceWithUndo() {
    val target = FakeTextTarget()
    val engine = WordPredictionEngine().apply { loadStarterDefaultsIfEmpty() }
    val controller = KeyboardController(
      target = target,
      predictionStore = EnginePredictionStore(engine),
    )
    controller.toggleLanguage() // Switch to English

    // Type "Helo" (capitalized typo for "hello")
    listOf("H", "e", "l", "o").forEach { letter ->
      controller.onKeyPressed(
        KeyboardKey(id = "k_$letter", primaryLabel = letter, kind = KeyKind.CHARACTER),
      )
    }
    assertEquals("Helo", target.buffer.toString())

    val suggestions = controller.uiState.value.predictions
    assertTrue(suggestions.isNotEmpty())
    assertEquals("Hello", suggestions.first().word)
    assertTrue(suggestions.first().isAutoCorrection)

    // Space auto-corrects to "Hello "
    controller.onKeyPressed(
      KeyboardKey(id = "space", primaryLabel = "English", kind = KeyKind.SPACE),
    )
    assertEquals("Hello ", target.buffer.toString())

    // Immediate Backspace undoes auto-correction back to "Helo"
    controller.onKeyPressed(
      KeyboardKey(id = "backspace", primaryLabel = "", kind = KeyKind.BACKSPACE),
    )
    assertEquals("Helo", target.buffer.toString())
    assertEquals("Helo", controller.uiState.value.currentWord)

    // Disabling auto-correction leaves raw input on Space
    controller.updatePredictionSettings(
      predictionsEnabled = true,
      learnEnabled = true,
      autoCorrectEnabled = false,
    )
    controller.onKeyPressed(
      KeyboardKey(id = "space", primaryLabel = "English", kind = KeyKind.SPACE),
    )
    assertEquals("Helo ", target.buffer.toString())
  }

  @Test
  fun amharicFidelDictionaryAutoCorrectionFixesWrongVowelOrder() {
    val target = FakeTextTarget()
    val engine = WordPredictionEngine().apply { loadStarterDefaultsIfEmpty() }
    val controller = KeyboardController(
      target = target,
      predictionStore = EnginePredictionStore(engine),
    )

    // Type "ሰለም" (wrong vowel order in middle character; target dictionary word is "ሰላም")
    val rows = KeyboardLayouts.buildAmharicRows(false, null, KeyboardMode.AMHARIC)
    val sKey = rows.flatMap { it.combinedKeys }.first { it.id == "key_s" }
    val lKey = rows.flatMap { it.combinedKeys }.first { it.id == "key_l" }
    val mKey = rows.flatMap { it.combinedKeys }.first { it.id == "key_m" }
    val sixthVowelKey = rows.flatMap { it.combinedKeys }.first { it.vowelSlot == VowelSlot.SIXTH }

    controller.onKeyPressed(sKey)
    controller.onKeyPressed(lKey)
    controller.onKeyPressed(mKey)
    controller.onKeyPressed(sixthVowelKey) // 6th order turns መ -> ም

    assertEquals("ሰለም", target.buffer.toString())
    val firstPrediction = controller.uiState.value.predictions.firstOrNull()
    assertEquals("ሰላም", firstPrediction?.word)
    assertTrue(firstPrediction?.isAutoCorrection == true)

    controller.onKeyPressed(
      KeyboardKey(id = "space", primaryLabel = "አማርኛ", kind = KeyKind.SPACE),
    )
    assertEquals("ሰላም ", target.buffer.toString())
  }

  @Test
  fun subtleHapticStrengthPresetsIncreaseProgressively() {
    val prefs = KeyboardPreferencesState()
    assertTrue(prefs.hapticFeedback)
    assertEquals(HapticStrength.SUBTLE, prefs.hapticStrength)
    assertTrue(HapticStrength.SUBTLE.durationMs < HapticStrength.BALANCED.durationMs)
    assertTrue(HapticStrength.BALANCED.durationMs < HapticStrength.CRISP.durationMs)
    assertTrue(HapticStrength.SUBTLE.amplitude < HapticStrength.CRISP.amplitude)
  }

  @Test
  fun themeEngineResolvesDarkLightAndCustomModesWithContrast() {
    val dark = KeyboardThemeEngine.resolve(
      mode = KeyboardThemeMode.DARK,
      customAccentArgb = 0xFF5CA9FFL,
      customKeyTintArgb = 0xFF2B2E35L,
      customDarkBase = true,
    )
    assertFalse(dark.isLight)
    assertEquals(KeyboardThemeMode.DARK, dark.mode)

    val light = KeyboardThemeEngine.resolve(
      mode = KeyboardThemeMode.LIGHT,
      customAccentArgb = 0xFF5CA9FFL,
      customKeyTintArgb = 0xFF2B2E35L,
      customDarkBase = true,
    )
    assertTrue(light.isLight)
    assertEquals(KeyboardThemeMode.LIGHT, light.mode)

    val customBrightAccentDarkBase = KeyboardThemeEngine.resolve(
      mode = KeyboardThemeMode.CUSTOM,
      customAccentArgb = 0xFF10B981L,
      customKeyTintArgb = 0xFF1D2E28L,
      customDarkBase = true,
    )
    assertFalse(customBrightAccentDarkBase.isLight)
    assertEquals(Color(0xFF10B981L), customBrightAccentDarkBase.accentColor)
    assertEquals(Color(0xFF1D2E28L), customBrightAccentDarkBase.keySurfaceDefault)

    val customLightSurface = KeyboardThemeEngine.resolve(
      mode = KeyboardThemeMode.CUSTOM,
      customAccentArgb = 0xFF2563EBL,
      customKeyTintArgb = 0xFFF0F6FFL,
      customDarkBase = false,
    )
    assertTrue(customLightSurface.isLight)
    assertEquals(Color(0xFFFFFFFF), customLightSurface.onAccentColor)
    assertEquals(Color(0xFFF0F6FFL), customLightSurface.keySurfaceDefault)
  }

  @Test
  fun clipboardHistoryBufferDeduplicatesPinsAndBoundsUnpinnedItems() {
    val buffer = ClipboardHistoryBuffer(maxUnpinnedItems = 3)
    assertTrue(buffer.addOrUpdate("   ", nowMs = 10L).isEmpty())

    buffer.addOrUpdate("ሰላም", nowMs = 100L)
    buffer.addOrUpdate("ኢትዮጵያ", nowMs = 200L)
    buffer.addOrUpdate("Hello", nowMs = 300L)

    // Pin the oldest clip ("ሰላም") so it survives trimming and floats to top
    val pinnedId = buffer.snapshot().first { it.content == "ሰላም" }.id
    buffer.togglePin(pinnedId)

    // Add 3 more unpinned items — unpinned should stay bounded to 3 while pinned remains
    buffer.addOrUpdate("Fourth", nowMs = 400L)
    buffer.addOrUpdate("Fifth", nowMs = 500L)
    val snapAfterTrim = buffer.snapshot()
    assertEquals(4, snapAfterTrim.size)
    assertEquals("ሰላም", snapAfterTrim.first().content)
    assertTrue(snapAfterTrim.first().isPinned)
    assertFalse(snapAfterTrim.any { it.content == "ኢትዮጵያ" })

    // Duplicate of existing item updates timestamp without duplicating entry
    buffer.addOrUpdate("Hello", nowMs = 600L)
    val helloCount = buffer.snapshot().count { it.content == "Hello" }
    assertEquals(1, helloCount)
    assertEquals("Hello", buffer.snapshot().first { !it.isPinned }.content)

    // Clearing unpinned leaves only pinned items
    val afterClear = buffer.clearUnpinned()
    assertEquals(1, afterClear.size)
    assertEquals("ሰላም", afterClear.first().content)

    // Deleting removes pinned item as well
    assertTrue(buffer.delete(pinnedId).isEmpty())
  }

  @Test
  fun controllerPastesClipboardTextAndUpdatesWordContext() {
    val target = FakeTextTarget()
    val engine = WordPredictionEngine().apply { loadStarterDefaultsIfEmpty() }
    val controller = KeyboardController(
      target = target,
      predictionStore = EnginePredictionStore(engine),
    )

    val rows = KeyboardLayouts.buildAmharicRows(false, null, KeyboardMode.AMHARIC)
    val sKey = rows.flatMap { it.combinedKeys }.first { it.id == "key_s" }
    controller.onKeyPressed(sKey)
    assertTrue(controller.uiState.value.activeFamily != null)

    controller.pasteClipboardText("ሰላም ኢትዮጵያ")
    assertEquals("ሰሰላም ኢትዮጵያ", target.buffer.toString())
    assertTrue(controller.uiState.value.activeFamily == null)
    assertEquals("ኢትዮጵያ", controller.uiState.value.currentWord)
    assertEquals("ሰሰላም", controller.uiState.value.previousWord)

    controller.pasteClipboardText("   ")
    assertEquals("ሰሰላም ኢትዮጵያ", target.buffer.toString())
  }

  @Test
  fun amharicHomophoneAndSkeletonLookupSuggestsDictionaryCorrections() {
    val engine = WordPredictionEngine().apply { loadStarterDefaultsIfEmpty() }

    // Homophone swap: ሠላም -> ሰላም (isAutoCorrection)
    val salom = engine.predict(
      prefix = "ሠላም",
      previousWord = null,
      language = WordPredictionEngine.LANG_AMHARIC,
    )
    assertTrue(salom.isNotEmpty())
    assertEquals("ሰላም", salom.first().word)
    assertTrue(salom.first().isAutoCorrection)
    assertTrue(salom.first().isDictionaryMatch)

    // Homophone swap: ሐገር -> ሀገር
    val hager = engine.findBestAutoCorrection(
      word = "ሐገር",
      previousWord = null,
      language = WordPredictionEngine.LANG_AMHARIC,
    )
    assertEquals("ሀገር", hager?.word)

    // Multi-syllable Fidel skeleton lookup: እመስ -> አመሰግናለሁ (homophone አ/እ + መ + ስ)
    val thankYou = engine.predict(
      prefix = "እመስ",
      previousWord = null,
      language = WordPredictionEngine.LANG_AMHARIC,
    )
    assertTrue(thankYou.any { it.word == "አመሰግናለሁ" })

    // Newly expanded Amharic dictionary word lookup
    val injera = engine.predict(
      prefix = "እንጀ",
      previousWord = null,
      language = WordPredictionEngine.LANG_AMHARIC,
    )
    assertTrue(injera.any { it.word == "እንጀራ" })
  }

  @Test
  fun undoLastAutoCorrectionRevertsAmharicWord() {
    val target = FakeTextTarget()
    val engine = WordPredictionEngine().apply { loadStarterDefaultsIfEmpty() }
    val controller = KeyboardController(
      target = target,
      predictionStore = EnginePredictionStore(engine),
    )

    val rows = KeyboardLayouts.buildAmharicRows(false, null, KeyboardMode.AMHARIC)
    val sKey = rows.flatMap { it.combinedKeys }.first { it.id == "key_s" }
    val lKey = rows.flatMap { it.combinedKeys }.first { it.id == "key_l" }
    val mKey = rows.flatMap { it.combinedKeys }.first { it.id == "key_m" }
    val sixthVowelKey = rows.flatMap { it.combinedKeys }.first { it.vowelSlot == VowelSlot.SIXTH }

    controller.onKeyPressed(sKey)
    controller.onKeyPressed(lKey)
    controller.onKeyPressed(mKey)
    controller.onKeyPressed(sixthVowelKey) // ሰለም
    controller.onKeyPressed(
      KeyboardKey(id = "space", primaryLabel = "አማርኛ", kind = KeyKind.SPACE),
    )
    assertEquals("ሰላም ", target.buffer.toString())
    assertTrue(controller.uiState.value.lastAutoCorrection != null)

    assertTrue(controller.undoLastAutoCorrection())
    assertEquals("ሰለም", target.buffer.toString())
    assertEquals("ሰለም", controller.uiState.value.currentWord)
    assertTrue(controller.uiState.value.lastAutoCorrection == null)
    assertFalse(controller.undoLastAutoCorrection())
  }

  @Test
  fun standardKeyboardMetricsMatchClearKeySpacingAndHeight() {
    val standardMetrics = ResponsiveKeyboardLayoutManager.computeMetrics(
      availableWidthDp = 412f,
      hasFoldingFeature = false,
      detectedHingeWidthDp = 0f,
      preferences = KeyboardPreferencesState(),
    )
    assertEquals(46f, standardMetrics.keyHeightDp.value, 0.01f)
    assertEquals(7f, standardMetrics.keyHorizontalGapDp.value, 0.01f)
    assertEquals(8f, standardMetrics.rowVerticalGapDp.value, 0.01f)
    assertEquals(18f, standardMetrics.primaryTextSizeSp.value, 0.01f)

    val wideMetrics = ResponsiveKeyboardLayoutManager.computeMetrics(
      availableWidthDp = 820f,
      hasFoldingFeature = true,
      detectedHingeWidthDp = 32f,
      preferences = KeyboardPreferencesState(),
    )
    assertEquals(8f, wideMetrics.keyHorizontalGapDp.value, 0.01f)
    assertEquals(8f, wideMetrics.rowVerticalGapDp.value, 0.01f)

    val narrowSplitMetrics = ResponsiveKeyboardLayoutManager.computeMetrics(
      availableWidthDp = 412f,
      hasFoldingFeature = false,
      detectedHingeWidthDp = 0f,
      preferences = KeyboardPreferencesState(splitPreference = SplitModePreference.ALWAYS_SPLIT),
    )
    assertEquals(5.5f, narrowSplitMetrics.keyHorizontalGapDp.value, 0.01f)
  }

  @Test
  fun imeBottomInsetCalculatorPreventsOverlapAndDoublePadding() {
    // Samsung One UI edge-to-edge: view reaches bottom, inset only reports gesture pill (45px)
    val samsungEdgeToEdge = ImeBottomInsetCalculator.computeExtraBottomPaddingPx(
      reportedInsetBottomPx = 45,
      systemNavBarHeightPx = 144,
      viewHeightPx = 960,
      viewBottomOnScreenPx = 2340,
      fullScreenHeightPx = 2340,
      bottomBufferPx = 12,
      minFallbackPaddingPx = 18,
    )
    assertEquals(156, samsungEdgeToEdge)

    // Already shifted above 3-button nav bar: no double-padding even if stale inset reported
    val alreadyShifted = ImeBottomInsetCalculator.computeExtraBottomPaddingPx(
      reportedInsetBottomPx = 144,
      systemNavBarHeightPx = 144,
      viewHeightPx = 960,
      viewBottomOnScreenPx = 2196,
      fullScreenHeightPx = 2340,
      bottomBufferPx = 12,
      minFallbackPaddingPx = 18,
    )
    assertEquals(18, alreadyShifted)

    // Partially cleared view (45px cleared, 144px required) adds only remaining 99px + 12px buffer
    val partialClearance = ImeBottomInsetCalculator.computeExtraBottomPaddingPx(
      reportedInsetBottomPx = 45,
      systemNavBarHeightPx = 144,
      viewHeightPx = 960,
      viewBottomOnScreenPx = 2295,
      fullScreenHeightPx = 2340,
      bottomBufferPx = 12,
      minFallbackPaddingPx = 18,
    )
    assertEquals(111, partialClearance)

    // Normal reported inset exceeding dimen fallback
    val tallerReportedInset = ImeBottomInsetCalculator.computeExtraBottomPaddingPx(
      reportedInsetBottomPx = 168,
      systemNavBarHeightPx = 144,
      viewHeightPx = 960,
      viewBottomOnScreenPx = 2340,
      fullScreenHeightPx = 2340,
      bottomBufferPx = 12,
      minFallbackPaddingPx = 18,
    )
    assertEquals(180, tallerReportedInset)

    // Initial layout pass before view height is known
    val initialPass = ImeBottomInsetCalculator.computeExtraBottomPaddingPx(
      reportedInsetBottomPx = 0,
      systemNavBarHeightPx = 144,
      viewHeightPx = 0,
      viewBottomOnScreenPx = 0,
      fullScreenHeightPx = 2340,
      bottomBufferPx = 12,
      minFallbackPaddingPx = 18,
    )
    assertEquals(156, initialPass)
  }

  @Test
  fun speechRecognitionSupportNormalizesRmsAndHandlesGeezFallback() {
    assertEquals(0f, SpeechRecognitionSupport.normalizeRmsDb(-5f), 0.001f)
    assertEquals(1f, SpeechRecognitionSupport.normalizeRmsDb(15f), 0.001f)
    assertEquals(0.5f, SpeechRecognitionSupport.normalizeRmsDb(4f), 0.001f)

    assertTrue(
      SpeechRecognitionSupport.shouldRetryWithFallback(
        language = SpeechLanguageOption.GEEZ,
        errorCode = SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
        alreadyUsedFallback = false,
      ),
    )
    assertFalse(
      SpeechRecognitionSupport.shouldRetryWithFallback(
        language = SpeechLanguageOption.GEEZ,
        errorCode = SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
        alreadyUsedFallback = true,
      ),
    )
    assertFalse(
      SpeechRecognitionSupport.shouldRetryWithFallback(
        language = SpeechLanguageOption.AMHARIC,
        errorCode = SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
        alreadyUsedFallback = false,
      ),
    )
    assertEquals("am-ET", SpeechLanguageOption.GEEZ.fallbackLocaleTag)
    assertTrue(
      SpeechRecognitionSupport.formatErrorMessage(
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS,
        SpeechLanguageOption.AMHARIC,
      ).contains("permission", ignoreCase = true),
    )
  }

  @Test
  fun commitVoiceTextInsertsCleanlyAndLearnsDictatedAmharicWords() {
    val target = FakeTextTarget()
    val engine = WordPredictionEngine().apply { loadStarterDefaultsIfEmpty() }
    val controller = KeyboardController(
      target = target,
      predictionStore = EnginePredictionStore(engine),
    )

    val rows = KeyboardLayouts.buildAmharicRows(false, null, KeyboardMode.AMHARIC)
    val sKey = rows.flatMap { it.combinedKeys }.first { it.id == "key_s" }
    controller.onKeyPressed(sKey)
    assertTrue(controller.uiState.value.activeFamily != null)

    controller.commitVoiceText("ሰላም ወዳጄ")
    assertEquals("ሰ ሰላም ወዳጄ ", target.buffer.toString())
    assertTrue(controller.uiState.value.activeFamily == null)
    assertEquals("", controller.uiState.value.currentWord)
    assertEquals("ወዳጄ", controller.uiState.value.previousWord)

    // Verify dictated word was learned for future predictions
    val predictions = engine.predict("ወዳ", null, WordPredictionEngine.LANG_AMHARIC)
    assertTrue(predictions.first().word == "ወዳጄ" && predictions.first().isUserLearned)

    // Blank transcript is ignored
    controller.commitVoiceText("   ")
    assertEquals("ሰ ሰላም ወዳጄ ", target.buffer.toString())
  }
}
