package com.example.data

import android.util.Log
import com.example.model.AccentDrillItem
import com.example.model.AccentEvaluationResult
import com.example.model.AccentLesson
import com.example.model.AccentLessonContent
import com.example.model.AccentSoundIssue
import com.example.model.CoachStyle
import com.example.model.SpeechLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "AiAccentRepository"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val MAX_INLINE_AUDIO_BYTES = 4 * 1024 * 1024 // 4 MB safety guard (< 20 MB API limit)

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class AiAccentRepository {

    private val lessonCache = ConcurrentHashMap<String, AccentLessonContent>()

    private val lessonContentSchema = Schema.obj(
        properties = mapOf(
            "coachIntro" to Schema.string(description = "Warm 1-sentence intro explaining what accent skill this lesson builds."),
            "prosodyNote" to Schema.string(description = "1 concise rule on rhythm, stress, or mouth shape for this target language and CEFR level."),
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "symbol" to Schema.string(description = "Short display badge: a letter/sound for A0 (e.g. 'Ñ', 'R', 'あ') or short 2-6 word label for A1-C2."),
                        "speakText" to Schema.string(description = "Exact text in the target language to hear via TTS and repeat aloud."),
                        "ipa" to Schema.string(description = "Clean IPA transcription for the target sound or key stressed word."),
                        "phoneticCue" to Schema.string(description = "Simple learner-friendly cue using CAPS for stressed syllable (e.g. 're-ser-VA-tion')."),
                        "mouthTip" to Schema.string(description = "Specific, concrete mouth/tongue/lip/airflow tip in English (under 24 words)."),
                        "exampleWord" to Schema.string(description = "Optional short keyword or anchor phrase."),
                    ),
                ),
                description = "4 to 8 progressive spoken drills for this lesson (use 6-8 individual letters/sounds for A0 alphabet lessons, 4-5 focused phrases for A1-C2).",
            ),
        ),
    )

    private val evaluationSchema = Schema.obj(
        properties = mapOf(
            "overallScore" to Schema.integer(description = "Overall accent & pronunciation score from 0 to 100."),
            "clarityScore" to Schema.integer(description = "Sound accuracy, vowel quality & consonant clarity from 0 to 100."),
            "rhythmScore" to Schema.integer(description = "Syllable stress, linking & pacing score from 0 to 100."),
            "intonationScore" to Schema.integer(description = "Pitch melody, warmth & naturalness score from 0 to 100."),
            "heardAs" to Schema.string(description = "Short accurate description or transcript of what the speaker actually sounded like in the recording."),
            "verdict" to Schema.string(description = "Short encouraging 4-8 word headline (e.g. 'Crisp rhythm — soften the R')."),
            "praisePoint" to Schema.string(description = "One specific, honest sound or rhythmic detail the speaker got right."),
            "drillTip" to Schema.string(description = "One actionable physical tip (tongue/lips/breath/stress) to jump higher on the next take."),
            "corrections" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "soundOrWord" to Schema.string(description = "The exact letter, sound, or word needing adjustment."),
                        "whatYouSaid" to Schema.string(description = "Brief note of how it sounded in the audio."),
                        "mouthTip" to Schema.string(description = "Clear physical placement tip (tongue, lips, jaw, voicing, airflow)."),
                        "retryPhrase" to Schema.string(description = "Short 1-4 word micro-drill in the target language to repeat."),
                    ),
                ),
                description = "Up to 3 specific pronunciation corrections heard in the audio. Empty array only if truly near-native spotless.",
            ),
        ),
    )

    private fun lessonConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = lessonContentSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun evaluationConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = evaluationSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryLessonModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = lessonConfig(ThinkingLevel.LOW),
            systemInstruction = content {
                text(
                    "You are an expert phonetics and accent coach designing progressive CEFR A0-to-C2 speaking lessons " +
                        "for FluentAI/human. Always return accurate IPA, natural native-language text, and concrete mouth/tongue placement tips.",
                )
            },
        )
    }

    private val fallbackLessonModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = lessonConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text(
                    "You are an expert phonetics and accent coach designing progressive CEFR A0-to-C2 speaking lessons " +
                        "for FluentAI/human. Always return accurate IPA, natural native-language text, and concrete mouth/tongue placement tips.",
                )
            },
        )
    }

    private val primaryEvalModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = evaluationConfig(ThinkingLevel.LOW),
            systemInstruction = content {
                text(
                    "You are an expert phonetician and warm human accent coach listening directly to a learner's voice recording. " +
                        "Judge the actual audio carefully: vowel quality, consonant articulation, aspiration, voicing, syllable stress, " +
                        "word linking, and pitch melody. Be honest yet encouraging: reward genuine accuracy, catch real accent habits " +
                        "(e.g., flat vowels, missing TH, tapped vs bunched R, choppy stress), and give physical tongue/lip/breath cues. " +
                        "If the recording is silent or unintelligible noise, score low and politely say you couldn't hear the phrase clearly.",
                )
            },
        )
    }

    private val fallbackEvalModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = evaluationConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text(
                    "You are an expert phonetician and warm human accent coach listening directly to a learner's voice recording. " +
                        "Judge the actual audio carefully: vowel quality, consonant articulation, aspiration, voicing, syllable stress, " +
                        "word linking, and pitch melody. Be honest yet encouraging and give physical tongue/lip/breath cues. " +
                        "If the recording is silent or unintelligible noise, score low and politely say you couldn't hear the phrase clearly.",
                )
            },
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary accent model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary accent model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun getOrGenerateLessonContent(
        lesson: AccentLesson,
        language: SpeechLanguage,
        forceRefresh: Boolean = false,
    ): AccentLessonContent {
        val cacheKey = "${language.bcp47}:${lesson.id}"
        if (!forceRefresh) {
            AccentCurriculum.builtInContentIfAvailable(lesson, language)?.let { return it }
            lessonCache[cacheKey]?.let { return it }
        }

        val itemCountHint = if (lesson.level.stageIndex == 0) {
            "6 to 8 authentic alphabet/script letters or core sounds"
        } else {
            "4 natural progressive spoken drills"
        }
        val prompt = """
            Build accent-training lesson content in ${language.displayName} (${language.nativeName}, ${language.bcp47}):
            - CEFR Stage: ${lesson.level.code} — ${lesson.level.title}
            - Lesson ${lesson.orderIndex + 1}/28: ${lesson.title}
            - Skill Focus: ${lesson.focusSkill}
            - Pedagogical Goal: ${lesson.aiPromptFocus}

            Provide $itemCountHint tailored authentically to ${language.displayName}.
            For A0 alphabet/sound lessons, include real native letters/characters (e.g., Hiragana for Japanese, Arabic letters, Hangul for Korean, accented vowels/consonants for Spanish/French/German/Portuguese/Italian) with clear example words.
            For A1-C2 lessons, write natural spoken phrases calibrated strictly to ${lesson.level.code} complexity (progressing from simple greetings at A1 up to subtle, idiomatic, near-native rhetoric at C2).
            For every item, make speakText clean plain text suitable for Text-to-Speech in ${language.displayName}, include accurate IPA, a CAPS-stressed phoneticCue, and a concrete physical mouthTip written in English.
        """.trimIndent()

        val jsonString = runWithFallback(
            primary = primaryLessonModel,
            fallback = fallbackLessonModel,
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI coach returned empty lesson content.")
        }

        val parsed = parseLessonContentJson(jsonString, lesson, language)
        if (parsed.items.isEmpty()) {
            throw IllegalStateException("AI coach returned no drills for this lesson.")
        }
        lessonCache[cacheKey] = parsed
        return parsed
    }

    suspend fun evaluateAccentAudio(
        audioBytes: ByteArray,
        mimeType: String = "audio/mp4",
        language: SpeechLanguage,
        lesson: AccentLesson,
        targetItem: AccentDrillItem,
        coachStyle: CoachStyle,
        overrideTargetText: String? = null,
    ): AccentEvaluationResult {
        if (audioBytes.size < 512) {
            throw IllegalArgumentException("Recording was too short. Hold closer to the mic and speak clearly.")
        }
        if (audioBytes.size > MAX_INLINE_AUDIO_BYTES) {
            throw IllegalArgumentException("Recording is too large. Keep your take under 25 seconds.")
        }

        val spokenTarget = overrideTargetText?.takeIf { it.isNotBlank() } ?: targetItem.speakText
        val promptText = """
            Listen carefully to the attached audio recording of a learner practicing ${language.displayName} (${language.bcp47}).
            - CEFR Accent Level: ${lesson.level.code} (${lesson.level.title})
            - Lesson: ${lesson.title} (${lesson.focusSkill})
            - Target to say: "$spokenTarget"
            - Display symbol/label: "${targetItem.symbol}"
            - Target IPA: ${targetItem.ipa}
            - Expected stress/cue: ${targetItem.phoneticCue}
            - Passing threshold for this lesson: ${lesson.passScore}%
            - Coach style: ${coachStyle.label} (${coachStyle.instructionHint})

            Evaluate their actual pronunciation from the audio (NOT guessing from the prompt):
            1. Score overallScore, clarityScore, rhythmScore, and intonationScore (0-100) calibrated fairly to ${lesson.level.code}.
               At A0, focus on accurate individual sound/letter articulation; at C1/C2, hold them to fine-grained native prosody and vowel purity.
            2. Write heardAs describing accurately what the speaker actually produced.
            3. Highlight one genuine praisePoint.
            4. Give one high-leverage drillTip for the next attempt.
            5. In corrections, list up to 3 specific sound/word issues actually heard in the recording with physical mouthTip guidance and a short retryPhrase in ${language.displayName}.
        """.trimIndent()

        val multimodalPrompt = content {
            inlineData(audioBytes, mimeType)
            text(promptText)
        }

        val jsonString = runWithFallback(
            primary = primaryEvalModel,
            fallback = fallbackEvalModel,
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(multimodalPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI accent coach returned an empty evaluation.")
        }

        return parseEvaluationJson(
            rawJson = jsonString,
            passScore = lesson.passScore,
            evaluatedItemId = targetItem.id,
        )
    }

    private fun JSONObject.optCleanString(key: String, fallback: String = ""): String =
        if (isNull(key)) fallback else optString(key, fallback).trim()

    internal fun parseLessonContentJson(
        rawJson: String,
        lesson: AccentLesson,
        language: SpeechLanguage,
    ): AccentLessonContent {
        val obj = JSONObject(rawJson)
        val arr = obj.optJSONArray("items")
        val items = buildList {
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val speakText = item.optCleanString("speakText")
                    val symbol = item.optCleanString("symbol", speakText).ifBlank { speakText }
                    if (speakText.isBlank()) continue
                    add(
                        AccentDrillItem(
                            id = "${lesson.id}_$i",
                            symbol = symbol,
                            speakText = speakText,
                            ipa = item.optCleanString("ipa"),
                            phoneticCue = item.optCleanString("phoneticCue"),
                            mouthTip = item.optCleanString("mouthTip"),
                            exampleWord = item.optCleanString("exampleWord"),
                            isSoundUnit = lesson.level.stageIndex == 0,
                        ),
                    )
                }
            }
        }
        return AccentLessonContent(
            lessonId = lesson.id,
            languageCode = language.bcp47,
            coachIntro = obj.optCleanString("coachIntro", lesson.subtitle),
            prosodyNote = obj.optCleanString("prosodyNote", "Pass at ${lesson.passScore}% to unlock the next lesson."),
            items = items,
        )
    }

    internal fun parseEvaluationJson(
        rawJson: String,
        passScore: Int,
        evaluatedItemId: String,
    ): AccentEvaluationResult {
        val obj = JSONObject(rawJson)
        val overall = obj.optInt("overallScore", 0).coerceIn(0, 100)
        val clarity = obj.optInt("clarityScore", overall).coerceIn(0, 100)
        val rhythm = obj.optInt("rhythmScore", overall).coerceIn(0, 100)
        val intonation = obj.optInt("intonationScore", overall).coerceIn(0, 100)

        val correctionsArr = obj.optJSONArray("corrections")
        val corrections = buildList {
            if (correctionsArr != null) {
                for (i in 0 until correctionsArr.length()) {
                    val item = correctionsArr.optJSONObject(i) ?: continue
                    val sound = item.optCleanString("soundOrWord")
                    val tip = item.optCleanString("mouthTip")
                    if (sound.isBlank() && tip.isBlank()) continue
                    add(
                        AccentSoundIssue(
                            soundOrWord = sound.ifBlank { "Pronunciation" },
                            whatYouSaid = item.optCleanString("whatYouSaid"),
                            mouthTip = tip,
                            retryPhrase = item.optCleanString("retryPhrase"),
                        ),
                    )
                }
            }
        }.take(3)

        return AccentEvaluationResult(
            overallScore = overall,
            clarityScore = clarity,
            rhythmScore = rhythm,
            intonationScore = intonation,
            heardAs = obj.optCleanString("heardAs"),
            passed = overall >= passScore,
            verdict = obj.optCleanString("verdict", if (overall >= passScore) "Strong take — ready to advance" else "Close — try once more"),
            praisePoint = obj.optCleanString("praisePoint"),
            drillTip = obj.optCleanString("drillTip"),
            corrections = corrections,
            evaluatedItemId = evaluatedItemId,
        )
    }
}
