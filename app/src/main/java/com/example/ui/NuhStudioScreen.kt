package com.example.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VerticalSplit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.keyboard.HapticStrength
import com.example.keyboard.KeyHeightPreference
import com.example.keyboard.KeyboardPreferencesState
import com.example.keyboard.NuhHapticFeedbackHelper
import com.example.keyboard.NuhKeyboardView
import com.example.keyboard.ResponsiveKeyboardLayoutManager
import com.example.keyboard.SplitModePreference
import com.example.keyboard.TextSizePreset
import com.example.prediction.LearnedWordEntity
import com.example.ui.theme.CustomThemePreset
import com.example.ui.theme.KeyboardThemeEngine
import com.example.ui.theme.KeyboardThemeMode
import com.example.ui.theme.LocalNuhTheme
import com.example.ui.theme.NotoEthiopicFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import kotlinx.coroutines.awaitCancellation

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NuhStudioScreen(
  viewModel: NuhStudioViewModel,
  onOpenSystemSettings: () -> Unit,
  onOpenImePicker: () -> Unit,
) {
  val scratchpad by viewModel.scratchpad.collectAsStateWithLifecycle()
  val posture by viewModel.foldablePosture.collectAsStateWithLifecycle()
  val imeStatus by viewModel.imeStatus.collectAsStateWithLifecycle()
  val prefs by viewModel.preferencesState.collectAsStateWithLifecycle()
  val showSettingsSheet by viewModel.showSettingsSheet.collectAsStateWithLifecycle()
  val useSystemIme by viewModel.useSystemImeInScratchpad.collectAsStateWithLifecycle()
  val keyboardUiState by viewModel.keyboardController.uiState.collectAsStateWithLifecycle()
  val topLearnedWords by viewModel.topLearnedWords.collectAsStateWithLifecycle()
  val learnedWordCount by viewModel.learnedWordCount.collectAsStateWithLifecycle()
  val clipboardItems by viewModel.clipboardItems.collectAsStateWithLifecycle()
  val speechState by viewModel.speechState.collectAsStateWithLifecycle()
  val requestMicPermissionEvent by viewModel.requestMicPermissionEvent.collectAsStateWithLifecycle()
  val clipboardManager = LocalClipboardManager.current
  val theme = LocalNuhTheme.current

  val micPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    viewModel.onMicPermissionResult(granted)
  }

  LaunchedEffect(requestMicPermissionEvent) {
    if (requestMicPermissionEvent) {
      viewModel.consumeRequestMicPermissionEvent()
      micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }
  }

  Scaffold(
    containerColor = theme.studioBgMid,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
  ) { innerPadding ->
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .background(
          Brush.verticalGradient(
            listOf(theme.studioBgTop, theme.studioBgMid, theme.studioBgBottom),
          ),
        ),
    ) {
      val isWide = maxWidth >= 600.dp
      val resolvedMetrics = remember(maxWidth, posture, prefs) {
        ResponsiveKeyboardLayoutManager.computeMetrics(
          availableWidthDp = maxWidth.value,
          hasFoldingFeature = posture.hasFoldingFeature,
          detectedHingeWidthDp = posture.hingeWidthDp,
          preferences = prefs,
        )
      }

      Column(
        modifier = Modifier
          .fillMaxSize()
          .statusBarsPadding(),
      ) {
        // Upper workspace (scrollable so keyboard never gets squeezed)
        Column(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          StudioHeader(
            posture = posture,
            isSplitActive = resolvedMetrics.isSplitMode,
            currentTextSize = prefs.textSizePreset,
            currentThemeMode = prefs.themeMode,
            onSelectTextSize = viewModel::setTextSizePreset,
            onSelectThemeMode = viewModel::setThemeMode,
            onApplyCustomPreset = viewModel::applyCustomThemePreset,
            onOpenSettings = { viewModel.setShowSettingsSheet(true) },
          )

          if (isWide) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              ImeActivationCard(
                imeStatus = imeStatus,
                onEnableClick = onOpenSystemSettings,
                onSelectClick = onOpenImePicker,
                modifier = Modifier.weight(1f),
              )
              SplitModeControlCard(
                prefs = prefs,
                isSplitActive = resolvedMetrics.isSplitMode,
                hingeGapDp = resolvedMetrics.hingeGapDp.value,
                onSelectSplitMode = viewModel::setSplitPreference,
                onChangeSplitGap = viewModel::setCustomSplitGap,
                modifier = Modifier.weight(1.1f),
              )
            }
          } else {
            ImeActivationCard(
              imeStatus = imeStatus,
              onEnableClick = onOpenSystemSettings,
              onSelectClick = onOpenImePicker,
              modifier = Modifier.fillMaxWidth(),
            )
            SplitModeControlCard(
              prefs = prefs,
              isSplitActive = resolvedMetrics.isSplitMode,
              hingeGapDp = resolvedMetrics.hingeGapDp.value,
              onSelectSplitMode = viewModel::setSplitPreference,
              onChangeSplitGap = viewModel::setCustomSplitGap,
              modifier = Modifier.fillMaxWidth(),
            )
          }

          ScratchpadCard(
            value = scratchpad,
            onValueChange = viewModel::onScratchpadValueChanged,
            padFontSp = prefs.textSizePreset.padFontSp,
            activeOrderInfo = keyboardUiState.activeFamily?.let { fam ->
              "${fam.baseGlyph} → ${keyboardUiState.activeGlyph ?: fam.baseGlyph}"
            },
            topLearnedWords = topLearnedWords,
            learnedWordCount = learnedWordCount,
            suppressSystemIme = !useSystemIme,
            useSystemIme = useSystemIme,
            onToggleSystemIme = { viewModel.setUseSystemImeInScratchpad(!useSystemIme) },
            onCopy = {
              if (scratchpad.text.isNotEmpty()) {
                clipboardManager.setText(AnnotatedString(scratchpad.text))
                viewModel.recordClipboardText(scratchpad.text)
              }
            },
            onClear = viewModel::clearScratchpad,
          )
        }

        // Embedded Live Nuh Keyboard at the bottom (hidden only if testing system IME)
        AnimatedVisibility(visible = !useSystemIme) {
          Surface(
            color = theme.keyboardBackdrop,
            tonalElevation = 6.dp,
            modifier = Modifier
              .fillMaxWidth()
              .navigationBarsPadding(),
          ) {
            NuhKeyboardView(
              controller = viewModel.keyboardController,
              preferences = prefs,
              clipboardItems = clipboardItems,
              speechState = speechState,
              hasFoldingFeature = posture.hasFoldingFeature,
              detectedHingeWidthDp = posture.hingeWidthDp,
              onToggleSplitPreference = {
                viewModel.toggleSplitPreferenceQuick(resolvedMetrics.isSplitMode)
              },
              onSelectTextSizePreset = viewModel::setTextSizePreset,
              onSyncClipboard = viewModel::syncClipboard,
              onTogglePinClipboard = viewModel::togglePinClipboardItem,
              onDeleteClipboard = viewModel::deleteClipboardItem,
              onClearClipboard = viewModel::clearClipboardHistory,
              onToggleVoiceTyping = viewModel::toggleVoiceTyping,
              onCancelVoiceTyping = viewModel::cancelVoiceTyping,
              onSelectVoiceLanguage = viewModel::selectVoiceLanguage,
              onRequestMicPermission = {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
              },
              onOpenSettings = { viewModel.setShowSettingsSheet(true) },
              modifier = Modifier.fillMaxWidth(),
            )
          }
        }
      }
    }

    if (showSettingsSheet) {
      KeyboardSettingsSheet(
        prefs = prefs,
        topLearnedWords = topLearnedWords,
        learnedWordCount = learnedWordCount,
        onDismiss = { viewModel.setShowSettingsSheet(false) },
        onSelectThemeMode = viewModel::setThemeMode,
        onApplyCustomPreset = viewModel::applyCustomThemePreset,
        onSelectCustomAccent = viewModel::setCustomAccentColor,
        onSelectCustomKeyTint = viewModel::setCustomKeyTintColor,
        onSelectCustomDarkBase = viewModel::setCustomDarkBase,
        onSelectSplitMode = viewModel::setSplitPreference,
        onSelectKeyHeight = viewModel::setKeyHeightPreference,
        onSelectTextSize = viewModel::setTextSizePreset,
        onChangeSplitGap = viewModel::setCustomSplitGap,
        onToggleHints = viewModel::setShowLatinHints,
        onToggleHaptics = viewModel::setHapticFeedback,
        onSelectHapticStrength = viewModel::setHapticStrength,
        onTogglePredictions = viewModel::setWordPredictionsEnabled,
        onToggleAutoCorrection = viewModel::setAutoCorrectionEnabled,
        onToggleLearnWords = viewModel::setLearnWordsEnabled,
        onForgetWord = viewModel::forgetLearnedWord,
        onResetLearnedWords = viewModel::resetLearnedVocabulary,
      )
    }
  }
}

@Composable
private fun StudioHeader(
  posture: FoldablePostureState,
  isSplitActive: Boolean,
  currentTextSize: TextSizePreset,
  currentThemeMode: KeyboardThemeMode,
  onSelectTextSize: (TextSizePreset) -> Unit,
  onSelectThemeMode: (KeyboardThemeMode) -> Unit,
  onApplyCustomPreset: (CustomThemePreset) -> Unit,
  onOpenSettings: () -> Unit,
) {
  val theme = LocalNuhTheme.current
  var showTextMenu by remember { mutableStateOf(false) }
  var showThemeMenu by remember { mutableStateOf(false) }

  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Text(
          text = "ኑህ ኪቦርድ",
          color = theme.accentColor,
          fontFamily = NotoEthiopicFontFamily,
          fontWeight = FontWeight.Bold,
          fontSize = 22.sp,
        )
        Text(
          text = "Nuh Keyboard",
          color = theme.textPrimary,
          fontFamily = SpaceGroteskFontFamily,
          fontWeight = FontWeight.Bold,
          fontSize = 20.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(modifier = Modifier.height(4.dp))
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        PostureChip(
          label = posture.postureLabel,
          highlight = posture.hasFoldingFeature,
        )
        PostureChip(
          label = if (isSplitActive) "Split View Active" else "Standard View",
          highlight = isSplitActive,
        )
      }
    }

    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Box {
        IconButton(
          onClick = { showThemeMenu = true },
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(theme.studioSurfaceElevated)
            .testTag("studio_theme_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Palette,
            contentDescription = stringResource(R.string.theme_cd),
            tint = theme.accentColor,
          )
        }

        DropdownMenu(
          expanded = showThemeMenu,
          onDismissRequest = { showThemeMenu = false },
          containerColor = theme.studioSurfaceElevated,
        ) {
          KeyboardThemeMode.entries.forEach { mode ->
            val selected = mode == currentThemeMode
            DropdownMenuItem(
              text = {
                Text(
                  text = "${mode.label} Theme",
                  color = if (selected) theme.accentColor else theme.textPrimary,
                  fontFamily = SpaceGroteskFontFamily,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                  fontSize = 14.sp,
                )
              },
              trailingIcon = if (selected) {
                {
                  Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = theme.accentColor,
                    modifier = Modifier.size(18.dp),
                  )
                }
              } else {
                null
              },
              onClick = {
                showThemeMenu = false
                onSelectThemeMode(mode)
              },
              modifier = Modifier.testTag("theme_mode_${mode.name}"),
            )
          }

          HorizontalDivider(color = theme.studioBorder)

          KeyboardThemeEngine.customPresets.forEach { preset ->
            DropdownMenuItem(
              text = {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Box(
                    modifier = Modifier
                      .size(12.dp)
                      .clip(CircleShape)
                      .background(Color(preset.accentArgb)),
                  )
                  Text(
                    text = preset.name,
                    color = theme.textPrimary,
                    fontFamily = SpaceGroteskFontFamily,
                    fontSize = 13.sp,
                  )
                }
              },
              onClick = {
                showThemeMenu = false
                onApplyCustomPreset(preset)
              },
              modifier = Modifier.testTag("theme_preset_${preset.id}"),
            )
          }
        }
      }

      Box {
        IconButton(
          onClick = { showTextMenu = true },
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(theme.studioSurfaceElevated)
            .testTag("studio_text_size_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.FormatSize,
            contentDescription = stringResource(R.string.text_size_cd),
            tint = theme.accentColor,
          )
        }

        DropdownMenu(
          expanded = showTextMenu,
          onDismissRequest = { showTextMenu = false },
          containerColor = theme.studioSurfaceElevated,
        ) {
          TextSizePreset.entries.forEach { preset ->
            val selected = preset == currentTextSize
            DropdownMenuItem(
              text = {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                  Text(
                    text = "${preset.label} (${preset.shortLabel})",
                    color = if (selected) theme.accentColor else theme.textPrimary,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    fontSize = 14.sp,
                  )
                  Text(
                    text = "አማ",
                    color = theme.keyVowelAccent,
                    fontFamily = NotoEthiopicFontFamily,
                    fontSize = preset.padFontSp.sp,
                  )
                }
              },
              trailingIcon = if (selected) {
                {
                  Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = theme.accentColor,
                    modifier = Modifier.size(18.dp),
                  )
                }
              } else {
                null
              },
              onClick = {
                showTextMenu = false
                onSelectTextSize(preset)
              },
              modifier = Modifier.testTag("studio_text_size_${preset.name}"),
            )
          }
        }
      }

      IconButton(
        onClick = onOpenSettings,
        modifier = Modifier
          .size(48.dp)
          .clip(CircleShape)
          .background(theme.studioSurfaceElevated)
          .testTag("studio_settings_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Tune,
          contentDescription = stringResource(R.string.settings_cd),
          tint = theme.textPrimary,
        )
      }
    }
  }
}

@Composable
private fun PostureChip(
  label: String,
  highlight: Boolean,
) {
  val theme = LocalNuhTheme.current
  Box(
    modifier = Modifier
      .clip(RoundedCornerShape(999.dp))
      .background(
        if (highlight) theme.accentColor.copy(alpha = 0.14f) else theme.studioSurfaceElevated,
      )
      .border(
        width = 1.dp,
        color = if (highlight) theme.accentColor.copy(alpha = 0.45f) else theme.studioBorder,
        shape = RoundedCornerShape(999.dp),
      )
      .padding(horizontal = 10.dp, vertical = 4.dp),
  ) {
    Text(
      text = label,
      color = if (highlight) theme.accentColor else theme.textSecondary,
      fontFamily = SpaceGroteskFontFamily,
      fontWeight = FontWeight.Medium,
      fontSize = 11.sp,
    )
  }
}

@Composable
private fun ImeActivationCard(
  imeStatus: ImeRegistrationStatus,
  onEnableClick: () -> Unit,
  onSelectClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val theme = LocalNuhTheme.current
  Surface(
    color = theme.studioSurface,
    shape = RoundedCornerShape(16.dp),
    modifier = modifier.border(1.dp, theme.studioBorder, RoundedCornerShape(16.dp)),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = if (imeStatus.isDefaultIme) Icons.Rounded.CheckCircle else Icons.Rounded.Keyboard,
          contentDescription = null,
          tint = when {
            imeStatus.isDefaultIme -> theme.statusSuccess
            imeStatus.isEnabledInSettings -> theme.accentColor
            else -> theme.statusWarning
          },
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = when {
            imeStatus.isDefaultIme -> stringResource(R.string.status_active)
            imeStatus.isEnabledInSettings -> stringResource(R.string.status_enabled)
            else -> stringResource(R.string.status_not_enabled)
          },
          color = theme.textPrimary,
          fontFamily = SpaceGroteskFontFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 14.sp,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = onEnableClick,
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 44.dp)
            .testTag("enable_ime_button"),
          shape = RoundedCornerShape(10.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Settings,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.enable_keyboard_action),
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        Button(
          onClick = onSelectClick,
          enabled = imeStatus.isEnabledInSettings,
          colors = ButtonDefaults.buttonColors(
            containerColor = theme.accentColor,
            contentColor = theme.onAccentColor,
          ),
          modifier = Modifier
            .weight(1f)
            .heightIn(min = 44.dp)
            .testTag("select_ime_button"),
          shape = RoundedCornerShape(10.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.SwapHoriz,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = stringResource(R.string.switch_keyboard_action),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
private fun SplitModeControlCard(
  prefs: KeyboardPreferencesState,
  isSplitActive: Boolean,
  hingeGapDp: Float,
  onSelectSplitMode: (SplitModePreference) -> Unit,
  onChangeSplitGap: (Float) -> Unit,
  modifier: Modifier = Modifier,
) {
  val theme = LocalNuhTheme.current
  Surface(
    color = theme.studioSurface,
    shape = RoundedCornerShape(16.dp),
    modifier = modifier.border(1.dp, theme.studioBorder, RoundedCornerShape(16.dp)),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.VerticalSplit,
            contentDescription = null,
            tint = theme.accentColor,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = "Foldable Split Layout",
            color = theme.textPrimary,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
          )
        }
        if (isSplitActive) {
          Text(
            text = "${hingeGapDp.toInt()}dp gap",
            color = theme.keyVowelAccent,
            fontFamily = SpaceGroteskFontFamily,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        val options = listOf(
          SplitModePreference.AUTO to "Auto",
          SplitModePreference.ALWAYS_SPLIT to "Split",
          SplitModePreference.ALWAYS_STANDARD to "Single",
        )
        options.forEach { (mode, title) ->
          val selected = prefs.splitPreference == mode
          Box(
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(10.dp))
              .background(if (selected) theme.accentColor else theme.studioSurfaceElevated)
              .border(
                width = 1.dp,
                color = if (selected) theme.accentColor else theme.studioBorder,
                shape = RoundedCornerShape(10.dp),
              )
              .clickable { onSelectSplitMode(mode) }
              .testTag("split_mode_${mode.name}")
              .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = title,
              color = if (selected) theme.onAccentColor else theme.textPrimary,
              fontFamily = SpaceGroteskFontFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 12.sp,
            )
          }
        }
      }

      AnimatedVisibility(visible = isSplitActive) {
        Column {
          Slider(
            value = prefs.customSplitGapDp,
            onValueChange = onChangeSplitGap,
            valueRange = 24f..136f,
            colors = SliderDefaults.colors(
              thumbColor = theme.accentColor,
              activeTrackColor = theme.accentColor,
              inactiveTrackColor = theme.studioSurfaceElevated,
            ),
            modifier = Modifier.testTag("split_gap_slider"),
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun ScratchpadCard(
  value: TextFieldValue,
  onValueChange: (TextFieldValue) -> Unit,
  padFontSp: Float,
  activeOrderInfo: String?,
  topLearnedWords: List<LearnedWordEntity>,
  learnedWordCount: Int,
  suppressSystemIme: Boolean,
  useSystemIme: Boolean,
  onToggleSystemIme: () -> Unit,
  onCopy: () -> Unit,
  onClear: () -> Unit,
) {
  val theme = LocalNuhTheme.current
  Surface(
    color = theme.studioSurface,
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, theme.studioBorder, RoundedCornerShape(16.dp)),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Text(
            text = "Live Typing Pad",
            color = theme.textPrimary,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
          )
          if (activeOrderInfo != null) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(theme.accentColor.copy(alpha = 0.16f))
                .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
              Text(
                text = activeOrderInfo,
                color = theme.accentColor,
                fontFamily = NotoEthiopicFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
              )
            }
          } else if (learnedWordCount > 0) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(theme.studioSurfaceElevated)
                .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
              Text(
                text = "$learnedWordCount learned",
                color = theme.keyVowelAccent,
                fontFamily = SpaceGroteskFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
              )
            }
          }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(if (useSystemIme) theme.accentColor.copy(alpha = 0.18f) else theme.studioSurfaceElevated)
              .clickable(onClick = onToggleSystemIme)
              .padding(horizontal = 8.dp, vertical = 6.dp),
          ) {
            Text(
              text = if (useSystemIme) "System IME" else "Built-in Pad",
              color = if (useSystemIme) theme.accentColor else theme.textSecondary,
              fontFamily = SpaceGroteskFontFamily,
              fontSize = 11.sp,
              fontWeight = FontWeight.Medium,
            )
          }
          IconButton(
            onClick = onCopy,
            modifier = Modifier
              .size(48.dp)
              .testTag("copy_scratchpad_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.ContentCopy,
              contentDescription = stringResource(R.string.copy_text_cd),
              tint = theme.textSecondary,
              modifier = Modifier.size(18.dp),
            )
          }
          IconButton(
            onClick = onClear,
            modifier = Modifier
              .size(48.dp)
              .testTag("clear_scratchpad_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.DeleteOutline,
              contentDescription = stringResource(R.string.clear_text_cd),
              tint = theme.textSecondary,
              modifier = Modifier.size(19.dp),
            )
          }
        }
      }

      val fieldBox: @Composable () -> Unit = {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 90.dp, max = 150.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(theme.studioBgMid)
            .border(1.dp, theme.studioBorder, RoundedCornerShape(12.dp))
            .padding(12.dp),
        ) {
          if (value.text.isEmpty()) {
            Text(
              text = stringResource(R.string.playground_placeholder),
              color = theme.textSecondary.copy(alpha = 0.65f),
              fontFamily = NotoEthiopicFontFamily,
              fontSize = (padFontSp - 2f).coerceAtLeast(13f).sp,
            )
          }
          BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = TextStyle(
              color = theme.textPrimary,
              fontFamily = NotoEthiopicFontFamily,
              fontSize = padFontSp.sp,
              lineHeight = (padFontSp * 1.45f).sp,
            ),
            cursorBrush = SolidColor(theme.accentColor),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("playground_text_field"),
          )
        }
      }

      if (suppressSystemIme) {
        InterceptPlatformTextInput(
          interceptor = { _, _ -> awaitCancellation() },
          content = fieldBox,
        )
      } else {
        fieldBox()
      }

      AnimatedVisibility(visible = topLearnedWords.isNotEmpty()) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = theme.accentColor,
            modifier = Modifier.size(14.dp),
          )
          LazyRow(
            modifier = Modifier.weight(1f),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            items(topLearnedWords.take(10), key = { it.word }) { item ->
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(999.dp))
                  .background(theme.studioSurfaceElevated)
                  .border(1.dp, theme.studioBorder, RoundedCornerShape(999.dp))
                  .padding(horizontal = 9.dp, vertical = 3.dp),
              ) {
                Text(
                  text = "${item.word} ×${item.userFrequency}",
                  color = theme.textSecondary,
                  fontFamily = NotoEthiopicFontFamily,
                  fontSize = 11.sp,
                )
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KeyboardSettingsSheet(
  prefs: KeyboardPreferencesState,
  topLearnedWords: List<LearnedWordEntity>,
  learnedWordCount: Int,
  onDismiss: () -> Unit,
  onSelectThemeMode: (KeyboardThemeMode) -> Unit,
  onApplyCustomPreset: (CustomThemePreset) -> Unit,
  onSelectCustomAccent: (Long) -> Unit,
  onSelectCustomKeyTint: (Long) -> Unit,
  onSelectCustomDarkBase: (Boolean) -> Unit,
  onSelectSplitMode: (SplitModePreference) -> Unit,
  onSelectKeyHeight: (KeyHeightPreference) -> Unit,
  onSelectTextSize: (TextSizePreset) -> Unit,
  onChangeSplitGap: (Float) -> Unit,
  onToggleHints: (Boolean) -> Unit,
  onToggleHaptics: (Boolean) -> Unit,
  onSelectHapticStrength: (HapticStrength) -> Unit,
  onTogglePredictions: (Boolean) -> Unit,
  onToggleAutoCorrection: (Boolean) -> Unit,
  onToggleLearnWords: (Boolean) -> Unit,
  onForgetWord: (LearnedWordEntity) -> Unit,
  onResetLearnedWords: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val view = LocalView.current
  val theme = LocalNuhTheme.current
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = theme.studioSurface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .padding(bottom = 28.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      Text(
        text = "Nuh Keyboard Preferences",
        color = theme.textPrimary,
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
      )

      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Keyboard Theme Engine",
          color = theme.textSecondary,
          fontFamily = SpaceGroteskFontFamily,
          fontSize = 13.sp,
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          KeyboardThemeMode.entries.forEach { mode ->
            val selected = prefs.themeMode == mode
            Box(
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(if (selected) theme.accentColor else theme.studioSurfaceElevated)
                .border(
                  width = 1.dp,
                  color = if (selected) theme.accentColor else theme.studioBorder,
                  shape = RoundedCornerShape(10.dp),
                )
                .clickable { onSelectThemeMode(mode) }
                .testTag("settings_theme_${mode.name}")
                .padding(vertical = 11.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = mode.label,
                color = if (selected) theme.onAccentColor else theme.textPrimary,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
              )
            }
          }
        }

        AnimatedVisibility(visible = prefs.themeMode == KeyboardThemeMode.CUSTOM) {
          Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            LazyRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              items(KeyboardThemeEngine.customPresets, key = { it.id }) { preset ->
                val isPresetSelected =
                  prefs.customAccentArgb == preset.accentArgb &&
                    prefs.customKeyTintArgb == preset.keyTintArgb &&
                    prefs.customDarkBase == preset.isDarkBase
                Row(
                  modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                      if (isPresetSelected) {
                        theme.accentColor.copy(alpha = 0.16f)
                      } else {
                        theme.studioSurfaceElevated
                      },
                    )
                    .border(
                      width = 1.dp,
                      color = if (isPresetSelected) theme.accentColor else theme.studioBorder,
                      shape = RoundedCornerShape(10.dp),
                    )
                    .clickable { onApplyCustomPreset(preset) }
                    .testTag("custom_preset_${preset.id}")
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Box(
                    modifier = Modifier
                      .size(12.dp)
                      .clip(CircleShape)
                      .background(Color(preset.accentArgb)),
                  )
                  Text(
                    text = preset.name,
                    color = theme.textPrimary,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = if (isPresetSelected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 12.sp,
                  )
                }
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              val bases = listOf(true to "Dark Surface", false to "Light Surface")
              bases.forEach { (isDarkBase, title) ->
                val selected = prefs.customDarkBase == isDarkBase
                Box(
                  modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (selected) theme.accentColor else theme.studioSurfaceElevated)
                    .border(
                      width = 1.dp,
                      color = if (selected) theme.accentColor else theme.studioBorder,
                      shape = RoundedCornerShape(10.dp),
                    )
                    .clickable { onSelectCustomDarkBase(isDarkBase) }
                    .testTag(if (isDarkBase) "custom_base_dark" else "custom_base_light")
                    .padding(vertical = 9.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = title,
                    color = if (selected) theme.onAccentColor else theme.textPrimary,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                  )
                }
              }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = "Accent Color",
                color = theme.textSecondary,
                fontFamily = SpaceGroteskFontFamily,
                fontSize = 12.sp,
              )
              LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                items(KeyboardThemeEngine.customAccentSwatches, key = { it.name }) { swatch ->
                  val selected = prefs.customAccentArgb == swatch.argb
                  Box(
                    modifier = Modifier
                      .size(38.dp)
                      .clip(CircleShape)
                      .background(Color(swatch.argb))
                      .border(
                        width = if (selected) 3.dp else 1.dp,
                        color = if (selected) theme.textPrimary else theme.studioBorder,
                        shape = CircleShape,
                      )
                      .clickable { onSelectCustomAccent(swatch.argb) }
                      .testTag("custom_accent_${swatch.name}"),
                    contentAlignment = Alignment.Center,
                  ) {
                    if (selected) {
                      Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = swatch.name,
                        tint = theme.onAccentColor,
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                }
              }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
              Text(
                text = "Key Cap Tint",
                color = theme.textSecondary,
                fontFamily = SpaceGroteskFontFamily,
                fontSize = 12.sp,
              )
              val tintSwatches = if (prefs.customDarkBase) {
                KeyboardThemeEngine.customKeyTintSwatchesDark
              } else {
                KeyboardThemeEngine.customKeyTintSwatchesLight
              }
              LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                items(tintSwatches, key = { it.name }) { swatch ->
                  val selected = prefs.customKeyTintArgb == swatch.argb
                  Box(
                    modifier = Modifier
                      .size(38.dp)
                      .clip(RoundedCornerShape(10.dp))
                      .background(Color(swatch.argb))
                      .border(
                        width = if (selected) 2.5.dp else 1.dp,
                        color = if (selected) theme.accentColor else theme.studioBorder,
                        shape = RoundedCornerShape(10.dp),
                      )
                      .clickable { onSelectCustomKeyTint(swatch.argb) }
                      .testTag("custom_tint_${swatch.name}"),
                    contentAlignment = Alignment.Center,
                  ) {
                    if (selected) {
                      Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = swatch.name,
                        tint = if (prefs.customDarkBase) Color.White else Color(0xFF0F172A),
                        modifier = Modifier.size(18.dp),
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }

      HorizontalDivider(color = theme.studioBorder)

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Split-Screen Posture",
          color = theme.textSecondary,
          fontFamily = SpaceGroteskFontFamily,
          fontSize = 13.sp,
        )
        SplitModePreference.entries.forEach { mode ->
          val selected = prefs.splitPreference == mode
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(if (selected) theme.accentColor.copy(alpha = 0.14f) else theme.studioSurfaceElevated)
              .border(
                width = 1.dp,
                color = if (selected) theme.accentColor else theme.studioBorder,
                shape = RoundedCornerShape(10.dp),
              )
              .clickable { onSelectSplitMode(mode) }
              .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = mode.label,
              color = theme.textPrimary,
              fontFamily = SpaceGroteskFontFamily,
              fontSize = 14.sp,
            )
            if (selected) {
              Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = theme.accentColor,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Key Height",
          color = theme.textSecondary,
          fontFamily = SpaceGroteskFontFamily,
          fontSize = 13.sp,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          KeyHeightPreference.entries.forEach { heightPref ->
            val selected = prefs.keyHeightPreference == heightPref
            Box(
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(if (selected) theme.accentColor else theme.studioSurfaceElevated)
                .clickable { onSelectKeyHeight(heightPref) }
                .padding(vertical = 11.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = heightPref.label,
                color = if (selected) theme.onAccentColor else theme.textPrimary,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
              )
            }
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Text Size (Keys & Pad)",
          color = theme.textSecondary,
          fontFamily = SpaceGroteskFontFamily,
          fontSize = 13.sp,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          TextSizePreset.entries.forEach { preset ->
            val selected = prefs.textSizePreset == preset
            Box(
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(if (selected) theme.accentColor else theme.studioSurfaceElevated)
                .clickable { onSelectTextSize(preset) }
                .testTag("settings_text_size_${preset.name}")
                .padding(vertical = 11.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = preset.shortLabel,
                color = if (selected) theme.onAccentColor else theme.textPrimary,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
              )
            }
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "Center Hinge Split Gap",
            color = theme.textSecondary,
            fontFamily = SpaceGroteskFontFamily,
            fontSize = 13.sp,
          )
          Text(
            text = "${prefs.customSplitGapDp.toInt()} dp",
            color = theme.accentColor,
            fontFamily = SpaceGroteskFontFamily,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
          )
        }
        Slider(
          value = prefs.customSplitGapDp,
          onValueChange = onChangeSplitGap,
          valueRange = 24f..136f,
          colors = SliderDefaults.colors(
            thumbColor = theme.accentColor,
            activeTrackColor = theme.accentColor,
            inactiveTrackColor = theme.studioSurfaceElevated,
          ),
        )
      }

      HorizontalDivider(color = theme.studioBorder)

      SettingToggleRow(
        title = "Word Prediction Bar",
        checked = prefs.wordPredictionsEnabled,
        onCheckedChange = onTogglePredictions,
        modifier = Modifier.testTag("toggle_word_predictions"),
      )

      SettingToggleRow(
        title = "Auto-Correction (Dictionary)",
        checked = prefs.autoCorrectionEnabled,
        onCheckedChange = onToggleAutoCorrection,
        modifier = Modifier.testTag("toggle_auto_correction"),
      )

      SettingToggleRow(
        title = "Learn Most Frequent Words",
        checked = prefs.learnWordsEnabled,
        onCheckedChange = onToggleLearnWords,
        modifier = Modifier.testTag("toggle_learn_words"),
      )

      SettingToggleRow(
        title = "Show Latin Key Hints (q, w, e...)",
        checked = prefs.showLatinHints,
        onCheckedChange = onToggleHints,
        modifier = Modifier.testTag("toggle_latin_hints"),
      )

      SettingToggleRow(
        title = "Haptic Key Feedback",
        checked = prefs.hapticFeedback,
        onCheckedChange = { enabled ->
          onToggleHaptics(enabled)
          if (enabled) {
            NuhHapticFeedbackHelper.triggerKeyPress(
              view = view,
              enabled = true,
              strength = prefs.hapticStrength,
            )
          }
        },
        modifier = Modifier.testTag("toggle_haptic_feedback"),
      )

      AnimatedVisibility(visible = prefs.hapticFeedback) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Key Press Vibration Strength",
            color = theme.textSecondary,
            fontFamily = SpaceGroteskFontFamily,
            fontSize = 12.sp,
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            HapticStrength.entries.forEach { strength ->
              val selected = prefs.hapticStrength == strength
              Box(
                modifier = Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(10.dp))
                  .background(if (selected) theme.accentColor else theme.studioSurfaceElevated)
                  .clickable {
                    onSelectHapticStrength(strength)
                    NuhHapticFeedbackHelper.triggerKeyPress(
                      view = view,
                      enabled = true,
                      strength = strength,
                    )
                  }
                  .testTag("haptic_strength_${strength.name}")
                  .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = strength.label,
                  color = if (selected) theme.onAccentColor else theme.textPrimary,
                  fontFamily = SpaceGroteskFontFamily,
                  fontWeight = FontWeight.SemiBold,
                  fontSize = 12.sp,
                )
              }
            }
          }
        }
      }

      HorizontalDivider(color = theme.studioBorder)

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "Most Frequently Used ($learnedWordCount)",
            color = theme.textSecondary,
            fontFamily = SpaceGroteskFontFamily,
            fontSize = 13.sp,
          )
          if (learnedWordCount > 0) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(theme.studioSurfaceElevated)
                .border(1.dp, theme.studioBorder, RoundedCornerShape(8.dp))
                .clickable(onClick = onResetLearnedWords)
                .testTag("reset_learned_words_button")
                .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
              Text(
                text = "Reset Learned",
                color = theme.statusWarning,
                fontFamily = SpaceGroteskFontFamily,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
              )
            }
          }
        }

        if (topLearnedWords.isEmpty()) {
          Text(
            text = "Start typing Amharic or English words — Nuh Keyboard will automatically learn your favorite words and phrases.",
            color = theme.textSecondary.copy(alpha = 0.75f),
            fontFamily = SpaceGroteskFontFamily,
            fontSize = 12.sp,
          )
        } else {
          LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(topLearnedWords, key = { it.word }) { entity ->
              Row(
                modifier = Modifier
                  .clip(RoundedCornerShape(10.dp))
                  .background(theme.studioSurfaceElevated)
                  .border(1.dp, theme.studioBorder, RoundedCornerShape(10.dp))
                  .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = "${entity.word} ×${entity.userFrequency}",
                  color = theme.textPrimary,
                  fontFamily = NotoEthiopicFontFamily,
                  fontSize = 13.sp,
                )
                IconButton(
                  onClick = { onForgetWord(entity) },
                  modifier = Modifier.size(28.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Forget ${entity.word}",
                    tint = theme.textSecondary,
                    modifier = Modifier.size(14.dp),
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SettingToggleRow(
  title: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val theme = LocalNuhTheme.current
  Row(
    modifier = modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = title,
      color = theme.textPrimary,
      fontFamily = SpaceGroteskFontFamily,
      fontSize = 14.sp,
      modifier = Modifier.weight(1f),
    )
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors = SwitchDefaults.colors(
        checkedThumbColor = theme.onAccentColor,
        checkedTrackColor = theme.accentColor,
      ),
    )
  }
}
