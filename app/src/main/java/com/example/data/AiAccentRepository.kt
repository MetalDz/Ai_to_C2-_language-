package com.example.data

import android.util.Log
import com.example.model.AccentDrillItem
import com.example.model.AccentEvaluationResult
import com.example.model.AccentLesson
import com.example.model.AccentLessonContent
import com.example.model.AccentSoundIssue
import com.example.model.CoachStyle
import com.example.model.GrammarFillExercise
import com.example.model.GrammarRuleCard
import com.example.model.LessonTrack
import com.example.model.ListeningQuizItem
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

private const val TAG = "AiAccentRepository"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 12_000L
private const val FALLBACK_TIMEOUT_MS = 25_000L
private const val MAX_INLINE_AUDIO_BYTES = 4 * 1024 * 1024 // 4 MB safety guard (< 20 MB API limit)
private const val MAX_LESSON_CACHE_ENTRIES = 32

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

    private val lessonCache = object : LinkedHashMap<String, AccentLessonContent>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, AccentLessonContent>?): Boolean =
            size > MAX_LESSON_CACHE_ENTRIES
    }

    private fun getCachedLesson(key: String): AccentLessonContent? =
        synchronized(lessonCache) { lessonCache[key] }

    private fun putCachedLesson(key: String, content: AccentLessonContent) {
        synchronized(lessonCache) { lessonCache[key] = content }
    }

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
            "grammarRule" to Schema.obj(
                properties = mapOf(
                    "title" to Schema.string(description = "Short grammar rule title."),
                    "pattern" to Schema.string(description = "Formula pattern (e.g. Subject + am/is/are + Complement)."),
                    "explanation" to Schema.string(description = "Concise friendly explanation (1-2 sentences)."),
                    "correctExample" to Schema.string(description = "Natural correct spoken example in the target language."),
                    "commonMistake" to Schema.string(description = "Common learner mistake to avoid."),
                ),
                nullable = true,
            ),
            "grammarExercises" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "prompt" to Schema.string(description = "Short instruction label."),
                        "blankSentence" to Schema.string(description = "Sentence in the target language with ___ blank."),
                        "options" to Schema.array(items = Schema.string(), description = "3 short answer choices."),
                        "correctOption" to Schema.string(description = "Exact matching string from options."),
                        "explanation" to Schema.string(description = "One-sentence explanation in English."),
                        "spokenTarget" to Schema.string(description = "Full corrected sentence to speak aloud."),
                    ),
                ),
                description = "3 fill-in-the-blank exercises for GRAMMAR lessons; empty array for other tracks.",
            ),
            "listeningItems" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "focusContrast" to Schema.string(description = "Contrast tested (e.g. /iː/ vs /ɪ/ or THIRteen vs thirTEEN)."),
                        "audioTextA" to Schema.string(description = "First spoken option text in the target language."),
                        "audioTextB" to Schema.string(description = "Second contrasting spoken option text in the target language."),
                        "targetIsA" to Schema.boolean(description = "True if the mystery audio should play audioTextA, false for audioTextB."),
                        "promptLabel" to Schema.string(description = "Short question asked to the listener."),
                        "optionALabel" to Schema.string(description = "Short label for choice A."),
                        "optionBLabel" to Schema.string(description = "Short label for choice B."),
                        "explanation" to Schema.string(description = "Concise ear-training explanation."),
                    ),
                ),
                description = "3 auditory discrimination quizzes for LISTENING lessons; empty array for other tracks.",
            ),
        ),
        optionalProperties = listOf("grammarRule", "grammarExercises", "listeningItems"),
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
            "weakSoundTag" to Schema.string(description = "Short 1-4 word label for the single weakest sound/rule if overallScore < 80 (e.g. 'TH /θ/', 'Schwa /ə/', '-ed endings'), else empty string."),
            "targetContour" to Schema.array(
                items = Schema.integer(),
                description = "Exactly 8 integers (15-95) sketching the ideal native pitch/stress contour across the target phrase.",
            ),
            "spokenContour" to Schema.array(
                items = Schema.integer(),
                description = "Exactly 8 integers (15-95) sketching the learner's actual pitch/stress contour heard in the recording.",
            ),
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
        optionalProperties = listOf("weakSoundTag", "targetContour", "spokenContour"),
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
            getCachedLesson(cacheKey)?.let { return it }
        }

        val trackDirective = when (lesson.track) {
            LessonTrack.ACCENT -> "Provide ${if (lesson.level.stageIndex == 0) "6 to 8 authentic alphabet/script letters or core sounds" else "4 natural progressive spoken drills"} tailored authentically to ${language.displayName}. Leave grammarExercises and listeningItems empty."
            LessonTrack.DEEP_ACCENT -> "Provide 4 deep phonetic mechanics drills with crystal-clear IPA, tongue/airflow/voicing precision tips, and regional/connected-speech nuance in ${language.displayName}. Leave grammarExercises and listeningItems empty."
            LessonTrack.GRAMMAR -> "Populate grammarRule (title, pattern formula, explanation, correctExample, commonMistake), exactly 3 grammarExercises (fill-in-the-blank with 3 distinct options, correctOption matching one option, explanation, and spokenTarget), AND 4 spoken drill items practicing that exact grammar smoothly with natural stress and linking in ${language.displayName}."
            LessonTrack.LISTENING -> "Populate exactly 3 listeningItems (minimal pairs, stress shifts, reductions, or intonation contrasts with audioTextA, audioTextB, targetIsA, promptLabel, optionALabel, optionBLabel, and explanation), AND 3 spoken drill items in ${language.displayName} so the learner practices saying the same contrasts aloud."
        }
        val prompt = """
            Build ${lesson.track.label} lesson content in ${language.displayName} (${language.nativeName}, ${language.bcp47}):
            - Track: ${lesson.track.label} (${lesson.track.badge})
            - CEFR Stage: ${lesson.level.code} — ${lesson.level.title}
            - Lesson: ${lesson.title}
            - Skill Focus: ${lesson.focusSkill}
            - Pedagogical Goal: ${lesson.aiPromptFocus}

            $trackDirective
            For A0 alphabet/sound lessons, include real native letters/characters (e.g., Hiragana for Japanese, Arabic letters, Hangul for Korean, accented vowels/consonants for Spanish/French/German/Portuguese/Italian) with clear example words.
            For A1-C2 lessons, write natural spoken phrases calibrated strictly to ${lesson.level.code} complexity.
            For every spoken item, make speakText clean plain text suitable for Text-to-Speech in ${language.displayName}, include accurate IPA, a CAPS-stressed phoneticCue, and a concrete physical mouthTip written in English.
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
        putCachedLesson(cacheKey, parsed)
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
            3. Highlight one genuine praisePoint and one high-leverage drillTip for the next attempt.
            4. Provide targetContour (8 integers 15-95) for the ideal pitch/stress arc across "$spokenTarget", and spokenContour (8 integers 15-95) for the learner's actual heard pitch/stress arc.
            5. If overallScore < 80, set weakSoundTag to the single concise sound/rule to practice again (e.g. "TH /θ/", "Schwa /ə/", "Flap T", "-ed endings"); otherwise "".
            6. In corrections, list up to 3 specific sound/word issues actually heard in the recording with physical mouthTip guidance and a short retryPhrase in ${language.displayName}.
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
        val grammarRuleObj = obj.optJSONObject("grammarRule")
        val grammarRule = grammarRuleObj?.let { gr ->
            val title = gr.optCleanString("title")
            val pattern = gr.optCleanString("pattern")
            if (title.isBlank() && pattern.isBlank()) null else {
                GrammarRuleCard(
                    title = title.ifBlank { lesson.title },
                    pattern = pattern,
                    explanation = gr.optCleanString("explanation"),
                    correctExample = gr.optCleanString("correctExample"),
                    commonMistake = gr.optCleanString("commonMistake"),
                )
            }
        }
        val grArr = obj.optJSONArray("grammarExercises")
        val grammarExercises = buildList {
            if (grArr != null) {
                for (i in 0 until grArr.length()) {
                    val ex = grArr.optJSONObject(i) ?: continue
                    val blank = ex.optCleanString("blankSentence")
                    val optsArr = ex.optJSONArray("options")
                    val opts = buildList {
                        if (optsArr != null) {
                            for (j in 0 until optsArr.length()) {
                                val v = optsArr.optString(j, "").trim()
                                if (v.isNotBlank()) add(v)
                            }
                        }
                    }
                    val correct = ex.optCleanString("correctOption")
                    if (blank.isBlank() || opts.size < 2 || correct.isBlank()) continue
                    add(
                        GrammarFillExercise(
                            id = "${lesson.id}_gx_$i",
                            prompt = ex.optCleanString("prompt", "Choose the best form"),
                            blankSentence = blank,
                            options = opts.take(4),
                            correctOption = correct,
                            explanation = ex.optCleanString("explanation"),
                            spokenTarget = ex.optCleanString("spokenTarget", blank.replace("___", correct)),
                        ),
                    )
                }
            }
        }
        val listenArr = obj.optJSONArray("listeningItems")
        val listeningItems = buildList {
            if (listenArr != null) {
                for (i in 0 until listenArr.length()) {
                    val q = listenArr.optJSONObject(i) ?: continue
                    val textA = q.optCleanString("audioTextA")
                    val textB = q.optCleanString("audioTextB")
                    if (textA.isBlank() || textB.isBlank()) continue
                    add(
                        ListeningQuizItem(
                            id = "${lesson.id}_lq_$i",
                            focusContrast = q.optCleanString("focusContrast", lesson.focusSkill),
                            audioTextA = textA,
                            audioTextB = textB,
                            targetIsA = q.optBoolean("targetIsA", true),
                            promptLabel = q.optCleanString("promptLabel", "Which did you hear?"),
                            optionALabel = q.optCleanString("optionALabel", textA),
                            optionBLabel = q.optCleanString("optionBLabel", textB),
                            explanation = q.optCleanString("explanation"),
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
            grammarRule = grammarRule,
            grammarExercises = grammarExercises,
            listeningItems = listeningItems,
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

        fun readContour(key: String): List<Int> {
            val arr = obj.optJSONArray(key) ?: return emptyList()
            return buildList {
                for (i in 0 until arr.length()) {
                    add(arr.optInt(i, 50).coerceIn(10, 100))
                }
            }.take(10)
        }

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
            targetContour = readContour("targetContour"),
            spokenContour = readContour("spokenContour"),
            weakSoundTag = obj.optCleanString("weakSoundTag").take(48),
        )
    }
}
