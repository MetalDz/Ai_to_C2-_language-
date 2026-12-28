package com.example.speech

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val TAG = "VoiceRecorderManager"
private const val MIN_VALID_AUDIO_BYTES = 512L
private const val DEFAULT_MAX_AI_AUDIO_BYTES = 4 * 1024 * 1024

class VoiceRecorderManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var amplitudeJob: Job? = null
    private var playbackJob: Job? = null
    private var recordingFile: File? = null
    private var recordingStartedAtMs: Long = 0L

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _isPlayingBack = MutableStateFlow(false)
    val isPlayingBack: StateFlow<Boolean> = _isPlayingBack.asStateFlow()

    private val _hasRecording = MutableStateFlow(false)
    val hasRecording: StateFlow<Boolean> = _hasRecording.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _elapsedSeconds = MutableStateFlow(0)
    val elapsedSeconds: StateFlow<Int> = _elapsedSeconds.asStateFlow()

    private val _playbackProgress = MutableStateFlow(0f)
    val playbackProgress: StateFlow<Float> = _playbackProgress.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun startRecording(
        fileName: String = "shadow_take.m4a",
        compactForAi: Boolean = false,
    ) {
        stopPlayback()
        stopRecordingInternal(keepFile = false)
        _errorMessage.value = null

        val outFile = File(context.cacheDir, fileName)
        if (outFile.exists()) outFile.delete()
        recordingFile = outFile

        var createdRecorder: MediaRecorder? = null
        try {
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            createdRecorder = mr
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            if (compactForAi) {
                mr.setAudioChannels(1)
                mr.setAudioEncodingBitRate(48_000)
                mr.setAudioSamplingRate(16_000)
            } else {
                mr.setAudioEncodingBitRate(96_000)
                mr.setAudioSamplingRate(44_100)
            }
            mr.setOutputFile(outFile.absolutePath)
            mr.prepare()
            mr.start()
            recorder = mr
            createdRecorder = null
            recordingStartedAtMs = System.currentTimeMillis()
            _isRecording.value = true
            _hasRecording.value = false
            _elapsedSeconds.value = 0

            val startedAt = recordingStartedAtMs
            amplitudeJob = scope.launch {
                while (isActive && _isRecording.value) {
                    val activeRecorder = recorder ?: break
                    val maxAmp = runCatching { activeRecorder.maxAmplitude }.getOrDefault(0)
                    _amplitude.value = (maxAmp / 22_000f).coerceIn(0.06f, 1f)
                    _elapsedSeconds.value = ((System.currentTimeMillis() - startedAt) / 1000L).toInt()
                    delay(80L)
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start recording", e)
            createdRecorder?.let { runCatching { it.release() } }
            _errorMessage.value = "Could not start recording on this device."
            stopRecordingInternal(keepFile = false)
        }
    }

    /**
     * Reads recorded audio bytes off the main thread with a strict size cap to avoid ANRs and OOMs.
     */
    suspend fun readRecordingBytesAsync(maxBytes: Int = DEFAULT_MAX_AI_AUDIO_BYTES): ByteArray? =
        withContext(Dispatchers.IO) {
            val file = recordingFile ?: return@withContext null
            if (!file.exists()) return@withContext null
            val len = file.length()
            if (len < MIN_VALID_AUDIO_BYTES || len > maxBytes.toLong()) return@withContext null
            runCatching { file.readBytes() }.getOrNull()
        }

    fun setErrorMessage(message: String?) {
        _errorMessage.value = message
    }

    fun stopRecording() {
        if (!_isRecording.value) return
        stopRecordingInternal(keepFile = true)
    }

    private fun stopRecordingInternal(keepFile: Boolean) {
        amplitudeJob?.cancel()
        amplitudeJob = null
        val mr = recorder
        recorder = null
        val hadTooShortDuration = _isRecording.value &&
            (System.currentTimeMillis() - recordingStartedAtMs) < 250L
        _isRecording.value = false
        _amplitude.value = 0f

        if (mr != null) {
            // MediaRecorder.stop() throws RuntimeException if called immediately after start().
            if (!hadTooShortDuration) {
                runCatching { mr.stop() }.onFailure { Log.w(TAG, "MediaRecorder stop warning", it) }
            }
            runCatching { mr.release() }
        }
        val file = recordingFile
        val isValidFile = keepFile && !hadTooShortDuration &&
            file != null && file.exists() && file.length() >= MIN_VALID_AUDIO_BYTES
        _hasRecording.value = isValidFile
        if (!keepFile || (keepFile && !isValidFile)) {
            runCatching { file?.delete() }
            if (!keepFile) {
                recordingFile = null
                _elapsedSeconds.value = 0
            }
        }
    }

    fun togglePlayback() {
        if (_isPlayingBack.value) {
            stopPlayback()
            return
        }
        if (_isRecording.value) {
            stopRecordingInternal(keepFile = true)
        }
        val file = recordingFile
        if (file == null || !file.exists() || file.length() < MIN_VALID_AUDIO_BYTES) {
            _errorMessage.value = "Record your take first to play it back."
            return
        }
        _errorMessage.value = null
        var createdPlayer: MediaPlayer? = null
        try {
            val mp = MediaPlayer().apply {
                createdPlayer = this
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stopPlayback()
                }
                setOnErrorListener { _, _, _ ->
                    _errorMessage.value = "Couldn't play back recording."
                    stopPlayback()
                    true
                }
                setOnPreparedListener { prepared ->
                    if (player !== prepared) return@setOnPreparedListener
                    runCatching {
                        prepared.start()
                        _isPlayingBack.value = true
                        _playbackProgress.value = 0f
                        playbackJob = scope.launch {
                            while (isActive && _isPlayingBack.value) {
                                val active = player ?: break
                                val progress = runCatching {
                                    val duration = active.duration.coerceAtLeast(1)
                                    (active.currentPosition.toFloat() / duration).coerceIn(0f, 1f)
                                }.getOrNull() ?: break
                                _playbackProgress.value = progress
                                delay(60L)
                            }
                        }
                    }.onFailure { err ->
                        Log.e(TAG, "Failed to start MediaPlayer", err)
                        _errorMessage.value = "Couldn't play back recording."
                        stopPlayback()
                    }
                }
                prepareAsync()
            }
            player = mp
            createdPlayer = null
        } catch (e: Exception) {
            Log.e(TAG, "Failed to play back recording", e)
            createdPlayer?.let { runCatching { it.release() } }
            _errorMessage.value = "Couldn't play back recording."
            stopPlayback()
        }
    }

    fun stopPlayback() {
        playbackJob?.cancel()
        playbackJob = null
        val mp = player
        player = null
        _isPlayingBack.value = false
        _playbackProgress.value = 0f
        if (mp != null) {
            runCatching {
                if (mp.isPlaying) mp.stop()
            }
            runCatching { mp.release() }
        }
    }

    fun clearRecording() {
        stopPlayback()
        stopRecordingInternal(keepFile = false)
        _elapsedSeconds.value = 0
        _errorMessage.value = null
    }

    fun destroy() {
        clearRecording()
        scope.cancel()
    }
}
