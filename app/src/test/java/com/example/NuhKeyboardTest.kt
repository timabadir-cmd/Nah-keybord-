package com.example

import com.example.keyboard.EnginePredictionStore
import com.example.keyboard.EthiopicPhoneticEngine
import com.example.keyboard.KeyboardController
import com.example.keyboard.KeyboardLayouts
import com.example.keyboard.KeyboardMode
import com.example.keyboard.KeyboardPreferencesState
import com.example.keyboard.KeyboardTextTarget
import com.example.keyboard.ResponsiveKeyboardLayoutManager
import com.example.keyboard.SplitModePreference
import com.example.keyboard.TextSizePreset
import com.example.keyboard.VowelSlot
import com.example.prediction.WordPredictionEngine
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
}
