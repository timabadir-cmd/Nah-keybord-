package com.example.speech

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class SpeechLanguageOption(
  val localeTag: String,
  val fallbackLocaleTag: String?,
  val shortLabel: String,
  val displayName: String,
) {
  AMHARIC(
    localeTag = "am-ET",
    fallbackLocaleTag = null,
    shortLabel = "አማ",
    displayName = "Amharic",
  ),
  GEEZ(
    localeTag = "gez-ET",
    fallbackLocaleTag = "am-ET",
    shortLabel = "ግዕዝ",
    displayName = "Ge'ez",
  ),
  ENGLISH(
    localeTag = "en-US",
    fallbackLocaleTag = null,
    shortLabel = "EN",
    displayName = "English",
  ),
}

data class SpeechRecognitionUiState(
  val isAvailable: Boolean = true,
  val isListening: Boolean = false,
  val isProcessing: Boolean = false,
  val hasPermission: Boolean = false,
  val selectedLanguage: SpeechLanguageOption = SpeechLanguageOption.AMHARIC,
  val rmsLevel: Float = 0f,
  val partialText: String = "",
  val statusMessage: String? = null,
  val errorMessage: String? = null,
)

object SpeechRecognitionSupport {
  fun normalizeRmsDb(rmsdB: Float): Float {
    // Android SpeechRecognizer typically emits rmsdB roughly in [-2f, 10f]
    return ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
  }

  fun shouldRetryWithFallback(
    language: SpeechLanguageOption,
    errorCode: Int,
    alreadyUsedFallback: Boolean,
  ): Boolean {
    if (alreadyUsedFallback || language.fallbackLocaleTag == null) return false
    return errorCode == SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ||
      errorCode == SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE
  }

  fun formatErrorMessage(errorCode: Int, language: SpeechLanguageOption): String {
    return when (errorCode) {
      SpeechRecognizer.ERROR_AUDIO -> "Audio recording error. Please try again."
      SpeechRecognizer.ERROR_CLIENT -> "Voice session cancelled."
      SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required for voice typing."
      SpeechRecognizer.ERROR_NETWORK,
      SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
      -> "Network unavailable for speech recognition."
      SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Tap mic to speak again."
      SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognizer is busy. Wait a moment and retry."
      SpeechRecognizer.ERROR_SERVER -> "Speech service error. Please try again."
      SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected. Tap mic to speak."
      SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
      SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE,
      -> "${language.displayName} speech pack is not available on this device."
      else -> "Voice typing error. Please try again."
    }
  }
}

class NuhSpeechRecognizerManager(
  private val context: Context,
  private val onFinalResult: (String) -> Unit,
  private val onPermissionRequired: () -> Unit = {},
) {
  private val appContext = context.applicationContext
  private val mainHandler = Handler(Looper.getMainLooper())
  private var speechRecognizer: SpeechRecognizer? = null
  private var usedFallbackLocale = false

  private val _uiState = MutableStateFlow(
    SpeechRecognitionUiState(
      isAvailable = isRecognitionAvailable(),
      hasPermission = hasRecordAudioPermission(),
    ),
  )
  val uiState: StateFlow<SpeechRecognitionUiState> = _uiState.asStateFlow()

  private val recognitionListener = object : RecognitionListener {
    override fun onReadyForSpeech(params: Bundle?) {
      _uiState.update {
        it.copy(
          isListening = true,
          isProcessing = false,
          errorMessage = null,
          statusMessage = if (usedFallbackLocale && it.selectedLanguage == SpeechLanguageOption.GEEZ) {
            "Listening (Amharic engine for Ge'ez)…"
          } else {
            "Listening (${it.selectedLanguage.displayName})…"
          },
        )
      }
    }

    override fun onBeginningOfSpeech() {
      _uiState.update {
        it.copy(
          isListening = true,
          isProcessing = false,
          errorMessage = null,
          statusMessage = "Speaking…",
        )
      }
    }

    override fun onRmsChanged(rmsdB: Float) {
      val normalized = SpeechRecognitionSupport.normalizeRmsDb(rmsdB)
      _uiState.update { it.copy(rmsLevel = normalized) }
    }

    override fun onBufferReceived(buffer: ByteArray?) = Unit

    override fun onEndOfSpeech() {
      _uiState.update {
        it.copy(
          isListening = false,
          isProcessing = true,
          rmsLevel = 0f,
          statusMessage = "Recognizing…",
        )
      }
    }

    override fun onError(error: Int) {
      val currentLang = _uiState.value.selectedLanguage
      if (SpeechRecognitionSupport.shouldRetryWithFallback(currentLang, error, usedFallbackLocale)) {
        val fallbackTag = currentLang.fallbackLocaleTag ?: return
        usedFallbackLocale = true
        mainHandler.post {
          startListeningInternal(localeTag = fallbackTag, resetFallbackFlag = false)
        }
        return
      }

      val isPermissionError = error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS
      _uiState.update {
        it.copy(
          isListening = false,
          isProcessing = false,
          rmsLevel = 0f,
          hasPermission = if (isPermissionError) false else hasRecordAudioPermission(),
          statusMessage = null,
          errorMessage = SpeechRecognitionSupport.formatErrorMessage(error, currentLang),
        )
      }
    }

    override fun onResults(results: Bundle?) {
      val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
      val bestText = matches?.firstOrNull()?.trim().orEmpty()
      _uiState.update {
        it.copy(
          isListening = false,
          isProcessing = false,
          rmsLevel = 0f,
          partialText = "",
          statusMessage = if (bestText.isNotEmpty()) "Inserted" else null,
          errorMessage = if (bestText.isEmpty()) "Didn't catch that. Tap mic to speak again." else null,
        )
      }
      if (bestText.isNotEmpty()) {
        onFinalResult(bestText)
      }
    }

    override fun onPartialResults(partialResults: Bundle?) {
      val partial = partialResults
        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
        ?.firstOrNull()
        ?.trim()
        .orEmpty()
      if (partial.isNotEmpty()) {
        _uiState.update { it.copy(partialText = partial) }
      }
    }

    override fun onEvent(eventType: Int, params: Bundle?) = Unit
  }

  fun hasRecordAudioPermission(): Boolean {
    return ContextCompat.checkSelfPermission(
      appContext,
      Manifest.permission.RECORD_AUDIO,
    ) == PackageManager.PERMISSION_GRANTED
  }

  fun isRecognitionAvailable(): Boolean {
    return runCatching { SpeechRecognizer.isRecognitionAvailable(appContext) }.getOrDefault(false)
  }

  fun refreshAvailabilityAndPermission() {
    _uiState.update {
      it.copy(
        isAvailable = isRecognitionAvailable(),
        hasPermission = hasRecordAudioPermission(),
      )
    }
  }

  fun selectLanguage(option: SpeechLanguageOption) {
    val wasListening = _uiState.value.isListening || _uiState.value.isProcessing
    _uiState.update {
      it.copy(
        selectedLanguage = option,
        errorMessage = null,
        statusMessage = null,
        partialText = "",
      )
    }
    if (wasListening) {
      startListening()
    }
  }

  fun toggleListening() {
    if (_uiState.value.isListening || _uiState.value.isProcessing) {
      stopListening()
    } else {
      startListening()
    }
  }

  fun startListening() {
    runOnMainThread {
      val available = isRecognitionAvailable()
      val granted = hasRecordAudioPermission()
      if (!available) {
        _uiState.update {
          it.copy(
            isAvailable = false,
            isListening = false,
            isProcessing = false,
            errorMessage = "No speech recognition service found on this device.",
            statusMessage = null,
          )
        }
        return@runOnMainThread
      }
      if (!granted) {
        _uiState.update {
          it.copy(
            isAvailable = true,
            hasPermission = false,
            isListening = false,
            isProcessing = false,
            errorMessage = "Microphone permission needed for hands-free typing.",
            statusMessage = null,
          )
        }
        onPermissionRequired()
        return@runOnMainThread
      }

      val targetLocale = _uiState.value.selectedLanguage.localeTag
      startListeningInternal(localeTag = targetLocale, resetFallbackFlag = true)
    }
  }

  private fun startListeningInternal(localeTag: String, resetFallbackFlag: Boolean) {
    if (resetFallbackFlag) {
      usedFallbackLocale = false
    }
    val recognizer = ensureRecognizer()
    runCatching { recognizer.cancel() }

    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
      putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
      putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
      putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, localeTag)
      putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
      putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
      putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
    }

    _uiState.update {
      it.copy(
        isAvailable = true,
        hasPermission = true,
        isListening = true,
        isProcessing = false,
        partialText = "",
        errorMessage = null,
        statusMessage = if (usedFallbackLocale && it.selectedLanguage == SpeechLanguageOption.GEEZ) {
          "Listening (Amharic engine for Ge'ez)…"
        } else {
          "Listening (${it.selectedLanguage.displayName})…"
        },
      )
    }

    runCatching {
      recognizer.startListening(intent)
    }.onFailure { err ->
      _uiState.update {
        it.copy(
          isListening = false,
          isProcessing = false,
          rmsLevel = 0f,
          statusMessage = null,
          errorMessage = err.localizedMessage ?: "Unable to start speech recognition.",
        )
      }
    }
  }

  fun stopListening() {
    runOnMainThread {
      runCatching { speechRecognizer?.stopListening() }
      _uiState.update {
        it.copy(
          isListening = false,
          isProcessing = false,
          rmsLevel = 0f,
          statusMessage = null,
        )
      }
    }
  }

  fun cancel() {
    runOnMainThread {
      runCatching { speechRecognizer?.cancel() }
      _uiState.update {
        it.copy(
          isListening = false,
          isProcessing = false,
          rmsLevel = 0f,
          partialText = "",
          statusMessage = null,
          errorMessage = null,
        )
      }
    }
  }

  fun destroy() {
    runOnMainThread {
      runCatching {
        speechRecognizer?.cancel()
        speechRecognizer?.destroy()
      }
      speechRecognizer = null
      _uiState.update {
        it.copy(
          isListening = false,
          isProcessing = false,
          rmsLevel = 0f,
          partialText = "",
          statusMessage = null,
        )
      }
    }
  }

  private fun ensureRecognizer(): SpeechRecognizer {
    return speechRecognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also { created ->
      created.setRecognitionListener(recognitionListener)
      speechRecognizer = created
    }
  }

  private fun runOnMainThread(block: () -> Unit) {
    if (Looper.myLooper() == Looper.getMainLooper()) {
      block()
    } else {
      mainHandler.post(block)
    }
  }
}
