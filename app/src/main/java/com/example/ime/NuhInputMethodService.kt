package com.example.ime

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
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
import com.example.speech.NuhSpeechRecognizerManager
import com.example.ui.theme.LocalNuhTheme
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
  private lateinit var speechRecognizerManager: NuhSpeechRecognizerManager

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
    speechRecognizerManager = NuhSpeechRecognizerManager(
      context = this,
      onFinalResult = { transcript ->
        keyboardController.commitVoiceText(transcript)
      },
      onPermissionRequired = {
        // An InputMethodService cannot show the runtime permission prompt directly;
        // launch MainActivity with a flag so the user can grant RECORD_AUDIO in one tap.
      },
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

  private var currentInputComposeView: View? = null

  override fun onCreateInputView(): View {
    window?.window?.let { imeWindow ->
      WindowCompat.setDecorFitsSystemWindows(imeWindow, true)
      imeWindow.decorView.let { decor ->
        decor.setViewTreeLifecycleOwner(this)
        decor.setViewTreeViewModelStoreOwner(this)
        decor.setViewTreeSavedStateRegistryOwner(this)
      }
    }

    return ComposeView(this).apply {
      currentInputComposeView = this
      setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
      setContent {
        val prefs by NuhPreferencesStore.state.collectAsStateWithLifecycle()
        val clipboardItems by clipboardRepository.recentClips.collectAsStateWithLifecycle()
        val speechState by speechRecognizerManager.uiState.collectAsStateWithLifecycle()
        NuhKeyboardTheme(
          themeMode = prefs.themeMode,
          customAccentArgb = prefs.customAccentArgb,
          customKeyTintArgb = prefs.customKeyTintArgb,
          customDarkBase = prefs.customDarkBase,
        ) {
          val theme = LocalNuhTheme.current
          LaunchedEffect(theme.isLight, theme.keyboardBackdrop) {
            setBackgroundColor(
              if (theme.isLight) theme.keyboardBackdrop.toArgb() else AndroidColor.BLACK,
            )
          }
          val isUnfolded = ResponsiveKeyboardLayoutManager.isHardwareUnfoldedOrTablet(this@NuhInputMethodService)
          NuhKeyboardView(
            controller = keyboardController,
            preferences = prefs,
            clipboardItems = clipboardItems,
            speechState = speechState,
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
            onToggleVoiceTyping = { speechRecognizerManager.toggleListening() },
            onCancelVoiceTyping = { speechRecognizerManager.cancel() },
            onSelectVoiceLanguage = { option -> speechRecognizerManager.selectLanguage(option) },
            onRequestMicPermission = {
              val intent = Intent(this@NuhInputMethodService, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                putExtra(MainActivity.EXTRA_REQUEST_MIC_PERMISSION, true)
              }
              startActivity(intent)
            },
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
      applyBottomNavInset(this)
    }
  }

  private fun applyBottomNavInset(view: View) {
    ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
      updateBottomNavPadding(v, insets)
      insets
    }
    view.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
      updateBottomNavPadding(v, ViewCompat.getRootWindowInsets(v))
    }
    ViewCompat.requestApplyInsets(view)
  }

  private fun updateBottomNavPadding(view: View, insets: WindowInsetsCompat?) {
    val rootInsets = ViewCompat.getRootWindowInsets(view)
    val reportedInsetBottomPx = maxOf(
      extractBottomSystemBarInsetPx(insets),
      extractBottomSystemBarInsetPx(rootInsets),
    )
    val systemNavBarHeightPx = resolveSystemNavBarHeightPx()
    val fullScreenHeightPx = resolveFullScreenHeightPx()
    val locationOnScreen = IntArray(2)
    view.getLocationOnScreen(locationOnScreen)
    val viewBottomOnScreenPx = locationOnScreen[1] + view.height

    val extraBottom = ImeBottomInsetCalculator.computeExtraBottomPaddingPx(
      reportedInsetBottomPx = reportedInsetBottomPx,
      systemNavBarHeightPx = systemNavBarHeightPx,
      viewHeightPx = view.height,
      viewBottomOnScreenPx = viewBottomOnScreenPx,
      fullScreenHeightPx = fullScreenHeightPx,
      bottomBufferPx = dp(4),
      minFallbackPaddingPx = dp(6),
    )
    if (view.paddingBottom != extraBottom) {
      view.setPadding(view.paddingLeft, view.paddingTop, view.paddingRight, extraBottom)
    }
  }

  private fun extractBottomSystemBarInsetPx(insets: WindowInsetsCompat?): Int {
    if (insets == null) return 0
    return maxOf(
      insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom,
      insets.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars()).bottom,
      insets.getInsets(WindowInsetsCompat.Type.mandatorySystemGestures()).bottom,
      insets.getInsets(WindowInsetsCompat.Type.tappableElement()).bottom,
    )
  }

  private fun resolveSystemNavBarHeightPx(): Int {
    val frameId = resources.getIdentifier("navigation_bar_frame_height", "dimen", "android")
    val barId = resources.getIdentifier("navigation_bar_height", "dimen", "android")
    val framePx = if (frameId > 0) resources.getDimensionPixelSize(frameId) else 0
    val barPx = if (barId > 0) resources.getDimensionPixelSize(barId) else 0
    val measured = maxOf(framePx, barPx)
    return if (measured > 0) measured.coerceIn(dp(44), dp(64)) else dp(48)
  }

  private fun resolveFullScreenHeightPx(): Int {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      getSystemService(WindowManager::class.java)?.maximumWindowMetrics?.bounds?.height()
        ?: resources.displayMetrics.heightPixels
    } else {
      resources.displayMetrics.heightPixels
    }
  }

  private fun dp(value: Int): Int =
    (value * resources.displayMetrics.density).toInt()

  override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
    super.onStartInputView(info, restarting)
    NuhPreferencesStore.reload(this)
    clipboardRepository.syncFromSystemClipboard(this)
    speechRecognizerManager.refreshAvailabilityAndPermission()
    val prefs = NuhPreferencesStore.state.value
    keyboardController.updatePredictionSettings(
      predictionsEnabled = prefs.wordPredictionsEnabled,
      learnEnabled = prefs.learnWordsEnabled,
      autoCorrectEnabled = prefs.autoCorrectionEnabled,
    )
    val before = currentInputConnection?.getTextBeforeCursor(64, 0)?.toString().orEmpty()
    keyboardController.syncContextFromTextBeforeCursor(before)
    currentInputComposeView?.let { ViewCompat.requestApplyInsets(it) }
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
  }

  override fun onFinishInputView(finishingInput: Boolean) {
    super.onFinishInputView(finishingInput)
    speechRecognizerManager.cancel()
    keyboardController.resetComposition()
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
  }

  override fun onDestroy() {
    currentInputComposeView = null
    speechRecognizerManager.destroy()
    lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
    store.clear()
    super.onDestroy()
  }
}

object ImeBottomInsetCalculator {
  fun computeExtraBottomPaddingPx(
    reportedInsetBottomPx: Int,
    systemNavBarHeightPx: Int,
    viewHeightPx: Int,
    viewBottomOnScreenPx: Int,
    fullScreenHeightPx: Int,
    bottomBufferPx: Int,
    minFallbackPaddingPx: Int,
  ): Int {
    val requiredBottomPx = maxOf(reportedInsetBottomPx, systemNavBarHeightPx)
    if (viewHeightPx <= 0 || fullScreenHeightPx <= 0) {
      return if (requiredBottomPx > 0) requiredBottomPx + bottomBufferPx else minFallbackPaddingPx
    }
    val alreadyClearedPx = (fullScreenHeightPx - viewBottomOnScreenPx).coerceAtLeast(0)
    val neededExtraPx = (requiredBottomPx - alreadyClearedPx).coerceAtLeast(0)
    return if (neededExtraPx > 0) neededExtraPx + bottomBufferPx else minFallbackPaddingPx
  }
}
