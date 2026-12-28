package com.example.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccentCurriculum
import com.example.data.AiAccentRepository
import com.example.data.AiLanguageRepository
import com.example.data.LiveTalkRepository
import com.example.data.PreferencesRepository
import com.example.data.ProgressCalculator
import com.example.data.cloud.CloudSyncRepository
import com.example.data.local.LiveTalkEntity
import com.example.data.local.PracticeDatabase
import com.example.data.local.PracticeSessionEntity
import com.example.data.local.buildLiveTalkEntity
import com.example.data.local.toAnalysisResult
import com.example.data.local.toEntity
import com.example.model.AccentDrillItem
import com.example.model.AccentEvaluationState
import com.example.model.AccentLesson
import com.example.model.AccentLessonContentState
import com.example.model.AccentLessonProgress
import com.example.model.AccentLevel
import com.example.model.AccentStudioState
import com.example.model.ActiveAccentLessonState
import com.example.model.AiVoiceProfile
import com.example.model.CefrLevel
import com.example.model.CloudSyncStatus
import com.example.model.CoachMessage
import com.example.model.CoachPersona
import com.example.model.CoachScenario
import com.example.model.CoachStyle
import com.example.model.CustomScenario
import com.example.model.FlashcardItem
import com.example.model.FlashcardReviewRating
import com.example.model.LessonTrack
import com.example.model.LiveCallPhase
import com.example.model.LiveSessionSummary
import com.example.model.ProgressSnapshot
import com.example.model.RegionalAccent
import com.example.model.ShadowingComparison
import com.example.model.Sm2Scheduler
import com.example.model.SpeechAnalysisResult
import com.example.model.SpeechLanguage
import com.example.model.SpeechScorer
import com.example.model.ThemeMode
import com.example.model.TurnFeedback
import com.example.model.TurnPatienceMode
import com.example.model.UserPreferences
import com.example.model.WeakSoundRecord
import com.example.notifications.ReminderHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.combine
import com.example.speech.AiVoiceManager
import com.example.speech.SentenceStreamBuffer
import com.example.speech.SpeechRecognitionState
import com.example.speech.SpeechRecognizerManager
import com.example.speech.TextToSpeechManager
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.UUID

private const val TAG = "FluentViewModel"
private const val LIVE_TURN_ECHO_GUARD_MS = 350L
private const val MAX_SILENCE_RETRIES = 2
private val WHITESPACE_REGEX = Regex("\\s+")

enum class AppTab {
    SPEAK,
    ACCENT,
    COACH,
    PHRASEBOOK,
    PROGRESS,
}

data class ShadowDrillState(
    val targetPhrase: String,
    val language: SpeechLanguage,
    val stressCue: String = "",
    val comparison: ShadowingComparison? = null,
    val isScoringSpeech: Boolean = false,
)

private enum class MicPurpose {
    SPEAK,
    COACH,
    CARD_GRADE,
    SHADOW_SCORE,
}

sealed interface AnalysisUiState {
    data object Idle : AnalysisUiState
    data object Loading : AnalysisUiState
    data class Success(val result: SpeechAnalysisResult) : AnalysisUiState
    data class Error(val message: String) : AnalysisUiState
}

data class SpeakUiState(
    val inputText: String = "",
    val analysisState: AnalysisUiState = AnalysisUiState.Idle,
    val lastSavedSessionId: Long? = null,
    val isSpeechTargetActive: Boolean = false,
)

data class CoachUiState(
    val persona: CoachPersona = CoachPersona.AI_COACH,
    val scenario: CoachScenario = CoachScenario.FREE_CHAT,
    val activeCustomScenario: CustomScenario? = null,
    val practiceLanguage: SpeechLanguage = SpeechLanguage.ENGLISH,
    val messages: List<CoachMessage> = emptyList(),
    val isSending: Boolean = false,
    val errorMessage: String? = null,
    val draftText: String = "",
    val isMicListeningForCoach: Boolean = false,
    val autoSpeakReplies: Boolean = true,
    val liveCallPhase: LiveCallPhase = LiveCallPhase.OFF,
    val liveCaption: String = "",
    val liveStatusMessage: String = "",
    val liveElapsedSeconds: Long = 0L,
    val suggestedReplies: List<String> = emptyList(),
    val lastFeedback: TurnFeedback? = null,
    val sessionSummary: LiveSessionSummary? = null,
    val turnPatienceMode: TurnPatienceMode = TurnPatienceMode.PATIENT,
    val pendingUtterance: String = "",
    val sendCountdownProgress: Float = 0f,
) {
    val userTurnCount: Int get() = messages.count { it.isUser }
    val averageFluency: Int?
        get() {
            val scores = messages.mapNotNull { it.feedback?.score }
            return if (scores.isNotEmpty()) scores.average().toInt() else null
        }
}

class FluentViewModel(application: Application) : AndroidViewModel(application) {

    private val aiRepository = AiLanguageRepository()
    private val accentRepository = AiAccentRepository()
    private val preferencesRepository = PreferencesRepository(application)
    private val cloudSync = CloudSyncRepository(application)
    private val database = PracticeDatabase.getInstance(application)
    private val sessionDao = database.practiceSessionDao()
    private val liveTalkRepository = LiveTalkRepository(database.liveTalkDao())

    private val speechRecognizer = SpeechRecognizerManager(application)
    private val ttsManager = TextToSpeechManager(application)
    private val aiVoiceManager = AiVoiceManager(application)

    private var activeAnalysisJob: Job? = null
    private var activeCoachJob: Job? = null
    private var activeAccentLoadJob: Job? = null
    private var activeAccentEvalJob: Job? = null
    private var autoResumeListenJob: Job? = null
    private var pendingSendJob: Job? = null
    private var liveTimerJob: Job? = null
    private var activeMicTarget: AppTab = AppTab.SPEAK
    private var activeMicPurpose: MicPurpose = MicPurpose.SPEAK
    private var activeGradingCard: FlashcardItem? = null
    private var activeLiveTurnEndMarker: String? = null
    private var consecutiveSilenceRetries: Int = 0
    private var liveSessionStartTurns: Int = 0
    private var currentCoachSessionId: Long? = null
    private var currentCoachSessionIsLive: Boolean = false
    private var currentCoachSessionIsFavorite: Boolean = false
    private var currentCoachSessionDurationOffset: Long = 0L
    private var currentCoachSessionTimestampMs: Long = 0L
    private var activeSessionToken: Long = 0L
    private val persistMutex = Mutex()
    private val currentUid: String get() = runCatching { Firebase.auth.currentUser?.uid }.getOrNull().orEmpty()

    val preferences: StateFlow<UserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = UserPreferences(),
        )

    val phrasebookSessions: StateFlow<List<PracticeSessionEntity>> = sessionDao.observeAll()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList(),
        )

    val liveTalkHistory: StateFlow<List<LiveTalkEntity>> = liveTalkRepository.allTalks
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList(),
        )

    val customScenarios: StateFlow<List<CustomScenario>> = cloudSync.observeCustomScenarios(currentUid)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList(),
        )

    val flashcards: StateFlow<List<FlashcardItem>> = cloudSync.observeFlashcards(currentUid)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList(),
        )

    val accentProgress: StateFlow<List<AccentLessonProgress>> = cloudSync.observeAccentProgress(currentUid)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList(),
        )

    val weakSounds: StateFlow<List<WeakSoundRecord>> = cloudSync.observeWeakSounds(currentUid)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = emptyList(),
        )

    private val _accentState = MutableStateFlow(AccentStudioState())
    val accentState: StateFlow<AccentStudioState> = _accentState.asStateFlow()

    val progressSnapshot: StateFlow<ProgressSnapshot> = combine(
        phrasebookSessions,
        liveTalkHistory,
        flashcards,
        preferences,
    ) { sessions, talks, cards, prefs ->
        ProgressCalculator.compute(
            sessions = sessions,
            talks = talks,
            flashcards = cards,
            dailyGoalMinutes = prefs.dailyGoalMinutes,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = ProgressSnapshot(),
    )

    private val _cloudSyncStatus = MutableStateFlow<CloudSyncStatus>(CloudSyncStatus.Idle)
    val cloudSyncStatus: StateFlow<CloudSyncStatus> = _cloudSyncStatus.asStateFlow()

    private val _openCardsTabNonce = MutableStateFlow(0)
    val openCardsTabNonce: StateFlow<Int> = _openCardsTabNonce.asStateFlow()

    private val _scoringCardId = MutableStateFlow<String?>(null)
    val scoringCardId: StateFlow<String?> = _scoringCardId.asStateFlow()

    private val _cardComparison = MutableStateFlow<ShadowingComparison?>(null)
    val cardComparison: StateFlow<ShadowingComparison?> = _cardComparison.asStateFlow()

    private val _shadowDrill = MutableStateFlow<ShadowDrillState?>(null)
    val shadowDrill: StateFlow<ShadowDrillState?> = _shadowDrill.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    val speechState: StateFlow<SpeechRecognitionState> = speechRecognizer.state
    val partialTranscript: StateFlow<String> = speechRecognizer.partialText
    val rmsLevel: StateFlow<Float> = speechRecognizer.rmsLevel
    val activeUtteranceId: StateFlow<String?> = combine(
        aiVoiceManager.activeUtteranceId,
        ttsManager.activeUtteranceId,
    ) { ai, tts -> ai ?: tts }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = null,
        )
    val aiVoiceLoadingUtteranceId: StateFlow<String?> = aiVoiceManager.loadingUtteranceId
    val isSpeechRecognizerAvailable: Boolean = speechRecognizer.isAvailable

    private val _selectedTab = MutableStateFlow(AppTab.SPEAK)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _speakState = MutableStateFlow(SpeakUiState())
    val speakState: StateFlow<SpeakUiState> = _speakState.asStateFlow()

    private val _coachState = MutableStateFlow(
        CoachUiState(
            messages = listOf(
                CoachMessage(
                    id = UUID.randomUUID().toString(),
                    isUser = false,
                    text = CoachScenario.FREE_CHAT.starterFor(SpeechLanguage.ENGLISH),
                ),
            ),
        ),
    )
    val coachState: StateFlow<CoachUiState> = _coachState.asStateFlow()

    init {
        // Cancel the auto-send countdown the moment the learner starts speaking their next clause!
        viewModelScope.launch {
            speechRecognizer.partialText.collect { partial ->
                if (partial.isNotBlank() &&
                    activeMicTarget == AppTab.COACH &&
                    _coachState.value.liveCallPhase == LiveCallPhase.LISTENING &&
                    pendingSendJob?.isActive == true
                ) {
                    pendingSendJob?.cancel()
                    pendingSendJob = null
                    _coachState.update {
                        it.copy(
                            sendCountdownProgress = 0f,
                            liveStatusMessage = "Listening… take your time",
                        )
                    }
                }
            }
        }

        viewModelScope.launch {
            speechRecognizer.state.collect { state ->
                when (state) {
                    is SpeechRecognitionState.Starting,
                    is SpeechRecognitionState.Listening,
                    -> {
                        if (activeMicTarget == AppTab.COACH &&
                            _coachState.value.liveCallPhase != LiveCallPhase.OFF
                        ) {
                            _coachState.update {
                                it.copy(
                                    liveCallPhase = LiveCallPhase.LISTENING,
                                    liveStatusMessage = when {
                                        it.pendingUtterance.isNotBlank() && it.turnPatienceMode == TurnPatienceMode.MANUAL ->
                                            "Take your time — tap Done when finished"
                                        it.pendingUtterance.isNotBlank() ->
                                            "Keep speaking or tap Done…"
                                        else -> "Listening… take your time"
                                    },
                                    isMicListeningForCoach = true,
                                )
                            }
                        }
                    }

                    is SpeechRecognitionState.Processing -> {
                        // Do NOT switch to THINKING prematurely on a mid-sentence breath!
                        // Stay in LISTENING until the patience timer actually decides to send.
                        if (activeMicTarget == AppTab.COACH &&
                            _coachState.value.liveCallPhase != LiveCallPhase.OFF
                        ) {
                            _coachState.update {
                                it.copy(
                                    liveCallPhase = LiveCallPhase.LISTENING,
                                    liveStatusMessage = if (it.pendingUtterance.isNotBlank()) {
                                        "Keep speaking or tap Done…"
                                    } else {
                                        "Listening… take your time"
                                    },
                                )
                            }
                        }
                    }

                    is SpeechRecognitionState.FinalResult -> {
                        val recognized = state.text.trim()
                        consecutiveSilenceRetries = 0
                        when (activeMicPurpose) {
                            MicPurpose.CARD_GRADE -> {
                                val card = activeGradingCard
                                _scoringCardId.value = null
                                activeGradingCard = null
                                activeMicPurpose = MicPurpose.SPEAK
                                speechRecognizer.clearResultState()
                                if (card != null && recognized.isNotBlank()) {
                                    _cardComparison.value = SpeechScorer.compare(card.targetPhrase, recognized)
                                }
                            }

                            MicPurpose.SHADOW_SCORE -> {
                                activeMicPurpose = MicPurpose.SPEAK
                                speechRecognizer.clearResultState()
                                _shadowDrill.update { drill ->
                                    if (drill != null) {
                                        drill.copy(
                                            comparison = if (recognized.isNotBlank()) {
                                                SpeechScorer.compare(drill.targetPhrase, recognized)
                                            } else {
                                                drill.comparison
                                            },
                                            isScoringSpeech = false,
                                        )
                                    } else {
                                        null
                                    }
                                }
                            }

                            MicPurpose.COACH -> {
                                val current = _coachState.value
                                if (current.liveCallPhase != LiveCallPhase.OFF) {
                                    speechRecognizer.clearResultState()
                                    if (recognized.isNotBlank()) {
                                        val combined = if (current.pendingUtterance.isBlank()) {
                                            recognized
                                        } else {
                                            "${current.pendingUtterance} $recognized"
                                        }
                                        _coachState.update {
                                            it.copy(
                                                pendingUtterance = combined,
                                                draftText = "",
                                                liveCaption = combined,
                                                isMicListeningForCoach = false,
                                            )
                                        }
                                        handleLiveUtterancePause(combined)
                                    } else {
                                        scheduleLiveListening(delayMs = 200L)
                                    }
                                } else {
                                    _coachState.update {
                                        it.copy(
                                            draftText = "",
                                            isMicListeningForCoach = false,
                                        )
                                    }
                                    speechRecognizer.clearResultState()
                                    sendCoachMessage(recognized)
                                }
                            }

                            MicPurpose.SPEAK -> {
                                _speakState.update {
                                    it.copy(
                                        inputText = recognized,
                                        isSpeechTargetActive = false,
                                    )
                                }
                                speechRecognizer.clearResultState()
                                if (preferences.value.autoAnalyzeAfterSpeech) {
                                    analyzeCurrentText()
                                }
                            }
                        }
                    }

                    is SpeechRecognitionState.Error -> {
                        _speakState.update { it.copy(isSpeechTargetActive = false) }
                        if (activeMicPurpose == MicPurpose.CARD_GRADE) {
                            activeMicPurpose = MicPurpose.SPEAK
                            activeGradingCard = null
                            _scoringCardId.value = null
                            _toastMessage.value = state.message
                        } else if (activeMicPurpose == MicPurpose.SHADOW_SCORE) {
                            activeMicPurpose = MicPurpose.SPEAK
                            _shadowDrill.update { it?.copy(isScoringSpeech = false) }
                            _toastMessage.value = state.message
                        } else {
                            val current = _coachState.value
                            val inLiveCall = current.liveCallPhase != LiveCallPhase.OFF
                            if (activeMicTarget == AppTab.COACH && inLiveCall) {
                                // If we already captured part of a sentence, silence just means they paused/finished.
                                // Let the countdown timer finish (or stay open in Manual mode) with ZERO error!
                                if (current.pendingUtterance.isNotBlank() && state.isSilenceOrNoMatch) {
                                    if (current.turnPatienceMode == TurnPatienceMode.MANUAL) {
                                        scheduleLiveListening(delayMs = 250L)
                                    } else if (pendingSendJob?.isActive != true) {
                                        commitPendingUtterance()
                                    }
                                } else if (state.isSilenceOrNoMatch && consecutiveSilenceRetries < MAX_SILENCE_RETRIES) {
                                    consecutiveSilenceRetries += 1
                                    _coachState.update {
                                        it.copy(
                                            isMicListeningForCoach = false,
                                            liveCallPhase = LiveCallPhase.LISTENING,
                                            liveStatusMessage = "Still listening — go ahead whenever you're ready.",
                                        )
                                    }
                                    scheduleLiveListening(delayMs = 450L)
                                } else {
                                    pendingSendJob?.cancel()
                                    pendingSendJob = null
                                    _coachState.update {
                                        it.copy(
                                            isMicListeningForCoach = false,
                                            sendCountdownProgress = 0f,
                                            liveCallPhase = LiveCallPhase.PAUSED,
                                            liveStatusMessage = state.message,
                                        )
                                    }
                                }
                            } else {
                                _coachState.update {
                                    it.copy(
                                        isMicListeningForCoach = false,
                                        errorMessage = if (activeMicTarget == AppTab.COACH) state.message else it.errorMessage,
                                    )
                                }
                            }
                        }
                    }

                    SpeechRecognitionState.Idle -> {
                        _speakState.update { it.copy(isSpeechTargetActive = false) }
                        _coachState.update { it.copy(isMicListeningForCoach = false) }
                    }
                }
            }
        }

        // Drive hands-free live loop when AI finishes speaking its final chunk.
        viewModelScope.launch {
            ttsManager.utteranceCompleted.collect { event ->
                val expectedMarker = activeLiveTurnEndMarker
                if (expectedMarker != null && event.utteranceId == expectedMarker) {
                    activeLiveTurnEndMarker = null
                    if (_coachState.value.liveCallPhase == LiveCallPhase.SPEAKING &&
                        _selectedTab.value == AppTab.COACH
                    ) {
                        scheduleLiveListening(delayMs = LIVE_TURN_ECHO_GUARD_MS)
                    }
                }
            }
        }

        // Keep offline device TTS matched to the learner's selected voice profile & gender.
        viewModelScope.launch {
            preferences.collect { prefs ->
                ttsManager.setVoiceProfile(AiVoiceProfile.fromId(prefs.aiVoiceId))
            }
        }

        // Keep home-screen widget & reminder copy synced off the main thread only when stats change.
        viewModelScope.launch {
            progressSnapshot
                .map { snap ->
                    listOf(
                        snap.currentStreakDays,
                        snap.dueFlashcardsCount,
                        snap.todayMinutes,
                        snap.dailyGoalMinutes,
                    )
                }
                .distinctUntilChanged()
                .collect { (streak, dueCards, todayMinutes, goalMinutes) ->
                    withContext(Dispatchers.IO) {
                        ReminderHelper.updateWidgetStats(
                            context = getApplication(),
                            streakDays = streak,
                            dueCards = dueCards,
                            todayMinutes = todayMinutes,
                            goalMinutes = goalMinutes,
                        )
                    }
                }
        }

        // Initial cross-device Firestore pull & merge when signed in.
        if (currentUid.isNotBlank()) {
            syncNow(silent = true)
        }
    }

    private fun looksIncompleteSentence(text: String): Boolean {
        val trimmed = text.trim().lowercase()
        if (trimmed.isEmpty()) return false
        if (trimmed.endsWith(",") || trimmed.endsWith("...") || trimmed.endsWith("…")) return true
        val lastWord = trimmed.split(Regex("\\s+")).lastOrNull()?.trimEnd('.', '!', '?') ?: return false
        val trailingConnectors = setOf(
            "and", "but", "so", "because", "or", "the", "a", "an", "to", "in", "on", "at",
            "of", "for", "with", "that", "if", "when", "while", "my", "your", "our", "is",
            "are", "was", "were", "have", "has", "very", "really", "just", "maybe", "like",
            "y", "pero", "porque", "que", "el", "la", "de", "en", "con", "et", "mais", "pour",
        )
        return lastWord in trailingConnectors
    }

    private fun handleLiveUtterancePause(combined: String) {
        val mode = _coachState.value.turnPatienceMode
        val baseWait = mode.waitMs

        // Always keep listening immediately so learners can continue seamlessly after a breath!
        scheduleLiveListening(delayMs = 180L)

        pendingSendJob?.cancel()
        if (baseWait == null) {
            // Manual mode: never interrupt until the learner taps "Done · Send".
            _coachState.update {
                it.copy(
                    sendCountdownProgress = 0f,
                    liveStatusMessage = "Take your time — tap Done when finished",
                )
            }
            return
        }

        val totalWaitMs = baseWait + if (looksIncompleteSentence(combined)) 1_500L else 0L
        val tickMs = 80L
        val steps = (totalWaitMs / tickMs).coerceAtLeast(1L)

        _coachState.update {
            it.copy(
                sendCountdownProgress = 1f,
                liveStatusMessage = "Keep speaking or tap Done…",
            )
        }

        pendingSendJob = viewModelScope.launch {
            for (step in 1..steps) {
                delay(tickMs)
                // If the learner started speaking again while waiting, stop the countdown immediately!
                if (speechRecognizer.partialText.value.isNotBlank()) {
                    _coachState.update {
                        it.copy(
                            sendCountdownProgress = 0f,
                            liveStatusMessage = "Listening… take your time",
                        )
                    }
                    return@launch
                }
                val remaining = 1f - (step.toFloat() / steps.toFloat())
                _coachState.update { it.copy(sendCountdownProgress = remaining.coerceIn(0f, 1f)) }
            }
            // User stayed genuinely quiet for the full grace window — commit the complete turn!
            commitPendingUtterance()
        }
    }

    fun cycleTurnPatienceMode() {
        val values = TurnPatienceMode.entries
        val current = _coachState.value.turnPatienceMode
        val next = values[(values.indexOf(current) + 1) % values.size]
        _coachState.update { it.copy(turnPatienceMode = next) }
        val pending = _coachState.value.pendingUtterance
        if (pending.isNotBlank() && _coachState.value.liveCallPhase == LiveCallPhase.LISTENING) {
            handleLiveUtterancePause(pending)
        }
    }

    fun commitPendingUtterance() {
        pendingSendJob?.cancel()
        pendingSendJob = null
        autoResumeListenJob?.cancel()

        val partial = speechRecognizer.partialText.value.trim()
        val accumulated = _coachState.value.pendingUtterance.trim()
        val finalText = when {
            accumulated.isBlank() -> partial
            partial.isBlank() -> accumulated
            partial.equals(accumulated, ignoreCase = true) || accumulated.endsWith(partial, ignoreCase = true) -> accumulated
            else -> "$accumulated $partial"
        }.trim()

        speechRecognizer.cancel()
        _coachState.update {
            it.copy(
                pendingUtterance = "",
                sendCountdownProgress = 0f,
                isMicListeningForCoach = false,
            )
        }

        if (finalText.isNotBlank()) {
            sendCoachMessage(finalText)
        } else if (_coachState.value.liveCallPhase != LiveCallPhase.OFF) {
            scheduleLiveListening(delayMs = 200L)
        }
    }

    private fun startLiveTimer() {
        liveTimerJob?.cancel()
        liveTimerJob = viewModelScope.launch {
            while (_coachState.value.liveCallPhase != LiveCallPhase.OFF) {
                delay(1_000L)
                if (_coachState.value.liveCallPhase != LiveCallPhase.OFF) {
                    _coachState.update { it.copy(liveElapsedSeconds = it.liveElapsedSeconds + 1L) }
                }
            }
        }
    }

    private fun scheduleLiveListening(delayMs: Long) {
        autoResumeListenJob?.cancel()
        autoResumeListenJob = viewModelScope.launch {
            delay(delayMs)
            val phase = _coachState.value.liveCallPhase
            if ((phase == LiveCallPhase.SPEAKING || phase == LiveCallPhase.LISTENING || phase == LiveCallPhase.THINKING) &&
                _selectedTab.value == AppTab.COACH &&
                isSpeechRecognizerAvailable
            ) {
                activeMicTarget = AppTab.COACH
                activeMicPurpose = MicPurpose.COACH
                _coachState.update {
                    val status = when {
                        it.pendingUtterance.isNotBlank() && it.turnPatienceMode == TurnPatienceMode.MANUAL ->
                            "Take your time — tap Done when finished"
                        it.pendingUtterance.isNotBlank() ->
                            "Keep speaking or tap Done…"
                        else -> "Listening… speak naturally"
                    }
                    it.copy(
                        liveCallPhase = LiveCallPhase.LISTENING,
                        liveStatusMessage = status,
                        isMicListeningForCoach = true,
                        errorMessage = null,
                    )
                }
                speechRecognizer.startListening(_coachState.value.practiceLanguage.bcp47)
            }
        }
    }

    fun selectTab(tab: AppTab) {
        if (tab != _selectedTab.value) {
            if (_coachState.value.liveCallPhase != LiveCallPhase.OFF) {
                endLiveCall(showSummaryIfActive = false)
            }
            if (activeMicPurpose == MicPurpose.CARD_GRADE || activeMicPurpose == MicPurpose.SHADOW_SCORE) {
                activeMicPurpose = MicPurpose.SPEAK
                activeGradingCard = null
                _scoringCardId.value = null
                _shadowDrill.update { it?.copy(isScoringSpeech = false) }
            }
            speechRecognizer.cancel()
            stopAllSpeechPlayback()
            _selectedTab.value = tab
        }
    }

    fun updateInputText(text: String) {
        _speakState.update { it.copy(inputText = text) }
    }

    fun clearSpeakInput() {
        activeAnalysisJob?.cancel()
        speechRecognizer.cancel()
        stopAllSpeechPlayback()
        _speakState.value = SpeakUiState()
    }

    fun toggleSpeakMic() {
        val current = speechRecognizer.state.value
        if (current is SpeechRecognitionState.Listening || current is SpeechRecognitionState.Starting) {
            speechRecognizer.stopListening()
        } else {
            stopAllSpeechPlayback()
            activeMicTarget = AppTab.SPEAK
            activeMicPurpose = MicPurpose.SPEAK
            _speakState.update { it.copy(isSpeechTargetActive = true) }
            speechRecognizer.startListening(preferences.value.sourceLanguage.bcp47)
        }
    }

    fun toggleCoachMic() {
        val current = speechRecognizer.state.value
        if (current is SpeechRecognitionState.Listening || current is SpeechRecognitionState.Starting) {
            speechRecognizer.stopListening()
        } else {
            activeCoachJob?.cancel()
            activeLiveTurnEndMarker = null
            autoResumeListenJob?.cancel()
            pendingSendJob?.cancel()
            pendingSendJob = null
            stopAllSpeechPlayback()
            activeMicTarget = AppTab.COACH
            activeMicPurpose = MicPurpose.COACH
            _coachState.update {
                it.copy(
                    isMicListeningForCoach = true,
                    isSending = false,
                    errorMessage = null,
                )
            }
            speechRecognizer.startListening(_coachState.value.practiceLanguage.bcp47)
        }
    }

    fun toggleAutoSpeakReplies() {
        val next = !_coachState.value.autoSpeakReplies
        if (!next) {
            stopAllSpeechPlayback()
        }
        _coachState.update { it.copy(autoSpeakReplies = next) }
    }

    fun cycleTtsSpeed() {
        val current = preferences.value.ttsSpeed
        val next = when {
            current < 0.85f -> 1.0f
            current < 1.08f -> 1.15f
            else -> 0.75f
        }
        setTtsSpeed(next)
    }

    // --- Live Hands-Free Voice Conversation Controls ---

    fun startLiveCall() {
        autoResumeListenJob?.cancel()
        pendingSendJob?.cancel()
        pendingSendJob = null
        activeCoachJob?.cancel()
        speechRecognizer.cancel()
        stopAllSpeechPlayback()
        consecutiveSilenceRetries = 0
        liveSessionStartTurns = _coachState.value.userTurnCount
        currentCoachSessionIsLive = true
        _selectedTab.value = AppTab.COACH

        val language = _coachState.value.practiceLanguage
        val starter = _coachState.value.messages.lastOrNull { !it.isUser && it.text.isNotBlank() }?.text
            ?: _coachState.value.scenario.starterFor(language)

        val greetMarker = "live_greet_${UUID.randomUUID()}"
        activeLiveTurnEndMarker = greetMarker

        _coachState.update {
            it.copy(
                autoSpeakReplies = true,
                liveCallPhase = LiveCallPhase.SPEAKING,
                liveCaption = starter,
                liveStatusMessage = "speaking…",
                liveElapsedSeconds = 0L,
                pendingUtterance = "",
                sendCountdownProgress = 0f,
                sessionSummary = null,
                errorMessage = null,
                isSending = false,
            )
        }

        startLiveTimer()

        ttsManager.enqueueSpeak(
            text = starter,
            languageTag = language.bcp47,
            utteranceId = greetMarker,
            speechRate = preferences.value.ttsSpeed,
            flushExisting = true,
        )
    }

    fun pauseLiveCall() {
        autoResumeListenJob?.cancel()
        pendingSendJob?.cancel()
        pendingSendJob = null
        activeCoachJob?.cancel()
        activeCoachJob = null
        activeLiveTurnEndMarker = null
        speechRecognizer.cancel()
        stopAllSpeechPlayback()
        _coachState.update {
            it.copy(
                messages = it.messages.filterNot { msg -> msg.isStreaming && msg.text.isBlank() }
                    .map { msg -> if (msg.isStreaming) msg.copy(isStreaming = false) else msg },
                isSending = false,
                liveCallPhase = LiveCallPhase.PAUSED,
                liveStatusMessage = "Paused — tap to resume",
                sendCountdownProgress = 0f,
                isMicListeningForCoach = false,
            )
        }
    }

    fun replayLastCoachReply() {
        val lastCoach = _coachState.value.messages.lastOrNull { !it.isUser && it.text.isNotBlank() } ?: return
        autoResumeListenJob?.cancel()
        pendingSendJob?.cancel()
        pendingSendJob = null
        speechRecognizer.cancel()
        stopAllSpeechPlayback()
        val language = _coachState.value.practiceLanguage
        val isLive = _coachState.value.liveCallPhase != LiveCallPhase.OFF
        val marker = if (isLive) "live_replay_${UUID.randomUUID()}" else "replay_${lastCoach.id}"
        if (isLive) {
            activeLiveTurnEndMarker = marker
            _coachState.update {
                it.copy(
                    liveCallPhase = LiveCallPhase.SPEAKING,
                    liveCaption = lastCoach.text,
                    liveStatusMessage = "replaying…",
                    sendCountdownProgress = 0f,
                )
            }
        }
        ttsManager.enqueueSpeak(
            text = lastCoach.text,
            languageTag = language.bcp47,
            utteranceId = marker,
            speechRate = preferences.value.ttsSpeed,
            flushExisting = true,
        )
    }

    fun interruptLiveCallAndSpeak() {
        autoResumeListenJob?.cancel()
        pendingSendJob?.cancel()
        pendingSendJob = null
        activeCoachJob?.cancel()
        activeLiveTurnEndMarker = null
        stopAllSpeechPlayback()
        consecutiveSilenceRetries = 0
        activeMicTarget = AppTab.COACH
        activeMicPurpose = MicPurpose.COACH

        if (!isSpeechRecognizerAvailable) {
            _coachState.update {
                it.copy(
                    liveCallPhase = LiveCallPhase.PAUSED,
                    liveStatusMessage = "Speech recognition unavailable — type below.",
                    isSending = false,
                )
            }
            return
        }

        _coachState.update {
            it.copy(
                liveCallPhase = LiveCallPhase.LISTENING,
                liveStatusMessage = "Listening… take your time",
                liveCaption = it.pendingUtterance,
                sendCountdownProgress = 0f,
                isMicListeningForCoach = true,
                isSending = false,
                errorMessage = null,
            )
        }
        speechRecognizer.startListening(_coachState.value.practiceLanguage.bcp47)
    }

    fun endLiveCall(showSummaryIfActive: Boolean = true) {
        autoResumeListenJob?.cancel()
        pendingSendJob?.cancel()
        pendingSendJob = null
        activeCoachJob?.cancel()
        activeCoachJob = null
        liveTimerJob?.cancel()
        activeLiveTurnEndMarker = null
        consecutiveSilenceRetries = 0

        val current = _coachState.value
        val wasLive = current.liveCallPhase != LiveCallPhase.OFF
        if (wasLive) {
            speechRecognizer.cancel()
            stopAllSpeechPlayback()

            val cleanCurrent = current.copy(
                messages = current.messages.filterNot { msg -> msg.isStreaming && msg.text.isBlank() }
                    .map { msg -> if (msg.isStreaming) msg.copy(isStreaming = false) else msg },
            )
            val sessionTurns = cleanCurrent.userTurnCount - liveSessionStartTurns
            val summary = if (showSummaryIfActive && sessionTurns > 0) {
                val userMessages = cleanCurrent.messages.filter { it.isUser }
                val words = userMessages.sumOf { msg ->
                    msg.text.trim().split(WHITESPACE_REGEX).count { it.isNotBlank() }
                }
                val highlights = userMessages
                    .mapNotNull { msg ->
                        val recast = msg.feedback?.recast?.trim().orEmpty()
                        if (recast.isNotBlank() && !recast.equals(msg.text.trim(), ignoreCase = true)) {
                            msg.text to recast
                        } else {
                            null
                        }
                    }
                    .take(4)

                LiveSessionSummary(
                    totalTurns = sessionTurns,
                    durationSeconds = cleanCurrent.liveElapsedSeconds,
                    averageFluency = cleanCurrent.averageFluency,
                    wordsSpoken = words,
                    language = cleanCurrent.practiceLanguage,
                    scenarioLabel = cleanCurrent.scenario.label,
                    highlights = highlights,
                )
            } else {
                null
            }

            currentCoachSessionDurationOffset += cleanCurrent.liveElapsedSeconds
            if (cleanCurrent.userTurnCount > 0) {
                persistCoachSnapshot(
                    state = cleanCurrent,
                    existingId = currentCoachSessionId,
                    isLiveVoice = true,
                    isFavorite = currentCoachSessionIsFavorite,
                    totalDurationSeconds = currentCoachSessionDurationOffset,
                )
            }

            _coachState.update {
                it.copy(
                    messages = cleanCurrent.messages,
                    isSending = false,
                    liveCallPhase = LiveCallPhase.OFF,
                    liveCaption = "",
                    liveStatusMessage = "",
                    liveElapsedSeconds = 0L,
                    isMicListeningForCoach = false,
                    pendingUtterance = "",
                    sendCountdownProgress = 0f,
                    sessionSummary = summary,
                )
            }
        }
    }

    fun dismissSessionSummary() {
        _coachState.update { it.copy(sessionSummary = null) }
    }

    fun clearSpeechError() {
        speechRecognizer.clearResultState()
    }

    fun analyzeCurrentText() {
        val text = _speakState.value.inputText.trim()
        if (text.isEmpty()) return

        activeAnalysisJob?.cancel()
        speechRecognizer.clearResultState()

        val prefs = preferences.value
        _speakState.update { it.copy(analysisState = AnalysisUiState.Loading) }

        activeAnalysisJob = viewModelScope.launch {
            try {
                val result = aiRepository.analyzeAndTranslate(
                    spokenText = text,
                    sourceLanguage = prefs.sourceLanguage,
                    targetLanguages = prefs.targetLanguages,
                    coachStyle = prefs.coachStyle,
                    cefrLevel = prefs.cefrLevel,
                )
                val entity = result.toEntity()
                val savedId = runCatching {
                    sessionDao.insert(entity)
                }.getOrNull()
                if (currentUid.isNotBlank()) {
                    launch { cloudSync.upsertPhrase(entity) }
                }

                _speakState.update {
                    it.copy(
                        analysisState = AnalysisUiState.Success(result),
                        lastSavedSessionId = savedId,
                    )
                }

                if (prefs.autoSpeakFirstTranslation) {
                    val top = result.translations.firstOrNull()
                    if (top != null && top.text.isNotBlank()) {
                        speakText(
                            text = top.text,
                            languageTag = top.languageCode,
                            utteranceId = "auto_${top.languageCode}_${result.timestampMs}",
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Analysis timed out", e)
                _speakState.update {
                    it.copy(analysisState = AnalysisUiState.Error("Analysis timed out. Please try again."))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Analysis failed", e)
                val friendlyMsg = if (e.javaClass.simpleName == "ResponseStoppedException") {
                    "Response was too long to finish. Try a shorter sentence."
                } else {
                    e.localizedMessage ?: "Couldn't check & translate right now. Please try again."
                }
                _speakState.update {
                    it.copy(analysisState = AnalysisUiState.Error(friendlyMsg))
                }
            }
        }
    }

    fun practiceTranslationPhrase(phrase: String, languageCode: String) {
        val language = SpeechLanguage.fromCode(languageCode)
        viewModelScope.launch {
            preferencesRepository.setSourceLanguage(language)
        }
        _speakState.update {
            it.copy(
                inputText = phrase,
                analysisState = AnalysisUiState.Idle,
            )
        }
        _selectedTab.value = AppTab.SPEAK
    }

    fun loadSessionIntoStudio(entity: PracticeSessionEntity) {
        val lang = SpeechLanguage.fromCode(entity.sourceLanguageCode)
        viewModelScope.launch {
            preferencesRepository.setSourceLanguage(lang)
        }
        _speakState.value = SpeakUiState(
            inputText = entity.originalText,
            analysisState = AnalysisUiState.Success(entity.toAnalysisResult()),
            lastSavedSessionId = entity.id,
        )
        _selectedTab.value = AppTab.SPEAK
    }

    private fun pauseMicForPlaybackIfLive(utteranceId: String) {
        val inLiveListening = _coachState.value.liveCallPhase == LiveCallPhase.LISTENING
        if (inLiveListening && (utteranceId.startsWith("live_shadow_") || utteranceId.startsWith("fb_") || utteranceId.startsWith("coach_"))) {
            autoResumeListenJob?.cancel()
            pendingSendJob?.cancel()
            pendingSendJob = null
            activeLiveTurnEndMarker = null
            speechRecognizer.cancel()
            _coachState.update {
                it.copy(
                    liveCallPhase = LiveCallPhase.PAUSED,
                    liveStatusMessage = "Listen, then tap to speak",
                    sendCountdownProgress = 0f,
                    isMicListeningForCoach = false,
                )
            }
        }
    }

    fun stopAllSpeechPlayback() {
        aiVoiceManager.stop()
        ttsManager.stop()
    }

    fun onAppBackgrounded() {
        if (_coachState.value.liveCallPhase != LiveCallPhase.OFF &&
            _coachState.value.liveCallPhase != LiveCallPhase.PAUSED
        ) {
            pauseLiveCall()
        } else {
            speechRecognizer.cancel()
            stopAllSpeechPlayback()
        }
    }

    fun speakText(text: String, languageTag: String, utteranceId: String) {
        pauseMicForPlaybackIfLive(utteranceId)
        val prefs = preferences.value
        val resolvedTag = prefs.englishRegion.resolveLanguageTag(languageTag)
        val voice = AiVoiceProfile.fromId(prefs.aiVoiceId)
        val useAi = prefs.useAiVoice && _coachState.value.liveCallPhase == LiveCallPhase.OFF
        if (useAi) {
            ttsManager.stop()
            aiVoiceManager.speak(
                text = text,
                languageTag = resolvedTag,
                utteranceId = utteranceId,
                voice = voice,
                slowPace = false,
                onFallbackToDevice = { reason ->
                    _toastMessage.value = reason
                    ttsManager.speak(
                        text = text,
                        languageTag = resolvedTag,
                        utteranceId = utteranceId,
                        speechRate = prefs.ttsSpeed,
                    )
                },
            )
        } else {
            aiVoiceManager.stop()
            ttsManager.speak(
                text = text,
                languageTag = resolvedTag,
                utteranceId = utteranceId,
                speechRate = prefs.ttsSpeed,
            )
        }
    }

    fun speakSlowShadow(text: String, languageTag: String, utteranceId: String) {
        pauseMicForPlaybackIfLive(utteranceId)
        val prefs = preferences.value
        val resolvedTag = prefs.englishRegion.resolveLanguageTag(languageTag)
        val voice = AiVoiceProfile.fromId(prefs.aiVoiceId)
        val useAi = prefs.useAiVoice && _coachState.value.liveCallPhase == LiveCallPhase.OFF
        if (useAi) {
            ttsManager.stop()
            aiVoiceManager.speak(
                text = text,
                languageTag = resolvedTag,
                utteranceId = utteranceId,
                voice = voice,
                slowPace = true,
                onFallbackToDevice = { reason ->
                    _toastMessage.value = reason
                    ttsManager.speakWithRate(
                        text = text,
                        languageTag = resolvedTag,
                        utteranceId = utteranceId,
                        speechRate = 0.76f,
                    )
                },
            )
        } else {
            aiVoiceManager.stop()
            ttsManager.speakWithRate(
                text = text,
                languageTag = resolvedTag,
                utteranceId = utteranceId,
                speechRate = 0.76f,
            )
        }
    }

    fun previewVoice(voice: AiVoiceProfile, language: SpeechLanguage) {
        val prefs = preferences.value
        val resolvedTag = prefs.englishRegion.resolveLanguageTag(language.bcp47)
        val sample = AiVoiceProfile.previewSampleFor(language)
        val utteranceId = "voice_preview_${voice.id}"
        if (prefs.useAiVoice) {
            aiVoiceManager.resetCooldown()
            ttsManager.stop()
            aiVoiceManager.speak(
                text = sample,
                languageTag = resolvedTag,
                utteranceId = utteranceId,
                voice = voice,
                slowPace = false,
                onFallbackToDevice = { reason ->
                    _toastMessage.value = reason
                    ttsManager.setVoiceProfile(voice)
                    ttsManager.speak(
                        text = sample,
                        languageTag = resolvedTag,
                        utteranceId = utteranceId,
                        speechRate = prefs.ttsSpeed,
                    )
                },
            )
        } else {
            aiVoiceManager.stop()
            ttsManager.setVoiceProfile(voice)
            ttsManager.speak(
                text = sample,
                languageTag = resolvedTag,
                utteranceId = utteranceId,
                speechRate = prefs.ttsSpeed,
            )
        }
    }

    fun toggleFavorite(entity: PracticeSessionEntity) {
        val nextFav = !entity.isFavorite
        viewModelScope.launch {
            sessionDao.setFavorite(entity.id, nextFav)
            if (currentUid.isNotBlank()) {
                cloudSync.upsertPhrase(entity.copy(isFavorite = nextFav))
            }
        }
    }

    fun deleteSession(id: Long) {
        val snapshot = phrasebookSessions.value.firstOrNull { it.id == id }
        viewModelScope.launch {
            sessionDao.deleteById(id)
            if (snapshot != null && currentUid.isNotBlank()) {
                cloudSync.deletePhrase(snapshot)
            }
        }
    }

    // --- Coach Chat Actions ---

    fun setCoachPersona(persona: CoachPersona) {
        if (_coachState.value.persona == persona) return
        _coachState.update { it.copy(persona = persona) }
    }

    fun setCoachScenario(scenario: CoachScenario) {
        val previous = _coachState.value
        if (previous.userTurnCount > 0) {
            persistCoachSnapshot(
                state = previous,
                existingId = currentCoachSessionId,
                isLiveVoice = currentCoachSessionIsLive,
                isFavorite = currentCoachSessionIsFavorite,
                totalDurationSeconds = currentCoachSessionDurationOffset + previous.liveElapsedSeconds,
            )
        }
        resetCurrentSessionTracking()
        activeCoachJob?.cancel()
        autoResumeListenJob?.cancel()
        pendingSendJob?.cancel()
        pendingSendJob = null
        liveTimerJob?.cancel()
        activeLiveTurnEndMarker = null
        stopAllSpeechPlayback()
        val language = previous.practiceLanguage
        _coachState.update {
            it.copy(
                scenario = scenario,
                activeCustomScenario = null,
                isSending = false,
                errorMessage = null,
                liveCallPhase = LiveCallPhase.OFF,
                liveCaption = "",
                liveStatusMessage = "",
                liveElapsedSeconds = 0L,
                pendingUtterance = "",
                sendCountdownProgress = 0f,
                suggestedReplies = emptyList(),
                lastFeedback = null,
                sessionSummary = null,
                messages = listOf(
                    CoachMessage(
                        id = UUID.randomUUID().toString(),
                        isUser = false,
                        text = scenario.starterFor(language),
                    ),
                ),
            )
        }
    }

    fun setCoachLanguage(language: SpeechLanguage) {
        if (_coachState.value.practiceLanguage == language) return
        val onlyStarterPresent = _coachState.value.messages.size <= 1 &&
            _coachState.value.messages.none { it.isUser }
        _coachState.update { state ->
            state.copy(
                practiceLanguage = language,
                suggestedReplies = emptyList(),
                messages = if (onlyStarterPresent) {
                    listOf(
                        CoachMessage(
                            id = UUID.randomUUID().toString(),
                            isUser = false,
                            text = state.scenario.starterFor(language),
                        ),
                    )
                } else {
                    state.messages
                },
            )
        }
    }

    fun updateCoachDraft(text: String) {
        _coachState.update { it.copy(draftText = text) }
    }

    fun resetCoachConversation() {
        val previous = _coachState.value
        if (previous.userTurnCount > 0) {
            persistCoachSnapshot(
                state = previous,
                existingId = currentCoachSessionId,
                isLiveVoice = currentCoachSessionIsLive,
                isFavorite = currentCoachSessionIsFavorite,
                totalDurationSeconds = currentCoachSessionDurationOffset + previous.liveElapsedSeconds,
            )
        }
        resetCurrentSessionTracking()
        activeCoachJob?.cancel()
        autoResumeListenJob?.cancel()
        pendingSendJob?.cancel()
        pendingSendJob = null
        liveTimerJob?.cancel()
        activeLiveTurnEndMarker = null
        stopAllSpeechPlayback()
        val scenario = previous.scenario
        val language = previous.practiceLanguage
        _coachState.update {
            it.copy(
                isSending = false,
                errorMessage = null,
                draftText = "",
                liveCallPhase = LiveCallPhase.OFF,
                liveCaption = "",
                liveStatusMessage = "",
                liveElapsedSeconds = 0L,
                pendingUtterance = "",
                sendCountdownProgress = 0f,
                suggestedReplies = emptyList(),
                lastFeedback = null,
                sessionSummary = null,
                messages = listOf(
                    CoachMessage(
                        id = UUID.randomUUID().toString(),
                        isUser = false,
                        text = scenario.starterFor(language),
                    ),
                ),
            )
        }
    }

    fun toggleTranslateCoachMessage(messageId: String) {
        val targetMsg = _coachState.value.messages.firstOrNull { it.id == messageId } ?: return
        if (targetMsg.translationText != null) {
            _coachState.update { state ->
                state.copy(
                    messages = state.messages.map {
                        if (it.id == messageId) it.copy(translationText = null) else it
                    },
                )
            }
            return
        }
        if (targetMsg.isTranslating) return

        val fromLang = _coachState.value.practiceLanguage
        val toLang = preferences.value.sourceLanguage.let {
            if (it == fromLang) {
                preferences.value.targetLanguages.firstOrNull { target -> target != fromLang }
                    ?: SpeechLanguage.SPANISH
            } else {
                it
            }
        }

        _coachState.update { state ->
            state.copy(
                messages = state.messages.map {
                    if (it.id == messageId) it.copy(isTranslating = true) else it
                },
            )
        }

        viewModelScope.launch {
            try {
                val translated = aiRepository.translateCoachMessage(
                    text = targetMsg.text,
                    fromLanguage = fromLang,
                    toLanguage = toLang,
                )
                _coachState.update { state ->
                    state.copy(
                        messages = state.messages.map {
                            if (it.id == messageId) {
                                it.copy(translationText = translated, isTranslating = false)
                            } else {
                                it
                            }
                        },
                    )
                }
                persistCurrentCoachSession()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Translation peek failed", e)
                _coachState.update { state ->
                    state.copy(
                        messages = state.messages.map {
                            if (it.id == messageId) it.copy(isTranslating = false) else it
                        },
                        errorMessage = "Couldn't translate that message right now.",
                    )
                }
            }
        }
    }

    fun sendCoachMessage(rawText: String? = null) {
        val text = (rawText ?: _coachState.value.draftText).trim()
        if (text.isEmpty() || _coachState.value.isSending) return

        // Cancel any lingering live-turn countdown or listening loop if user sends via chip or text.
        pendingSendJob?.cancel()
        pendingSendJob = null
        autoResumeListenJob?.cancel()
        val currentState = _coachState.value
        val isLiveVoice = currentState.liveCallPhase != LiveCallPhase.OFF
        if (currentState.isMicListeningForCoach) {
            speechRecognizer.cancel()
        }
        val shouldSpeak = isLiveVoice || currentState.autoSpeakReplies
        val ttsRate = preferences.value.ttsSpeed
        val practiceLang = currentState.practiceLanguage
        val coachStyle = preferences.value.coachStyle

        val priorHistory: List<Content> = currentState.messages
            .filter { !it.isStreaming && it.text.isNotBlank() }
            .takeLast(14)
            .map { msg ->
                content(role = if (msg.isUser) "user" else "model") {
                    text(msg.text)
                }
            }

        val userMsgId = UUID.randomUUID().toString()
        val userMsg = CoachMessage(
            id = userMsgId,
            isUser = true,
            text = text,
        )
        val assistantMsgId = UUID.randomUUID().toString()
        val streamingPlaceholder = CoachMessage(
            id = assistantMsgId,
            isUser = false,
            text = "",
            isStreaming = true,
        )

        if (shouldSpeak) {
            stopAllSpeechPlayback()
        }

        _coachState.update {
            it.copy(
                messages = it.messages + userMsg + streamingPlaceholder,
                draftText = "",
                pendingUtterance = "",
                sendCountdownProgress = 0f,
                isMicListeningForCoach = false,
                isSending = true,
                errorMessage = null,
                suggestedReplies = emptyList(),
                liveCallPhase = if (isLiveVoice) LiveCallPhase.THINKING else LiveCallPhase.OFF,
                liveStatusMessage = if (isLiveVoice) "thinking…" else "",
                liveCaption = if (isLiveVoice) "" else "",
            )
        }

        val sentenceBuffer = SentenceStreamBuffer()
        var emittedLength = 0
        var chunkIndex = 0
        val endMarkerId = "turn_end_$assistantMsgId"
        activeLiveTurnEndMarker = if (isLiveVoice) endMarkerId else null

        activeCoachJob?.cancel()
        activeCoachJob = viewModelScope.launch {
            try {
                val cefrLevel = preferences.value.cefrLevel
                val customScenario = currentState.activeCustomScenario
                val reply = aiRepository.sendCoachMessageStream(
                    userMessage = text,
                    priorHistory = priorHistory,
                    persona = currentState.persona,
                    scenario = currentState.scenario,
                    practiceLanguage = practiceLang,
                    coachStyle = coachStyle,
                    cefrLevel = cefrLevel,
                    customScenario = customScenario,
                    isLiveVoice = isLiveVoice,
                    onChunk = { accumulated ->
                        _coachState.update { state ->
                            state.copy(
                                messages = state.messages.map { msg ->
                                    if (msg.id == assistantMsgId) {
                                        msg.copy(text = accumulated, isStreaming = true)
                                    } else {
                                        msg
                                    }
                                },
                                liveCaption = if (state.liveCallPhase != LiveCallPhase.OFF) accumulated else state.liveCaption,
                            )
                        }

                        val livePhaseNow = _coachState.value.liveCallPhase
                        val allowSpeakNow = shouldSpeak &&
                            (!isLiveVoice || (livePhaseNow != LiveCallPhase.OFF && livePhaseNow != LiveCallPhase.PAUSED))
                        if (allowSpeakNow) {
                            val (sentences, newLength) = sentenceBuffer.append(accumulated, emittedLength)
                            emittedLength = newLength
                            sentences.forEach { sentence ->
                                val isFirstChunk = chunkIndex == 0
                                if (!isFirstChunk) {
                                    ttsManager.enqueuePause(170L, "pause_${assistantMsgId}_$chunkIndex")
                                }
                                val uttId = "stream_${assistantMsgId}_${chunkIndex++}"
                                ttsManager.enqueueSpeak(
                                    text = sentence,
                                    languageTag = practiceLang.bcp47,
                                    utteranceId = uttId,
                                    speechRate = ttsRate,
                                    flushExisting = isFirstChunk,
                                )
                                if (isFirstChunk && _coachState.value.liveCallPhase != LiveCallPhase.OFF &&
                                    _coachState.value.liveCallPhase != LiveCallPhase.PAUSED
                                ) {
                                    _coachState.update {
                                        it.copy(
                                            liveCallPhase = LiveCallPhase.SPEAKING,
                                            liveStatusMessage = "speaking…",
                                        )
                                    }
                                }
                            }
                        }
                    },
                )

                if (reply.isBlank()) {
                    activeLiveTurnEndMarker = null
                    _coachState.update { state ->
                        state.copy(
                            messages = state.messages.filterNot { it.id == assistantMsgId },
                            isSending = false,
                            liveCallPhase = if (state.liveCallPhase != LiveCallPhase.OFF) LiveCallPhase.PAUSED else LiveCallPhase.OFF,
                            liveStatusMessage = if (state.liveCallPhase != LiveCallPhase.OFF) "Empty reply — tap to retry." else "",
                            errorMessage = "Coach returned an empty reply. Please try again.",
                        )
                    }
                } else {
                    val livePhaseEnd = _coachState.value.liveCallPhase
                    val allowSpeakEnd = shouldSpeak &&
                        (!isLiveVoice || (livePhaseEnd != LiveCallPhase.OFF && livePhaseEnd != LiveCallPhase.PAUSED))
                    if (allowSpeakEnd) {
                        val remaining = sentenceBuffer.flushRemaining()
                        if (!remaining.isNullOrBlank()) {
                            val isFirstChunk = chunkIndex == 0
                            ttsManager.enqueueSpeak(
                                text = remaining,
                                languageTag = practiceLang.bcp47,
                                utteranceId = if (isLiveVoice) endMarkerId else "stream_${assistantMsgId}_$chunkIndex",
                                speechRate = ttsRate,
                                flushExisting = isFirstChunk,
                            )
                            if (isFirstChunk && _coachState.value.liveCallPhase != LiveCallPhase.OFF &&
                                _coachState.value.liveCallPhase != LiveCallPhase.PAUSED
                            ) {
                                _coachState.update {
                                    it.copy(
                                        liveCallPhase = LiveCallPhase.SPEAKING,
                                        liveStatusMessage = "speaking…",
                                    )
                                }
                            }
                        } else if (isLiveVoice && livePhaseEnd != LiveCallPhase.OFF && livePhaseEnd != LiveCallPhase.PAUSED) {
                            ttsManager.emitSilentEndMarker(practiceLang.bcp47, endMarkerId)
                        }
                    }

                    _coachState.update { state ->
                        state.copy(
                            messages = state.messages.map { msg ->
                                if (msg.id == assistantMsgId) {
                                    msg.copy(text = reply, isStreaming = false)
                                } else {
                                    msg
                                }
                            },
                            isSending = false,
                            liveCaption = if (state.liveCallPhase != LiveCallPhase.OFF) reply else state.liveCaption,
                        )
                    }
                    if (isLiveVoice) currentCoachSessionIsLive = true
                    persistCurrentCoachSession()

                    // Launch non-blocking micro-feedback + suggested quick replies in parallel with TTS!
                    launch {
                        try {
                            val feedback = aiRepository.evaluateCoachTurn(
                                userMessage = text,
                                coachReply = reply,
                                practiceLanguage = practiceLang,
                                scenario = currentState.scenario,
                                coachStyle = coachStyle,
                                cefrLevel = preferences.value.cefrLevel,
                                scenarioLabelOverride = currentState.activeCustomScenario?.title,
                            )
                            _coachState.update { state ->
                                state.copy(
                                    lastFeedback = feedback,
                                    suggestedReplies = feedback.suggestedReplies,
                                    messages = state.messages.map { msg ->
                                        if (msg.id == userMsgId) msg.copy(feedback = feedback) else msg
                                    },
                                )
                            }
                            persistCurrentCoachSession()
                        } catch (ce: CancellationException) {
                            throw ce
                        } catch (e: Exception) {
                            Log.w(TAG, "Background turn feedback skipped", e)
                        }
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Coach message timed out", e)
                activeLiveTurnEndMarker = null
                _coachState.update { state ->
                    state.copy(
                        messages = state.messages.filterNot { it.id == assistantMsgId && it.text.isBlank() }
                            .map { if (it.id == assistantMsgId) it.copy(isStreaming = false) else it },
                        isSending = false,
                        liveCallPhase = if (state.liveCallPhase != LiveCallPhase.OFF) LiveCallPhase.PAUSED else LiveCallPhase.OFF,
                        liveStatusMessage = "Timed out — tap to try again.",
                        errorMessage = "Coach timed out. Please try again.",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Coach message failed", e)
                activeLiveTurnEndMarker = null
                _coachState.update { state ->
                    state.copy(
                        messages = state.messages.filterNot { it.id == assistantMsgId && it.text.isBlank() }
                            .map { if (it.id == assistantMsgId) it.copy(isStreaming = false) else it },
                        isSending = false,
                        liveCallPhase = if (state.liveCallPhase != LiveCallPhase.OFF) LiveCallPhase.PAUSED else LiveCallPhase.OFF,
                        liveStatusMessage = e.localizedMessage ?: "Connection interrupted — tap to resume.",
                        errorMessage = e.localizedMessage ?: "Couldn't reach the coach right now.",
                    )
                }
            }
        }
    }

    // --- Live Talk History Actions ---

    private fun resetCurrentSessionTracking() {
        activeSessionToken++
        currentCoachSessionId = null
        currentCoachSessionIsLive = false
        currentCoachSessionIsFavorite = false
        currentCoachSessionDurationOffset = 0L
        currentCoachSessionTimestampMs = 0L
    }

    private fun persistCurrentCoachSession() {
        val snapshot = _coachState.value
        if (snapshot.userTurnCount == 0) return
        val duration = currentCoachSessionDurationOffset + snapshot.liveElapsedSeconds
        persistCoachSnapshot(
            state = snapshot,
            existingId = currentCoachSessionId,
            isLiveVoice = currentCoachSessionIsLive,
            isFavorite = currentCoachSessionIsFavorite,
            totalDurationSeconds = duration,
        )
    }

    private fun persistCoachSnapshot(
        state: CoachUiState,
        existingId: Long?,
        isLiveVoice: Boolean,
        isFavorite: Boolean,
        totalDurationSeconds: Long,
    ) {
        val snapshotToken = if (existingId == currentCoachSessionId) activeSessionToken else -1L
        viewModelScope.launch {
            persistMutex.withLock {
                val resolvedId = if (snapshotToken == activeSessionToken) {
                    currentCoachSessionId ?: existingId
                } else {
                    existingId
                }
                val stableTimestamp = if (snapshotToken == activeSessionToken) {
                    if (currentCoachSessionTimestampMs <= 0L) {
                        currentCoachSessionTimestampMs = System.currentTimeMillis()
                    }
                    currentCoachSessionTimestampMs
                } else {
                    System.currentTimeMillis()
                }
                val entity = buildLiveTalkEntity(
                    existingId = resolvedId,
                    messages = state.messages,
                    scenario = state.scenario,
                    persona = state.persona,
                    language = state.practiceLanguage,
                    durationSeconds = totalDurationSeconds,
                    isLiveVoice = isLiveVoice,
                    isFavorite = isFavorite,
                    timestampMs = stableTimestamp,
                ).let { base ->
                    val custom = state.activeCustomScenario
                    if (custom != null) base.copy(scenarioName = custom.id, scenarioLabel = custom.title) else base
                }
                runCatching {
                    val savedId = liveTalkRepository.save(entity)
                    if (snapshotToken == activeSessionToken && currentCoachSessionId == null) {
                        currentCoachSessionId = savedId
                    }
                    if (currentUid.isNotBlank()) {
                        cloudSync.upsertLiveTalk(entity)
                    }
                }.onFailure { err ->
                    Log.w(TAG, "Failed to persist live talk history", err)
                }
            }
        }
    }

    fun toggleLiveTalkFavorite(entity: LiveTalkEntity) {
        val nextFav = !entity.isFavorite
        if (currentCoachSessionId == entity.id) {
            currentCoachSessionIsFavorite = nextFav
        }
        viewModelScope.launch {
            liveTalkRepository.setFavorite(entity.id, nextFav)
            if (currentUid.isNotBlank()) {
                cloudSync.upsertLiveTalk(entity.copy(isFavorite = nextFav))
            }
        }
    }

    fun deleteLiveTalk(id: Long) {
        val snapshot = liveTalkHistory.value.firstOrNull { it.id == id }
        if (currentCoachSessionId == id) {
            resetCurrentSessionTracking()
        }
        viewModelScope.launch {
            liveTalkRepository.deleteById(id)
            if (snapshot != null && currentUid.isNotBlank()) {
                cloudSync.deleteLiveTalk(snapshot)
            }
        }
    }

    fun resumeLiveTalk(entity: LiveTalkEntity) {
        activeCoachJob?.cancel()
        autoResumeListenJob?.cancel()
        pendingSendJob?.cancel()
        pendingSendJob = null
        liveTimerJob?.cancel()
        activeLiveTurnEndMarker = null
        stopAllSpeechPlayback()

        val restoredMessages = entity.toCoachMessages()
        activeSessionToken++
        currentCoachSessionId = entity.id
        currentCoachSessionIsLive = entity.isLiveVoice
        currentCoachSessionIsFavorite = entity.isFavorite
        currentCoachSessionDurationOffset = entity.durationSeconds
        currentCoachSessionTimestampMs = entity.timestampMs

        val matchedCustom = customScenarios.value.firstOrNull { it.id == entity.scenarioName }
        _coachState.update {
            it.copy(
                persona = entity.persona,
                scenario = entity.scenario,
                activeCustomScenario = matchedCustom,
                practiceLanguage = entity.language,
                messages = restoredMessages.ifEmpty {
                    listOf(
                        CoachMessage(
                            id = UUID.randomUUID().toString(),
                            isUser = false,
                            text = entity.scenario.starterFor(entity.language),
                        ),
                    )
                },
                isSending = false,
                errorMessage = null,
                draftText = "",
                liveCallPhase = LiveCallPhase.OFF,
                liveCaption = "",
                liveStatusMessage = "",
                liveElapsedSeconds = 0L,
                pendingUtterance = "",
                sendCountdownProgress = 0f,
                suggestedReplies = restoredMessages.lastOrNull { m -> m.isUser }
                    ?.feedback?.suggestedReplies.orEmpty(),
                lastFeedback = restoredMessages.lastOrNull { m -> m.isUser && m.feedback != null }?.feedback,
                sessionSummary = null,
            )
        }
        _selectedTab.value = AppTab.COACH
    }

    // --- Cloud Sync Actions ---

    fun syncNow(silent: Boolean = false) {
        if (currentUid.isBlank()) return
        if (_cloudSyncStatus.value is CloudSyncStatus.Syncing) return
        _cloudSyncStatus.value = CloudSyncStatus.Syncing

        viewModelScope.launch {
            try {
                var firstFailure: Throwable? = null

                // 1. Pull remote phrases & merge into Room by timestampMs
                val remotePhrasesResult = cloudSync.fetchSyncedPhrases()
                if (remotePhrasesResult.isFailure && firstFailure == null) {
                    firstFailure = remotePhrasesResult.exceptionOrNull()
                }
                remotePhrasesResult.getOrNull()?.forEach { remote ->
                    val existing = sessionDao.getByTimestamp(remote.timestampMs)
                    if (existing == null) {
                        sessionDao.insert(remote)
                    } else if (existing.isFavorite != remote.isFavorite) {
                        sessionDao.setFavorite(existing.id, remote.isFavorite)
                    }
                }
                // 2. Push any local phrases up (idempotent deterministic doc IDs)
                if (!silent) {
                    sessionDao.getAllOnce().take(40).forEach { local ->
                        val res = cloudSync.upsertPhrase(local)
                        if (res.isFailure && firstFailure == null) firstFailure = res.exceptionOrNull()
                    }
                }

                // 3. Pull remote live talks & merge into Room
                val remoteTalksResult = cloudSync.fetchSyncedLiveTalks()
                if (remoteTalksResult.isFailure && firstFailure == null) {
                    firstFailure = remoteTalksResult.exceptionOrNull()
                }
                remoteTalksResult.getOrNull()?.forEach { remote ->
                    val existing = database.liveTalkDao().getByTimestamp(remote.timestampMs)
                    if (existing == null) {
                        liveTalkRepository.save(remote)
                    } else if (remote.turnCount > existing.turnCount || existing.isFavorite != remote.isFavorite) {
                        liveTalkRepository.save(remote.copy(id = existing.id))
                    }
                }
                if (!silent) {
                    database.liveTalkDao().getAllOnce().take(40).forEach { local ->
                        val res = cloudSync.upsertLiveTalk(local)
                        if (res.isFailure && firstFailure == null) firstFailure = res.exceptionOrNull()
                    }
                }

                // 4. Sync settings profile
                val remotePrefsResult = cloudSync.fetchSettingsProfile()
                if (remotePrefsResult.isFailure && firstFailure == null) {
                    firstFailure = remotePrefsResult.exceptionOrNull()
                }
                val remotePrefs = remotePrefsResult.getOrNull()
                if (remotePrefs != null && silent) {
                    preferencesRepository.applySyncedPreferences(remotePrefs)
                } else {
                    val pushRes = cloudSync.pushSettingsProfile(preferencesRepository.preferencesFlow.first())
                    if (pushRes.isFailure && firstFailure == null) firstFailure = pushRes.exceptionOrNull()
                }

                _cloudSyncStatus.value = if (firstFailure != null) {
                    CloudSyncStatus.Error(firstFailure.localizedMessage ?: "Couldn't sync everything right now.")
                } else {
                    CloudSyncStatus.Synced(System.currentTimeMillis())
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Cloud sync error", e)
                _cloudSyncStatus.value = CloudSyncStatus.Error(
                    e.localizedMessage ?: "Couldn't sync right now.",
                )
            }
        }
    }

    private fun pushPrefsSoon() {
        if (currentUid.isBlank()) return
        viewModelScope.launch {
            val latest = preferencesRepository.preferencesFlow.first()
            cloudSync.pushSettingsProfile(latest)
        }
    }

    // --- Custom Scenarios ---

    fun selectCustomScenario(custom: CustomScenario) {
        val previous = _coachState.value
        if (previous.userTurnCount > 0) {
            persistCoachSnapshot(
                state = previous,
                existingId = currentCoachSessionId,
                isLiveVoice = currentCoachSessionIsLive,
                isFavorite = currentCoachSessionIsFavorite,
                totalDurationSeconds = currentCoachSessionDurationOffset + previous.liveElapsedSeconds,
            )
        }
        resetCurrentSessionTracking()
        activeCoachJob?.cancel()
        autoResumeListenJob?.cancel()
        pendingSendJob?.cancel()
        pendingSendJob = null
        liveTimerJob?.cancel()
        activeLiveTurnEndMarker = null
        stopAllSpeechPlayback()

        _coachState.update {
            it.copy(
                activeCustomScenario = custom,
                practiceLanguage = custom.language,
                isSending = false,
                errorMessage = null,
                liveCallPhase = LiveCallPhase.OFF,
                liveCaption = "",
                liveStatusMessage = "",
                liveElapsedSeconds = 0L,
                pendingUtterance = "",
                sendCountdownProgress = 0f,
                suggestedReplies = emptyList(),
                lastFeedback = null,
                sessionSummary = null,
                messages = listOf(
                    CoachMessage(
                        id = UUID.randomUUID().toString(),
                        isUser = false,
                        text = custom.starterPrompt,
                    ),
                ),
            )
        }
    }

    fun createAndStartCustomScenario(
        title: String,
        contextPrompt: String,
        starterPrompt: String,
        language: SpeechLanguage,
        level: CefrLevel,
    ) {
        viewModelScope.launch {
            preferencesRepository.setCefrLevel(level)
            pushPrefsSoon()
            val result = cloudSync.upsertCustomScenario(
                title = title,
                contextPrompt = contextPrompt,
                starterPrompt = starterPrompt,
                language = language,
                level = level,
            )
            result.onSuccess { docId ->
                selectCustomScenario(
                    CustomScenario(
                        id = docId,
                        title = title,
                        contextPrompt = contextPrompt,
                        starterPrompt = starterPrompt,
                        languageCode = language.bcp47,
                        cefrLevel = level.code,
                    ),
                )
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "Couldn't save custom scenario."
            }
        }
    }

    fun deleteCustomScenario(scenarioId: String) {
        if (_coachState.value.activeCustomScenario?.id == scenarioId) {
            setCoachScenario(CoachScenario.FREE_CHAT)
        }
        viewModelScope.launch {
            cloudSync.deleteCustomScenario(scenarioId)
        }
    }

    // --- Spaced-Repetition Flashcards ---

    fun openPhrasebookCardsTab() {
        _openCardsTabNonce.value += 1
        _selectedTab.value = AppTab.PHRASEBOOK
    }

    fun addManualFlashcard(prompt: String, targetPhrase: String, language: SpeechLanguage) {
        viewModelScope.launch {
            cloudSync.upsertFlashcard(
                prompt = prompt,
                targetPhrase = targetPhrase,
                languageCode = language.bcp47,
                sourceType = "manual",
            ).onSuccess {
                _toastMessage.value = "Added to Flashcards"
            }.onFailure {
                _toastMessage.value = "Couldn't save flashcard."
            }
        }
    }

    fun addPhraseToFlashcards(entity: PracticeSessionEntity) {
        val target = entity.naturalAlternative.takeIf { it.isNotBlank() } ?: entity.correctedText
        val hint = entity.toAnalysisResult().pronunciationHints.firstOrNull()?.let { "${it.word}: ${it.stressGuide}" }
        viewModelScope.launch {
            cloudSync.upsertFlashcard(
                prompt = entity.originalText,
                targetPhrase = target,
                languageCode = entity.sourceLanguageCode,
                sourceType = "phrase",
                hint = hint,
            ).onSuccess {
                _toastMessage.value = "Added to Flashcards"
            }.onFailure {
                _toastMessage.value = "Couldn't add card."
            }
        }
    }

    fun importFlashcardsFromHistory() {
        viewModelScope.launch {
            var imported = 0
            phrasebookSessions.value.take(10).forEach { session ->
                val target = session.naturalAlternative.takeIf { it.isNotBlank() } ?: session.correctedText
                if (target.isNotBlank() && session.originalText.isNotBlank()) {
                    val res = cloudSync.upsertFlashcard(
                        prompt = session.originalText,
                        targetPhrase = target,
                        languageCode = session.sourceLanguageCode,
                        sourceType = "phrase",
                    )
                    if (res.isSuccess) imported += 1
                }
            }
            liveTalkHistory.value.take(8).forEach { talk ->
                talk.toCoachMessages()
                    .filter { it.isUser && it.feedback != null }
                    .forEach { msg ->
                        val fb = msg.feedback ?: return@forEach
                        val target = fb.shadowLine.ifBlank { fb.recast }
                        if (target.isNotBlank() && imported < 25) {
                            val hint = listOf(fb.accentFocusWord, fb.stressGuide)
                                .filter { it.isNotBlank() }
                                .joinToString(" · ")
                                .takeIf { it.isNotBlank() }
                            val res = cloudSync.upsertFlashcard(
                                prompt = msg.text,
                                targetPhrase = target,
                                languageCode = talk.languageCode,
                                sourceType = "talk",
                                hint = hint,
                            )
                            if (res.isSuccess) imported += 1
                        }
                    }
            }
            _toastMessage.value = if (imported > 0) {
                "Imported $imported cards from your history"
            } else {
                "No new phrases found to import yet."
            }
        }
    }

    fun startVoiceGradeForCard(card: FlashcardItem) {
        stopAllSpeechPlayback()
        speechRecognizer.cancel()
        activeGradingCard = card
        _scoringCardId.value = card.id
        _cardComparison.value = null
        activeMicPurpose = MicPurpose.CARD_GRADE
        speechRecognizer.startListening(card.languageCode)
    }

    fun stopVoiceGrade() {
        speechRecognizer.stopListening()
        _scoringCardId.value = null
        activeGradingCard = null
        if (activeMicPurpose == MicPurpose.CARD_GRADE) {
            activeMicPurpose = MicPurpose.SPEAK
        }
    }

    fun reviewFlashcard(card: FlashcardItem, rating: FlashcardReviewRating, spokenScore: Int?) {
        val update = Sm2Scheduler.schedule(
            current = card,
            rating = rating,
            spokenScore = spokenScore,
        )
        _cardComparison.value = null
        viewModelScope.launch {
            cloudSync.recordFlashcardReview(card.id, update)
        }
    }

    fun deleteFlashcard(cardId: String) {
        viewModelScope.launch {
            cloudSync.deleteFlashcard(cardId)
        }
    }

    // --- Side-by-Side Shadowing Drill ---

    fun openShadowDrill(targetPhrase: String, language: SpeechLanguage, stressCue: String = "") {
        if (_coachState.value.liveCallPhase == LiveCallPhase.LISTENING) {
            pauseLiveCall()
        }
        stopAllSpeechPlayback()
        speechRecognizer.cancel()
        _shadowDrill.value = ShadowDrillState(
            targetPhrase = targetPhrase.trim(),
            language = language,
            stressCue = stressCue,
        )
    }

    fun dismissShadowDrill() {
        if (activeMicPurpose == MicPurpose.SHADOW_SCORE) {
            speechRecognizer.cancel()
            activeMicPurpose = MicPurpose.SPEAK
        }
        stopAllSpeechPlayback()
        _shadowDrill.value = null
    }

    fun startShadowSpeechScore() {
        val drill = _shadowDrill.value ?: return
        stopAllSpeechPlayback()
        speechRecognizer.cancel()
        activeMicPurpose = MicPurpose.SHADOW_SCORE
        _shadowDrill.update { it?.copy(isScoringSpeech = true, comparison = null) }
        speechRecognizer.startListening(drill.language.bcp47)
    }

    fun stopShadowSpeechScore() {
        speechRecognizer.stopListening()
        _shadowDrill.update { it?.copy(isScoringSpeech = false) }
        if (activeMicPurpose == MicPurpose.SHADOW_SCORE) {
            activeMicPurpose = MicPurpose.SPEAK
        }
    }

    // --- Accent Path (A0 Alphabet & Sounds -> C2 Mastery) ---

    fun selectAccentLanguage(language: SpeechLanguage) {
        if (_accentState.value.selectedLanguage == language) return
        activeAccentLoadJob?.cancel()
        activeAccentEvalJob?.cancel()
        stopAllSpeechPlayback()
        val track = _accentState.value.selectedTrack
        val progressMap = AccentCurriculum.progressMapForLanguage(accentProgress.value, language)
        val recommendedLevel = AccentCurriculum.currentLevel(progressMap, track)
        _accentState.value = AccentStudioState(
            selectedLanguage = language,
            selectedTrack = track,
            selectedLevelFilter = recommendedLevel,
            activeLesson = null,
        )
    }

    fun selectAccentTrack(track: LessonTrack) {
        val current = _accentState.value
        if (current.selectedTrack == track) return
        val progressMap = AccentCurriculum.progressMapForLanguage(accentProgress.value, current.selectedLanguage)
        val recommendedLevel = AccentCurriculum.currentLevel(progressMap, track)
        _accentState.update {
            it.copy(
                selectedTrack = track,
                selectedLevelFilter = recommendedLevel,
            )
        }
    }

    fun selectAccentLevelFilter(level: AccentLevel) {
        _accentState.update { it.copy(selectedLevelFilter = level) }
    }

    fun drillWeakSound(record: WeakSoundRecord) {
        val language = SpeechLanguage.fromCode(record.languageCode)
        val matchingLesson = AccentCurriculum.allTrackLessons.firstOrNull { it.id == record.lessonId }
        val progressMap = AccentCurriculum.progressMapForLanguage(accentProgress.value, language)
        if (matchingLesson != null && AccentCurriculum.isLessonUnlocked(matchingLesson, progressMap)) {
            _accentState.update {
                it.copy(
                    selectedLanguage = language,
                    selectedTrack = matchingLesson.track,
                    selectedLevelFilter = matchingLesson.level,
                )
            }
            openAccentLesson(matchingLesson)
        } else {
            val phrase = record.examplePhrase.ifBlank { record.soundLabel }
            openShadowDrill(
                targetPhrase = phrase,
                language = language,
                stressCue = record.tip,
            )
        }
    }

    fun dismissWeakSound(record: WeakSoundRecord) {
        if (currentUid.isBlank()) return
        viewModelScope.launch {
            cloudSync.dismissWeakSound(record).onFailure { err ->
                Log.w(TAG, "Failed to dismiss weak sound", err)
                _toastMessage.value = "Couldn't remove that sound right now."
            }
        }
    }

    fun openAccentLesson(lesson: AccentLesson) {
        val language = _accentState.value.selectedLanguage
        val progressMap = AccentCurriculum.progressMapForLanguage(accentProgress.value, language)
        if (!AccentCurriculum.isLessonUnlocked(lesson, progressMap)) {
            _toastMessage.value = "Complete the previous lesson first to unlock ${lesson.title}."
            return
        }
        if (_coachState.value.liveCallPhase != LiveCallPhase.OFF) {
            endLiveCall(showSummaryIfActive = false)
        }
        speechRecognizer.cancel()
        stopAllSpeechPlayback()
        activeAccentLoadJob?.cancel()
        activeAccentEvalJob?.cancel()

        val existingProgress = progressMap[lesson.id]
        val nextLesson = AccentCurriculum.nextLessonAfter(lesson)
        val builtIn = AccentCurriculum.builtInContentIfAvailable(lesson, language)

        _accentState.update {
            it.copy(
                selectedTrack = lesson.track,
                selectedLevelFilter = lesson.level,
                activeLesson = ActiveAccentLessonState(
                    lesson = lesson,
                    language = language,
                    contentState = if (builtIn != null) {
                        AccentLessonContentState.Ready(builtIn)
                    } else {
                        AccentLessonContentState.Loading
                    },
                    selectedItemIndex = 0,
                    evaluationState = AccentEvaluationState.Idle,
                    sessionBestScore = existingProgress?.bestScore ?: 0,
                    passedInSession = existingProgress?.completed == true,
                    leveledUpTo = null,
                    isNextLessonAvailable = nextLesson != null,
                    nextLessonTitle = nextLesson?.let { n -> "${n.level.code} · ${n.title}" }.orEmpty(),
                ),
            )
        }

        if (builtIn == null) {
            loadAccentLessonContent(lesson, language, forceRefresh = false)
        }
    }

    fun retryAccentLessonLoad() {
        val active = _accentState.value.activeLesson ?: return
        loadAccentLessonContent(active.lesson, active.language, forceRefresh = true)
    }

    private fun loadAccentLessonContent(
        lesson: AccentLesson,
        language: SpeechLanguage,
        forceRefresh: Boolean,
    ) {
        activeAccentLoadJob?.cancel()
        _accentState.update { state ->
            val active = state.activeLesson
            if (active != null && active.lesson.id == lesson.id && active.language == language) {
                state.copy(activeLesson = active.copy(contentState = AccentLessonContentState.Loading))
            } else {
                state
            }
        }
        activeAccentLoadJob = viewModelScope.launch {
            try {
                val content = accentRepository.getOrGenerateLessonContent(
                    lesson = lesson,
                    language = language,
                    forceRefresh = forceRefresh,
                )
                _accentState.update { state ->
                    val active = state.activeLesson
                    if (active != null && active.lesson.id == lesson.id && active.language == language) {
                        state.copy(
                            activeLesson = active.copy(
                                contentState = AccentLessonContentState.Ready(content),
                                selectedItemIndex = active.selectedItemIndex.coerceIn(0, (content.items.size - 1).coerceAtLeast(0)),
                            ),
                        )
                    } else {
                        state
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: TimeoutCancellationException) {
                Log.w(TAG, "Accent lesson generation timed out", e)
                _accentState.update { state ->
                    val active = state.activeLesson
                    if (active != null && active.lesson.id == lesson.id && active.language == language) {
                        state.copy(
                            activeLesson = active.copy(
                                contentState = AccentLessonContentState.Error("Lesson loading timed out. Please try again."),
                            ),
                        )
                    } else {
                        state
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Accent lesson load failed", e)
                _accentState.update { state ->
                    val active = state.activeLesson
                    if (active != null && active.lesson.id == lesson.id && active.language == language) {
                        state.copy(
                            activeLesson = active.copy(
                                contentState = AccentLessonContentState.Error(
                                    e.localizedMessage ?: "Couldn't load this accent lesson right now.",
                                ),
                            ),
                        )
                    } else {
                        state
                    }
                }
            }
        }
    }

    fun closeAccentLesson() {
        activeAccentLoadJob?.cancel()
        activeAccentEvalJob?.cancel()
        stopAllSpeechPlayback()
        _accentState.update { it.copy(activeLesson = null) }
    }

    fun selectAccentDrillItem(index: Int) {
        activeAccentEvalJob?.cancel()
        stopAllSpeechPlayback()
        _accentState.update { state ->
            val active = state.activeLesson ?: return@update state
            val maxIndex = ((active.contentState as? AccentLessonContentState.Ready)?.content?.items?.size ?: 1) - 1
            val safeIndex = index.coerceIn(0, maxIndex.coerceAtLeast(0))
            state.copy(
                activeLesson = active.copy(
                    selectedItemIndex = safeIndex,
                    evaluationState = AccentEvaluationState.Idle,
                    isEvaluatingOverrideText = null,
                ),
            )
        }
    }

    fun clearAccentEvaluation() {
        activeAccentEvalJob?.cancel()
        _accentState.update { state ->
            val active = state.activeLesson ?: return@update state
            state.copy(
                activeLesson = active.copy(
                    evaluationState = AccentEvaluationState.Idle,
                    isEvaluatingOverrideText = null,
                ),
            )
        }
    }

    fun evaluateAccentRecording(
        audioBytes: ByteArray,
        item: AccentDrillItem,
        overrideText: String? = null,
    ) {
        val activeSnapshot = _accentState.value.activeLesson ?: return
        activeAccentEvalJob?.cancel()
        stopAllSpeechPlayback()

        val lesson = activeSnapshot.lesson
        val language = activeSnapshot.language
        val coachStyle = preferences.value.coachStyle

        _accentState.update { state ->
            val current = state.activeLesson ?: return@update state
            state.copy(
                activeLesson = current.copy(
                    evaluationState = AccentEvaluationState.Analyzing,
                    isEvaluatingOverrideText = overrideText,
                ),
            )
        }

        activeAccentEvalJob = viewModelScope.launch {
            try {
                val result = accentRepository.evaluateAccentAudio(
                    audioBytes = audioBytes,
                    mimeType = "audio/mp4",
                    language = language,
                    lesson = lesson,
                    targetItem = item,
                    coachStyle = coachStyle,
                    overrideTargetText = overrideText,
                )

                val prevMap = AccentCurriculum.progressMapForLanguage(accentProgress.value, language)
                val prevLevel = AccentCurriculum.currentLevel(prevMap, lesson.track)
                val wasAlreadyCompleted = prevMap[lesson.id]?.completed == true
                val isNowPassed = wasAlreadyCompleted || result.passed

                val simulatedProgress = AccentLessonProgress(
                    id = AccentCurriculum.progressDocId(language, lesson.id),
                    languageCode = language.bcp47,
                    lessonId = lesson.id,
                    cefrLevel = lesson.level.code,
                    bestScore = maxOf(prevMap[lesson.id]?.bestScore ?: 0, result.overallScore),
                    attempts = (prevMap[lesson.id]?.attempts ?: 0) + 1,
                    completed = isNowPassed,
                )
                val updatedMap = prevMap + (lesson.id to simulatedProgress)
                val nextLevel = AccentCurriculum.currentLevel(updatedMap, lesson.track)
                val leveledUp = if (nextLevel.stageIndex > prevLevel.stageIndex) nextLevel else null

                if (leveledUp != null) {
                    val targetCefr = leveledUp.toCefrLevelOrNull()
                    if (targetCefr != null && targetCefr.ordinal > preferences.value.cefrLevel.ordinal) {
                        preferencesRepository.setCefrLevel(targetCefr)
                        pushPrefsSoon()
                    }
                }

                _accentState.update { state ->
                    val current = state.activeLesson
                    if (current != null && current.lesson.id == lesson.id && current.language == language) {
                        state.copy(
                            activeLesson = current.copy(
                                evaluationState = AccentEvaluationState.Success(result),
                                sessionBestScore = maxOf(current.sessionBestScore, result.overallScore),
                                passedInSession = current.passedInSession || result.passed,
                                leveledUpTo = leveledUp ?: current.leveledUpTo,
                                isEvaluatingOverrideText = null,
                            ),
                        )
                    } else {
                        state
                    }
                }

                if (currentUid.isNotBlank()) {
                    // Launch on viewModelScope so navigating away or starting a new take
                    // cannot cancel cloud progress writes for a completed evaluation.
                    viewModelScope.launch {
                        cloudSync.recordAccentLessonAttempt(
                            language = language,
                            lessonId = lesson.id,
                            level = lesson.level,
                            score = result.overallScore,
                            passed = result.passed,
                            feedbackTip = result.drillTip,
                        ).onFailure { err ->
                            Log.w(TAG, "Failed to sync accent progress", err)
                        }
                    }
                    val matchingExistingWeak = weakSounds.value.firstOrNull { ws ->
                        ws.languageCode.equals(language.bcp47, ignoreCase = true) &&
                            ((result.weakSoundTag.isNotBlank() && ws.soundLabel.equals(result.weakSoundTag, ignoreCase = true)) ||
                                ws.lessonId == lesson.id)
                    }
                    if (result.weakSoundTag.isNotBlank() && result.overallScore < 80) {
                        viewModelScope.launch {
                            cloudSync.recordWeakSound(
                                language = language,
                                soundLabel = result.weakSoundTag,
                                lessonId = lesson.id,
                                examplePhrase = overrideText ?: item.speakText,
                                tip = result.drillTip,
                                score = result.overallScore,
                            ).onFailure { err ->
                                Log.w(TAG, "Failed to record weak sound", err)
                            }
                        }
                    } else if (result.overallScore >= 80 && matchingExistingWeak != null) {
                        viewModelScope.launch {
                            cloudSync.recordWeakSound(
                                language = language,
                                soundLabel = matchingExistingWeak.soundLabel,
                                lessonId = matchingExistingWeak.lessonId,
                                examplePhrase = matchingExistingWeak.examplePhrase,
                                tip = result.drillTip.ifBlank { matchingExistingWeak.tip },
                                score = result.overallScore,
                            ).onFailure { err ->
                                Log.w(TAG, "Failed to resolve weak sound", err)
                            }
                        }
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: TimeoutCancellationException) {
                Log.w(TAG, "Accent evaluation timed out", e)
                _accentState.update { state ->
                    val current = state.activeLesson
                    if (current != null && current.lesson.id == lesson.id && current.language == language) {
                        state.copy(
                            activeLesson = current.copy(
                                evaluationState = AccentEvaluationState.Error("Audio check timed out. Please try a shorter take."),
                                isEvaluatingOverrideText = null,
                            ),
                        )
                    } else {
                        state
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Accent evaluation failed", e)
                val friendlyMsg = if (e.javaClass.simpleName == "ResponseStoppedException") {
                    "Feedback was cut short. Please try recording again."
                } else {
                    e.localizedMessage ?: "Couldn't evaluate your recording right now. Please try again."
                }
                _accentState.update { state ->
                    val current = state.activeLesson
                    if (current != null && current.lesson.id == lesson.id && current.language == language) {
                        state.copy(
                            activeLesson = current.copy(
                                evaluationState = AccentEvaluationState.Error(friendlyMsg),
                                isEvaluatingOverrideText = null,
                            ),
                        )
                    } else {
                        state
                    }
                }
            }
        }
    }

    fun advanceToNextAccentLesson() {
        val current = _accentState.value.activeLesson ?: return
        val next = AccentCurriculum.nextLessonAfter(current.lesson)
        if (next != null) {
            openAccentLesson(next)
        } else {
            closeAccentLesson()
            _toastMessage.value = "Incredible work — you completed the C2 Accent Path!"
        }
    }

    fun consumeToastMessage() {
        _toastMessage.value = null
    }

    // --- Preference Actions ---

    fun setSourceLanguage(language: SpeechLanguage) {
        viewModelScope.launch {
            preferencesRepository.setSourceLanguage(language)
            pushPrefsSoon()
        }
    }

    fun toggleTargetLanguage(language: SpeechLanguage) {
        val current = preferences.value.targetLanguages.toMutableList()
        if (language in current) {
            if (current.size > 1) {
                current.remove(language)
            }
        } else {
            if (current.size >= 6) {
                current.removeAt(0)
            }
            current.add(language)
        }
        viewModelScope.launch {
            preferencesRepository.setTargetLanguages(current)
            pushPrefsSoon()
        }
    }

    fun setCoachStyle(style: CoachStyle) {
        viewModelScope.launch {
            preferencesRepository.setCoachStyle(style)
            pushPrefsSoon()
        }
    }

    fun setCefrLevel(level: CefrLevel) {
        viewModelScope.launch {
            preferencesRepository.setCefrLevel(level)
            pushPrefsSoon()
        }
    }

    fun setDailyGoalMinutes(minutes: Int) {
        viewModelScope.launch {
            preferencesRepository.setDailyGoalMinutes(minutes)
            pushPrefsSoon()
        }
    }

    fun setReminder(enabled: Boolean, hour: Int, minute: Int) {
        ReminderHelper.scheduleDailyReminder(getApplication(), enabled, hour, minute)
        viewModelScope.launch {
            preferencesRepository.setReminder(enabled, hour, minute)
            pushPrefsSoon()
        }
    }

    fun setAutoAnalyze(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoAnalyze(enabled)
            pushPrefsSoon()
        }
    }

    fun setAutoSpeak(enabled: Boolean) {
        viewModelScope.launch {
            preferencesRepository.setAutoSpeak(enabled)
            pushPrefsSoon()
        }
    }

    fun setTtsSpeed(speed: Float) {
        viewModelScope.launch {
            preferencesRepository.setTtsSpeed(speed)
            pushPrefsSoon()
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
            pushPrefsSoon()
        }
    }

    fun setAiVoiceId(voiceId: String) {
        val validated = AiVoiceProfile.fromId(voiceId).id
        viewModelScope.launch {
            preferencesRepository.setAiVoiceId(validated)
            pushPrefsSoon()
        }
    }

    fun setUseAiVoice(enabled: Boolean) {
        if (enabled) {
            aiVoiceManager.resetCooldown()
        } else {
            aiVoiceManager.stop()
        }
        viewModelScope.launch {
            preferencesRepository.setUseAiVoice(enabled)
            pushPrefsSoon()
        }
    }

    fun setEnglishRegion(region: RegionalAccent) {
        viewModelScope.launch {
            preferencesRepository.setEnglishRegion(region)
            pushPrefsSoon()
        }
    }

    override fun onCleared() {
        super.onCleared()
        activeAccentLoadJob?.cancel()
        activeAccentEvalJob?.cancel()
        autoResumeListenJob?.cancel()
        pendingSendJob?.cancel()
        liveTimerJob?.cancel()
        speechRecognizer.destroy()
        aiVoiceManager.shutdown()
        ttsManager.shutdown()
    }
}
