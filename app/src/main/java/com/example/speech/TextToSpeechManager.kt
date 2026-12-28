package com.example.speech

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import com.example.model.AiVoiceProfile
import com.example.model.VoiceGender
import java.util.Locale

private const val TAG = "TextToSpeechMgr"
private const val NATURAL_SPEECH_PITCH = 0.98f
private const val CLEAR_SHADOW_PITCH = 1.0f

data class UtteranceEvent(
    val utteranceId: String,
    val succeeded: Boolean,
)

private data class PendingSpeech(
    val text: String,
    val languageTag: String,
    val utteranceId: String,
    val speechRate: Float,
    val pitch: Float,
    val queueMode: Int,
)

class TextToSpeechManager(context: Context) {

    private var tts: TextToSpeech? = null
    @Volatile
    private var isInitialized = false
    private val pendingQueue = ArrayDeque<PendingSpeech>()
    private val queueLock = Any()
    private val bestVoiceCache = mutableMapOf<String, Voice?>()
    @Volatile
    private var preferredProfile: AiVoiceProfile = AiVoiceProfile.CHARON

    private val _activeUtteranceId = MutableStateFlow<String?>(null)
    val activeUtteranceId: StateFlow<String?> = _activeUtteranceId.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _utteranceCompleted = MutableSharedFlow<UtteranceEvent>(extraBufferCapacity = 32)
    val utteranceCompleted: SharedFlow<UtteranceEvent> = _utteranceCompleted.asSharedFlow()

    init {
        try {
            tts = TextToSpeech(context.applicationContext) { status ->
                val ok = status == TextToSpeech.SUCCESS
                isInitialized = ok
                if (ok) {
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _activeUtteranceId.value = utteranceId
                            _isSpeaking.value = true
                        }

                        override fun onDone(utteranceId: String?) {
                            if (_activeUtteranceId.compareAndSet(utteranceId, null)) {
                                _isSpeaking.value = false
                            }
                            if (!utteranceId.isNullOrEmpty()) {
                                _utteranceCompleted.tryEmit(UtteranceEvent(utteranceId, succeeded = true))
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            if (_activeUtteranceId.compareAndSet(utteranceId, null)) {
                                _isSpeaking.value = false
                            }
                            if (!utteranceId.isNullOrEmpty()) {
                                _utteranceCompleted.tryEmit(UtteranceEvent(utteranceId, succeeded = false))
                            }
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            Log.w(TAG, "TTS error ($errorCode) for utterance=$utteranceId")
                            if (_activeUtteranceId.compareAndSet(utteranceId, null)) {
                                _isSpeaking.value = false
                            }
                            if (!utteranceId.isNullOrEmpty()) {
                                _utteranceCompleted.tryEmit(UtteranceEvent(utteranceId, succeeded = false))
                            }
                        }

                        override fun onStop(utteranceId: String?, interrupted: Boolean) {
                            if (_activeUtteranceId.compareAndSet(utteranceId, null)) {
                                _isSpeaking.value = false
                            }
                        }
                    })
                    flushPendingQueue()
                } else {
                    Log.w(TAG, "TextToSpeech initialization failed with status=$status")
                    synchronized(queueLock) {
                        while (pendingQueue.isNotEmpty()) {
                            val item = pendingQueue.removeFirst()
                            _utteranceCompleted.tryEmit(UtteranceEvent(item.utteranceId, succeeded = false))
                        }
                    }
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error creating TextToSpeech engine", e)
        }
    }

    fun setVoiceProfile(profile: AiVoiceProfile) {
        if (preferredProfile.id != profile.id) {
            preferredProfile = profile
            synchronized(bestVoiceCache) { bestVoiceCache.clear() }
        }
    }

    /**
     * Speaks a single utterance immediately, toggling off if the same utteranceId is currently playing.
     */
    fun speak(
        text: String,
        languageTag: String,
        utteranceId: String,
        speechRate: Float = 1.0f,
    ) {
        val profile = preferredProfile
        speakWithRate(
            text = text,
            languageTag = languageTag,
            utteranceId = utteranceId,
            speechRate = (speechRate * profile.rateMultiplier).coerceIn(0.65f, 1.35f),
            pitch = profile.pitchFallback,
        )
    }

    /**
     * Speaks an utterance immediately at a specific speed and pitch (used for slow accent shadowing drills).
     */
    fun speakWithRate(
        text: String,
        languageTag: String,
        utteranceId: String,
        speechRate: Float,
        pitch: Float = CLEAR_SHADOW_PITCH,
    ) {
        val cleaned = sanitizeForSpeech(text)
        if (cleaned.isBlank()) {
            _utteranceCompleted.tryEmit(UtteranceEvent(utteranceId, succeeded = false))
            return
        }

        if (_activeUtteranceId.value == utteranceId && _isSpeaking.value) {
            stop()
            return
        }

        dispatchSpeech(
            PendingSpeech(
                text = cleaned,
                languageTag = languageTag,
                utteranceId = utteranceId,
                speechRate = speechRate,
                pitch = pitch,
                queueMode = TextToSpeech.QUEUE_FLUSH,
            ),
        )
    }

    /**
     * Enqueues a streamed sentence segment so live AI replies start speaking immediately.
     */
    fun enqueueSpeak(
        text: String,
        languageTag: String,
        utteranceId: String,
        speechRate: Float = 1.0f,
        flushExisting: Boolean = false,
    ) {
        val cleaned = sanitizeForSpeech(text)
        if (cleaned.isBlank()) {
            _utteranceCompleted.tryEmit(UtteranceEvent(utteranceId, succeeded = true))
            return
        }

        dispatchSpeech(
            PendingSpeech(
                text = cleaned,
                languageTag = languageTag,
                utteranceId = utteranceId,
                speechRate = speechRate,
                pitch = NATURAL_SPEECH_PITCH,
                queueMode = if (flushExisting) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD,
            ),
        )
    }

    /**
     * Inserts a short natural breathing pause between streamed sentences so speech sounds relaxed and human.
     */
    fun enqueuePause(durationMs: Long, utteranceId: String) {
        if (!isInitialized || durationMs <= 0L) return
        try {
            tts?.playSilentUtterance(durationMs.coerceIn(60L, 450L), TextToSpeech.QUEUE_ADD, utteranceId)
        } catch (e: Exception) {
            Log.w(TAG, "Failed playing natural pause", e)
        }
    }

    /**
     * Emits a silent completion marker at the end of a queued stream if nothing else was queued.
     */
    fun emitSilentEndMarker(languageTag: String, utteranceId: String) {
        if (!isInitialized) {
            _utteranceCompleted.tryEmit(UtteranceEvent(utteranceId, succeeded = true))
            return
        }
        try {
            val engine = tts
            if (engine == null) {
                _utteranceCompleted.tryEmit(UtteranceEvent(utteranceId, succeeded = true))
                return
            }
            val locale = Locale.forLanguageTag(languageTag)
            applyBestVoiceForLocale(engine, locale, languageTag)
            engine.playSilentUtterance(120L, TextToSpeech.QUEUE_ADD, utteranceId)
        } catch (e: Exception) {
            Log.w(TAG, "Failed playing silent end marker", e)
            _utteranceCompleted.tryEmit(UtteranceEvent(utteranceId, succeeded = true))
        }
    }

    private fun dispatchSpeech(item: PendingSpeech) {
        if (!isInitialized) {
            synchronized(queueLock) {
                if (item.queueMode == TextToSpeech.QUEUE_FLUSH) {
                    pendingQueue.clear()
                }
                pendingQueue.addLast(item)
            }
            return
        }
        speakInternal(item)
    }

    private fun flushPendingQueue() {
        val items = synchronized(queueLock) {
            val copy = pendingQueue.toList()
            pendingQueue.clear()
            copy
        }
        items.forEach { speakInternal(it) }
    }

    private fun applyBestVoiceForLocale(engine: TextToSpeech, locale: Locale, languageTag: String) {
        val profile = preferredProfile
        val cacheKey = "$languageTag|${profile.gender.name}|${profile.id}"
        val cached = synchronized(bestVoiceCache) {
            if (bestVoiceCache.containsKey(cacheKey)) {
                return@synchronized Pair(true, bestVoiceCache[cacheKey])
            }
            Pair(false, null)
        }

        val chosenVoice = if (cached.first) {
            cached.second
        } else {
            val candidate = runCatching {
                val targetLang = locale.language.lowercase(Locale.ROOT)
                val targetCountry = locale.country.lowercase(Locale.ROOT)
                val matchingVoices = engine.voices
                    ?.filter { voice ->
                        voice.locale.language.equals(targetLang, ignoreCase = true) &&
                            !voice.isNetworkConnectionRequired &&
                            voice.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) != true
                    }
                    .orEmpty()
                val sortedVoices = matchingVoices.sortedByDescending { voice ->
                    var score = voice.quality * 10
                    if (targetCountry.isNotEmpty() && voice.locale.country.equals(targetCountry, ignoreCase = true)) {
                        score += 400
                    }
                    val lowerName = voice.name.lowercase(Locale.ROOT)
                    if ("neural" in lowerName || "natural" in lowerName || "enhanced" in lowerName || "studio" in lowerName) {
                        score += 180
                    }
                    if ("wavenet" in lowerName || "local" in lowerName) {
                        score += 80
                    }
                    val isLikelyMale = "male" in lowerName && "female" !in lowerName ||
                        "-m-" in lowerName || "_m_" in lowerName || lowerName.endsWith("-m") ||
                        "iom" in lowerName || "sfg" !in lowerName && ("tpd" in lowerName || "iol" in lowerName)
                    val isLikelyFemale = "female" in lowerName || "-f-" in lowerName || "_f_" in lowerName ||
                        lowerName.endsWith("-f") || "iob" in lowerName || "sfg" in lowerName || "tpc" in lowerName
                    when (profile.gender) {
                        VoiceGender.MALE -> {
                            if (isLikelyMale) score += 260
                            if (isLikelyFemale) score -= 180
                        }
                        VoiceGender.FEMALE -> {
                            if (isLikelyFemale) score += 260
                            if (isLikelyMale) score -= 180
                        }
                    }
                    score -= voice.latency
                    score
                }
                if (sortedVoices.size > 1) {
                    val genderBucket = if (profile.gender == VoiceGender.MALE) {
                        AiVoiceProfile.maleVoices.indexOf(profile)
                    } else {
                        AiVoiceProfile.femaleVoices.indexOf(profile)
                    }.coerceAtLeast(0)
                    // Prefer top quality voice, gently cycling among same-country matches for variety
                    val topCountry = sortedVoices.first().locale.country
                    val sameRegion = sortedVoices.filter { it.locale.country.equals(topCountry, ignoreCase = true) }
                    sameRegion.getOrNull(genderBucket % sameRegion.size.coerceAtLeast(1)) ?: sortedVoices.first()
                } else {
                    sortedVoices.firstOrNull()
                }
            }.getOrNull()
            synchronized(bestVoiceCache) {
                bestVoiceCache[cacheKey] = candidate
            }
            candidate
        }

        if (chosenVoice != null) {
            val voiceResult = runCatching { engine.setVoice(chosenVoice) }.getOrDefault(TextToSpeech.ERROR)
            if (voiceResult == TextToSpeech.SUCCESS) return
        }

        val langResult = engine.setLanguage(locale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            Log.w(TAG, "TTS locale $languageTag not fully supported; falling back to default.")
            engine.language = Locale.getDefault()
        }
    }

    private fun speakInternal(item: PendingSpeech) {
        val engine = tts ?: run {
            _utteranceCompleted.tryEmit(UtteranceEvent(item.utteranceId, succeeded = false))
            return
        }
        try {
            val locale = Locale.forLanguageTag(item.languageTag)
            applyBestVoiceForLocale(engine, locale, item.languageTag)
            engine.setSpeechRate(item.speechRate.coerceIn(0.6f, 1.4f))
            engine.setPitch(item.pitch.coerceIn(0.80f, 1.20f))
            val status = engine.speak(item.text, item.queueMode, null, item.utteranceId)
            if (status == TextToSpeech.SUCCESS) {
                _activeUtteranceId.value = item.utteranceId
                _isSpeaking.value = true
            } else {
                Log.w(TAG, "engine.speak returned status=$status for id=${item.utteranceId}")
                _activeUtteranceId.value = null
                _isSpeaking.value = false
                _utteranceCompleted.tryEmit(UtteranceEvent(item.utteranceId, succeeded = false))
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed speaking text", e)
            _activeUtteranceId.value = null
            _isSpeaking.value = false
            _utteranceCompleted.tryEmit(UtteranceEvent(item.utteranceId, succeeded = false))
        }
    }

    fun stop() {
        synchronized(queueLock) {
            pendingQueue.clear()
        }
        try {
            tts?.stop()
        } catch (e: Exception) {
            Log.w(TAG, "Error stopping TTS", e)
        }
        _activeUtteranceId.value = null
        _isSpeaking.value = false
    }

    fun shutdown() {
        synchronized(queueLock) {
            pendingQueue.clear()
        }
        synchronized(bestVoiceCache) {
            bestVoiceCache.clear()
        }
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (e: Exception) {
            Log.w(TAG, "Error shutting down TTS", e)
        } finally {
            tts = null
            isInitialized = false
            _activeUtteranceId.value = null
            _isSpeaking.value = false
        }
    }

    companion object {
        private val MARKDOWN_CHARS_REGEX = Regex("[*_`#~>]+")
        private val MULTI_SPACE_REGEX = Regex("\\s+")
        private val EMOJI_MISC_REGEX = Regex("[\\p{So}\\p{Cn}]+")

        fun sanitizeForSpeech(raw: String): String {
            return raw
                .replace(MARKDOWN_CHARS_REGEX, "")
                .replace(EMOJI_MISC_REGEX, " ")
                .replace("•", ". ")
                .replace("·", ", ")
                .replace(MULTI_SPACE_REGEX, " ")
                .trim()
        }
    }
}
