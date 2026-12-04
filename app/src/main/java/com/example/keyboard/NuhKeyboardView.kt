package com.example.keyboard

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VerticalSplit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.prediction.WordPrediction
import com.example.ui.theme.KeyAccentCyan
import com.example.ui.theme.KeyDividerHinge
import com.example.ui.theme.KeySurfaceActiveShift
import com.example.ui.theme.KeySurfaceDefault
import com.example.ui.theme.KeySurfaceEnter
import com.example.ui.theme.KeySurfacePressed
import com.example.ui.theme.KeySurfaceSpecial
import com.example.ui.theme.KeyTextHint
import com.example.ui.theme.KeyTextPrimary
import com.example.ui.theme.KeyVowelBlue
import com.example.ui.theme.KeyboardBackdrop
import com.example.ui.theme.NotoEthiopicFontFamily
import com.example.ui.theme.ObsidianCardBorder
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.SpaceGroteskFontFamily

@Composable
fun NuhKeyboardView(
  controller: KeyboardController,
  preferences: KeyboardPreferencesState,
  hasFoldingFeature: Boolean = false,
  detectedHingeWidthDp: Float = 0f,
  onToggleSplitPreference: () -> Unit = {},
  onSelectTextSizePreset: (TextSizePreset) -> Unit = {},
  onOpenSettings: () -> Unit = { controller.openSettings() },
  modifier: Modifier = Modifier,
) {
  val uiState by controller.uiState.collectAsStateWithLifecycle()
  val view = LocalView.current

  fun performHaptic() {
    if (preferences.hapticFeedback) {
      view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }
  }

  BoxWithConstraints(
    modifier = modifier
      .fillMaxWidth()
      .background(KeyboardBackdrop),
  ) {
    val metrics = remember(
      maxWidth,
      hasFoldingFeature,
      detectedHingeWidthDp,
      preferences,
    ) {
      ResponsiveKeyboardLayoutManager.computeMetrics(
        availableWidthDp = maxWidth.value,
        hasFoldingFeature = hasFoldingFeature,
        detectedHingeWidthDp = detectedHingeWidthDp,
        preferences = preferences,
      )
    }

    var showTextSizeMenu by remember { mutableStateOf(false) }

    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(
          horizontal = metrics.horizontalPaddingDp,
          vertical = 6.dp,
        ),
      verticalArrangement = Arrangement.spacedBy(metrics.rowVerticalGapDp),
    ) {
      KeyboardTopToolbar(
        uiState = uiState,
        metrics = metrics,
        currentTextSize = preferences.textSizePreset,
        isTextSizeMenuOpen = showTextSizeMenu,
        wordPredictionsEnabled = preferences.wordPredictionsEnabled,
        onPredictionSelected = { prediction ->
          performHaptic()
          controller.onPredictionSelected(prediction)
        },
        onPhraseSelected = {
          performHaptic()
          controller.onQuickPhraseSelected(it)
        },
        onToggleSplit = {
          performHaptic()
          onToggleSplitPreference()
        },
        onToggleTextSizeMenu = {
          performHaptic()
          showTextSizeMenu = !showTextSizeMenu
        },
        onToggleLanguage = {
          performHaptic()
          controller.toggleLanguage()
        },
        onOpenSettings = onOpenSettings,
      )

      AnimatedVisibility(
        visible = showTextSizeMenu,
        enter = fadeIn(),
        exit = fadeOut(),
      ) {
        TextSizeMenuStrip(
          currentTextSize = preferences.textSizePreset,
          onSelectTextSize = { preset ->
            performHaptic()
            onSelectTextSizePreset(preset)
            showTextSizeMenu = false
          },
          onDismiss = { showTextSizeMenu = false },
        )
      }

      AnimatedVisibility(
        visible = uiState.activeOrders.isNotEmpty(),
        enter = fadeIn(),
        exit = fadeOut(),
      ) {
        FidelOrdersStrip(
          orders = uiState.activeOrders,
          activeGlyph = uiState.activeGlyph,
          metrics = metrics,
          onOrderSelected = { glyph ->
            performHaptic()
            controller.onOrderSelectedFromStrip(glyph)
          },
        )
      }

      AnimatedVisibility(
        visible = uiState.longPressKey != null,
        enter = fadeIn(),
        exit = fadeOut(),
      ) {
        uiState.longPressKey?.let { popupKey ->
          LongPressOrdersPopup(
            key = popupKey,
            onSelect = { option ->
              performHaptic()
              controller.onLongPressOptionSelected(option)
            },
            onDismiss = { controller.dismissLongPress() },
          )
        }
      }

      uiState.rows.forEachIndexed { rowIndex, row ->
        if (metrics.isSplitMode) {
          val leftWeight = row.leftKeys.sumOf { it.weight.toDouble() }.toFloat()
          val rightWeight = row.rightKeys.sumOf { it.weight.toDouble() }.toFloat()

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              modifier = Modifier.weight(leftWeight),
              horizontalArrangement = Arrangement.spacedBy(metrics.keyHorizontalGapDp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              row.leftKeys.forEach { key ->
                KeyboardKeyCap(
                  key = key,
                  isShifted = uiState.shifted,
                  showHints = preferences.showLatinHints,
                  metrics = metrics,
                  onTap = {
                    performHaptic()
                    controller.onKeyPressed(key)
                  },
                  onLongPress = {
                    performHaptic()
                    controller.onLongPressKey(key)
                  },
                  onSpaceSwipeLanguage = {
                    performHaptic()
                    controller.toggleLanguage()
                  },
                  modifier = Modifier.weight(key.weight),
                )
              }
            }

            SplitHingeDivider(
              widthDp = metrics.hingeGapDp,
              heightDp = metrics.keyHeightDp,
              showGlowIndicator = rowIndex == 2,
            )

            Row(
              modifier = Modifier.weight(rightWeight),
              horizontalArrangement = Arrangement.spacedBy(metrics.keyHorizontalGapDp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              row.rightKeys.forEach { key ->
                KeyboardKeyCap(
                  key = key,
                  isShifted = uiState.shifted,
                  showHints = preferences.showLatinHints,
                  metrics = metrics,
                  onTap = {
                    performHaptic()
                    controller.onKeyPressed(key)
                  },
                  onLongPress = {
                    performHaptic()
                    controller.onLongPressKey(key)
                  },
                  onSpaceSwipeLanguage = {
                    performHaptic()
                    controller.toggleLanguage()
                  },
                  modifier = Modifier.weight(key.weight),
                )
              }
            }
          }
        } else {
          // Standard Single-Panel Layout (also mirrors Row 5 single wide spacebar cleanly)
          val keysForSingleMode = remember(row, rowIndex) {
            if (rowIndex == 4) {
              val leftWithoutSpace = row.leftKeys.dropLast(1)
              val rightWithoutSpace = row.rightKeys.drop(1)
              val combinedSpace = KeyboardKey(
                id = "space_single",
                primaryLabel = row.leftKeys.last().primaryLabel,
                hintLabel = row.leftKeys.last().hintLabel,
                kind = KeyKind.SPACE,
                weight = 4.5f,
              )
              leftWithoutSpace + combinedSpace + rightWithoutSpace
            } else {
              row.combinedKeys
            }
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(metrics.keyHorizontalGapDp),
            verticalAlignment = Alignment.CenterVertically,
          ) {
            keysForSingleMode.forEach { key ->
              KeyboardKeyCap(
                key = key,
                isShifted = uiState.shifted,
                showHints = preferences.showLatinHints,
                metrics = metrics,
                onTap = {
                  performHaptic()
                  controller.onKeyPressed(key)
                },
                onLongPress = {
                  performHaptic()
                  controller.onLongPressKey(key)
                },
                onSpaceSwipeLanguage = {
                  performHaptic()
                  controller.toggleLanguage()
                },
                modifier = Modifier.weight(key.weight),
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun KeyboardTopToolbar(
  uiState: KeyboardUiState,
  metrics: KeyboardLayoutMetrics,
  currentTextSize: TextSizePreset,
  isTextSizeMenuOpen: Boolean,
  wordPredictionsEnabled: Boolean,
  onPredictionSelected: (WordPrediction) -> Unit,
  onPhraseSelected: (String) -> Unit,
  onToggleSplit: () -> Unit,
  onToggleTextSizeMenu: () -> Unit,
  onToggleLanguage: () -> Unit,
  onOpenSettings: () -> Unit,
) {

  Row(
    modifier = Modifier
      .fillMaxWidth()
      .height(40.dp)
      .clip(RoundedCornerShape(10.dp))
      .background(KeySurfaceSpecial)
      .padding(horizontal = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    LazyRow(
      modifier = Modifier.weight(1f),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      if (wordPredictionsEnabled && uiState.predictions.isNotEmpty()) {
        items(uiState.predictions, key = { it.word }) { prediction ->
          val highlightLearned = prediction.isUserLearned
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(
                if (highlightLearned) KeyAccentCyan.copy(alpha = 0.14f) else ObsidianSurfaceElevated,
              )
              .border(
                width = 1.dp,
                color = if (highlightLearned) KeyAccentCyan.copy(alpha = 0.45f) else ObsidianCardBorder,
                shape = RoundedCornerShape(8.dp),
              )
              .clickable { onPredictionSelected(prediction) }
              .testTag("prediction_chip_${prediction.word}")
              .padding(horizontal = 10.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              if (highlightLearned) {
                Box(
                  modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(KeyAccentCyan),
                )
              }
              Text(
                text = prediction.word,
                color = if (highlightLearned) KeyAccentCyan else KeyTextPrimary,
                fontFamily = NotoEthiopicFontFamily,
                fontWeight = if (highlightLearned) FontWeight.SemiBold else FontWeight.Normal,
                fontSize = metrics.predictionTextSizeSp,
                maxLines = 1,
              )
            }
          }
        }
      } else {
        items(EthiopicPhoneticEngine.quickAmharicPhrases) { phrase ->
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(ObsidianSurfaceElevated)
              .clickable { onPhraseSelected(phrase) }
              .padding(horizontal = 10.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = phrase,
              color = KeyTextHint,
              fontFamily = NotoEthiopicFontFamily,
              fontSize = metrics.predictionTextSizeSp,
            )
          }
        }
      }
    }

    Spacer(modifier = Modifier.width(6.dp))

    Box(
      modifier = Modifier
        .clip(RoundedCornerShape(8.dp))
        .background(if (metrics.isSplitMode) KeyAccentCyan.copy(alpha = 0.16f) else ObsidianSurfaceElevated)
        .border(
          width = 1.dp,
          color = if (metrics.isSplitMode) KeyAccentCyan.copy(alpha = 0.6f) else ObsidianCardBorder,
          shape = RoundedCornerShape(8.dp),
        )
        .clickable(onClick = onToggleSplit)
        .testTag("keyboard_split_toggle_button")
        .padding(horizontal = 7.dp, vertical = 5.dp),
      contentAlignment = Alignment.Center,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Icon(
          imageVector = if (metrics.isSplitMode) Icons.Rounded.VerticalSplit else Icons.Rounded.Keyboard,
          contentDescription = stringResource(R.string.split_toggle_cd),
          tint = if (metrics.isSplitMode) KeyAccentCyan else KeyTextHint,
          modifier = Modifier.size(15.dp),
        )
        Text(
          text = if (metrics.isSplitMode) "SPLIT" else "STD",
          color = if (metrics.isSplitMode) KeyAccentCyan else KeyTextHint,
          fontFamily = SpaceGroteskFontFamily,
          fontWeight = FontWeight.Bold,
          fontSize = 10.sp,
        )
      }
    }

    Spacer(modifier = Modifier.width(4.dp))

    Box(
      modifier = Modifier
        .clip(RoundedCornerShape(8.dp))
        .background(if (isTextSizeMenuOpen) KeyAccentCyan.copy(alpha = 0.16f) else ObsidianSurfaceElevated)
        .border(
          width = 1.dp,
          color = if (isTextSizeMenuOpen) KeyAccentCyan.copy(alpha = 0.6f) else ObsidianCardBorder,
          shape = RoundedCornerShape(8.dp),
        )
        .clickable(onClick = onToggleTextSizeMenu)
        .testTag("keyboard_text_size_button")
        .padding(horizontal = 7.dp, vertical = 5.dp),
      contentAlignment = Alignment.Center,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.FormatSize,
          contentDescription = stringResource(R.string.text_size_cd),
          tint = KeyAccentCyan,
          modifier = Modifier.size(14.dp),
        )
        Text(
          text = currentTextSize.shortLabel,
          color = if (isTextSizeMenuOpen) KeyAccentCyan else KeyTextPrimary,
          fontFamily = SpaceGroteskFontFamily,
          fontWeight = FontWeight.Bold,
          fontSize = 10.sp,
        )
      }
    }

    Spacer(modifier = Modifier.width(4.dp))

    Box(
      modifier = Modifier
        .clip(RoundedCornerShape(8.dp))
        .background(ObsidianSurfaceElevated)
        .clickable(onClick = onToggleLanguage)
        .testTag("toolbar_lang_badge")
        .padding(horizontal = 8.dp, vertical = 5.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = if (uiState.mode == KeyboardMode.ENGLISH) "EN" else "አማ",
        color = KeyVowelBlue,
        fontFamily = NotoEthiopicFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
      )
    }

    IconButton(
      onClick = onOpenSettings,
      modifier = Modifier
        .size(34.dp)
        .testTag("keyboard_settings_button"),
    ) {
      Icon(
        imageVector = Icons.Rounded.Settings,
        contentDescription = stringResource(R.string.settings_cd),
        tint = KeyTextHint,
        modifier = Modifier.size(18.dp),
      )
    }
  }
}

@Composable
private fun TextSizeMenuStrip(
  currentTextSize: TextSizePreset,
  onSelectTextSize: (TextSizePreset) -> Unit,
  onDismiss: () -> Unit,
) {
  Surface(
    color = ObsidianSurfaceElevated,
    shape = RoundedCornerShape(10.dp),
    border = androidx.compose.foundation.BorderStroke(1.dp, KeyAccentCyan.copy(alpha = 0.45f)),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("keyboard_text_size_menu"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 6.dp),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Icon(
        imageVector = Icons.Rounded.FormatSize,
        contentDescription = stringResource(R.string.text_size_cd),
        tint = KeyAccentCyan,
        modifier = Modifier.size(16.dp),
      )
      TextSizePreset.entries.forEach { preset ->
        val selected = preset == currentTextSize
        Box(
          modifier = Modifier
            .weight(1f)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) KeyAccentCyan else KeySurfaceSpecial)
            .border(
              width = 1.dp,
              color = if (selected) KeyAccentCyan else ObsidianCardBorder,
              shape = RoundedCornerShape(8.dp),
            )
            .clickable { onSelectTextSize(preset) }
            .testTag("keyboard_text_size_${preset.name}")
            .padding(vertical = 5.dp),
          contentAlignment = Alignment.Center,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = preset.shortLabel,
              color = if (selected) Color(0xFF061523) else KeyTextPrimary,
              fontFamily = SpaceGroteskFontFamily,
              fontWeight = FontWeight.Bold,
              fontSize = 11.sp,
            )
            Text(
              text = "ሀ",
              color = if (selected) Color(0xFF061523) else KeyVowelBlue,
              fontFamily = NotoEthiopicFontFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = (12f * preset.keyScale).sp,
            )
          }
        }
      }
      IconButton(
        onClick = onDismiss,
        modifier = Modifier.size(28.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Close,
          contentDescription = null,
          tint = KeyTextHint,
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
}

@Composable
private fun FidelOrdersStrip(
  orders: List<String>,
  activeGlyph: String?,
  metrics: KeyboardLayoutMetrics,
  onOrderSelected: (String) -> Unit,
) {
  LazyRow(
    modifier = Modifier
      .fillMaxWidth()
      .height(34.dp)
      .clip(RoundedCornerShape(8.dp))
      .background(KeySurfaceSpecial.copy(alpha = 0.85f))
      .padding(horizontal = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    items(orders) { glyph ->
      val isSelected = glyph == activeGlyph
      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(7.dp))
          .background(if (isSelected) KeyAccentCyan else ObsidianSurfaceElevated)
          .border(
            width = 1.dp,
            color = if (isSelected) KeyAccentCyan else ObsidianCardBorder,
            shape = RoundedCornerShape(7.dp),
          )
          .clickable { onOrderSelected(glyph) }
          .padding(horizontal = 11.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
      ) {
        Text(
          text = glyph,
          color = if (isSelected) Color(0xFF061523) else KeyVowelBlue,
          fontFamily = NotoEthiopicFontFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = metrics.predictionTextSizeSp * 1.1f,
        )
      }
    }
  }
}

@Composable
private fun LongPressOrdersPopup(
  key: KeyboardKey,
  onSelect: (String) -> Unit,
  onDismiss: () -> Unit,
) {
  Surface(
    color = ObsidianSurfaceElevated,
    shape = RoundedCornerShape(12.dp),
    tonalElevation = 8.dp,
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, KeyAccentCyan.copy(alpha = 0.45f), RoundedCornerShape(12.dp)),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 8.dp, vertical = 6.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      LazyRow(
        modifier = Modifier.weight(1f),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        items(key.longPressOptions) { option ->
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(KeySurfaceDefault)
              .clickable { onSelect(option) }
              .padding(horizontal = 12.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = option,
              color = KeyTextPrimary,
              fontFamily = NotoEthiopicFontFamily,
              fontSize = 18.sp,
              fontWeight = FontWeight.Medium,
            )
          }
        }
      }
      IconButton(
        onClick = onDismiss,
        modifier = Modifier.size(32.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.Close,
          contentDescription = "Close popup",
          tint = KeyTextHint,
          modifier = Modifier.size(16.dp),
        )
      }
    }
  }
}

@Composable
private fun SplitHingeDivider(
  widthDp: androidx.compose.ui.unit.Dp,
  heightDp: androidx.compose.ui.unit.Dp,
  showGlowIndicator: Boolean,
) {
  Box(
    modifier = Modifier
      .width(widthDp)
      .height(heightDp),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier = Modifier
        .width(2.dp)
        .fillMaxHeight(0.76f)
        .background(
          Brush.verticalGradient(
            listOf(
              Color.Transparent,
              if (showGlowIndicator) KeyAccentCyan.copy(alpha = 0.55f) else KeyDividerHinge,
              Color.Transparent,
            ),
          ),
        ),
    )
    if (showGlowIndicator) {
      Box(
        modifier = Modifier
          .size(6.dp)
          .clip(CircleShape)
          .background(KeyAccentCyan.copy(alpha = 0.65f)),
      )
    }
  }
}

@Composable
private fun KeyboardKeyCap(
  key: KeyboardKey,
  isShifted: Boolean,
  showHints: Boolean,
  metrics: KeyboardLayoutMetrics,
  onTap: () -> Unit,
  onLongPress: () -> Unit,
  onSpaceSwipeLanguage: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var isPressed by remember { mutableStateOf(false) }
  val coroutineScope = rememberCoroutineScope()
  val currentOnTap by rememberUpdatedState(onTap)
  val currentOnLongPress by rememberUpdatedState(onLongPress)
  val currentOnSpaceSwipe by rememberUpdatedState(onSpaceSwipeLanguage)
  val currentLongPressOptions by rememberUpdatedState(key.longPressOptions)
  val currentKind by rememberUpdatedState(key.kind)

  val bgColor = when {
    isPressed -> KeySurfacePressed
    key.kind == KeyKind.SHIFT && isShifted -> KeySurfaceActiveShift
    key.kind == KeyKind.ENTER -> KeySurfaceEnter
    key.kind == KeyKind.SHIFT ||
      key.kind == KeyKind.BACKSPACE ||
      key.kind == KeyKind.SYMBOLS_TOGGLE ||
      key.kind == KeyKind.LANGUAGE_SWITCH -> KeySurfaceSpecial
    else -> KeySurfaceDefault
  }

  val textColor = when {
    key.kind == KeyKind.SHIFT && isShifted -> Color(0xFF061523)
    key.kind == KeyKind.VOWEL_MODIFIER || key.kind == KeyKind.PUNCTUATION_BLUE -> KeyVowelBlue
    else -> KeyTextPrimary
  }

  val spaceCd = if (key.kind == KeyKind.SPACE) stringResource(R.string.space_cd) else null

  Box(
    modifier = modifier
      .height(metrics.keyHeightDp)
      .graphicsLayer {
        val scale = if (isPressed) 0.95f else 1f
        scaleX = scale
        scaleY = scale
      }
      .clip(RoundedCornerShape(8.dp))
      .background(bgColor)
      .border(
        width = 0.5.dp,
        color = if (isPressed) KeyAccentCyan.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.06f),
        shape = RoundedCornerShape(8.dp),
      )
      .semantics {
        if (spaceCd != null) contentDescription = spaceCd
        onClick {
          currentOnTap()
          true
        }
      }
      .pointerInput(key.id) {
        val swipeThresholdPx = 42.dp.toPx()
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          isPressed = true

          try {
            when (currentKind) {
              KeyKind.BACKSPACE -> {
                // Fire immediately on touch-down and auto-repeat smoothly with acceleration
                currentOnTap()
                val repeatJob = coroutineScope.launch {
                  delay(290L)
                  var repeatCount = 0
                  while (true) {
                    currentOnTap()
                    repeatCount++
                    delay(if (repeatCount > 10) 28L else 46L)
                  }
                }
                try {
                  waitForUpOrCancellation(PointerEventPass.Main)
                } finally {
                  repeatJob.cancel()
                }
              }

              KeyKind.SPACE -> {
                var swiped = false
                var totalDx = 0f
                var lastX = down.position.x
                var liftedCleanly = false

                while (true) {
                  val event = awaitPointerEvent(PointerEventPass.Main)
                  val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                  if (change == null || !change.pressed) {
                    liftedCleanly = change != null && !change.isConsumed
                    break
                  }
                  val dx = change.position.x - lastX
                  lastX = change.position.x
                  totalDx += dx
                  if (!swiped && kotlin.math.abs(totalDx) >= swipeThresholdPx) {
                    swiped = true
                    change.consume()
                    currentOnSpaceSwipe()
                  }
                }

                if (!swiped && liftedCleanly) {
                  currentOnTap()
                }
              }

              else -> {
                val supportsLongPress =
                  currentLongPressOptions.isNotEmpty() || currentKind == KeyKind.LANGUAGE_SWITCH
                if (supportsLongPress) {
                  var cancelledEarly = false
                  val up = withTimeoutOrNull(330L) {
                    val result = waitForUpOrCancellation(PointerEventPass.Main)
                    if (result == null) cancelledEarly = true
                    result
                  }
                  if (up != null) {
                    currentOnTap()
                  } else if (!cancelledEarly) {
                    currentOnLongPress()
                    waitForUpOrCancellation(PointerEventPass.Main)
                  }
                } else {
                  val up = waitForUpOrCancellation(PointerEventPass.Main)
                  if (up != null) {
                    currentOnTap()
                  }
                }
              }
            }
          } finally {
            isPressed = false
          }
        }
      }
      .testTag(key.id),
  ) {
    if (showHints && key.secondaryHintTopLeft != null) {
      Text(
        text = key.secondaryHintTopLeft,
        color = KeyTextHint,
        fontSize = metrics.hintTextSizeSp,
        modifier = Modifier
          .align(Alignment.TopStart)
          .padding(start = 5.dp, top = 2.dp),
      )
    }

    if (showHints && key.hintLabel != null) {
      Text(
        text = key.hintLabel,
        color = KeyTextHint,
        fontFamily = SpaceGroteskFontFamily,
        fontSize = metrics.hintTextSizeSp,
        maxLines = 1,
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(end = 5.dp, top = 2.dp),
      )
    }

    when (key.kind) {
      KeyKind.SHIFT -> {
        Icon(
          imageVector = Icons.Rounded.ArrowUpward,
          contentDescription = stringResource(R.string.shift_cd),
          tint = textColor,
          modifier = Modifier
            .align(Alignment.Center)
            .size(21.dp),
        )
      }

      KeyKind.BACKSPACE -> {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.Backspace,
          contentDescription = stringResource(R.string.backspace_cd),
          tint = textColor,
          modifier = Modifier
            .align(Alignment.Center)
            .size(20.dp),
        )
      }

      KeyKind.ENTER -> {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.KeyboardReturn,
          contentDescription = stringResource(R.string.enter_cd),
          tint = KeyAccentCyan,
          modifier = Modifier
            .align(Alignment.Center)
            .size(21.dp),
        )
      }

      KeyKind.SPACE -> {
        Text(
          text = key.primaryLabel,
          color = KeyTextHint,
          fontFamily = NotoEthiopicFontFamily,
          fontSize = 13.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier
            .align(Alignment.Center)
            .padding(horizontal = 6.dp),
        )
      }

      KeyKind.LANGUAGE_SWITCH -> {
        Text(
          text = key.primaryLabel,
          color = textColor,
          fontFamily = NotoEthiopicFontFamily,
          fontSize = 11.sp,
          lineHeight = 12.sp,
          textAlign = TextAlign.Center,
          fontWeight = FontWeight.SemiBold,
          modifier = Modifier.align(Alignment.Center),
        )
      }

      KeyKind.SYMBOLS_TOGGLE -> {
        Text(
          text = key.primaryLabel,
          color = KeyTextPrimary,
          fontFamily = NotoEthiopicFontFamily,
          fontSize = 14.sp,
          fontWeight = FontWeight.Medium,
          modifier = Modifier.align(Alignment.Center),
        )
      }

      else -> {
        Text(
          text = key.primaryLabel,
          color = textColor,
          fontFamily = NotoEthiopicFontFamily,
          fontSize = metrics.primaryTextSizeSp,
          fontWeight = FontWeight.Normal,
          maxLines = 1,
          modifier = Modifier.align(Alignment.Center),
        )
      }
    }
  }
}
