package com.example

import com.example.data.ProgressCalculator
import com.example.data.local.LiveTalkEntity
import com.example.data.local.PracticeSessionEntity
import com.example.model.FlashcardItem
import com.example.model.FlashcardReviewRating
import com.example.model.Sm2Scheduler
import com.example.model.SpeechScorer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class NewFeaturesUnitTest {

    @Test
    fun sm2Scheduler_advancesIntervalsAndResetsOnAgain() {
        val now = 1_735_000_000_000L
        val card = FlashcardItem(
            id = "c1",
            prompt = "Order coffee politely",
            targetPhrase = "Could I grab a latte?",
            languageCode = "en-US",
            intervalDays = 0,
            easeFactor = 2.5,
            repetitions = 0,
            dueAtMs = now,
        )

        val firstGood = Sm2Scheduler.schedule(card, FlashcardReviewRating.GOOD, spokenScore = 90, nowMs = now)
        assertEquals(1, firstGood.repetitions)
        assertEquals(1, firstGood.intervalDays)
        assertEquals(90, firstGood.lastScore)

        val afterFirst = card.copy(
            intervalDays = firstGood.intervalDays,
            easeFactor = firstGood.easeFactor,
            repetitions = firstGood.repetitions,
        )
        val secondGood = Sm2Scheduler.schedule(afterFirst, FlashcardReviewRating.GOOD, spokenScore = 95, nowMs = now)
        assertEquals(2, secondGood.repetitions)
        assertEquals(6, secondGood.intervalDays)

        val again = Sm2Scheduler.schedule(
            afterFirst.copy(intervalDays = 6, repetitions = 2),
            FlashcardReviewRating.AGAIN,
            spokenScore = 30,
            nowMs = now,
        )
        assertEquals(0, again.repetitions)
        assertEquals(1, again.intervalDays)
        assertEquals(now + 10 * 60_000L, again.dueAtMs)
        assertTrue(again.easeFactor >= 1.3)
    }

    @Test
    fun speechScorer_computesExactAndFuzzyWordMatches() {
        val comparison = SpeechScorer.compare(
            targetPhrase = "Could we grab the check, please?",
            spokenTranscript = "could we grab the check please",
        )
        assertEquals(100, comparison.accuracyScore)
        assertEquals(6, comparison.words.size)

        val partial = SpeechScorer.compare(
            targetPhrase = "I am running late.",
            spokenTranscript = "i am late",
        )
        assertEquals(75, partial.accuracyScore)
        assertEquals(listOf("running"), partial.missedWords)
    }

    @Test
    fun progressCalculator_computesStreaksTrendsAndDueCards() {
        val now = 1_735_000_000_000L
        val oneDayMs = 86_400_000L
        val sessions = listOf(
            PracticeSessionEntity(
                id = 1,
                originalText = "I go store",
                correctedText = "I went to the store.",
                fluencyScore = 78,
                hasChanges = true,
                naturalAlternative = "I ran to the store.",
                coachTip = "Use past tense.",
                sourceLanguageCode = "en-US",
                correctionsJson = """[{"original":"go","corrected":"went","explanation":"Past tense","category":"Verb Tense"}]""",
                pronunciationJson = "[]",
                translationsJson = "[]",
                timestampMs = now,
            ),
            PracticeSessionEntity(
                id = 2,
                originalText = "I eat dinner",
                correctedText = "I ate dinner.",
                fluencyScore = 88,
                hasChanges = true,
                naturalAlternative = "I had dinner.",
                coachTip = "Past tense.",
                sourceLanguageCode = "en-US",
                correctionsJson = """[{"original":"eat","corrected":"ate","explanation":"Past tense","category":"Verb Tense"}]""",
                pronunciationJson = "[]",
                translationsJson = "[]",
                timestampMs = now - oneDayMs,
            ),
        )
        val talks = listOf(
            LiveTalkEntity(
                id = 1,
                title = "Cafe Chat",
                scenarioName = "CAFE",
                scenarioLabel = "Cafe",
                personaName = "AI_COACH",
                languageCode = "es-ES",
                durationSeconds = 180,
                turnCount = 5,
                wordsSpoken = 62,
                averageFluency = 86,
                isLiveVoice = true,
                messagesJson = "[]",
                timestampMs = now,
            ),
        )
        val cards = listOf(
            FlashcardItem(id = "d1", prompt = "p1", targetPhrase = "t1", intervalDays = 1, dueAtMs = now - 1000L),
            FlashcardItem(id = "m1", prompt = "p2", targetPhrase = "t2", intervalDays = 21, repetitions = 3, dueAtMs = now + oneDayMs),
        )

        val snapshot = ProgressCalculator.compute(
            sessions = sessions,
            talks = talks,
            flashcards = cards,
            dailyGoalMinutes = 10,
            nowMs = now,
        )
        assertEquals(2, snapshot.currentStreakDays)
        assertEquals(2, snapshot.bestStreakDays)
        assertEquals(7, snapshot.trendPoints.size)
        assertEquals(1, snapshot.dueFlashcardsCount)
        assertEquals(1, snapshot.masteredFlashcardsCount)
        assertTrue(snapshot.weakSpots.any { it.label == "Verb Tense" && it.count == 2 })
        assertEquals(2, snapshot.languageBreakdown.size)
    }
}
