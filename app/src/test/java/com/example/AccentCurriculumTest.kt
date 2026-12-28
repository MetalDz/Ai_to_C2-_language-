package com.example

import com.example.data.AccentCurriculum
import com.example.data.AiAccentRepository
import com.example.model.AccentLessonProgress
import com.example.model.AccentLevel
import com.example.model.AiVoiceProfile
import com.example.model.CefrLevel
import com.example.model.LessonTrack
import com.example.model.RegionalAccent
import com.example.model.SpeechLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AccentCurriculumTest {

    @Test
    fun curriculum_has28SequentialLessonsAcrossA0ToC2() {
        val all = AccentCurriculum.allLessons
        assertEquals(28, all.size)
        all.forEachIndexed { idx, lesson ->
            assertEquals(idx, lesson.orderIndex)
        }
        assertEquals(AccentLevel.A0, all.first().level)
        assertEquals(AccentLevel.C2, all.last().level)
        assertEquals(AccentLevel.entries.size, 7)
        AccentLevel.entries.forEach { level ->
            assertEquals(4, AccentCurriculum.lessonsForLevel(level).size)
        }
        assertNull(AccentLevel.A0.toCefrLevelOrNull())
        assertEquals(CefrLevel.C2, AccentLevel.C2.toCefrLevelOrNull())
    }

    @Test
    fun curriculum_sequentialUnlockingAndStageProgression() {
        val all = AccentCurriculum.allLessons
        val emptyProgress = emptyMap<String, AccentLessonProgress>()

        assertTrue(AccentCurriculum.isLessonUnlocked(all[0], emptyProgress))
        assertFalse(AccentCurriculum.isLessonUnlocked(all[1], emptyProgress))
        assertEquals("a0_l1", AccentCurriculum.recommendedNextLesson(emptyProgress).id)
        assertEquals(AccentLevel.A0, AccentCurriculum.currentLevel(emptyProgress))

        // Completing A0 lessons unlocks A1 and advances currentLevel
        val a0Completed = AccentCurriculum.lessonsForLevel(AccentLevel.A0).associate { lesson ->
            lesson.id to AccentLessonProgress(
                id = AccentCurriculum.progressDocId(SpeechLanguage.ENGLISH, lesson.id),
                languageCode = SpeechLanguage.ENGLISH.bcp47,
                lessonId = lesson.id,
                cefrLevel = lesson.level.code,
                bestScore = 88,
                attempts = 1,
                completed = true,
            )
        }
        assertEquals("a1_l1", AccentCurriculum.recommendedNextLesson(a0Completed).id)
        assertEquals(AccentLevel.A1, AccentCurriculum.currentLevel(a0Completed))
        assertTrue(AccentCurriculum.isLessonUnlocked(all[4], a0Completed))
        assertFalse(AccentCurriculum.isLessonUnlocked(all[5], a0Completed))
        assertEquals("a1_l1", AccentCurriculum.nextLessonAfter(all[3])?.id)
        assertEquals("c2_l1", AccentCurriculum.nextLessonAfter(all[23])?.id)
        assertNull(AccentCurriculum.nextLessonAfter(all.last()))

        // All lessons completed stays at C2
        val allCompleted = all.associate { lesson ->
            lesson.id to AccentLessonProgress(
                id = AccentCurriculum.progressDocId(SpeechLanguage.ENGLISH, lesson.id),
                languageCode = SpeechLanguage.ENGLISH.bcp47,
                lessonId = lesson.id,
                cefrLevel = lesson.level.code,
                bestScore = 94,
                attempts = 1,
                completed = true,
            )
        }
        assertEquals(AccentLevel.C2, AccentCurriculum.currentLevel(allCompleted))
        assertEquals("c2_l4", AccentCurriculum.recommendedNextLesson(allCompleted).id)
        assertEquals(94, AccentCurriculum.averageBestScore(allCompleted))
    }

    @Test
    fun curriculum_builtInEnglishA0ContentAndDocId() {
        val firstLesson = AccentCurriculum.allLessons.first()
        val englishContent = AccentCurriculum.builtInContentIfAvailable(firstLesson, SpeechLanguage.ENGLISH)
        assertNotNull(englishContent)
        assertEquals(13, englishContent!!.items.size)
        assertEquals("A", englishContent.items.first().symbol)
        assertEquals("M", englishContent.items.last().symbol)

        // Non-English lessons dynamically use AI generation
        assertNull(AccentCurriculum.builtInContentIfAvailable(firstLesson, SpeechLanguage.SPANISH))

        val docId = AccentCurriculum.progressDocId(SpeechLanguage.SPANISH, "a0_l1")
        assertTrue(docId.matches(Regex("[a-z0-9_\\-]+")))
        assertTrue(docId.endsWith("_a0_l1"))
    }

    @Test
    fun aiAccentRepository_parsesLessonAndEvaluationJsonSafely() {
        val repo = AiAccentRepository()
        val lesson = AccentCurriculum.lessonsForLevel(AccentLevel.A1).first()
        val lessonJson = """
            {
              "coachIntro": "Focus on warm rising tone.",
              "prosodyNote": "Lift the final stressed word.",
              "items": [
                {
                  "symbol": "Good morning",
                  "speakText": "Buenos días",
                  "ipa": "/ˈbwenos ˈði.as/",
                  "phoneticCue": "BWE-nos DEE-as",
                  "mouthTip": "Keep the vowel crisp and short.",
                  "exampleWord": "Buenos"
                }
              ]
            }
        """.trimIndent()
        val parsedLesson = repo.parseLessonContentJson(lessonJson, lesson, SpeechLanguage.SPANISH)
        assertEquals(1, parsedLesson.items.size)
        assertEquals("Buenos días", parsedLesson.items.first().speakText)
        assertFalse(parsedLesson.items.first().isSoundUnit)

        val evalJson = """
            {
              "overallScore": 84,
              "clarityScore": 88,
              "rhythmScore": 80,
              "intonationScore": 85,
              "heardAs": "bway-nos dee-ahs",
              "verdict": "Warm and clear — soften the D",
              "praisePoint": "Great open vowel clarity.",
              "drillTip": "Let the tongue lightly graze teeth on the D.",
              "corrections": [
                {
                  "soundOrWord": "días",
                  "whatYouSaid": "Hard English D stop",
                  "mouthTip": "Slide the tongue forward like a soft TH.",
                  "retryPhrase": "Buenos días"
                },
                {
                  "soundOrWord": "o",
                  "whatYouSaid": "Rounded off into a glide",
                  "mouthTip": "Hold lips still for a pure short O.",
                  "retryPhrase": "no"
                },
                {
                  "soundOrWord": "s",
                  "whatYouSaid": "Good hiss",
                  "mouthTip": "Keep it light.",
                  "retryPhrase": "días"
                },
                {
                  "soundOrWord": "extra",
                  "whatYouSaid": "Ignored past limit 3",
                  "mouthTip": "Should be truncated.",
                  "retryPhrase": "extra"
                }
              ]
            }
        """.trimIndent()
        val parsedEval = repo.parseEvaluationJson(evalJson, passScore = 75, evaluatedItemId = "a1_l1_0")
        assertTrue(parsedEval.passed)
        assertEquals(84, parsedEval.overallScore)
        assertEquals(3, parsedEval.corrections.size)
        assertEquals("a1_l1_0", parsedEval.evaluatedItemId)

        val belowPass = repo.parseEvaluationJson(evalJson, passScore = 90, evaluatedItemId = "a1_l1_0")
        assertFalse(belowPass.passed)
    }

    @Test
    fun voices_has5MaleAnd5FemaleUniqueProfilesAndRegionMapping() {
        assertEquals(5, AiVoiceProfile.maleVoices.size)
        assertEquals(5, AiVoiceProfile.femaleVoices.size)
        val allIds = AiVoiceProfile.entries.map { it.id }.toSet()
        val allGeminiNames = AiVoiceProfile.entries.map { it.geminiVoiceName }.toSet()
        assertEquals(10, allIds.size)
        assertEquals(10, allGeminiNames.size)

        assertEquals("en-GB", RegionalAccent.UK.resolveLanguageTag("en-US"))
        assertEquals("en-AU", RegionalAccent.AU.resolveLanguageTag("en-US"))
        assertEquals("en-US", RegionalAccent.AUTO.resolveLanguageTag("en-US"))
        assertEquals("es-ES", RegionalAccent.UK.resolveLanguageTag("es-ES"))
    }

    @Test
    fun tracks_haveExpectedCountsAndIndependentUnlocking() {
        assertEquals(28, AccentCurriculum.lessonsForTrack(LessonTrack.ACCENT).size)
        assertEquals(14, AccentCurriculum.lessonsForTrack(LessonTrack.GRAMMAR).size)
        assertEquals(14, AccentCurriculum.lessonsForTrack(LessonTrack.DEEP_ACCENT).size)
        assertEquals(7, AccentCurriculum.lessonsForTrack(LessonTrack.LISTENING).size)
        assertEquals(63, AccentCurriculum.allTrackLessons.size)

        val grammar = AccentCurriculum.lessonsForTrack(LessonTrack.GRAMMAR)
        val emptyProgress = emptyMap<String, AccentLessonProgress>()
        assertTrue(AccentCurriculum.isLessonUnlocked(grammar[0], emptyProgress))
        assertFalse(AccentCurriculum.isLessonUnlocked(grammar[1], emptyProgress))
        assertEquals("a0_g1", AccentCurriculum.recommendedNextLesson(emptyProgress, LessonTrack.GRAMMAR).id)
        assertEquals("a0_d1", AccentCurriculum.recommendedNextLesson(emptyProgress, LessonTrack.DEEP_ACCENT).id)
        assertEquals("a0_e1", AccentCurriculum.recommendedNextLesson(emptyProgress, LessonTrack.LISTENING).id)

        val starterGrammar = AccentCurriculum.builtInContentIfAvailable(grammar[0], SpeechLanguage.ENGLISH)
        assertNotNull(starterGrammar?.grammarRule)
        assertTrue(starterGrammar!!.grammarExercises.isNotEmpty())
        val starterEar = AccentCurriculum.builtInContentIfAvailable(
            AccentCurriculum.lessonsForTrack(LessonTrack.LISTENING).first(),
            SpeechLanguage.ENGLISH,
        )
        assertTrue(starterEar!!.listeningItems.isNotEmpty())
    }
}
