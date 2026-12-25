package com.example.data

import com.example.data.local.LiveTalkEntity
import com.example.data.local.PracticeSessionEntity
import com.example.data.local.toAnalysisResult
import com.example.model.DailyTrendPoint
import com.example.model.FlashcardItem
import com.example.model.LanguageBreakdownItem
import com.example.model.ProgressSnapshot
import com.example.model.SpeechLanguage
import com.example.model.WeakSpotItem
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.ceil

object ProgressCalculator {

    private const val WORDS_PER_PRACTICE_MINUTE_PHRASE = 0.75 // ~45s per analyzed phrase
    private val WHITESPACE_REGEX = Regex("\\s+")

    fun compute(
        sessions: List<PracticeSessionEntity>,
        talks: List<LiveTalkEntity>,
        flashcards: List<FlashcardItem>,
        dailyGoalMinutes: Int,
        nowMs: Long = System.currentTimeMillis(),
    ): ProgressSnapshot {
        val dayFmt = SimpleDateFormat("yyyyMMdd", Locale.US)
        val labelFmt = SimpleDateFormat("EEE", Locale.getDefault())

        fun dayKey(ts: Long): String = dayFmt.format(ts)

        val minutesByDay = mutableMapOf<String, Double>()
        val scoresByDay = mutableMapOf<String, MutableList<Int>>()
        val activeDays = mutableSetOf<String>()

        var totalWords = 0
        var totalTurns = 0
        val allScores = mutableListOf<Int>()

        val categoryCounts = mutableMapOf<String, Int>()
        val categoryExamples = mutableMapOf<String, String>()
        val accentCounts = mutableMapOf<String, Int>()
        val accentExamples = mutableMapOf<String, String>()

        val langCounts = mutableMapOf<SpeechLanguage, Int>()
        val langScores = mutableMapOf<SpeechLanguage, MutableList<Int>>()

        sessions.forEach { session ->
            val dk = dayKey(session.timestampMs)
            activeDays.add(dk)
            minutesByDay[dk] = (minutesByDay[dk] ?: 0.0) + WORDS_PER_PRACTICE_MINUTE_PHRASE
            scoresByDay.getOrPut(dk) { mutableListOf() }.add(session.fluencyScore)
            allScores.add(session.fluencyScore)
            totalTurns += 1
            totalWords += session.originalText.trim().split(WHITESPACE_REGEX).count { it.isNotBlank() }

            val lang = SpeechLanguage.fromCode(session.sourceLanguageCode)
            langCounts[lang] = (langCounts[lang] ?: 0) + 1
            langScores.getOrPut(lang) { mutableListOf() }.add(session.fluencyScore)

            val parsed = session.toAnalysisResult()
            parsed.corrections.forEach { c ->
                val cat = c.category.trim().ifBlank { "Grammar" }
                categoryCounts[cat] = (categoryCounts[cat] ?: 0) + 1
                categoryExamples.putIfAbsent(cat, "${c.original} → ${c.corrected}")
            }
        }

        talks.forEach { talk ->
            val dk = dayKey(talk.timestampMs)
            activeDays.add(dk)
            val mins = if (talk.durationSeconds > 0L) {
                talk.durationSeconds / 60.0
            } else {
                talk.turnCount * 0.6
            }
            minutesByDay[dk] = (minutesByDay[dk] ?: 0.0) + mins
            totalTurns += talk.turnCount
            totalWords += talk.wordsSpoken
            talk.averageFluency?.let { score ->
                scoresByDay.getOrPut(dk) { mutableListOf() }.add(score)
                allScores.add(score)
            }

            val lang = talk.language
            langCounts[lang] = (langCounts[lang] ?: 0) + 1
            talk.averageFluency?.let { score ->
                langScores.getOrPut(lang) { mutableListOf() }.add(score)
            }

            talk.toCoachMessages().forEach { msg ->
                val fb = msg.feedback ?: return@forEach
                val word = fb.accentFocusWord.trim()
                if (word.isNotBlank()) {
                    val norm = word.lowercase(Locale.ROOT)
                    accentCounts[norm] = (accentCounts[norm] ?: 0) + 1
                    val cue = fb.stressGuide.ifBlank { fb.shadowLine }
                    accentExamples.putIfAbsent(norm, if (cue.isNotBlank()) "$word · $cue" else word)
                }
            }
        }

        val todayKey = dayKey(nowMs)
        val todayMinutes = ceil(minutesByDay[todayKey] ?: 0.0).toInt()
        val totalMinutes = ceil(minutesByDay.values.sum()).toInt()

        // 7-day trend points oldest -> newest
        val cal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val trendPoints = (6 downTo 0).map { daysAgo ->
            val dayCal = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -daysAgo) }
            val dk = dayKey(dayCal.timeInMillis)
            val scores = scoresByDay[dk]
            DailyTrendPoint(
                dayLabel = labelFmt.format(dayCal.time).take(3),
                avgFluency = if (!scores.isNullOrEmpty()) scores.average().toInt() else null,
                practiceMinutes = ceil(minutesByDay[dk] ?: 0.0).toInt(),
            )
        }

        val (currentStreak, bestStreak) = computeStreaks(activeDays, nowMs, dayFmt)

        val weakSpots = buildList {
            categoryCounts.entries
                .sortedByDescending { it.value }
                .take(3)
                .forEach { (cat, count) ->
                    add(
                        WeakSpotItem(
                            label = cat,
                            count = count,
                            kind = "category",
                            examplePhrase = categoryExamples[cat].orEmpty(),
                        ),
                    )
                }
            accentCounts.entries
                .sortedByDescending { it.value }
                .take(3)
                .forEach { (word, count) ->
                    add(
                        WeakSpotItem(
                            label = word.replaceFirstChar { it.titlecase(Locale.getDefault()) },
                            count = count,
                            kind = "accent",
                            examplePhrase = accentExamples[word].orEmpty(),
                        ),
                    )
                }
        }

        val languageBreakdown = langCounts.entries
            .sortedByDescending { it.value }
            .take(5)
            .map { (lang, count) ->
                val scores = langScores[lang]
                LanguageBreakdownItem(
                    language = lang,
                    sessionCount = count,
                    avgFluency = if (!scores.isNullOrEmpty()) scores.average().toInt() else null,
                )
            }

        val dueCount = flashcards.count { it.dueAtMs <= nowMs }
        val masteredCount = flashcards.count { it.repetitions >= 3 && it.intervalDays >= 6 }

        return ProgressSnapshot(
            currentStreakDays = currentStreak,
            bestStreakDays = bestStreak,
            todayMinutes = todayMinutes,
            dailyGoalMinutes = dailyGoalMinutes.coerceAtLeast(1),
            totalTurns = totalTurns,
            totalWords = totalWords,
            totalMinutes = totalMinutes,
            averageFluency = if (allScores.isNotEmpty()) allScores.average().toInt() else null,
            dueFlashcardsCount = dueCount,
            masteredFlashcardsCount = masteredCount,
            trendPoints = trendPoints,
            weakSpots = weakSpots,
            languageBreakdown = languageBreakdown,
        )
    }

    private fun computeStreaks(
        activeDays: Set<String>,
        nowMs: Long,
        dayFmt: SimpleDateFormat,
    ): Pair<Int, Int> {
        if (activeDays.isEmpty()) return 0 to 0

        // Current streak (allows continuing if practiced today or yesterday)
        val todayCal = Calendar.getInstance().apply { timeInMillis = nowMs }
        val todayKey = dayFmt.format(todayCal.time)
        val yesterdayCal = (todayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        val yesterdayKey = dayFmt.format(yesterdayCal.time)

        val currentStreak = if (todayKey in activeDays || yesterdayKey in activeDays) {
            var streak = 0
            val cursor = (todayCal.clone() as Calendar).apply {
                if (todayKey !in activeDays) add(Calendar.DAY_OF_YEAR, -1)
            }
            while (dayFmt.format(cursor.time) in activeDays) {
                streak += 1
                cursor.add(Calendar.DAY_OF_YEAR, -1)
            }
            streak
        } else {
            0
        }

        // Best streak over sorted active days
        val parsedDays = activeDays.mapNotNull { runCatching { dayFmt.parse(it)?.time }.getOrNull() }.sorted()
        var best = 1
        var run = 1
        val cursorCal = Calendar.getInstance()
        val prevCal = Calendar.getInstance()
        for (i in 1 until parsedDays.size) {
            prevCal.timeInMillis = parsedDays[i - 1]
            cursorCal.timeInMillis = parsedDays[i]
            prevCal.add(Calendar.DAY_OF_YEAR, 1)
            val isNextDay = prevCal.get(Calendar.YEAR) == cursorCal.get(Calendar.YEAR) &&
                prevCal.get(Calendar.DAY_OF_YEAR) == cursorCal.get(Calendar.DAY_OF_YEAR)
            if (isNextDay) {
                run += 1
                if (run > best) best = run
            } else {
                run = 1
            }
        }
        return currentStreak to maxOf(best, currentStreak)
    }
}
