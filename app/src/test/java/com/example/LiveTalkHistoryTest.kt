package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.LiveTalkRepository
import com.example.data.local.PracticeDatabase
import com.example.data.local.buildLiveTalkEntity
import com.example.model.CoachMessage
import com.example.model.CoachPersona
import com.example.model.CoachScenario
import com.example.model.SpeechLanguage
import com.example.model.TurnFeedback
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LiveTalkHistoryTest {

    @Test
    fun `live talk entity round-trips through Room and preserves feedback`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, PracticeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = LiveTalkRepository(db.liveTalkDao())
            val messages = listOf(
                CoachMessage(id = "1", isUser = false, text = "Hello! What can I get for you?"),
                CoachMessage(
                    id = "2",
                    isUser = true,
                    text = "I want one coffee please",
                    feedback = TurnFeedback(
                        score = 88,
                        recast = "Could I have a coffee, please?",
                        tip = "Polite phrasing sounds more natural.",
                        suggestedReplies = listOf("I'd like a latte, please."),
                        accentFocusWord = "could I",
                        stressGuide = "kuh-DAI (link smoothly)",
                        intonationCue = "↗ gentle lift on 'please'",
                        shadowLine = "Could I get a coffee, please?",
                    ),
                ),
            )
            val entity = buildLiveTalkEntity(
                existingId = null,
                messages = messages,
                scenario = CoachScenario.COFFEE_SHOP,
                persona = CoachPersona.HUMAN_PARTNER,
                language = SpeechLanguage.ENGLISH,
                durationSeconds = 42L,
                isLiveVoice = true,
                isFavorite = false,
            )

            val savedId = repo.save(entity)
            assertTrue(savedId > 0L)

            repo.setFavorite(savedId, true)
            val saved = repo.allTalks.first().single()
            assertEquals(true, saved.isFavorite)
            assertEquals(1, saved.turnCount)
            assertEquals(88, saved.averageFluency)
            assertEquals(42L, saved.durationSeconds)
            assertEquals(CoachScenario.COFFEE_SHOP, saved.scenario)
            assertEquals(CoachPersona.HUMAN_PARTNER, saved.persona)

            val restored = saved.toCoachMessages()
            assertEquals(2, restored.size)
            assertEquals("Could I have a coffee, please?", restored[1].feedback?.recast)
            assertEquals("could I", restored[1].feedback?.accentFocusWord)
            assertEquals("kuh-DAI (link smoothly)", restored[1].feedback?.stressGuide)
            assertEquals("↗ gentle lift on 'please'", restored[1].feedback?.intonationCue)
            assertEquals("Could I get a coffee, please?", restored[1].feedback?.shadowLine)

            repo.deleteById(savedId)
            assertTrue(repo.allTalks.first().isEmpty())
        } finally {
            db.close()
        }
    }
}
