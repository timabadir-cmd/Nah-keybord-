package com.example

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import com.example.keyboard.ResponsiveKeyboardLayoutManager
import com.example.ui.FoldablePostureState
import com.example.ui.NuhStudioScreen
import com.example.ui.NuhStudioViewModel
import com.example.ui.theme.NuhKeyboardTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

  private val viewModel: NuhStudioViewModel by viewModels()

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    observeFoldablePosture()
    if (intent?.getBooleanExtra(EXTRA_REQUEST_MIC_PERMISSION, false) == true) {
      viewModel.requestMicPermission()
    }

    setContent {
      val prefs by viewModel.preferencesState.collectAsStateWithLifecycle()
      NuhKeyboardTheme(
        themeMode = prefs.themeMode,
        customAccentArgb = prefs.customAccentArgb,
        customKeyTintArgb = prefs.customKeyTintArgb,
        customDarkBase = prefs.customDarkBase,
      ) {
        val openSettings by viewModel.openSystemSettingsEvent.collectAsStateWithLifecycle()
        val openPicker by viewModel.openImePickerEvent.collectAsStateWithLifecycle()

        LaunchedEffect(openSettings) {
          if (openSettings) {
            viewModel.consumeOpenSystemImeSettings()
            openInputMethodSettings()
          }
        }

        LaunchedEffect(openPicker) {
          if (openPicker) {
            viewModel.consumeOpenImePicker()
            showInputMethodPicker()
          }
        }

        NuhStudioScreen(
          viewModel = viewModel,
          onOpenSystemSettings = { openInputMethodSettings() },
          onOpenImePicker = { showInputMethodPicker() },
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    if (intent.getBooleanExtra(EXTRA_REQUEST_MIC_PERMISSION, false)) {
      viewModel.requestMicPermission()
    }
  }

  override fun onResume() {
    super.onResume()
    viewModel.refreshImeStatus()
    viewModel.syncClipboard()
  }

  private fun observeFoldablePosture() {
    lifecycleScope.launch {
      repeatOnLifecycle(Lifecycle.State.STARTED) {
        WindowInfoTracker.getOrCreate(this@MainActivity)
          .windowLayoutInfo(this@MainActivity)
          .collect { layoutInfo ->
            val foldingFeature = layoutInfo.displayFeatures
              .filterIsInstance<FoldingFeature>()
              .firstOrNull()

            val density = resources.displayMetrics.density.coerceAtLeast(1f)
            val isUnfoldedWidth = ResponsiveKeyboardLayoutManager.isHardwareUnfoldedOrTablet(this@MainActivity)

            val hingeWidthDp = if (foldingFeature != null &&
              foldingFeature.orientation == FoldingFeature.Orientation.VERTICAL
            ) {
              foldingFeature.bounds.width() / density
            } else {
              0f
            }

            val postureLabel = when {
              foldingFeature?.state == FoldingFeature.State.HALF_OPENED -> "Foldable Half-Opened"
              foldingFeature != null -> "Foldable Unfolded"
              isUnfoldedWidth -> "Wide / Split Screen"
              else -> "Folded / Compact"
            }

            viewModel.updateFoldablePosture(
              FoldablePostureState(
                hasFoldingFeature = foldingFeature != null || isUnfoldedWidth,
                isHalfOpened = foldingFeature?.state == FoldingFeature.State.HALF_OPENED,
                isVerticalHinge = foldingFeature?.orientation == FoldingFeature.Orientation.VERTICAL,
                hingeWidthDp = hingeWidthDp,
                postureLabel = postureLabel,
              ),
            )
          }
      }
    }
  }

  private fun openInputMethodSettings() {
    startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
  }

  private fun showInputMethodPicker() {
    val imm = getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager
    imm?.showInputMethodPicker()
  }

  companion object {
    const val EXTRA_REQUEST_MIC_PERMISSION = "com.example.extra.REQUEST_MIC_PERMISSION"
  }
}
