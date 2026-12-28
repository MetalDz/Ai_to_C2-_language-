package com.example.speech

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaPlayer
import android.util.Log
import com.example.model.AiVoiceProfile
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File
import java.security.MessageDigest

private const val TAG = "AiVoiceManager"
private const val TTS_MODEL_NAME = "gemini-3.1-flash-tts-preview"
private const val TTS_TIMEOUT_MS = 20_000L
private const val DEFAULT_PCM_SAMPLE_RATE = 24_000
private const val MAX_CACHE_FILES = 40
private val RATE_REGEX = Regex("rate=(\\d+)", RegexOption.IGNORE_CASE)

private data class CachedAudio(
    val bytes: ByteArray,
    val mimeType: String,
)

/**
 * Synthesizes and caches natural neural speech via Firebase AI Logic (Gemini TTS)
 * across 10 distinct prebuilt voices (5 male, 5 female), with PCM AudioTrack and
 * container MediaPlayer playback.
 */
class AiVoiceManager(context: Context) {

    private val cacheDir = File(context.applicationContext.cacheDir, "ai_tts").apply { mkdirs() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var activeJob: Job? = null
    private var mediaPlayer: MediaPlayer? = null
    private var audioTrack: AudioTrack? = null

    private val _activeUtteranceId = MutableStateFlow<String?>(null)
    val activeUtteranceId: StateFlow<String?> = _activeUtteranceId.asStateFlow()

    private val _loadingUtteranceId = MutableStateFlow<String?>(null)
    val loadingUtteranceId: StateFlow<String?> = _loadingUtteranceId.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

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
        _loadingUtteranceId.value = utteranceId

        activeJob = scope.launch {
            try {
                val cached = withContext(Dispatchers.IO) {
                    readFromDiskCache(cleaned, languageTag, voice, slowPace)
                }
                val audio = cached ?: run {
                    val fetched = withTimeout(TTS_TIMEOUT_MS) {
                        synthesizeFromGemini(cleaned, languageTag, voice, slowPace)
                    }
                    withContext(Dispatchers.IO) {
                        writeToDiskCache(cleaned, languageTag, voice, slowPace, fetched)
                    }
                    fetched
                }

                _loadingUtteranceId.value = null
                playAudio(audio, utteranceId)
            } catch (ce: CancellationException) {
                if (_loadingUtteranceId.value == utteranceId) {
                    _loadingUtteranceId.value = null
                }
                if (ce is TimeoutCancellationException) {
                    Log.w(TAG, "AI voice synthesis timed out for $voice ($languageTag)")
                    onFallbackToDevice("AI voice timed out — using offline voice.")
                } else {
                    throw ce
                }
            } catch (e: Exception) {
                Log.w(TAG, "AI voice synthesis failed for ${voice.geminiVoiceName}: ${e.message}", e)
                if (_loadingUtteranceId.value == utteranceId) {
                    _loadingUtteranceId.value = null
                }
                onFallbackToDevice("AI voice unavailable — using offline voice.")
            }
        }
    }

    @OptIn(PublicPreviewAPI::class)
    private suspend fun synthesizeFromGemini(
        text: String,
        languageTag: String,
        voice: AiVoiceProfile,
        slowPace: Boolean,
    ): CachedAudio {
        val model = Firebase.ai.generativeModel(
            modelName = TTS_MODEL_NAME,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(
                    voice = Voice(voice.geminiVoiceName),
                    languageCode = languageTag,
                )
            },
        )

        val paceHint = if (slowPace) {
            "Speak slowly, clearly, and distinctly for a language learner shadowing every syllable: "
        } else {
            "Read aloud naturally with clear native pronunciation: "
        }

        val response = model.generateContent("$paceHint$text")
        val part = response.candidates.firstOrNull()
            ?.content?.parts
            ?.filterIsInstance<InlineDataPart>()
            ?.firstOrNull { it.inlineData.isNotEmpty() }
            ?: throw IllegalStateException("AI voice returned no audio bytes.")

        return CachedAudio(
            bytes = part.inlineData,
            mimeType = part.mimeType.ifBlank { "audio/L16;codec=pcm;rate=$DEFAULT_PCM_SAMPLE_RATE" },
        )
    }

    private fun playAudio(audio: CachedAudio, utteranceId: String) {
        val lowerMime = audio.mimeType.lowercase()
        val isRawPcm = lowerMime.contains("pcm") || lowerMime.contains("l16")
        if (isRawPcm) {
            val sampleRate = RATE_REGEX.find(lowerMime)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?: DEFAULT_PCM_SAMPLE_RATE
            playPcmBytes(audio.bytes, sampleRate.coerceIn(8_000, 48_000), utteranceId)
        } else {
            playContainerBytes(audio.bytes, lowerMime, utteranceId)
        }
    }

    private fun playPcmBytes(pcm: ByteArray, sampleRate: Int, utteranceId: String) {
        if (pcm.isEmpty()) return
        val minBuf = AudioTrack.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(pcm.size)

        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val format = AudioFormat.Builder()
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .setSampleRate(sampleRate)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .build()

        val track = AudioTrack.Builder()
            .setAudioAttributes(attrs)
            .setAudioFormat(format)
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()

        audioTrack = track
        _activeUtteranceId.value = utteranceId
        _isPlaying.value = true

        val totalFrames = (pcm.size / 2).coerceAtLeast(1)
        track.write(pcm, 0, pcm.size)
        track.notificationMarkerPosition = totalFrames
        track.setPlaybackPositionUpdateListener(object : AudioTrack.OnPlaybackPositionUpdateListener {
            override fun onMarkerReached(t: AudioTrack?) {
                if (audioTrack === t) {
                    releaseAudioTrack()
                    if (_activeUtteranceId.compareAndSet(utteranceId, null)) {
                        _isPlaying.value = false
                    }
                }
            }

            override fun onPeriodicNotification(t: AudioTrack?) = Unit
        })
        track.play()
    }

    private fun playContainerBytes(bytes: ByteArray, mimeType: String, utteranceId: String) {
        val ext = when {
            "wav" in mimeType -> ".wav"
            "ogg" in mimeType -> ".ogg"
            "mp4" in mimeType || "m4a" in mimeType -> ".m4a"
            else -> ".mp3"
        }
        scope.launch {
            val tempFile = withContext(Dispatchers.IO) {
                File(cacheDir, "play_tmp$ext").apply { writeBytes(bytes) }
            }
            val player = MediaPlayer()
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
                        prepared.start()
                    }
                }
                player.setOnCompletionListener {
                    if (mediaPlayer === player) {
                        releaseMediaPlayer()
                        if (_activeUtteranceId.compareAndSet(utteranceId, null)) {
                            _isPlaying.value = false
                        }
                    }
                }
                player.setOnErrorListener { _, _, _ ->
                    if (mediaPlayer === player) {
                        releaseMediaPlayer()
                        if (_activeUtteranceId.compareAndSet(utteranceId, null)) {
                            _isPlaying.value = false
                        }
                    }
                    true
                }
                player.prepareAsync()
            } catch (e: Exception) {
                Log.w(TAG, "Failed playing AI audio container", e)
                releaseMediaPlayer()
                if (_activeUtteranceId.compareAndSet(utteranceId, null)) {
                    _isPlaying.value = false
                }
            }
        }
    }

    private fun cacheKey(text: String, lang: String, voice: AiVoiceProfile, slow: Boolean): String {
        val raw = "${voice.geminiVoiceName}|$lang|$slow|$text"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(28)
    }

    private fun readFromDiskCache(
        text: String,
        lang: String,
        voice: AiVoiceProfile,
        slow: Boolean,
    ): CachedAudio? {
        val key = cacheKey(text, lang, voice, slow)
        val dataFile = File(cacheDir, "$key.bin")
        val metaFile = File(cacheDir, "$key.mime")
        if (!dataFile.exists() || dataFile.length() < 128L) return null
        return runCatching {
            val mime = if (metaFile.exists()) metaFile.readText() else "audio/L16;codec=pcm;rate=$DEFAULT_PCM_SAMPLE_RATE"
            dataFile.setLastModified(System.currentTimeMillis())
            CachedAudio(dataFile.readBytes(), mime)
        }.getOrNull()
    }

    private fun writeToDiskCache(
        text: String,
        lang: String,
        voice: AiVoiceProfile,
        slow: Boolean,
        audio: CachedAudio,
    ) {
        if (audio.bytes.size > 5 * 1024 * 1024) return
        val key = cacheKey(text, lang, voice, slow)
        runCatching {
            File(cacheDir, "$key.bin").writeBytes(audio.bytes)
            File(cacheDir, "$key.mime").writeText(audio.mimeType)
            pruneDiskCache()
        }
    }

    private fun pruneDiskCache() {
        val bins = cacheDir.listFiles { f -> f.extension == "bin" } ?: return
        if (bins.size <= MAX_CACHE_FILES) return
        bins.sortedBy { it.lastModified() }
            .take(bins.size - MAX_CACHE_FILES)
            .forEach { old ->
                old.delete()
                File(cacheDir, "${old.nameWithoutExtension}.mime").delete()
            }
    }

    fun stop() {
        activeJob?.cancel()
        activeJob = null
        releaseMediaPlayer()
        releaseAudioTrack()
        _loadingUtteranceId.value = null
        _activeUtteranceId.value = null
        _isPlaying.value = false
    }

    private fun releaseMediaPlayer() {
        val p = mediaPlayer
        mediaPlayer = null
        runCatching { p?.stop() }
        runCatching { p?.release() }
    }

    private fun releaseAudioTrack() {
        val t = audioTrack
        audioTrack = null
        runCatching { t?.stop() }
        runCatching { t?.release() }
    }

    fun shutdown() {
        stop()
        scope.cancel()
    }
}
