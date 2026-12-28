package com.example.speech

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.util.LruCache
import com.example.model.AiVoiceProfile
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "AiVoiceManager"
private const val TTS_MODEL_NAME = "gemini-3.1-flash-tts-preview"
private const val TTS_TIMEOUT_MS = 10_000L
private const val TTS_RETRY_TIMEOUT_MS = 6_000L
private const val FAILURE_COOLDOWN_MS = 30_000L
private const val FAILURES_BEFORE_COOLDOWN = 2
private const val DEFAULT_PCM_SAMPLE_RATE = 24_000
private const val MAX_MEMORY_CACHE_BYTES = 4 * 1024 * 1024 // 4 MB instant-replay cache
private const val MAX_CACHE_FILES = 40
private const val MAX_CACHE_BYTES = 18L * 1024L * 1024L // 18 MB disk cache ceiling
private const val TOUCH_INTERVAL_MS = 60_000L
private const val MAX_MODEL_CACHE = 16
private val RATE_REGEX = Regex("rate=(\\d+)", RegexOption.IGNORE_CASE)
private val HEX_CHARS = "0123456789abcdef".toCharArray()

private data class CachedAudio(
    val bytes: ByteArray,
    val mimeType: String,
)

/**
 * Synthesizes and caches natural neural speech via Firebase AI Logic (Gemini TTS)
 * across 10 distinct prebuilt voices (5 male, 5 female), with instant in-memory LRU
 * cache, disk cache, transient retry, failure cooldown, watchdog cleanup, and safe
 * fallback to offline device TTS on any synthesis or playback error.
 */
class AiVoiceManager(context: Context) {

    private val cacheDir = File(context.applicationContext.cacheDir, "ai_tts").apply { mkdirs() }
    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val modelCache = ConcurrentHashMap<String, GenerativeModel>()
    private val memoryCache = object : LruCache<String, CachedAudio>(MAX_MEMORY_CACHE_BYTES) {
        override fun sizeOf(key: String, value: CachedAudio): Int = value.bytes.size.coerceAtLeast(1)
    }

    private var activeJob: Job? = null
    private var watchdogJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null
    private var audioTrack: AudioTrack? = null
    private var activeTempFile: File? = null

    @Volatile
    private var consecutiveFailures = 0
    @Volatile
    private var cooldownUntilElapsedMs = 0L

    private val _activeUtteranceId = MutableStateFlow<String?>(null)
    val activeUtteranceId: StateFlow<String?> = _activeUtteranceId.asStateFlow()

    private val _loadingUtteranceId = MutableStateFlow<String?>(null)
    val loadingUtteranceId: StateFlow<String?> = _loadingUtteranceId.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    fun resetCooldown() {
        consecutiveFailures = 0
        cooldownUntilElapsedMs = 0L
    }

    fun speak(
        text: String,
        languageTag: String,
        utteranceId: String,
        voice: AiVoiceProfile,
        slowPace: Boolean = false,
        onFallbackToDevice: (reason: String) -> Unit,
    ) {
        val cleaned = TextToSpeechManager.sanitizeForSpeech(text)
        if (cleaned.isBlank()) return

        if (_activeUtteranceId.value == utteranceId || _loadingUtteranceId.value == utteranceId) {
            stop()
            return
        }

        stop()

        val key = cacheKey(cleaned, languageTag, voice, slowPace)

        // 1. Instant 0ms in-memory replay
        val memHit = synchronized(memoryCache) { memoryCache.get(key) }
        if (memHit != null) {
            playAudio(memHit, utteranceId, onFallbackToDevice)
            return
        }

        // 2. Skip slow remote waits if AI TTS just failed repeatedly (instant offline fallback)
        if (SystemClock.elapsedRealtime() < cooldownUntilElapsedMs) {
            onFallbackToDevice("AI voice cooling down — using offline voice.")
            return
        }

        _loadingUtteranceId.value = utteranceId

        activeJob = scope.launch {
            try {
                val diskHit = withContext(Dispatchers.IO) { readFromDiskCache(key) }
                val audio = if (diskHit != null) {
                    synchronized(memoryCache) { memoryCache.put(key, diskHit) }
                    diskHit
                } else {
                    val fetched = synthesizeWithRetry(cleaned, languageTag, voice, slowPace)
                    resetCooldown()
                    synchronized(memoryCache) { memoryCache.put(key, fetched) }
                    withContext(Dispatchers.IO) { writeToDiskCache(key, fetched) }
                    fetched
                }

                currentCoroutineContext().ensureActive()
                _loadingUtteranceId.value = null
                playAudio(audio, utteranceId, onFallbackToDevice)
            } catch (ce: CancellationException) {
                if (_loadingUtteranceId.value == utteranceId) {
                    _loadingUtteranceId.value = null
                }
                if (ce is TimeoutCancellationException) {
                    currentCoroutineContext().ensureActive()
                    recordFailure()
                    Log.w(TAG, "AI voice synthesis timed out for ${voice.geminiVoiceName} ($languageTag)")
                    onFallbackToDevice("AI voice timed out — using offline voice.")
                } else {
                    throw ce
                }
            } catch (e: Exception) {
                recordFailure()
                Log.w(TAG, "AI voice synthesis failed for ${voice.geminiVoiceName}: ${e.message}", e)
                if (_loadingUtteranceId.value == utteranceId) {
                    _loadingUtteranceId.value = null
                }
                onFallbackToDevice("AI voice unavailable — using offline voice.")
            }
        }
    }

    private fun recordFailure() {
        val next = consecutiveFailures + 1
        consecutiveFailures = next
        if (next >= FAILURES_BEFORE_COOLDOWN) {
            cooldownUntilElapsedMs = SystemClock.elapsedRealtime() + FAILURE_COOLDOWN_MS
        }
    }

    private fun isNonRetryableError(e: Throwable): Boolean {
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            return "app check" in msg || "403" in msg || "401" in msg
        }
        return false
    }

    @OptIn(PublicPreviewAPI::class)
    private fun getOrCreateModel(voice: AiVoiceProfile, languageTag: String?): GenerativeModel {
        val key = "${voice.geminiVoiceName}|${languageTag.orEmpty()}"
        modelCache[key]?.let { return it }
        if (modelCache.size >= MAX_MODEL_CACHE) {
            modelCache.clear()
        }
        val created = Firebase.ai.generativeModel(
            modelName = TTS_MODEL_NAME,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = if (!languageTag.isNullOrBlank()) {
                    SpeechConfig(
                        voice = Voice(voice.geminiVoiceName),
                        languageCode = languageTag,
                    )
                } else {
                    SpeechConfig(voice = Voice(voice.geminiVoiceName))
                }
            },
        )
        modelCache[key] = created
        return created
    }

    private suspend fun synthesizeWithRetry(
        text: String,
        languageTag: String,
        voice: AiVoiceProfile,
        slowPace: Boolean,
    ): CachedAudio {
        val prompt = buildTtsPrompt(text, slowPace)
        try {
            return withTimeout(TTS_TIMEOUT_MS) {
                synthesizeFromGemini(prompt, languageTag, voice)
            }
        } catch (ce: CancellationException) {
            if (ce is TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                throw ce
            }
            throw ce
        } catch (e: Exception) {
            if (isNonRetryableError(e)) throw e
            Log.w(TAG, "First AI voice attempt failed (${e.message}); retrying without language override")
        }

        // Single fast retry with bare text and auto-detected language for flaky empty/locale responses.
        return withTimeout(TTS_RETRY_TIMEOUT_MS) {
            synthesizeFromGemini(text, languageTag = null, voice = voice)
        }
    }

    private fun buildTtsPrompt(text: String, slowPace: Boolean): String = when {
        slowPace -> "Speak slowly and clearly: $text"
        text.length <= 3 -> "Say clearly: $text"
        else -> text
    }

    private suspend fun synthesizeFromGemini(
        prompt: String,
        languageTag: String?,
        voice: AiVoiceProfile,
    ): CachedAudio {
        val model = getOrCreateModel(voice, languageTag)
        val response = model.generateContent(prompt)
        val audioPart = response.candidates
            .asSequence()
            .flatMap { it.content.parts.asSequence() }
            .filterIsInstance<InlineDataPart>()
            .firstOrNull { it.inlineData.isNotEmpty() }
            ?: throw IllegalStateException("AI voice returned no audio bytes.")

        return CachedAudio(
            bytes = audioPart.inlineData,
            mimeType = audioPart.mimeType.ifBlank { "audio/L16;codec=pcm;rate=$DEFAULT_PCM_SAMPLE_RATE" },
        )
    }

    private fun playAudio(
        audio: CachedAudio,
        utteranceId: String,
        onFallbackToDevice: (reason: String) -> Unit,
    ) {
        val lowerMime = audio.mimeType.lowercase()
        val isRawPcm = lowerMime.contains("pcm") || lowerMime.contains("l16")
        if (isRawPcm) {
            val sampleRate = RATE_REGEX.find(lowerMime)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: DEFAULT_PCM_SAMPLE_RATE
            playPcmBytes(audio.bytes, sampleRate.coerceIn(8_000, 48_000), utteranceId, onFallbackToDevice)
        } else {
            scope.launch {
                playContainerBytes(audio.bytes, lowerMime, utteranceId, onFallbackToDevice)
            }
        }
    }

    private fun playPcmBytes(
        pcm: ByteArray,
        sampleRate: Int,
        utteranceId: String,
        onFallbackToDevice: (reason: String) -> Unit,
    ) {
        // Ensure even byte length for 16-bit PCM samples
        val alignedSize = pcm.size and 1.inv()
        if (alignedSize <= 0) {
            onFallbackToDevice("AI voice clip was empty — using offline voice.")
            return
        }

        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(alignedSize)

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        var track: AudioTrack? = null
        try {
            track = AudioTrack.Builder()
                .setAudioAttributes(attrs)
                .setAudioFormat(format)
                .setBufferSizeInBytes(minBuf)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            if (track.state != AudioTrack.STATE_INITIALIZED) {
                throw IllegalStateException("AudioTrack failed to initialize.")
            }

            val written = track.write(pcm, 0, alignedSize)
            if (written <= 0) {
                throw IllegalStateException("AudioTrack write failed ($written).")
            }

            val totalFrames = (written / 2).coerceAtLeast(1)
            val markerFrame = (totalFrames - 1).coerceAtLeast(1)
            val expectedDurationMs = (totalFrames * 1000L / sampleRate.coerceAtLeast(1)) + 1_200L

            audioTrack = track
            _activeUtteranceId.value = utteranceId
            _isPlaying.value = true

            val currentTrack = track
            track.notificationMarkerPosition = markerFrame
            track.setPlaybackPositionUpdateListener(
                object : AudioTrack.OnPlaybackPositionUpdateListener {
                    override fun onMarkerReached(t: AudioTrack?) {
                        if (audioTrack === t && t === currentTrack) {
                            finishPlayback(utteranceId)
                        }
                    }

                    override fun onPeriodicNotification(t: AudioTrack?) = Unit
                },
                mainHandler,
            )
            track.play()

            // Safety watchdog in case MODE_STATIC drops onMarkerReached on short clips/devices.
            watchdogJob?.cancel()
            watchdogJob = scope.launch {
                delay(expectedDurationMs.coerceIn(1_500L, 60_000L))
                if (audioTrack === currentTrack && _activeUtteranceId.value == utteranceId) {
                    finishPlayback(utteranceId)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed playing AI PCM audio", e)
            runCatching { track?.stop() }
            runCatching { track?.release() }
            if (audioTrack === track) {
                audioTrack = null
            }
            if (_activeUtteranceId.compareAndSet(utteranceId, null)) {
                _isPlaying.value = false
            }
            onFallbackToDevice("Couldn't play AI audio — using offline voice.")
        }
    }

    private suspend fun playContainerBytes(
        bytes: ByteArray,
        mimeType: String,
        utteranceId: String,
        onFallbackToDevice: (reason: String) -> Unit,
    ) {
        val ext = when {
            "wav" in mimeType -> ".wav"
            "ogg" in mimeType -> ".ogg"
            "mp4" in mimeType || "m4a" in mimeType -> ".m4a"
            else -> ".mp3"
        }
        val tempFile = withContext(Dispatchers.IO) {
            cacheDir.mkdirs()
            File.createTempFile("play_tmp_", ext, cacheDir).apply { writeBytes(bytes) }
        }
        currentCoroutineContext().ensureActive()

        val player = MediaPlayer()
        activeTempFile = tempFile
        mediaPlayer = player
        _activeUtteranceId.value = utteranceId
        _isPlaying.value = true
        try {
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build(),
            )
            player.setDataSource(tempFile.absolutePath)
            player.setOnPreparedListener { prepared ->
                if (mediaPlayer === prepared) {
                    runCatching { prepared.start() }.onFailure {
                        finishPlayback(utteranceId)
                        onFallbackToDevice("Couldn't play AI audio — using offline voice.")
                    }
                }
            }
            player.setOnCompletionListener {
                if (mediaPlayer === player) {
                    finishPlayback(utteranceId)
                }
            }
            player.setOnErrorListener { _, _, _ ->
                if (mediaPlayer === player) {
                    finishPlayback(utteranceId)
                    onFallbackToDevice("Couldn't play AI audio — using offline voice.")
                }
                true
            }
            player.prepareAsync()
        } catch (e: Exception) {
            Log.w(TAG, "Failed playing AI audio container", e)
            finishPlayback(utteranceId)
            onFallbackToDevice("Couldn't play AI audio — using offline voice.")
        }
    }

    private fun finishPlayback(utteranceId: String) {
        watchdogJob?.cancel()
        watchdogJob = null
        releaseMediaPlayer()
        releaseAudioTrack()
        if (_activeUtteranceId.compareAndSet(utteranceId, null)) {
            _isPlaying.value = false
        }
    }

    private fun cacheKey(text: String, lang: String, voice: AiVoiceProfile, slow: Boolean): String {
        val raw = "${voice.geminiVoiceName}|$lang|$slow|$text"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        val out = CharArray(28)
        for (i in 0 until 14) {
            val v = digest[i].toInt() and 0xFF
            out[i * 2] = HEX_CHARS[v ushr 4]
            out[i * 2 + 1] = HEX_CHARS[v and 0x0F]
        }
        return String(out)
    }

    private fun readFromDiskCache(key: String): CachedAudio? {
        val dataFile = File(cacheDir, "$key.bin")
        val metaFile = File(cacheDir, "$key.mime")
        if (!dataFile.exists() || dataFile.length() < 128L) return null
        return runCatching {
            val mime = if (metaFile.exists()) metaFile.readText() else "audio/L16;codec=pcm;rate=$DEFAULT_PCM_SAMPLE_RATE"
            val now = System.currentTimeMillis()
            if (now - dataFile.lastModified() > TOUCH_INTERVAL_MS) {
                dataFile.setLastModified(now)
            }
            CachedAudio(dataFile.readBytes(), mime)
        }.getOrNull()
    }

    private fun writeToDiskCache(key: String, audio: CachedAudio) {
        if (audio.bytes.size > 5 * 1024 * 1024) return
        runCatching {
            cacheDir.mkdirs()
            val dataTmp = File(cacheDir, "$key.bin.tmp")
            val dataFinal = File(cacheDir, "$key.bin")
            val metaTmp = File(cacheDir, "$key.mime.tmp")
            val metaFinal = File(cacheDir, "$key.mime")
            dataTmp.writeBytes(audio.bytes)
            metaTmp.writeText(audio.mimeType)
            if (!dataTmp.renameTo(dataFinal)) {
                dataTmp.copyTo(dataFinal, overwrite = true)
                dataTmp.delete()
            }
            if (!metaTmp.renameTo(metaFinal)) {
                metaTmp.copyTo(metaFinal, overwrite = true)
                metaTmp.delete()
            }
            pruneDiskCache()
        }
    }

    private fun pruneDiskCache() {
        val bins = cacheDir.listFiles { f -> f.extension == "bin" } ?: return
        var totalBytes = bins.sumOf { it.length() }
        if (bins.size <= MAX_CACHE_FILES && totalBytes <= MAX_CACHE_BYTES) return
        val sorted = bins.sortedBy { it.lastModified() }
        var remainingCount = sorted.size
        for (old in sorted) {
            if (remainingCount <= MAX_CACHE_FILES && totalBytes <= MAX_CACHE_BYTES) break
            totalBytes -= old.length()
            remainingCount -= 1
            old.delete()
            File(cacheDir, "${old.nameWithoutExtension}.mime").delete()
        }
    }

    fun stop() {
        activeJob?.cancel()
        activeJob = null
        watchdogJob?.cancel()
        watchdogJob = null
        releaseMediaPlayer()
        releaseAudioTrack()
        _loadingUtteranceId.value = null
        _activeUtteranceId.value = null
        _isPlaying.value = false
    }

    private fun releaseMediaPlayer() {
        val p = mediaPlayer
        val tmp = activeTempFile
        mediaPlayer = null
        activeTempFile = null
        runCatching { p?.reset() }
        runCatching { p?.release() }
        runCatching { tmp?.delete() }
    }

    private fun releaseAudioTrack() {
        val t = audioTrack
        audioTrack = null
        runCatching { t?.pause() }
        runCatching { t?.flush() }
        runCatching { t?.stop() }
        runCatching { t?.release() }
    }

    fun shutdown() {
        stop()
        synchronized(memoryCache) { memoryCache.evictAll() }
        modelCache.clear()
        runCatching {
            cacheDir.listFiles { f -> f.name.startsWith("play_tmp_") || f.extension == "tmp" }
                ?.forEach { it.delete() }
        }
        scope.cancel()
    }
}
