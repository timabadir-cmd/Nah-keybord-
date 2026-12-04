package com.example.keyboard

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object NuhPreferencesStore {
  private const val PREFS_NAME = "nuh_keyboard_prefs"
  private const val KEY_SPLIT_MODE = "split_mode"
  private const val KEY_HEIGHT_MODE = "key_height_mode"
  private const val KEY_TEXT_SIZE = "text_size_preset"
  private const val KEY_SPLIT_GAP = "split_gap_dp"
  private const val KEY_SHOW_HINTS = "show_latin_hints"
  private const val KEY_HAPTIC = "haptic_feedback"
  private const val KEY_WORD_PREDICTIONS = "word_predictions_enabled"
  private const val KEY_LEARN_WORDS = "learn_words_enabled"

  private val _state = MutableStateFlow(KeyboardPreferencesState())
  val state: StateFlow<KeyboardPreferencesState> = _state.asStateFlow()

  private var initialized = false

  fun init(context: Context) {
    if (initialized) return
    val prefs = prefs(context)
    _state.value = readFromPrefs(prefs)
    initialized = true
  }

  fun reload(context: Context) {
    _state.value = readFromPrefs(prefs(context))
  }

  fun updateSplitPreference(context: Context, pref: SplitModePreference) {
    prefs(context).edit { putString(KEY_SPLIT_MODE, pref.name) }
    _state.value = _state.value.copy(splitPreference = pref)
  }

  fun updateKeyHeightPreference(context: Context, pref: KeyHeightPreference) {
    prefs(context).edit { putString(KEY_HEIGHT_MODE, pref.name) }
    _state.value = _state.value.copy(keyHeightPreference = pref)
  }

  fun updateTextSizePreset(context: Context, preset: TextSizePreset) {
    prefs(context).edit { putString(KEY_TEXT_SIZE, preset.name) }
    _state.value = _state.value.copy(textSizePreset = preset)
  }

  fun updateCustomSplitGap(context: Context, gapDp: Float) {
    val clamped = gapDp.coerceIn(24f, 140f)
    prefs(context).edit { putFloat(KEY_SPLIT_GAP, clamped) }
    _state.value = _state.value.copy(customSplitGapDp = clamped)
  }

  fun updateShowLatinHints(context: Context, show: Boolean) {
    prefs(context).edit { putBoolean(KEY_SHOW_HINTS, show) }
    _state.value = _state.value.copy(showLatinHints = show)
  }

  fun updateHapticFeedback(context: Context, enabled: Boolean) {
    prefs(context).edit { putBoolean(KEY_HAPTIC, enabled) }
    _state.value = _state.value.copy(hapticFeedback = enabled)
  }

  fun updateWordPredictionsEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit { putBoolean(KEY_WORD_PREDICTIONS, enabled) }
    _state.value = _state.value.copy(wordPredictionsEnabled = enabled)
  }

  fun updateLearnWordsEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit { putBoolean(KEY_LEARN_WORDS, enabled) }
    _state.value = _state.value.copy(learnWordsEnabled = enabled)
  }

  private fun prefs(context: Context): SharedPreferences =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private fun readFromPrefs(prefs: SharedPreferences): KeyboardPreferencesState {
    val splitName = prefs.getString(KEY_SPLIT_MODE, SplitModePreference.AUTO.name)
    val heightName = prefs.getString(KEY_HEIGHT_MODE, KeyHeightPreference.NORMAL.name)
    val textSizeName = prefs.getString(KEY_TEXT_SIZE, TextSizePreset.NORMAL.name)
    return KeyboardPreferencesState(
      splitPreference = runCatching { SplitModePreference.valueOf(splitName ?: "") }
        .getOrDefault(SplitModePreference.AUTO),
      keyHeightPreference = runCatching { KeyHeightPreference.valueOf(heightName ?: "") }
        .getOrDefault(KeyHeightPreference.NORMAL),
      textSizePreset = runCatching { TextSizePreset.valueOf(textSizeName ?: "") }
        .getOrDefault(TextSizePreset.NORMAL),
      customSplitGapDp = prefs.getFloat(KEY_SPLIT_GAP, 72f),
      showLatinHints = prefs.getBoolean(KEY_SHOW_HINTS, true),
      hapticFeedback = prefs.getBoolean(KEY_HAPTIC, true),
      wordPredictionsEnabled = prefs.getBoolean(KEY_WORD_PREDICTIONS, true),
      learnWordsEnabled = prefs.getBoolean(KEY_LEARN_WORDS, true),
    )
  }
}
