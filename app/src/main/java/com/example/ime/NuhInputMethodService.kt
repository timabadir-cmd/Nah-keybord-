package com.example.ime

import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.clipboard.ClipboardRepository
import com.example.keyboard.KeyboardController
import com.example.keyboard.KeyboardTextTarget
import com.example.keyboard.NuhKeyboardView
import com.example.keyboard.NuhPreferencesStore
import com.example.keyboard.RepositoryPredictionStore
import com.example.keyboard.ResponsiveKeyboardLayoutManager
import com.example.keyboard.SplitModePreference
import com.example.prediction.PredictionRepository
import com.example.ui.theme.NuhKeyboardTheme
import kotlinx.coroutines.launch

class NuhInputMethodService :
  InputMethodService(),
  LifecycleOwner,
  ViewModelStoreOwner,
  SavedStateRegistryOwner {

  private val lifecycleRegistry = LifecycleRegistry(this)
  private val store = ViewModelStore()
  private val savedStateController = SavedStateRegistryController.create(this)

  override val lifecycle: Lifecycle
    get() = lifecycleRegistry

  override val viewModelStore: ViewModelStore
    get() = store

  override val savedStateRegistry: SavedStateRegistry
    get() = savedStateController.savedStateRegistry

  private lateinit var predictionRepository: PredictionRepository
  private lateinit var clipboardRepository: ClipboardRepository
  private lateinit var keyboardController: KeyboardController

  private val imeTextTarget = object : KeyboardTextTarget {
    override fun commitText(text: String) {
      currentInputConnection?.commitText(text, 1)
    }

    override fun replaceLastChar(newText: String) {
      val ic = currentInputConnection ?: return
      ic.beginBatchEdit()
      ic.deleteSurroundingTextInCodePoints(1, 0)
      ic.commitText(newText, 1)
      ic.endBatchEdit()
    }

    override fun replaceCurrentWord(prefixUtf16Length: Int, replacementWithSpace: String) {
      val ic = currentInputConnection ?: return
      ic.beginBatchEdit()
      if (prefixUtf16Length > 0) {
        ic.deleteSurroundingText(prefixUtf16Length, 0)
      }
      ic.commitText(replacementWithSpace, 1)
      ic.endBatchEdit()
    }

    override fun deleteBackward() {
      val ic = currentInputConnection ?: return
      val selected = ic.getSelectedText(0)
      if (!selected.isNullOrEmpty()) {
        ic.commitText("", 1)
      } else {
        this@NuhInputMethodService.sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
      }
    }

    override fun sendEnter() {
      val ic = currentInputConnection ?: return
      val editorInfo = currentInputEditorInfo
      val action = editorInfo?.imeOptions?.and(EditorInfo.IME_MASK_ACTION) ?: EditorInfo.IME_ACTION_NONE
      val noEnterAction = (editorInfo?.imeOptions ?: 0) and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0
      val isMultiLine = (editorInfo?.inputType ?: 0) and EditorInfo.TYPE_TEXT_FLAG_MULTI_LINE != 0

      if (!noEnterAction && !isMultiLine && action != EditorInfo.IME_ACTION_NONE && action != EditorInfo.IME_ACTION_UNSPECIFIED) {
        ic.performEditorAction(action)
      } else {
        this@NuhInputMethodService.sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
      }
    }

    override fun onOpenSettings() {
      val intent = Intent(this@NuhInputMethodService, MainActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      startActivity(intent)
    }

    override fun onSwitchSystemInputMethod() {
      val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
      imm?.showInputMethodPicker()
    }
  }

  override fun onCreate() {
    super.onCreate()
    savedStateController.performRestore(null)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    NuhPreferencesStore.init(this)
    predictionRepository = PredictionRepository.getInstance(this)
    clipboardRepository = ClipboardRepository.getInstance(this)
    keyboardController = KeyboardController(
      target = imeTextTarget,
      predictionStore = RepositoryPredictionStore(predictionRepository),
    )

    lifecycleScope.launch {
      predictionRepository.dictionaryVersion.collect {
        keyboardController.refreshPredictions()
      }
    }

    lifecycleScope.launch {
      NuhPreferencesStore.state.collect { prefs ->
        keyboardController.updatePredictionSettings(
          predictionsEnabled = prefs.wordPredictionsEnabled,
          learnEnabled = prefs.learnWordsEnabled,
          autoCorrectEnabled = prefs.autoCorrectionEnabled,
        )
      }
    }
  }

  override fun onCreateInputView(): View {
    window?.window?.decorView?.let { decor ->
      decor.setViewTreeLifecycleOwner(this)
      decor.setViewTreeViewModelStoreOwner(this)
      decor.setViewTreeSavedStateRegistryOwner(this)
    }

    return ComposeView(this).apply {
      setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
      setContent {
        val prefs by NuhPreferencesStore.state.collectAsStateWithLifecycle()
        val clipboardItems by clipboardRepository.recentClips.collectAsStateWithLifecycle()
        NuhKeyboardTheme(
          themeMode = prefs.themeMode,
          customAccentArgb = prefs.customAccentArgb,
          customKeyTintArgb = prefs.customKeyTintArgb,
          customDarkBase = prefs.customDarkBase,
        ) {
          val isUnfolded = ResponsiveKeyboardLayoutManager.isHardwareUnfoldedOrTablet(this@NuhInputMethodService)
          NuhKeyboardView(
            controller = keyboardController,
            preferences = prefs,
            clipboardItems = clipboardItems,
            hasFoldingFeature = isUnfolded,
            detectedHingeWidthDp = if (isUnfolded) 72f else 0f,
            onToggleSplitPreference = {
              val next = when (prefs.splitPreference) {
                SplitModePreference.ALWAYS_SPLIT -> SplitModePreference.ALWAYS_STANDARD
                SplitModePreference.ALWAYS_STANDARD -> SplitModePreference.ALWAYS_SPLIT
                SplitModePreference.AUTO ->
                  if (isUnfolded) SplitModePreference.ALWAYS_STANDARD else SplitModePreference.ALWAYS_SPLIT
              }
              NuhPreferencesStore.updateSplitPreference(this@NuhInputMethodService, next)
            },
            onSelectTextSizePreset = { preset ->
              NuhPreferencesStore.updateTextSizePreset(this@NuhInputMethodService, preset)
            },
            onSyncClipboard = { clipboardRepository.syncFromSystemClipboard(this@NuhInputMethodService) },
            onTogglePinClipboard = { item -> clipboardRepository.togglePin(item) },
            onDeleteClipboard = { id -> clipboardRepository.deleteClip(id) },
            onClearClipboard = { clipboardRepository.clearUnpinned() },
            modifier = Modifier
              .fillMaxWidth()
              .padding(bottom = 4.dp),
          )
        }
      }
    }
  }

  override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
    super.onStartInputView(info, restarting)
    NuhPreferencesStore.reload(this)
    clipboardRepository.syncFromSystemClipboard(this)
    val prefs = NuhPreferencesStore.state.value
    keyboardController.updatePredictionSettings(
      predictionsEnabled = prefs.wordPredictionsEnabled,
      learnEnabled = prefs.learnWordsEnabled,
      autoCorrectEnabled = prefs.autoCorrectionEnabled,
    )
    val before = currentInputConnection?.getTextBeforeCursor(64, 0)?.toString().orEmpty()
    keyboardController.syncContextFromTextBeforeCursor(before)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
  }

  override fun onFinishInputView(finishingInput: Boolean) {
    super.onFinishInputView(finishingInput)
    keyboardController.resetComposition()
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
  }

  override fun onDestroy() {
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    store.clear()
    super.onDestroy()
  }
}
