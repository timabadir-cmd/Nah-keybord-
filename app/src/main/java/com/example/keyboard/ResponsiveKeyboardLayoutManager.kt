package com.example.keyboard

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.KeyboardThemeMode

enum class SplitModePreference(val label: String) {
  AUTO("Auto (Fold / Unfold)"),
  ALWAYS_SPLIT("Always Split Screen"),
  ALWAYS_STANDARD("Always Standard"),
}

enum class KeyHeightPreference(val label: String, val baseDp: Float) {
  COMPACT("Compact", 42f),
  NORMAL("Balanced", 46f),
  TALL("Tall", 52f),
}

enum class TextSizePreset(
  val label: String,
  val shortLabel: String,
  val keyScale: Float,
  val padFontSp: Float,
  val predictionFontSp: Float,
) {
  SMALL("Small", "S", 0.86f, 15f, 12.5f),
  NORMAL("Medium", "M", 1.0f, 18f, 14f),
  LARGE("Large", "L", 1.15f, 21f, 15.5f),
  EXTRA_LARGE("Extra Large", "XL", 1.28f, 24f, 17f),
}

enum class HapticStrength(
  val label: String,
  val durationMs: Long,
  val amplitude: Int,
) {
  SUBTLE("Subtle", 8L, 52),
  BALANCED("Balanced", 14L, 96),
  CRISP("Crisp", 22L, 148),
}

data class KeyboardPreferencesState(
  val splitPreference: SplitModePreference = SplitModePreference.AUTO,
  val keyHeightPreference: KeyHeightPreference = KeyHeightPreference.NORMAL,
  val textSizePreset: TextSizePreset = TextSizePreset.NORMAL,
  val customSplitGapDp: Float = 72f,
  val showLatinHints: Boolean = true,
  val hapticFeedback: Boolean = true,
  val hapticStrength: HapticStrength = HapticStrength.SUBTLE,
  val wordPredictionsEnabled: Boolean = true,
  val autoCorrectionEnabled: Boolean = true,
  val learnWordsEnabled: Boolean = true,
  val themeMode: KeyboardThemeMode = KeyboardThemeMode.DARK,
  val customAccentArgb: Long = 0xFF10B981L,
  val customKeyTintArgb: Long = 0xFF1D2E28L,
  val customDarkBase: Boolean = true,
)

data class KeyboardLayoutMetrics(
  val isSplitMode: Boolean,
  val hingeGapDp: Dp,
  val keyHeightDp: Dp,
  val keyHorizontalGapDp: Dp,
  val rowVerticalGapDp: Dp,
  val horizontalPaddingDp: Dp,
  val primaryTextSizeSp: TextUnit,
  val hintTextSizeSp: TextUnit,
  val predictionTextSizeSp: TextUnit,
  val isLargeDisplay: Boolean,
)

object ResponsiveKeyboardLayoutManager {

  const val UNFOLDED_WIDTH_THRESHOLD_DP = 580f

  fun computeMetrics(
    availableWidthDp: Float,
    hasFoldingFeature: Boolean,
    detectedHingeWidthDp: Float,
    preferences: KeyboardPreferencesState,
  ): KeyboardLayoutMetrics {
    val isWideScreen = availableWidthDp >= UNFOLDED_WIDTH_THRESHOLD_DP
    val isSplitMode = when (preferences.splitPreference) {
      SplitModePreference.AUTO -> isWideScreen || hasFoldingFeature
      SplitModePreference.ALWAYS_SPLIT -> true
      SplitModePreference.ALWAYS_STANDARD -> false
    }

    val effectiveHingeGap = when {
      !isSplitMode -> 0.dp
      detectedHingeWidthDp >= 20f -> detectedHingeWidthDp.coerceIn(28f, 128f).dp
      availableWidthDp >= 720f -> preferences.customSplitGapDp.coerceIn(56f, 136f).dp
      availableWidthDp >= 560f -> (preferences.customSplitGapDp * 0.8f).coerceIn(36f, 108f).dp
      else -> (preferences.customSplitGapDp * 0.48f).coerceIn(20f, 56f).dp
    }

    val textScale = preferences.textSizePreset.keyScale
    val textHeightBoost = when (preferences.textSizePreset) {
      TextSizePreset.EXTRA_LARGE -> 4f
      TextSizePreset.LARGE -> 2f
      else -> 0f
    }

    val baseKeyHeight = preferences.keyHeightPreference.baseDp + textHeightBoost
    val responsiveKeyHeight = when {
      availableWidthDp >= 700f -> (baseKeyHeight + 4f).dp
      availableWidthDp < 380f -> (baseKeyHeight - 2f).dp
      else -> baseKeyHeight.dp
    }

    val keyHorizontalGap = when {
      isSplitMode && availableWidthDp < 480f -> 5.5.dp
      isWideScreen -> 8.dp
      else -> 7.dp
    }

    val basePrimarySp = when {
      isSplitMode && availableWidthDp < 480f -> 16.5f
      isWideScreen -> 20f
      else -> 18f
    }
    val primaryFontSize = (basePrimarySp * textScale).coerceIn(14f, 28f).sp

    val baseHintSp = when {
      isSplitMode && availableWidthDp < 480f -> 8.5f
      else -> 10f
    }
    val hintFontSize = (baseHintSp * (0.9f + (textScale - 1f) * 0.4f)).coerceIn(8f, 13f).sp

    return KeyboardLayoutMetrics(
      isSplitMode = isSplitMode,
      hingeGapDp = effectiveHingeGap,
      keyHeightDp = responsiveKeyHeight,
      keyHorizontalGapDp = keyHorizontalGap,
      rowVerticalGapDp = 8.dp,
      horizontalPaddingDp = if (isWideScreen) 10.dp else 6.dp,
      primaryTextSizeSp = primaryFontSize,
      hintTextSizeSp = hintFontSize,
      predictionTextSizeSp = preferences.textSizePreset.predictionFontSp.sp,
      isLargeDisplay = isWideScreen,
    )
  }

  fun isHardwareUnfoldedOrTablet(context: Context): Boolean {
    val config: Configuration = context.resources.configuration
    return config.smallestScreenWidthDp >= 600 || config.screenWidthDp >= UNFOLDED_WIDTH_THRESHOLD_DP
  }
}
