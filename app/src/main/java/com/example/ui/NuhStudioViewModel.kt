package com.example.ui

import android.app.Application
import android.content.ComponentName
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.clipboard.ClipboardRepository
import com.example.ime.NuhInputMethodService
import com.example.keyboard.HapticStrength
import com.example.keyboard.KeyHeightPreference
import com.example.keyboard.KeyboardController
import com.example.keyboard.KeyboardTextTarget
import com.example.keyboard.NuhPreferencesStore
import com.example.keyboard.RepositoryPredictionStore
import com.example.keyboard.SplitModePreference
import com.example.prediction.ClipboardItemEntity
import com.example.prediction.LearnedWordEntity
import com.example.prediction.PredictionRepository
import com.example.speech.NuhSpeechRecognizerManager
import com.example.speech.SpeechLanguageOption
import com.example.speech.SpeechRecognitionUiState
import com.example.ui.theme.CustomThemePreset
import com.example.ui.theme.KeyboardThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FoldablePostureState(
  val hasFoldingFeature: Boolean = false,
  val isHalfOpened: Boolean = false,
  val isVerticalHinge: Boolean = false,
  val hingeWidthDp: Float = 0f,
  val postureLabel: String = "Standard Display",
)

data class ImeRegistrationStatus(
  val isEnabledInSettings: Boolean = false,
  val isDefaultIme: Boolean = false,
)

class NuhStudioViewModel(application: Application) : AndroidViewModel(application) {

  private val predictionRepository = PredictionRepository.getInstance(application)
  private val clipboardRepository = ClipboardRepository.getInstance(application)

  private val _scratchpad = MutableStateFlow(
    TextFieldValue(text = "", selection = TextRange(0)),
  )
  val scratchpad: StateFlow<TextFieldValue> = _scratchpad.asStateFlow()

  private val _foldablePosture = MutableStateFlow(FoldablePostureState())
  val foldablePosture: StateFlow<FoldablePostureState> = _foldablePosture.asStateFlow()

  private val _imeStatus = MutableStateFlow(ImeRegistrationStatus())
  val imeStatus: StateFlow<ImeRegistrationStatus> = _imeStatus.asStateFlow()

  private val _showSettingsSheet = MutableStateFlow(false)
  val showSettingsSheet: StateFlow<Boolean> = _showSettingsSheet.asStateFlow()

  private val _useSystemImeInScratchpad = MutableStateFlow(false)
  val useSystemImeInScratchpad: StateFlow<Boolean> = _useSystemImeInScratchpad.asStateFlow()

  private val _openSystemSettingsEvent = MutableStateFlow(false)
  val openSystemSettingsEvent: StateFlow<Boolean> = _openSystemSettingsEvent.asStateFlow()

  private val _openImePickerEvent = MutableStateFlow(false)
  val openImePickerEvent: StateFlow<Boolean> = _openImePickerEvent.asStateFlow()

  private val _requestMicPermissionEvent = MutableStateFlow(false)
  val requestMicPermissionEvent: StateFlow<Boolean> = _requestMicPermissionEvent.asStateFlow()

  val preferencesState: StateFlow<com.example.keyboard.KeyboardPreferencesState> =
    NuhPreferencesStore.state

  val topLearnedWords: StateFlow<List<LearnedWordEntity>> =
    predictionRepository.observeTopLearnedWords(limit = 24)
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
      )

  val learnedWordCount: StateFlow<Int> =
    predictionRepository.observeLearnedWordCount()
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = 0,
      )

  val clipboardItems: StateFlow<List<ClipboardItemEntity>> =
    clipboardRepository.observeRecentClips()
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList(),
      )

  private val playgroundTarget = object : KeyboardTextTarget {
    override fun commitText(text: String) {
      _scratchpad.update { current ->
        val start = current.selection.min.coerceIn(0, current.text.length)
        val end = current.selection.max.coerceIn(0, current.text.length)
        val updated = buildString {
          append(current.text.substring(0, start))
          append(text)
          append(current.text.substring(end))
        }
        val cursor = start + text.length
        TextFieldValue(text = updated, selection = TextRange(cursor))
      }
    }

    override fun replaceLastChar(newText: String) {
      _scratchpad.update { current ->
        val end = current.selection.max.coerceIn(0, current.text.length)
        val start = current.selection.min.coerceIn(0, current.text.length)
        if (start != end) {
          val updated = current.text.replaceRange(start, end, newText)
          TextFieldValue(text = updated, selection = TextRange(start + newText.length))
        } else if (end > 0) {
          val charStart = Character.offsetByCodePoints(current.text, end, -1)
          val updated = current.text.replaceRange(charStart, end, newText)
          TextFieldValue(text = updated, selection = TextRange(charStart + newText.length))
        } else {
          val updated = newText + current.text
          TextFieldValue(text = updated, selection = TextRange(newText.length))
        }
      }
    }

    override fun replaceCurrentWord(prefixUtf16Length: Int, replacementWithSpace: String) {
      _scratchpad.update { current ->
        val end = current.selection.max.coerceIn(0, current.text.length)
        val start = current.selection.min.coerceIn(0, current.text.length)
        if (start != end) {
          val updated = current.text.replaceRange(start, end, replacementWithSpace)
          TextFieldValue(text = updated, selection = TextRange(start + replacementWithSpace.length))
        } else {
          val replaceStart = (end - prefixUtf16Length).coerceIn(0, end)
          val updated = current.text.replaceRange(replaceStart, end, replacementWithSpace)
          TextFieldValue(text = updated, selection = TextRange(replaceStart + replacementWithSpace.length))
        }
      }
    }

    override fun deleteBackward() {
      _scratchpad.update { current ->
        val start = current.selection.min.coerceIn(0, current.text.length)
        val end = current.selection.max.coerceIn(0, current.text.length)
        if (start != end) {
          val updated = current.text.removeRange(start, end)
          TextFieldValue(text = updated, selection = TextRange(start))
        } else if (start > 0) {
          val charStart = Character.offsetByCodePoints(current.text, start, -1)
          val updated = current.text.removeRange(charStart, start)
          TextFieldValue(text = updated, selection = TextRange(charStart))
        } else {
          current
        }
      }
    }

    override fun sendEnter() {
      commitText("\n")
    }

    override fun onOpenSettings() {
      _showSettingsSheet.value = true
    }

    override fun onSwitchSystemInputMethod() {
      _openImePickerEvent.value = true
    }
  }

  val keyboardController = KeyboardController(
    target = playgroundTarget,
    predictionStore = RepositoryPredictionStore(predictionRepository),
  )

  private val speechRecognizerManager = NuhSpeechRecognizerManager(
    context = application,
    onFinalResult = { transcript ->
      keyboardController.commitVoiceText(transcript)
    },
    onPermissionRequired = {
      _requestMicPermissionEvent.value = true
    },
  )

  val speechState: StateFlow<SpeechRecognitionUiState> = speechRecognizerManager.uiState

  init {
    NuhPreferencesStore.init(application)
    refreshImeStatus()

    viewModelScope.launch {
      predictionRepository.dictionaryVersion.collect {
        keyboardController.refreshPredictions()
      }
    }

    viewModelScope.launch {
      NuhPreferencesStore.state.collect { prefs ->
        keyboardController.updatePredictionSettings(
          predictionsEnabled = prefs.wordPredictionsEnabled,
          learnEnabled = prefs.learnWordsEnabled,
          autoCorrectEnabled = prefs.autoCorrectionEnabled,
        )
      }
    }
  }

  fun onScratchpadValueChanged(value: TextFieldValue) {
    _scratchpad.value = value
    val cursor = value.selection.max.coerceIn(0, value.text.length)
    keyboardController.syncContextFromTextBeforeCursor(value.text.substring(0, cursor))
  }

  fun clearScratchpad() {
    _scratchpad.value = TextFieldValue(text = "", selection = TextRange(0))
    keyboardController.resetComposition()
  }

  fun updateFoldablePosture(posture: FoldablePostureState) {
    _foldablePosture.value = posture
  }

  fun refreshImeStatus() {
    val ctx = getApplication<Application>()
    val imm = ctx.getSystemService(Application.INPUT_METHOD_SERVICE) as? InputMethodManager
    val expectedId = ComponentName(ctx, NuhInputMethodService::class.java).flattenToShortString()
    val enabled = imm?.enabledInputMethodList?.any { it.id == expectedId } == true
    val defaultIme = runCatching {
      Settings.Secure.getString(ctx.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
    }.getOrNull()
    val isDefault = defaultIme == expectedId
    _imeStatus.value = ImeRegistrationStatus(
      isEnabledInSettings = enabled,
      isDefaultIme = isDefault,
    )
    NuhPreferencesStore.reload(ctx)
    speechRecognizerManager.refreshAvailabilityAndPermission()
  }

  fun toggleVoiceTyping() {
    speechRecognizerManager.toggleListening()
  }

  fun startVoiceTyping() {
    speechRecognizerManager.startListening()
  }

  fun cancelVoiceTyping() {
    speechRecognizerManager.cancel()
  }

  fun selectVoiceLanguage(option: SpeechLanguageOption) {
    speechRecognizerManager.selectLanguage(option)
  }

  fun requestMicPermission() {
    _requestMicPermissionEvent.value = true
  }

  fun consumeRequestMicPermissionEvent() {
    _requestMicPermissionEvent.value = false
  }

  fun onMicPermissionResult(granted: Boolean) {
    speechRecognizerManager.refreshAvailabilityAndPermission()
    if (granted) {
      speechRecognizerManager.startListening()
    }
  }

  override fun onCleared() {
    speechRecognizerManager.destroy()
    super.onCleared()
  }

  fun setShowSettingsSheet(show: Boolean) {
    _showSettingsSheet.value = show
  }

  fun setUseSystemImeInScratchpad(useSystem: Boolean) {
    _useSystemImeInScratchpad.value = useSystem
  }

  fun requestOpenSystemImeSettings() {
    _openSystemSettingsEvent.value = true
  }

  fun consumeOpenSystemImeSettings() {
    _openSystemSettingsEvent.value = false
  }

  fun requestOpenImePicker() {
    _openImePickerEvent.value = true
  }

  fun consumeOpenImePicker() {
    _openImePickerEvent.value = false
  }

  fun toggleSplitPreferenceQuick(isCurrentlySplit: Boolean) {
    val next = if (isCurrentlySplit) {
      SplitModePreference.ALWAYS_STANDARD
    } else {
      SplitModePreference.ALWAYS_SPLIT
    }
    NuhPreferencesStore.updateSplitPreference(getApplication(), next)
  }

  fun setSplitPreference(pref: SplitModePreference) {
    NuhPreferencesStore.updateSplitPreference(getApplication(), pref)
  }

  fun setKeyHeightPreference(pref: KeyHeightPreference) {
    NuhPreferencesStore.updateKeyHeightPreference(getApplication(), pref)
  }

  fun setTextSizePreset(preset: com.example.keyboard.TextSizePreset) {
    NuhPreferencesStore.updateTextSizePreset(getApplication(), preset)
  }

  fun setCustomSplitGap(gapDp: Float) {
    NuhPreferencesStore.updateCustomSplitGap(getApplication(), gapDp)
  }

  fun setShowLatinHints(show: Boolean) {
    NuhPreferencesStore.updateShowLatinHints(getApplication(), show)
  }

  fun setHapticFeedback(enabled: Boolean) {
    NuhPreferencesStore.updateHapticFeedback(getApplication(), enabled)
  }

  fun setHapticStrength(strength: HapticStrength) {
    NuhPreferencesStore.updateHapticStrength(getApplication(), strength)
  }

  fun setWordPredictionsEnabled(enabled: Boolean) {
    NuhPreferencesStore.updateWordPredictionsEnabled(getApplication(), enabled)
  }

  fun setAutoCorrectionEnabled(enabled: Boolean) {
    NuhPreferencesStore.updateAutoCorrectionEnabled(getApplication(), enabled)
  }

  fun setLearnWordsEnabled(enabled: Boolean) {
    NuhPreferencesStore.updateLearnWordsEnabled(getApplication(), enabled)
  }

  fun setThemeMode(mode: KeyboardThemeMode) {
    NuhPreferencesStore.updateThemeMode(getApplication(), mode)
  }

  fun applyCustomThemePreset(preset: CustomThemePreset) {
    NuhPreferencesStore.applyCustomPreset(getApplication(), preset)
  }

  fun setCustomAccentColor(argb: Long) {
    NuhPreferencesStore.updateCustomAccent(getApplication(), argb)
  }

  fun setCustomKeyTintColor(argb: Long) {
    NuhPreferencesStore.updateCustomKeyTint(getApplication(), argb)
  }

  fun setCustomDarkBase(darkBase: Boolean) {
    NuhPreferencesStore.updateCustomDarkBase(getApplication(), darkBase)
  }

  fun syncClipboard() {
    clipboardRepository.syncFromSystemClipboard(getApplication())
  }

  fun recordClipboardText(text: String) {
    clipboardRepository.recordCopiedText(text)
  }

  fun togglePinClipboardItem(item: ClipboardItemEntity) {
    clipboardRepository.togglePin(item)
  }

  fun deleteClipboardItem(id: Long) {
    clipboardRepository.deleteClip(id)
  }

  fun clearClipboardHistory() {
    clipboardRepository.clearUnpinned()
  }

  fun forgetLearnedWord(entity: LearnedWordEntity) {
    viewModelScope.launch {
      predictionRepository.removeOrForgetWord(entity.word, entity.language)
    }
  }

  fun resetLearnedVocabulary() {
    viewModelScope.launch {
      predictionRepository.resetAllLearnedWords()
    }
  }
}
