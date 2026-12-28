package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties

enum class LessonTrack(
    val label: String,
    val badge: String,
) {
    ACCENT("Accent", "Core"),
    GRAMMAR("Grammar", "Rules"),
    DEEP_ACCENT("Deep Accent", "Mechanics"),
    LISTENING("Ear Training", "Quiz");
}

/**
 * 7-stage progressive curriculum running from foundational alphabet sounds (A0)
 * all the way to near-native mastery (C2).
 */
enum class AccentLevel(
    val code: String,
    val title: String,
    val subtitle: String,
    val stageIndex: Int,
) {
    A0(
        code = "A0",
        title = "Alphabet & Sounds",
        subtitle = "Letters, core vowels & signature consonants",
        stageIndex = 0,
    ),
    A1(
        code = "A1",
        title = "First Words & Stress",
        subtitle = "Clear syllables, greetings & polite cadence",
        stageIndex = 1,
    ),
    A2(
        code = "A2",
        title = "Connected Rhythm",
        subtitle = "Word linking, weak forms & crisp endings",
        stageIndex = 2,
    ),
    B1(
        code = "B1",
        title = "Natural Flow",
        subtitle = "Sentence stress, contractions & storytelling",
        stageIndex = 3,
    ),
    B2(
        code = "B2",
        title = "Nuance & Contrasts",
        subtitle = "Minimal pairs, idioms & executive clarity",
        stageIndex = 4,
    ),
    C1(
        code = "C1",
        title = "Native Prosody",
        subtitle = "Register shifts, pauses & persuasive pitch",
        stageIndex = 5,
    ),
    C2(
        code = "C2",
        title = "Mastery & Artistry",
        subtitle = "Micro-intonation, irony & spontaneous speed",
        stageIndex = 6,
    );

    fun toCefrLevelOrNull(): CefrLevel? = when (this) {
        A0 -> null
        A1 -> CefrLevel.A1
        A2 -> CefrLevel.A2
        B1 -> CefrLevel.B1
        B2 -> CefrLevel.B2
        C1 -> CefrLevel.C1
        C2 -> CefrLevel.C2
    }

    companion object {
        fun fromCode(code: String?): AccentLevel =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) || it.name.equals(code, ignoreCase = true) }
                ?: A0
    }
}

data class AccentDrillItem(
    val id: String,
    val symbol: String,
    val speakText: String,
    val ipa: String,
    val phoneticCue: String,
    val mouthTip: String,
    val exampleWord: String = "",
    val isSoundUnit: Boolean = false,
)

data class GrammarRuleCard(
    val title: String,
    val pattern: String,
    val explanation: String,
    val correctExample: String,
    val commonMistake: String,
)

data class GrammarFillExercise(
    val id: String,
    val prompt: String,
    val blankSentence: String,
    val options: List<String>,
    val correctOption: String,
    val explanation: String,
    val spokenTarget: String,
)

data class ListeningQuizItem(
    val id: String,
    val focusContrast: String,
    val audioTextA: String,
    val audioTextB: String,
    val targetIsA: Boolean,
    val promptLabel: String,
    val optionALabel: String,
    val optionBLabel: String,
    val explanation: String,
)

data class AccentLesson(
    val id: String,
    val orderIndex: Int,
    val level: AccentLevel,
    val title: String,
    val subtitle: String,
    val focusSkill: String,
    val passScore: Int = 75,
    val masteryScore: Int = 90,
    val aiPromptFocus: String,
    val builtInEnglishItems: List<AccentDrillItem> = emptyList(),
    val track: LessonTrack = LessonTrack.ACCENT,
    val builtInGrammarRule: GrammarRuleCard? = null,
    val builtInGrammarExercises: List<GrammarFillExercise> = emptyList(),
    val builtInListeningItems: List<ListeningQuizItem> = emptyList(),
)

data class AccentLessonContent(
    val lessonId: String,
    val languageCode: String,
    val coachIntro: String,
    val prosodyNote: String,
    val items: List<AccentDrillItem>,
    val grammarRule: GrammarRuleCard? = null,
    val grammarExercises: List<GrammarFillExercise> = emptyList(),
    val listeningItems: List<ListeningQuizItem> = emptyList(),
)

data class AccentSoundIssue(
    val soundOrWord: String,
    val whatYouSaid: String,
    val mouthTip: String,
    val retryPhrase: String,
)

data class AccentEvaluationResult(
    val overallScore: Int,
    val clarityScore: Int,
    val rhythmScore: Int,
    val intonationScore: Int,
    val heardAs: String,
    val passed: Boolean,
    val verdict: String,
    val praisePoint: String,
    val drillTip: String,
    val corrections: List<AccentSoundIssue>,
    val evaluatedItemId: String = "",
    val targetContour: List<Int> = emptyList(),
    val spokenContour: List<Int> = emptyList(),
    val weakSoundTag: String = "",
)

@Keep
@IgnoreExtraProperties
data class WeakSoundRecord(
    @DocumentId val id: String = "",
    val languageCode: String = SpeechLanguage.ENGLISH.bcp47,
    val soundLabel: String = "",
    val lessonId: String = "",
    val examplePhrase: String = "",
    val tip: String = "",
    val bestScore: Int = 0,
    val attempts: Int = 1,
    val resolved: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AccentLessonProgress(
    @DocumentId val id: String = "",
    val languageCode: String = SpeechLanguage.ENGLISH.bcp47,
    val lessonId: String = "",
    val cefrLevel: String = AccentLevel.A0.code,
    val bestScore: Int = 0,
    val attempts: Int = 0,
    val completed: Boolean = false,
    val lastFeedbackTip: String? = null,
    val completedAtMs: Long? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
) {
    @get:Exclude val level: AccentLevel get() = AccentLevel.fromCode(cefrLevel)
    @get:Exclude val isMastered: Boolean get() = bestScore >= 90
}

sealed interface AccentLessonContentState {
    data object Loading : AccentLessonContentState
    data class Ready(val content: AccentLessonContent) : AccentLessonContentState
    data class Error(val message: String) : AccentLessonContentState
}

sealed interface AccentEvaluationState {
    data object Idle : AccentEvaluationState
    data object Analyzing : AccentEvaluationState
    data class Success(val result: AccentEvaluationResult) : AccentEvaluationState
    data class Error(val message: String) : AccentEvaluationState
}

data class ActiveAccentLessonState(
    val lesson: AccentLesson,
    val language: SpeechLanguage,
    val contentState: AccentLessonContentState = AccentLessonContentState.Loading,
    val selectedItemIndex: Int = 0,
    val evaluationState: AccentEvaluationState = AccentEvaluationState.Idle,
    val sessionBestScore: Int = 0,
    val passedInSession: Boolean = false,
    val leveledUpTo: AccentLevel? = null,
    val isNextLessonAvailable: Boolean = false,
    val nextLessonTitle: String = "",
    val isEvaluatingOverrideText: String? = null,
)

data class AccentStageSummary(
    val level: AccentLevel,
    val completedCount: Int,
    val totalCount: Int,
    val masteredCount: Int,
) {
    val isComplete: Boolean get() = totalCount > 0 && completedCount >= totalCount
    val progressFraction: Float get() = if (totalCount == 0) 0f else completedCount.toFloat() / totalCount
}

data class AccentStudioState(
    val selectedLanguage: SpeechLanguage = SpeechLanguage.ENGLISH,
    val selectedLevelFilter: AccentLevel = AccentLevel.A0,
    val selectedTrack: LessonTrack = LessonTrack.ACCENT,
    val activeLesson: ActiveAccentLessonState? = null,
)
