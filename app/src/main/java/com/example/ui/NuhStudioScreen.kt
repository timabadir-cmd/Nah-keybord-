package com.example.ui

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
import com.example.keyboard.KeyHeightPreference
import com.example.keyboard.KeyboardPreferencesState
import com.example.keyboard.NuhKeyboardView
import com.example.keyboard.ResponsiveKeyboardLayoutManager
import com.example.keyboard.SplitModePreference
import com.example.keyboard.TextSizePreset
import com.example.prediction.LearnedWordEntity
import com.example.ui.theme.KeyAccentCyan
import com.example.ui.theme.KeyVowelBlue
import com.example.ui.theme.NotoEthiopicFontFamily
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianCardBorder
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.ObsidianSurfaceElevated
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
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
  val clipboardManager = LocalClipboardManager.current

  Scaffold(
    containerColor = ObsidianBg,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
  ) { innerPadding ->
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxSize()
        .padding(innerPadding)
        .background(
          Brush.verticalGradient(
            listOf(Color(0xFF101622), ObsidianBg, Color(0xFF0A0C10)),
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
            onSelectTextSize = viewModel::setTextSizePreset,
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
              }
            },
            onClear = viewModel::clearScratchpad,
          )
        }

        // Embedded Live Nuh Keyboard at the bottom (hidden only if testing system IME)
        AnimatedVisibility(visible = !useSystemIme) {
          Surface(
            color = Color(0xFF0F1115),
            tonalElevation = 6.dp,
            modifier = Modifier
              .fillMaxWidth()
              .navigationBarsPadding(),
          ) {
            NuhKeyboardView(
              controller = viewModel.keyboardController,
              preferences = prefs,
              hasFoldingFeature = posture.hasFoldingFeature,
              detectedHingeWidthDp = posture.hingeWidthDp,
              onToggleSplitPreference = {
                viewModel.toggleSplitPreferenceQuick(resolvedMetrics.isSplitMode)
              },
              onSelectTextSizePreset = viewModel::setTextSizePreset,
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
        onSelectSplitMode = viewModel::setSplitPreference,
        onSelectKeyHeight = viewModel::setKeyHeightPreference,
        onSelectTextSize = viewModel::setTextSizePreset,
        onChangeSplitGap = viewModel::setCustomSplitGap,
        onToggleHints = viewModel::setShowLatinHints,
        onToggleHaptics = viewModel::setHapticFeedback,
        onTogglePredictions = viewModel::setWordPredictionsEnabled,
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
  onSelectTextSize: (TextSizePreset) -> Unit,
  onOpenSettings: () -> Unit,
) {
  var showTextMenu by remember { mutableStateOf(false) }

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
          color = KeyAccentCyan,
          fontFamily = NotoEthiopicFontFamily,
          fontWeight = FontWeight.Bold,
          fontSize = 22.sp,
        )
        Text(
          text = "Nuh Keyboard",
          color = TextPrimary,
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
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Box {
        IconButton(
          onClick = { showTextMenu = true },
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(ObsidianSurfaceElevated)
            .testTag("studio_text_size_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.FormatSize,
            contentDescription = stringResource(R.string.text_size_cd),
            tint = KeyAccentCyan,
          )
        }

        DropdownMenu(
          expanded = showTextMenu,
          onDismissRequest = { showTextMenu = false },
          containerColor = ObsidianSurfaceElevated,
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
                    color = if (selected) KeyAccentCyan else TextPrimary,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    fontSize = 14.sp,
                  )
                  Text(
                    text = "አማ",
                    color = KeyVowelBlue,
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
                    tint = KeyAccentCyan,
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
          .background(ObsidianSurfaceElevated)
          .testTag("studio_settings_button"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Tune,
          contentDescription = stringResource(R.string.settings_cd),
          tint = TextPrimary,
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
  Box(
    modifier = Modifier
      .clip(RoundedCornerShape(999.dp))
      .background(
        if (highlight) KeyAccentCyan.copy(alpha = 0.14f) else ObsidianSurfaceElevated,
      )
      .border(
        width = 1.dp,
        color = if (highlight) KeyAccentCyan.copy(alpha = 0.45f) else ObsidianCardBorder,
        shape = RoundedCornerShape(999.dp),
      )
      .padding(horizontal = 10.dp, vertical = 4.dp),
  ) {
    Text(
      text = label,
      color = if (highlight) KeyAccentCyan else TextSecondary,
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
  Surface(
    color = ObsidianSurface,
    shape = RoundedCornerShape(16.dp),
    modifier = modifier.border(1.dp, ObsidianCardBorder, RoundedCornerShape(16.dp)),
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
            imeStatus.isDefaultIme -> StatusSuccess
            imeStatus.isEnabledInSettings -> KeyAccentCyan
            else -> StatusWarning
          },
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = when {
            imeStatus.isDefaultIme -> stringResource(R.string.status_active)
            imeStatus.isEnabledInSettings -> stringResource(R.string.status_enabled)
            else -> stringResource(R.string.status_not_enabled)
          },
          color = TextPrimary,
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
            containerColor = KeyAccentCyan,
            contentColor = Color(0xFF061523),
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
  Surface(
    color = ObsidianSurface,
    shape = RoundedCornerShape(16.dp),
    modifier = modifier.border(1.dp, ObsidianCardBorder, RoundedCornerShape(16.dp)),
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
            tint = KeyAccentCyan,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = "Foldable Split Layout",
            color = TextPrimary,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
          )
        }
        if (isSplitActive) {
          Text(
            text = "${hingeGapDp.toInt()}dp gap",
            color = KeyVowelBlue,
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
              .background(if (selected) KeyAccentCyan else ObsidianSurfaceElevated)
              .border(
                width = 1.dp,
                color = if (selected) KeyAccentCyan else ObsidianCardBorder,
                shape = RoundedCornerShape(10.dp),
              )
              .clickable { onSelectSplitMode(mode) }
              .testTag("split_mode_${mode.name}")
              .padding(vertical = 10.dp),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = title,
              color = if (selected) Color(0xFF061523) else TextPrimary,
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
              thumbColor = KeyAccentCyan,
              activeTrackColor = KeyAccentCyan,
              inactiveTrackColor = ObsidianSurfaceElevated,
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
  Surface(
    color = ObsidianSurface,
    shape = RoundedCornerShape(16.dp),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, ObsidianCardBorder, RoundedCornerShape(16.dp)),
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
            color = TextPrimary,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp,
          )
          if (activeOrderInfo != null) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(KeyAccentCyan.copy(alpha = 0.16f))
                .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
              Text(
                text = activeOrderInfo,
                color = KeyAccentCyan,
                fontFamily = NotoEthiopicFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
              )
            }
          } else if (learnedWordCount > 0) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(ObsidianSurfaceElevated)
                .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
              Text(
                text = "$learnedWordCount learned",
                color = KeyVowelBlue,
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
              .background(if (useSystemIme) KeyAccentCyan.copy(alpha = 0.18f) else ObsidianSurfaceElevated)
              .clickable(onClick = onToggleSystemIme)
              .padding(horizontal = 8.dp, vertical = 6.dp),
          ) {
            Text(
              text = if (useSystemIme) "System IME" else "Built-in Pad",
              color = if (useSystemIme) KeyAccentCyan else TextSecondary,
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
              tint = TextSecondary,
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
              tint = TextSecondary,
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
            .background(ObsidianBg)
            .border(1.dp, ObsidianCardBorder, RoundedCornerShape(12.dp))
            .padding(12.dp),
        ) {
          if (value.text.isEmpty()) {
            Text(
              text = stringResource(R.string.playground_placeholder),
              color = TextSecondary.copy(alpha = 0.65f),
              fontFamily = NotoEthiopicFontFamily,
              fontSize = (padFontSp - 2f).coerceAtLeast(13f).sp,
            )
          }
          BasicTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = TextStyle(
              color = TextPrimary,
              fontFamily = NotoEthiopicFontFamily,
              fontSize = padFontSp.sp,
              lineHeight = (padFontSp * 1.45f).sp,
            ),
            cursorBrush = SolidColor(KeyAccentCyan),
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
            tint = KeyAccentCyan,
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
                  .background(ObsidianSurfaceElevated)
                  .border(1.dp, ObsidianCardBorder, RoundedCornerShape(999.dp))
                  .padding(horizontal = 9.dp, vertical = 3.dp),
              ) {
                Text(
                  text = "${item.word} ×${item.userFrequency}",
                  color = TextSecondary,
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
  onSelectSplitMode: (SplitModePreference) -> Unit,
  onSelectKeyHeight: (KeyHeightPreference) -> Unit,
  onSelectTextSize: (TextSizePreset) -> Unit,
  onChangeSplitGap: (Float) -> Unit,
  onToggleHints: (Boolean) -> Unit,
  onToggleHaptics: (Boolean) -> Unit,
  onTogglePredictions: (Boolean) -> Unit,
  onToggleLearnWords: (Boolean) -> Unit,
  onForgetWord: (LearnedWordEntity) -> Unit,
  onResetLearnedWords: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = ObsidianSurface,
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
        color = TextPrimary,
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
      )

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Split-Screen Posture",
          color = TextSecondary,
          fontFamily = SpaceGroteskFontFamily,
          fontSize = 13.sp,
        )
        SplitModePreference.entries.forEach { mode ->
          val selected = prefs.splitPreference == mode
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(10.dp))
              .background(if (selected) KeyAccentCyan.copy(alpha = 0.14f) else ObsidianSurfaceElevated)
              .border(
                width = 1.dp,
                color = if (selected) KeyAccentCyan else ObsidianCardBorder,
                shape = RoundedCornerShape(10.dp),
              )
              .clickable { onSelectSplitMode(mode) }
              .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = mode.label,
              color = TextPrimary,
              fontFamily = SpaceGroteskFontFamily,
              fontSize = 14.sp,
            )
            if (selected) {
              Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = KeyAccentCyan,
                modifier = Modifier.size(18.dp),
              )
            }
          }
        }
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Key Height",
          color = TextSecondary,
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
                .background(if (selected) KeyAccentCyan else ObsidianSurfaceElevated)
                .clickable { onSelectKeyHeight(heightPref) }
                .padding(vertical = 11.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = heightPref.label,
                color = if (selected) Color(0xFF061523) else TextPrimary,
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
          color = TextSecondary,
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
                .background(if (selected) KeyAccentCyan else ObsidianSurfaceElevated)
                .clickable { onSelectTextSize(preset) }
                .testTag("settings_text_size_${preset.name}")
                .padding(vertical = 11.dp),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                text = preset.shortLabel,
                color = if (selected) Color(0xFF061523) else TextPrimary,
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
            color = TextSecondary,
            fontFamily = SpaceGroteskFontFamily,
            fontSize = 13.sp,
          )
          Text(
            text = "${prefs.customSplitGapDp.toInt()} dp",
            color = KeyAccentCyan,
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
            thumbColor = KeyAccentCyan,
            activeTrackColor = KeyAccentCyan,
            inactiveTrackColor = ObsidianSurfaceElevated,
          ),
        )
      }

      HorizontalDivider(color = ObsidianCardBorder)

      SettingToggleRow(
        title = "Word Prediction Bar",
        checked = prefs.wordPredictionsEnabled,
        onCheckedChange = onTogglePredictions,
      )

      SettingToggleRow(
        title = "Learn Most Frequent Words",
        checked = prefs.learnWordsEnabled,
        onCheckedChange = onToggleLearnWords,
      )

      SettingToggleRow(
        title = "Show Latin Key Hints (q, w, e...)",
        checked = prefs.showLatinHints,
        onCheckedChange = onToggleHints,
      )

      SettingToggleRow(
        title = "Haptic Key Feedback",
        checked = prefs.hapticFeedback,
        onCheckedChange = onToggleHaptics,
      )

      HorizontalDivider(color = ObsidianCardBorder)

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = "Most Frequently Used ($learnedWordCount)",
            color = TextSecondary,
            fontFamily = SpaceGroteskFontFamily,
            fontSize = 13.sp,
          )
          if (learnedWordCount > 0) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(ObsidianSurfaceElevated)
                .border(1.dp, ObsidianCardBorder, RoundedCornerShape(8.dp))
                .clickable(onClick = onResetLearnedWords)
                .testTag("reset_learned_words_button")
                .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
              Text(
                text = "Reset Learned",
                color = StatusWarning,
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
            color = TextSecondary.copy(alpha = 0.75f),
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
                  .background(ObsidianSurfaceElevated)
                  .border(1.dp, ObsidianCardBorder, RoundedCornerShape(10.dp))
                  .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Text(
                  text = "${entity.word} ×${entity.userFrequency}",
                  color = TextPrimary,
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
                    tint = TextSecondary,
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
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Text(
      text = title,
      color = TextPrimary,
      fontFamily = SpaceGroteskFontFamily,
      fontSize = 14.sp,
      modifier = Modifier.weight(1f),
    )
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      colors = SwitchDefaults.colors(
        checkedThumbColor = Color(0xFF061523),
        checkedTrackColor = KeyAccentCyan,
      ),
    )
  }
}
