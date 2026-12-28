package com.example.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "SpeechRecognizerMgr"

sealed interface SpeechRecognitionState {
    data object Idle : SpeechRecognitionState
    data object Starting : SpeechRecognitionState
    data object Listening : SpeechRecognitionState
    data object Processing : SpeechRecognitionState
    data class FinalResult(val text: String) : SpeechRecognitionState
    data class Error(
        val message: String,
        val errorCode: Int = -1,
        val isRecoverable: Boolean = true,
        val isSilenceOrNoMatch: Boolean = false,
    ) : SpeechRecognitionState
}

class SpeechRecognizerManager(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    @Volatile
    private var isSessionActive = false

    private val _state = MutableStateFlow<SpeechRecognitionState>(SpeechRecognitionState.Idle)
    val state: StateFlow<SpeechRecognitionState> = _state.asStateFlow()

    private val _partialText = MutableStateFlow("")
    val partialText: StateFlow<String> = _partialText.asStateFlow()

    private val _rmsLevel = MutableStateFlow(0f)
    val rmsLevel: StateFlow<Float> = _rmsLevel.asStateFlow()

    val isAvailable: Boolean
        get() = try {
            SpeechRecognizer.isRecognitionAvailable(appContext)
        } catch (e: Exception) {
            Log.w(TAG, "Failed checking SpeechRecognizer availability", e)
            false
        }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }

    private fun ensureRecognizer(): SpeechRecognizer? {
        if (!isAvailable) return null
        if (speechRecognizer == null) {
            speechRecognizer = try {
                SpeechRecognizer.createSpeechRecognizer(appContext).apply {
                    setRecognitionListener(listener)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed creating SpeechRecognizer", e)
                null
            }
        }
        return speechRecognizer
    }

    private fun recreateRecognizer(): SpeechRecognizer? {
        destroyInternal()
        return ensureRecognizer()
    }

    fun startListening(languageTag: String) {
        runOnMain {
            val recognizer = ensureRecognizer()
            if (recognizer == null) {
                _state.value = SpeechRecognitionState.Error(
                    message = "Speech recognition service is not available on this device.",
                    isRecoverable = false,
                )
                return@runOnMain
            }

            _partialText.value = ""
            _rmsLevel.value = 0f
            _state.value = SpeechRecognitionState.Starting

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, appContext.packageName)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 10_000L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 4_500L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 3_500L)
            }

            try {
                isSessionActive = true
                recognizer.startListening(intent)
            } catch (e: SecurityException) {
                isSessionActive = false
                Log.e(TAG, "Missing microphone permission", e)
                _state.value = SpeechRecognitionState.Error(
                    message = "Microphone permission is required.",
                    errorCode = SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS,
                    isRecoverable = false,
                )
            } catch (e: Exception) {
                isSessionActive = false
                Log.e(TAG, "Failed to start listening; recreating recognizer once", e)
                try {
                    val recreated = recreateRecognizer()
                    if (recreated != null) {
                        isSessionActive = true
                        recreated.startListening(intent)
                    } else {
                        _state.value = SpeechRecognitionState.Error(
                            message = e.localizedMessage ?: "Unable to start microphone listener.",
                        )
                    }
                } catch (retryEx: Exception) {
                    isSessionActive = false
                    Log.e(TAG, "Retry startListening failed", retryEx)
                    _state.value = SpeechRecognitionState.Error(
                        message = retryEx.localizedMessage ?: "Unable to start microphone listener.",
                    )
                }
            }
        }
    }

    fun stopListening() {
        runOnMain {
            try {
                speechRecognizer?.stopListening()
                if (_state.value is SpeechRecognitionState.Listening ||
                    _state.value is SpeechRecognitionState.Starting
                ) {
                    _state.value = SpeechRecognitionState.Processing
                }
            } catch (e: Exception) {
                Log.w(TAG, "Error stopping SpeechRecognizer", e)
            }
        }
    }

    fun cancel() {
        runOnMain {
            isSessionActive = false
            try {
                speechRecognizer?.cancel()
            } catch (e: Exception) {
                Log.w(TAG, "Error cancelling SpeechRecognizer", e)
            }
            _rmsLevel.value = 0f
            _partialText.value = ""
            _state.value = SpeechRecognitionState.Idle
        }
    }

    fun clearResultState() {
        if (_state.value is SpeechRecognitionState.FinalResult ||
            _state.value is SpeechRecognitionState.Error
        ) {
            _partialText.value = ""
            _state.value = SpeechRecognitionState.Idle
        }
    }

    private fun destroyInternal() {
        isSessionActive = false
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (e: Exception) {
            Log.w(TAG, "Error destroying SpeechRecognizer", e)
        } finally {
            speechRecognizer = null
        }
    }

    fun destroy() {
        runOnMain {
            destroyInternal()
            _rmsLevel.value = 0f
            _partialText.value = ""
            _state.value = SpeechRecognitionState.Idle
        }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            if (!isSessionActive) return
            _state.value = SpeechRecognitionState.Listening
        }

        override fun onBeginningOfSpeech() {
            if (!isSessionActive) return
            _state.value = SpeechRecognitionState.Listening
        }

        override fun onRmsChanged(rmsdB: Float) {
            if (!isSessionActive) return
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            val prev = _rmsLevel.value
            if (normalized == 0f || normalized == 1f || kotlin.math.abs(normalized - prev) >= 0.025f) {
                _rmsLevel.value = normalized
            }
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            if (!isSessionActive) return
            _rmsLevel.value = 0f
            _state.value = SpeechRecognitionState.Processing
        }

        override fun onError(error: Int) {
            if (!isSessionActive) return
            isSessionActive = false
            _rmsLevel.value = 0f
            val isSilence = error == SpeechRecognizer.ERROR_NO_MATCH ||
                error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT

            // Recreate recognizer when it gets stuck in a busy/audio/server error state.
            if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY ||
                error == SpeechRecognizer.ERROR_AUDIO ||
                error == SpeechRecognizer.ERROR_SERVER
            ) {
                destroyInternal()
            }

            val message = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "Audio recording error. Check microphone access."
                SpeechRecognizer.ERROR_CLIENT -> "Speech recognition stopped."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                SpeechRecognizer.ERROR_NETWORK -> "Network error during speech recognition."
                SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech network request timed out."
                SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Try speaking a bit closer."
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognizer was busy — ready to try again."
                SpeechRecognizer.ERROR_SERVER -> "Speech recognition server error."
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected. Tap the mic to try again."
                else -> "Speech recognition error ($error)."
            }

            if (error == SpeechRecognizer.ERROR_CLIENT) {
                _state.value = SpeechRecognitionState.Idle
            } else {
                _state.value = SpeechRecognitionState.Error(
                    message = message,
                    errorCode = error,
                    isRecoverable = error != SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS,
                    isSilenceOrNoMatch = isSilence,
                )
            }
        }

        override fun onResults(results: Bundle?) {
            if (!isSessionActive) return
            isSessionActive = false
            _rmsLevel.value = 0f
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val best = matches?.firstOrNull { it.isNotBlank() } ?: _partialText.value
            _partialText.value = ""
            if (best.isNotBlank()) {
                _state.value = SpeechRecognitionState.FinalResult(best.trim())
            } else {
                _state.value = SpeechRecognitionState.Error(
                    message = "No speech recognized. Try again.",
                    errorCode = SpeechRecognizer.ERROR_NO_MATCH,
                    isSilenceOrNoMatch = true,
                )
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            if (!isSessionActive) return
            val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val partial = matches?.firstOrNull { it.isNotBlank() }
            if (!partial.isNullOrBlank()) {
                _partialText.value = partial
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }
}
