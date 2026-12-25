package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import kotlin.math.max
import kotlin.math.roundToInt

enum class CefrLevel(
    val code: String,
    val label: String,
    val description: String,
    val aiDirective: String,
) {
    A1("A1", "Beginner", "Simple everyday words & short phrases", "Use very simple A1 vocabulary, short sentences, present tense, and slow gentle explanations."),
    A2("A2", "Elementary", "Routine topics & clear expressions", "Use straightforward A2 vocabulary and clear, short everyday sentences with light encouragement."),
    B1("B1", "Intermediate", "Travel, work & daily conversations", "Use natural B1 conversational language with common expressions and gentle nudges toward richer phrasing."),
    B2("B2", "Upper-Int", "Fluent discussions & nuance", "Use natural B2 speech with contractions, phrasal verbs, idioms, and nuanced phrasing suggestions."),
    C1("C1", "Advanced", "Flexible, idiomatic & precise", "Speak at a natural C1 native level with subtle idioms, register shifts, and crisp precision feedback."),
    C2("C2", "Mastery", "Near-native subtlety & rhetoric", "Engage at C2 near-native sophistication, focusing on subtle tone, rhythm, prosody, and stylistic polish.");

    companion object {
        fun fromCode(code: String?): CefrLevel =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) || it.name.equals(code, ignoreCase = true) }
                ?: B1
    }
}

@Keep
@IgnoreExtraProperties
data class CustomScenario(
    @DocumentId val id: String = "",
    val title: String = "",
    val contextPrompt: String = "",
    val starterPrompt: String = "",
    val languageCode: String = SpeechLanguage.ENGLISH.bcp47,
    val cefrLevel: String = CefrLevel.B1.code,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    @get:Exclude val language: SpeechLanguage get() = SpeechLanguage.fromCode(languageCode)
    @get:Exclude val level: CefrLevel get() = CefrLevel.fromCode(cefrLevel)
}

enum class FlashcardReviewRating(val label: String, val scoreHint: Int) {
    AGAIN("Again", 40),
    HARD("Hard", 68),
    GOOD("Good", 84),
    EASY("Easy", 96),
}

@Keep
@IgnoreExtraProperties
data class FlashcardItem(
    @DocumentId val id: String = "",
    val prompt: String = "",
    val targetPhrase: String = "",
    val languageCode: String = SpeechLanguage.ENGLISH.bcp47,
    val sourceType: String = "manual",
    val hint: String? = null,
    val intervalDays: Int = 0,
    val easeFactor: Double = 2.5,
    val repetitions: Int = 0,
    val lastScore: Int? = null,
    val dueAtMs: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    @get:Exclude val language: SpeechLanguage get() = SpeechLanguage.fromCode(languageCode)
    @get:Exclude val isDue: Boolean get() = dueAtMs <= System.currentTimeMillis()
}

data class Sm2Update(
    val intervalDays: Int,
    val easeFactor: Double,
    val repetitions: Int,
    val dueAtMs: Long,
    val lastScore: Int,
)

object Sm2Scheduler {
    private const val DAY_MS = 86_400_000L

    fun ratingForScore(score: Int): FlashcardReviewRating = when {
        score < 60 -> FlashcardReviewRating.AGAIN
        score < 78 -> FlashcardReviewRating.HARD
        score < 90 -> FlashcardReviewRating.GOOD
        else -> FlashcardReviewRating.EASY
    }

    fun schedule(
        current: FlashcardItem,
        rating: FlashcardReviewRating,
        spokenScore: Int? = null,
        nowMs: Long = System.currentTimeMillis(),
    ): Sm2Update {
        val quality = when (rating) {
            FlashcardReviewRating.AGAIN -> 2
            FlashcardReviewRating.HARD -> 3
            FlashcardReviewRating.GOOD -> 4
            FlashcardReviewRating.EASY -> 5
        }
        val nextEase = max(
            1.3,
            current.easeFactor + (0.1 - (5 - quality) * (0.08 + (5 - quality) * 0.02)),
        ).coerceAtMost(5.0)

        val (nextReps, nextIntervalDays) = if (quality < 3) {
            0 to 1
        } else {
            val reps = current.repetitions + 1
            val interval = when (reps) {
                1 -> if (rating == FlashcardReviewRating.EASY) 3 else 1
                2 -> if (rating == FlashcardReviewRating.HARD) 3 else 6
                else -> max(
                    current.intervalDays + 1,
                    (current.intervalDays * nextEase * if (rating == FlashcardReviewRating.EASY) 1.25 else 1.0).roundToInt(),
                )
            }.coerceIn(1, 3650)
            reps to interval
        }

        val dueMs = if (rating == FlashcardReviewRating.AGAIN) {
            nowMs + 10 * 60_000L // Retry again in 10 minutes
        } else {
            nowMs + nextIntervalDays * DAY_MS
        }

        return Sm2Update(
            intervalDays = nextIntervalDays,
            easeFactor = ((nextEase * 100.0).roundToInt() / 100.0),
            repetitions = nextReps,
            dueAtMs = dueMs,
            lastScore = (spokenScore ?: rating.scoreHint).coerceIn(0, 100),
        )
    }
}

data class WordComparisonResult(
    val word: String,
    val matched: Boolean,
)

data class ShadowingComparison(
    val targetPhrase: String,
    val spokenTranscript: String,
    val accuracyScore: Int,
    val words: List<WordComparisonResult>,
    val missedWords: List<String>,
)

object SpeechScorer {
    private val NON_WORD_REGEX = Regex("[^\\p{L}\\p{N}]+")

    fun normalizeTokens(text: String): List<String> =
        text.lowercase()
            .split(NON_WORD_REGEX)
            .filter { it.isNotBlank() }

    fun compare(targetPhrase: String, spokenTranscript: String): ShadowingComparison {
        val displayWords = targetPhrase.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        val targetNorm = displayWords.map { it.lowercase().replace(NON_WORD_REGEX, "") }
        val spokenCounts = normalizeTokens(spokenTranscript).groupingBy { it }.eachCount().toMutableMap()

        val wordResults = displayWords.mapIndexed { idx, rawWord ->
            val key = targetNorm[idx]
            val available = spokenCounts[key] ?: 0
            val matched = if (key.isEmpty()) {
                true
            } else if (available > 0) {
                spokenCounts[key] = available - 1
                true
            } else {
                // Allow near match for minor ASR variation (1 char diff on words >= 4 chars)
                val fuzzyKey = spokenCounts.entries.firstOrNull { (token, count) ->
                    count > 0 && key.length >= 4 && token.length >= 4 && editDistance(key, token) <= 1
                }?.key
                if (fuzzyKey != null) {
                    spokenCounts[fuzzyKey] = (spokenCounts[fuzzyKey] ?: 1) - 1
                    true
                } else {
                    false
                }
            }
            WordComparisonResult(word = rawWord, matched = matched)
        }

        val scoreable = wordResults.filter { it.word.replace(NON_WORD_REGEX, "").isNotBlank() }
        val matchedCount = scoreable.count { it.matched }
        val score = if (scoreable.isEmpty()) 0 else ((matchedCount * 100f) / scoreable.size).roundToInt().coerceIn(0, 100)
        val missed = wordResults.filter { !it.matched }.map { it.word.trim(',', '.', '!', '?', ';', ':', '"', '\'') }
            .filter { it.isNotBlank() }

        return ShadowingComparison(
            targetPhrase = targetPhrase,
            spokenTranscript = spokenTranscript,
            accuracyScore = score,
            words = wordResults,
            missedWords = missed,
        )
    }

    private fun editDistance(a: String, b: String): Int {
        if (kotlin.math.abs(a.length - b.length) > 1) return 2
        val dp = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            var prev = dp[0]
            dp[0] = i
            for (j in 1..b.length) {
                val temp = dp[j]
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                dp[j] = minOf(dp[j] + 1, dp[j - 1] + 1, prev + cost)
                prev = temp
            }
        }
        return dp[b.length]
    }
}

sealed interface CloudSyncStatus {
    data object Idle : CloudSyncStatus
    data object Syncing : CloudSyncStatus
    data class Synced(val lastSyncedAtMs: Long) : CloudSyncStatus
    data class Error(val message: String) : CloudSyncStatus
}

data class DailyTrendPoint(
    val dayLabel: String,
    val avgFluency: Int?,
    val practiceMinutes: Int,
)

data class WeakSpotItem(
    val label: String,
    val count: Int,
    val kind: String, // "category" or "accent"
    val examplePhrase: String = "",
)

data class LanguageBreakdownItem(
    val language: SpeechLanguage,
    val sessionCount: Int,
    val avgFluency: Int?,
)

data class ProgressSnapshot(
    val currentStreakDays: Int = 0,
    val bestStreakDays: Int = 0,
    val todayMinutes: Int = 0,
    val dailyGoalMinutes: Int = 10,
    val totalTurns: Int = 0,
    val totalWords: Int = 0,
    val totalMinutes: Int = 0,
    val averageFluency: Int? = null,
    val dueFlashcardsCount: Int = 0,
    val masteredFlashcardsCount: Int = 0,
    val trendPoints: List<DailyTrendPoint> = emptyList(),
    val weakSpots: List<WeakSpotItem> = emptyList(),
    val languageBreakdown: List<LanguageBreakdownItem> = emptyList(),
)
