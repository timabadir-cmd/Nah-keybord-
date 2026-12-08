package com.example.keyboard

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.example.ui.theme.CustomThemePreset
import com.example.ui.theme.KeyboardThemeEngine
import com.example.ui.theme.KeyboardThemeMode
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
  private const val KEY_HAPTIC_STRENGTH = "haptic_strength"
  private const val KEY_WORD_PREDICTIONS = "word_predictions_enabled"
  private const val KEY_AUTO_CORRECTION = "auto_correction_enabled"
  private const val KEY_LEARN_WORDS = "learn_words_enabled"
  private const val KEY_THEME_MODE = "theme_mode"
  private const val KEY_CUSTOM_ACCENT = "custom_theme_accent"
  private const val KEY_CUSTOM_KEY_TINT = "custom_theme_key_tint"
  private const val KEY_CUSTOM_DARK_BASE = "custom_theme_dark_base"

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

  fun updateHapticStrength(context: Context, strength: HapticStrength) {
    prefs(context).edit { putString(KEY_HAPTIC_STRENGTH, strength.name) }
    _state.value = _state.value.copy(hapticStrength = strength)
  }

  fun updateWordPredictionsEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit { putBoolean(KEY_WORD_PREDICTIONS, enabled) }
    _state.value = _state.value.copy(wordPredictionsEnabled = enabled)
  }

  fun updateAutoCorrectionEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit { putBoolean(KEY_AUTO_CORRECTION, enabled) }
    _state.value = _state.value.copy(autoCorrectionEnabled = enabled)
  }

  fun updateLearnWordsEnabled(context: Context, enabled: Boolean) {
    prefs(context).edit { putBoolean(KEY_LEARN_WORDS, enabled) }
    _state.value = _state.value.copy(learnWordsEnabled = enabled)
  }

  fun updateThemeMode(context: Context, mode: KeyboardThemeMode) {
    prefs(context).edit { putString(KEY_THEME_MODE, mode.name) }
    _state.value = _state.value.copy(themeMode = mode)
  }

  fun applyCustomPreset(context: Context, preset: CustomThemePreset) {
    prefs(context).edit {
      putString(KEY_THEME_MODE, KeyboardThemeMode.CUSTOM.name)
      putLong(KEY_CUSTOM_ACCENT, preset.accentArgb)
      putLong(KEY_CUSTOM_KEY_TINT, preset.keyTintArgb)
      putBoolean(KEY_CUSTOM_DARK_BASE, preset.isDarkBase)
    }
    _state.value = _state.value.copy(
      themeMode = KeyboardThemeMode.CUSTOM,
      customAccentArgb = preset.accentArgb,
      customKeyTintArgb = preset.keyTintArgb,
      customDarkBase = preset.isDarkBase,
    )
  }

  fun updateCustomAccent(context: Context, argb: Long) {
    prefs(context).edit {
      putString(KEY_THEME_MODE, KeyboardThemeMode.CUSTOM.name)
      putLong(KEY_CUSTOM_ACCENT, argb)
    }
    _state.value = _state.value.copy(
      themeMode = KeyboardThemeMode.CUSTOM,
      customAccentArgb = argb,
    )
  }

  fun updateCustomKeyTint(context: Context, argb: Long) {
    prefs(context).edit {
      putString(KEY_THEME_MODE, KeyboardThemeMode.CUSTOM.name)
      putLong(KEY_CUSTOM_KEY_TINT, argb)
    }
    _state.value = _state.value.copy(
      themeMode = KeyboardThemeMode.CUSTOM,
      customKeyTintArgb = argb,
    )
  }

  fun updateCustomDarkBase(context: Context, darkBase: Boolean) {
    val currentTint = _state.value.customKeyTintArgb
    val defaultTint = if (darkBase) {
      KeyboardThemeEngine.customKeyTintSwatchesDark.first().argb
    } else {
      KeyboardThemeEngine.customKeyTintSwatchesLight.first().argb
    }
    val tintSwatches = if (darkBase) {
      KeyboardThemeEngine.customKeyTintSwatchesDark
    } else {
      KeyboardThemeEngine.customKeyTintSwatchesLight
    }
    val nextTint = if (tintSwatches.any { it.argb == currentTint }) currentTint else defaultTint

    prefs(context).edit {
      putString(KEY_THEME_MODE, KeyboardThemeMode.CUSTOM.name)
      putBoolean(KEY_CUSTOM_DARK_BASE, darkBase)
      putLong(KEY_CUSTOM_KEY_TINT, nextTint)
    }
    _state.value = _state.value.copy(
      themeMode = KeyboardThemeMode.CUSTOM,
      customDarkBase = darkBase,
      customKeyTintArgb = nextTint,
    )
  }

  private fun prefs(context: Context): SharedPreferences =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  private fun readFromPrefs(prefs: SharedPreferences): KeyboardPreferencesState {
    val splitName = prefs.getString(KEY_SPLIT_MODE, SplitModePreference.AUTO.name)
    val heightName = prefs.getString(KEY_HEIGHT_MODE, KeyHeightPreference.NORMAL.name)
    val textSizeName = prefs.getString(KEY_TEXT_SIZE, TextSizePreset.NORMAL.name)
    val hapticStrengthName = prefs.getString(KEY_HAPTIC_STRENGTH, HapticStrength.SUBTLE.name)
    val themeName = prefs.getString(KEY_THEME_MODE, KeyboardThemeMode.DARK.name)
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
      hapticStrength = runCatching { HapticStrength.valueOf(hapticStrengthName ?: "") }
        .getOrDefault(HapticStrength.SUBTLE),
      wordPredictionsEnabled = prefs.getBoolean(KEY_WORD_PREDICTIONS, true),
      autoCorrectionEnabled = prefs.getBoolean(KEY_AUTO_CORRECTION, true),
      learnWordsEnabled = prefs.getBoolean(KEY_LEARN_WORDS, true),
      themeMode = runCatching { KeyboardThemeMode.valueOf(themeName ?: "") }
        .getOrDefault(KeyboardThemeMode.DARK),
      customAccentArgb = prefs.getLong(KEY_CUSTOM_ACCENT, 0xFF10B981L),
      customKeyTintArgb = prefs.getLong(KEY_CUSTOM_KEY_TINT, 0xFF1D2E28L),
      customDarkBase = prefs.getBoolean(KEY_CUSTOM_DARK_BASE, true),
    )
  }
}
