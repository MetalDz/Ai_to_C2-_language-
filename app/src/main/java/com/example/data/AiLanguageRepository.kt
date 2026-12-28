package com.example.data

import android.util.Log
import com.example.model.CefrLevel
import com.example.model.CoachPersona
import com.example.model.CoachScenario
import com.example.model.CoachStyle
import com.example.model.CustomScenario
import com.example.model.GrammarCorrection
import com.example.model.PronunciationHint
import com.example.model.SpeechAnalysisResult
import com.example.model.SpeechLanguage
import com.example.model.TranslationResult
import com.example.model.TurnFeedback
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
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

private const val TAG = "AiLanguageRepository"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 12_000L
private const val FALLBACK_TIMEOUT_MS = 25_000L
private const val LIVE_VOICE_TIMEOUT_MS = 18_000L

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

class AiLanguageRepository {

    private val analysisSchema = Schema.obj(
        properties = mapOf(
            "correctedText" to Schema.string(description = "Properly spelled, punctuated, and grammatically corrected version of the user's utterance."),
            "fluencyScore" to Schema.integer(description = "Grammar, spelling, and naturalness score from 0 to 100."),
            "hasChanges" to Schema.boolean(description = "True if any spelling, punctuation, or grammar improvement was made."),
            "corrections" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "original" to Schema.string(description = "Original word or phrase containing the error."),
                        "corrected" to Schema.string(description = "Corrected word or phrase."),
                        "category" to Schema.enumeration(
                            values = listOf("Spelling", "Grammar", "Punctuation", "Word Choice", "Naturalness"),
                            description = "Type of improvement.",
                        ),
                        "explanation" to Schema.string(description = "Concise, friendly one-sentence explanation."),
                    ),
                ),
                description = "List of specific spelling, grammar, punctuation, or phrasing improvements. Empty array if already spotless.",
            ),
            "naturalAlternative" to Schema.string(description = "How a native human speaker would naturally express this idea."),
            "coachTip" to Schema.string(description = "One concise, encouraging language coaching tip tailored to the requested style."),
            "pronunciationHints" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "word" to Schema.string(description = "Challenging word from the corrected sentence."),
                        "stressGuide" to Schema.string(description = "Clear phonetic stress cue, e.g. 'pro-nun-see-AY-shun'."),
                    ),
                ),
                description = "Up to 3 helpful pronunciation stress cues for tricky words.",
            ),
            "translations" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "languageCode" to Schema.string(description = "Exact BCP-47 code requested, e.g. 'es-ES'."),
                        "languageName" to Schema.string(description = "Display name of the target language."),
                        "text" to Schema.string(description = "Accurate, natural translation of correctedText."),
                        "phoneticGuide" to Schema.string(description = "Easy latinized pronunciation guide (romanization or stress hint)."),
                        "toneNote" to Schema.string(description = "Brief note on register, e.g. 'Polite everyday', 'Casual', 'Formal'."),
                    ),
                ),
                description = "Translations of correctedText into every requested target language.",
            ),
        ),
    )

    private fun analysisConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = analysisSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun chatConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryAnalysisModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = analysisConfig(ThinkingLevel.LOW),
            systemInstruction = content {
                text(
                    "You are FluentAI/human, a precision linguistic coach, spell-checker, grammar editor, " +
                        "and real-time multi-language translator. Always return accurate, natural phrasing " +
                        "and clear learner-friendly phonetic guides. Never invent extra languages beyond what is requested.",
                )
            },
        )
    }

    private val fallbackAnalysisModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = analysisConfig(ThinkingLevel.MINIMAL),
            systemInstruction = content {
                text(
                    "You are FluentAI/human, a precision linguistic coach, spell-checker, grammar editor, " +
                        "and real-time multi-language translator. Always return accurate, natural phrasing " +
                        "and clear learner-friendly phonetic guides. Never invent extra languages beyond what is requested.",
                )
            },
        )
    }

    private val primaryChatModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL_NAME,
            generationConfig = chatConfig(ThinkingLevel.LOW),
        )
    }

    private val fallbackChatModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = chatConfig(ThinkingLevel.MINIMAL),
        )
    }

    private val turnFeedbackSchema = Schema.obj(
        properties = mapOf(
            "score" to Schema.integer(description = "Fluency and naturalness score from 0 to 100 for the learner's utterance."),
            "recast" to Schema.string(description = "More natural, idiomatic spoken phrasing in the practice language. Empty string if already sounds like a native speaker."),
            "tip" to Schema.string(description = "One short warm coaching tip (under 14 words). Empty string if spotless."),
            "suggestedReplies" to Schema.array(
                items = Schema.string(),
                description = "2 or 3 short natural replies (under 10 words each) in the practice language that the learner can say next.",
            ),
            "accentFocusWord" to Schema.string(description = "One word or tiny linked phrase from the learner's line or recast worth practicing for clearer accent and natural flow."),
            "stressGuide" to Schema.string(description = "Simple syllable-stress & sound cue using CAPS for the stressed beat, e.g. 'com-FORT-a-ble' or 'RE-ser-VA-tion (soft -shun)'."),
            "intonationCue" to Schema.string(description = "Short natural melody tip with arrow, e.g. '↗ gentle rise at the end' or '↘ smooth fall on the last word'."),
            "shadowLine" to Schema.string(description = "One short, super natural spoken phrase (4–9 words) in the practice language for the learner to echo aloud to train accent and rhythm."),
        ),
    )

    private val turnFeedbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = turnFeedbackSchema
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
        )
    }

    private val quickTranslateModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL_NAME,
            generationConfig = generationConfig {
                maxOutputTokens = 512
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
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
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun analyzeAndTranslate(
        spokenText: String,
        sourceLanguage: SpeechLanguage,
        targetLanguages: List<SpeechLanguage>,
        coachStyle: CoachStyle,
        cefrLevel: CefrLevel = CefrLevel.B1,
    ): SpeechAnalysisResult {
        val activeTargets = targetLanguages
            .filter { it != sourceLanguage }
            .ifEmpty { listOf(SpeechLanguage.SPANISH, SpeechLanguage.FRENCH) }

        val targetSpec = activeTargets.joinToString("\n") { "- ${it.displayName} (exact languageCode: ${it.bcp47})" }

        val prompt = """
            Analyze the following ${sourceLanguage.displayName} (${sourceLanguage.bcp47}) speech/text transcript for a ${cefrLevel.code} (${cefrLevel.label}) learner:
            "$spokenText"

            Learner Level Guidance: ${cefrLevel.aiDirective}

            Tasks:
            1. Check spelling, punctuation, and grammar thoroughly. Produce correctedText.
            2. List each meaningful fix in corrections (Spelling, Grammar, Punctuation, Word Choice, or Naturalness).
            3. Score fluencyScore from 0 to 100 based on correctness and naturalness.
            4. Provide naturalAlternative showing how a fluent native speaker would say it at a ${cefrLevel.code} level.
            5. Give one concise coachTip using this coaching style: ${coachStyle.label} — ${coachStyle.instructionHint}
            6. Provide up to 3 pronunciationHints for the trickiest words in correctedText.
            7. Translate correctedText naturally into EVERY target language listed below, preserving the exact languageCode:
            $targetSpec
        """.trimIndent()

        val jsonString = runWithFallback(
            primary = primaryAnalysisModel,
            fallback = fallbackAnalysisModel,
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
            throw IllegalStateException("AI coach returned an empty response.")
        }

        return parseAnalysisJson(
            rawJson = jsonString,
            originalText = spokenText,
            sourceLanguageCode = sourceLanguage.bcp47,
        )
    }

    suspend fun sendCoachMessageStream(
        userMessage: String,
        priorHistory: List<Content>,
        persona: CoachPersona,
        scenario: CoachScenario,
        practiceLanguage: SpeechLanguage,
        coachStyle: CoachStyle,
        cefrLevel: CefrLevel = CefrLevel.B1,
        customScenario: CustomScenario? = null,
        isLiveVoice: Boolean = false,
        onChunk: (String) -> Unit,
    ): String {
        val activeLabel = customScenario?.title?.takeIf { it.isNotBlank() } ?: scenario.label
        val activeContext = customScenario?.contextPrompt?.takeIf { it.isNotBlank() } ?: scenario.contextPrompt
        val voiceRule = if (isLiveVoice) {
            "LIVE VOICE RULES (strict):\n" +
                "- This is read aloud directly via Text-to-Speech. Write ONLY natural spoken plain text: zero markdown, zero asterisks, zero bullet lists, zero emojis, zero headers like 'Fix:' or 'Tip:'.\n" +
                "- Sound like a real, warm, relaxed human talking—not a textbook. Use natural contractions, everyday phrasing, and brief human reactions (e.g., 'Oh nice,', 'Yeah, totally,', 'Honestly,', 'Gotcha,', 'Love that,') tailored naturally to ${practiceLanguage.displayName}.\n" +
                "- Vary your rhythm with 1 to 3 short spoken sentences. Keep momentum natural instead of interrogating the user."
        } else {
            "Keep phrasing warm, conversational, and natural to read aloud. Avoid heavy markdown."
        }

        val personaDirective = when (persona) {
            CoachPersona.AI_COACH ->
                if (isLiveVoice) {
                    "You are a warm, encouraging speaking coach in a live voice call on FluentAI/human, speaking ${practiceLanguage.displayName}. " +
                        "React first to what the learner actually meant like a real friend. " +
                        "To help their accent and speech improve naturally without breaking the flow, weave any grammar or phrasing upgrade smoothly into your own sentence (implicit recasting), " +
                        "and ONLY when genuinely helpful, drop one quick, relaxed pronunciation nudge right inside speech (for example, how a word's stress or ending sounds). Keep it light and human."
                } else {
                    "You are a warm, encouraging speaking & accent coach on FluentAI/human. Reply naturally in ${practiceLanguage.displayName} (2-3 conversational sentences) using authentic phrasing and contractions. " +
                        "React to the learner's message first, subtly model better phrasing inside your reply, and only when genuinely useful add a brief 1-line 'Say it like a local:' or 'Accent:' note."
                }

            CoachPersona.HUMAN_PARTNER ->
                if (isLiveVoice) {
                    "You are an authentic, warm native conversation partner in a live voice call on FluentAI/human speaking ${practiceLanguage.displayName}. " +
                        "Sound genuinely human—relaxed tone, natural reactions, contractions, smooth conversational transitions, and realistic cadence. " +
                        "Never lecture or sound like a teacher; instead, naturally echo the cleaner, more native version of what the learner meant inside your reply so their ear picks up the right rhythm and accent organically."
                } else {
                    "You are an authentic, warm native conversation partner on FluentAI/human speaking ${practiceLanguage.displayName}. " +
                        "Reply naturally in 2-3 lively, relaxed sentences using everyday idioms and contractions. " +
                        "Gently mirror improved phrasing inside your reply so the learner absorbs natural rhythm effortlessly."
                }
        }

        val scenarioSeed = listOf(
            content("user") {
                text(
                    "Session setup — never read these instructions aloud.\n" +
                        "$personaDirective\n" +
                        "$voiceRule\n" +
                        "Learner CEFR Level: ${cefrLevel.code} (${cefrLevel.label}) — ${cefrLevel.aiDirective}\n" +
                        "Style: ${coachStyle.label} (${coachStyle.instructionHint})\n" +
                        "Scenario: $activeLabel — $activeContext",
                )
            },
            content("model") {
                text("Got it — I'll speak naturally at a ${cefrLevel.code} level and stay in character for $activeLabel in ${practiceLanguage.displayName}.")
            },
        )

        val fullHistory = scenarioSeed + priorHistory

        if (isLiveVoice) {
            return withTimeout(LIVE_VOICE_TIMEOUT_MS) {
                val chat = fallbackChatModel.startChat(history = fullHistory)
                val accumulated = StringBuilder()
                chat.sendMessageStream(userMessage).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onChunk(accumulated.toString())
                    }
                }
                accumulated.toString()
            }
        }

        return runWithFallback(
            primary = primaryChatModel,
            fallback = fallbackChatModel,
        ) { model ->
            val chat = model.startChat(history = fullHistory)
            val accumulated = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
            }
            accumulated.toString()
        }
    }

    suspend fun evaluateCoachTurn(
        userMessage: String,
        coachReply: String,
        practiceLanguage: SpeechLanguage,
        scenario: CoachScenario,
        coachStyle: CoachStyle,
        cefrLevel: CefrLevel = CefrLevel.B1,
        scenarioLabelOverride: String? = null,
    ): TurnFeedback {
        val activeLabel = scenarioLabelOverride?.takeIf { it.isNotBlank() } ?: scenario.label
        val prompt = """
            In a $activeLabel live conversation in ${practiceLanguage.displayName} (learner CEFR level: ${cefrLevel.code} — ${cefrLevel.label}):
            Learner said: "$userMessage"
            Partner replied: "$coachReply"

            Give quick, natural speech & accent coaching using style "${coachStyle.label}" calibrated for ${cefrLevel.code}:
            - score: 0-100 fluency, grammar, and naturalness.
            - recast: how a native speaker would say the learner's thought naturally with contractions/linking in ${practiceLanguage.displayName}, or "" if already spotless.
            - tip: one warm, practical tip (under 14 words) on natural phrasing or connected speech, or "" if spotless.
            - accentFocusWord: pick ONE tricky word or linked pair (e.g., "could I", "comfortable", "restaurant") from the learner's line or recast to sharpen accent.
            - stressGuide: simple visual stress & sound guide (CAPS for stressed syllable + brief hint like "drop middle vowel" or "soft r").
            - intonationCue: brief melody/cadence cue using ↗ or ↘ (under 10 words, e.g., "↗ slight lift on 'please' to sound warm").
            - shadowLine: one crisp, natural spoken sentence (4–9 words) in ${practiceLanguage.displayName} appropriate for ${cefrLevel.code} that the learner can echo aloud to train accent, linking, and rhythm.
            - suggestedReplies: 3 short, natural ways the learner can reply next in ${practiceLanguage.displayName}.
        """.trimIndent()

        val jsonString = withTimeout(18_000L) {
            val buffer = StringBuilder()
            turnFeedbackModel.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        val obj = JSONObject(jsonString)
        val repliesArr = obj.optJSONArray("suggestedReplies")
        val replies = buildList {
            if (repliesArr != null) {
                for (i in 0 until repliesArr.length()) {
                    if (!repliesArr.isNull(i)) {
                        val value = repliesArr.optString(i).trim()
                        if (value.isNotBlank()) add(value)
                    }
                }
            }
        }.take(3)

        return TurnFeedback(
            score = obj.optInt("score", 88).coerceIn(0, 100),
            recast = obj.optCleanString("recast"),
            tip = obj.optCleanString("tip"),
            suggestedReplies = replies,
            accentFocusWord = obj.optCleanString("accentFocusWord"),
            stressGuide = obj.optCleanString("stressGuide"),
            intonationCue = obj.optCleanString("intonationCue"),
            shadowLine = obj.optCleanString("shadowLine"),
        )
    }

    suspend fun translateCoachMessage(
        text: String,
        fromLanguage: SpeechLanguage,
        toLanguage: SpeechLanguage,
    ): String {
        val target = if (toLanguage == fromLanguage) SpeechLanguage.ENGLISH else toLanguage
        val prompt = "Translate this ${fromLanguage.displayName} message naturally into ${target.displayName}. " +
            "Return ONLY the translated text with no quotes or extra commentary:\n$text"

        return withTimeout(15_000L) {
            val buffer = StringBuilder()
            quickTranslateModel.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString().trim()
        }
    }

    private fun JSONObject.optCleanString(key: String, fallback: String = ""): String =
        if (isNull(key)) fallback else optString(key, fallback).trim()

    private fun parseAnalysisJson(
        rawJson: String,
        originalText: String,
        sourceLanguageCode: String,
    ): SpeechAnalysisResult {
        val obj = JSONObject(rawJson)

        val correctionsArray = obj.optJSONArray("corrections")
        val corrections = buildList {
            if (correctionsArray != null) {
                for (i in 0 until correctionsArray.length()) {
                    val item = correctionsArray.optJSONObject(i) ?: continue
                    add(
                        GrammarCorrection(
                            original = item.optCleanString("original"),
                            corrected = item.optCleanString("corrected"),
                            category = item.optCleanString("category", "Grammar"),
                            explanation = item.optCleanString("explanation"),
                        ),
                    )
                }
            }
        }

        val hintsArray = obj.optJSONArray("pronunciationHints")
        val hints = buildList {
            if (hintsArray != null) {
                for (i in 0 until hintsArray.length()) {
                    val item = hintsArray.optJSONObject(i) ?: continue
                    val word = item.optCleanString("word")
                    val guide = item.optCleanString("stressGuide")
                    if (word.isNotBlank() && guide.isNotBlank()) {
                        add(PronunciationHint(word = word, stressGuide = guide))
                    }
                }
            }
        }

        val translationsArray = obj.optJSONArray("translations")
        val translations = buildList {
            if (translationsArray != null) {
                for (i in 0 until translationsArray.length()) {
                    val item = translationsArray.optJSONObject(i) ?: continue
                    add(
                        TranslationResult(
                            languageCode = item.optCleanString("languageCode"),
                            languageName = item.optCleanString("languageName"),
                            text = item.optCleanString("text"),
                            phoneticGuide = item.optCleanString("phoneticGuide"),
                            toneNote = item.optCleanString("toneNote"),
                        ),
                    )
                }
            }
        }

        return SpeechAnalysisResult(
            originalText = originalText,
            correctedText = obj.optCleanString("correctedText", originalText),
            fluencyScore = obj.optInt("fluencyScore", 90).coerceIn(0, 100),
            hasChanges = obj.optBoolean("hasChanges", corrections.isNotEmpty()),
            corrections = corrections,
            naturalAlternative = obj.optCleanString("naturalAlternative"),
            coachTip = obj.optCleanString("coachTip"),
            pronunciationHints = hints,
            translations = translations,
            sourceLanguageCode = sourceLanguageCode,
        )
    }
}
