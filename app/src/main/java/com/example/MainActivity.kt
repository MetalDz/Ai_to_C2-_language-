package com.example

import com.example.ui.components.AppIcons
import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.key
import androidx.credentials.CredentialManager
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.auth.authStateFlow
import com.example.auth.signOutGoogle
import com.example.core.configureAppCheck
import com.example.model.AiVoiceProfile
import com.example.model.FlashcardItem
import com.example.model.ThemeMode
import com.example.notifications.ReminderHelper
import com.example.ui.AppTab
import com.example.ui.FluentViewModel
import com.example.ui.components.AccentLessonSheet
import com.example.ui.components.FluentBrandWordmark
import com.example.ui.components.GoogleAccountAvatar
import com.example.ui.components.SettingsBottomSheet
import com.example.ui.components.ShadowingDrillSheet
import com.example.ui.components.VoicePickerSheet
import com.example.ui.screens.AccentScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CoachScreen
import com.example.ui.screens.PhrasebookScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.screens.SpeakScreen
import com.example.ui.theme.FluentAITheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val launchLiveVoiceRequest = mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)
        if (intent?.getBooleanExtra(ReminderHelper.EXTRA_LAUNCH_LIVE_VOICE, false) == true) {
            launchLiveVoiceRequest.value = true
            intent.removeExtra(ReminderHelper.EXTRA_LAUNCH_LIVE_VOICE)
        }

        enableEdgeToEdge()

        setContent {
            val auth = remember { Firebase.auth }
            val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
            val systemDark = isSystemInDarkTheme()
            val pendingLiveLaunch by launchLiveVoiceRequest

            val user = currentUser
            val applySystemBars: (Boolean) -> Unit = remember {
                { dark ->
                    enableEdgeToEdge(
                        statusBarStyle = if (dark) {
                            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                        },
                        navigationBarStyle = if (dark) {
                            SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                        },
                    )
                }
            }

            if (user == null) {
                LaunchedEffect(systemDark) { applySystemBars(systemDark) }

                FluentAITheme(darkTheme = systemDark) {
                    AuthScreen(onAuthSuccess = { /* authStateFlow updates automatically */ })
                }
            } else {
                key(user.uid) {
                    val viewModel: FluentViewModel = viewModel(key = user.uid)
                    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
                    val useDarkTheme = when (preferences.themeMode) {
                        ThemeMode.SYSTEM -> systemDark
                        ThemeMode.LIGHT -> false
                        ThemeMode.DARK -> true
                    }

                    LaunchedEffect(useDarkTheme) { applySystemBars(useDarkTheme) }

                    FluentAITheme(darkTheme = useDarkTheme) {
                        FluentAppRoot(
                            viewModel = viewModel,
                            currentUser = user,
                            pendingLiveLaunch = pendingLiveLaunch,
                            onConsumeLiveLaunch = { launchLiveVoiceRequest.value = false },
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(ReminderHelper.EXTRA_LAUNCH_LIVE_VOICE, false)) {
            launchLiveVoiceRequest.value = true
            intent.removeExtra(ReminderHelper.EXTRA_LAUNCH_LIVE_VOICE)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FluentAppRoot(
    viewModel: FluentViewModel,
    currentUser: FirebaseUser,
    pendingLiveLaunch: Boolean,
    onConsumeLiveLaunch: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val speakState by viewModel.speakState.collectAsStateWithLifecycle()
    val accentState by viewModel.accentState.collectAsStateWithLifecycle()
    val accentProgress by viewModel.accentProgress.collectAsStateWithLifecycle()
    val weakSounds by viewModel.weakSounds.collectAsStateWithLifecycle()
    val coachState by viewModel.coachState.collectAsStateWithLifecycle()
    val phrasebookSessions by viewModel.phrasebookSessions.collectAsStateWithLifecycle()
    val liveTalkHistory by viewModel.liveTalkHistory.collectAsStateWithLifecycle()
    val customScenarios by viewModel.customScenarios.collectAsStateWithLifecycle()
    val flashcards by viewModel.flashcards.collectAsStateWithLifecycle()
    val progressSnapshot by viewModel.progressSnapshot.collectAsStateWithLifecycle()
    val cloudSyncStatus by viewModel.cloudSyncStatus.collectAsStateWithLifecycle()
    val openCardsTabNonce by viewModel.openCardsTabNonce.collectAsStateWithLifecycle()
    val scoringCardId by viewModel.scoringCardId.collectAsStateWithLifecycle()
    val cardComparison by viewModel.cardComparison.collectAsStateWithLifecycle()
    val shadowDrill by viewModel.shadowDrill.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()
    val speechState by viewModel.speechState.collectAsStateWithLifecycle()
    val activeUtteranceId by viewModel.activeUtteranceId.collectAsStateWithLifecycle()
    val aiVoiceLoadingUtteranceId by viewModel.aiVoiceLoadingUtteranceId.collectAsStateWithLifecycle()
    val activeVoice = remember(preferences.aiVoiceId) { AiVoiceProfile.fromId(preferences.aiVoiceId) }

    var showSettingsSheet by remember { mutableStateOf(false) }
    var showVoicePickerSheet by remember { mutableStateOf(false) }
    var pendingMicMode by remember { mutableStateOf("speak") }
    var pendingCardForMic by remember { mutableStateOf<FlashcardItem?>(null) }

    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED,
        )
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    hasMicPermission = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO,
                    ) == PackageManager.PERMISSION_GRANTED
                }
                Lifecycle.Event.ON_STOP -> {
                    viewModel.onAppBackgrounded()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            when (pendingMicMode) {
                "live" -> viewModel.startLiveCall()
                "coach_single" -> viewModel.toggleCoachMic()
                "card_grade" -> pendingCardForMic?.let { viewModel.startVoiceGradeForCard(it) }
                "shadow_score" -> viewModel.startShadowSpeechScore()
                "shadow_record", "accent" -> Unit
                else -> viewModel.toggleSpeakMic()
            }
        }
        pendingCardForMic = null
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            viewModel.setReminder(true, preferences.reminderHour, preferences.reminderMinute)
        } else {
            viewModel.setReminder(false, preferences.reminderHour, preferences.reminderMinute)
            scope.launch {
                snackbarHostState.showSnackbar("Enable notifications in Android Settings to receive daily reminders.")
            }
        }
    }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeToastMessage()
        }
    }

    LaunchedEffect(pendingLiveLaunch, hasMicPermission) {
        if (pendingLiveLaunch) {
            onConsumeLiveLaunch()
            viewModel.selectTab(AppTab.COACH)
            if (!viewModel.isSpeechRecognizerAvailable || hasMicPermission) {
                viewModel.startLiveCall()
            } else {
                pendingMicMode = "live"
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val copiedMessage = stringResource(R.string.copied_snackbar)
    val copyToClipboard: (String) -> Unit = remember(context, copiedMessage, scope) {
        { text ->
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("FluentAI", text))
            scope.launch {
                snackbarHostState.showSnackbar(copiedMessage)
            }
        }
    }

    BackHandler(enabled = selectedTab != AppTab.SPEAK) {
        viewModel.selectTab(AppTab.SPEAK)
    }

    val navSpeakLabel = stringResource(R.string.nav_speak)
    val navAccentLabel = stringResource(R.string.nav_accent)
    val navCoachLabel = stringResource(R.string.nav_coach)
    val navHistoryLabel = stringResource(R.string.nav_history)
    val navProgressLabel = stringResource(R.string.nav_progress)
    val navItems = remember(navSpeakLabel, navAccentLabel, navCoachLabel, navHistoryLabel, navProgressLabel) {
        listOf(
            Triple(AppTab.SPEAK, navSpeakLabel, Pair(AppIcons.GraphicEq, AppIcons.OutlinedGraphicEq)),
            Triple(AppTab.ACCENT, navAccentLabel, Pair(AppIcons.School, AppIcons.OutlinedSchool)),
            Triple(AppTab.COACH, navCoachLabel, Pair(AppIcons.AutoAwesome, AppIcons.OutlinedAutoAwesome)),
            Triple(AppTab.PHRASEBOOK, navHistoryLabel, Pair(AppIcons.Bookmark, AppIcons.OutlinedBookmarkBorder)),
            Triple(AppTab.PROGRESS, navProgressLabel, Pair(AppIcons.Insights, AppIcons.OutlinedInsights)),
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                CenterAlignedTopAppBar(
                    title = { FluentBrandWordmark() },
                    actions = {
                        IconButton(
                            onClick = { showSettingsSheet = true },
                            modifier = Modifier.testTag("account_avatar_button"),
                        ) {
                            GoogleAccountAvatar(user = currentUser, size = 30.dp)
                        }
                        IconButton(
                            onClick = { showSettingsSheet = true },
                            modifier = Modifier.testTag("open_settings_button"),
                        ) {
                            Icon(
                                imageVector = AppIcons.Tune,
                                contentDescription = stringResource(R.string.settings_content_desc),
                                tint = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        navItems.forEach { (tab, label, icons) ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) icons.first else icons.second,
                                        contentDescription = label,
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding(),
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxHeight(),
                    ) {
                        navItems.forEach { (tab, label, icons) ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) icons.first else icons.second,
                                        contentDescription = label,
                                    )
                                },
                                label = {
                                    Text(
                                        text = label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (selectedTab) {
                        AppTab.SPEAK -> SpeakScreen(
                            speakState = speakState,
                            preferences = preferences,
                            speechState = speechState,
                            partialTranscriptFlow = viewModel.partialTranscript,
                            rmsLevelFlow = viewModel.rmsLevel,
                            activeUtteranceId = activeUtteranceId,
                            isSpeechAvailable = viewModel.isSpeechRecognizerAvailable,
                            hasMicPermission = hasMicPermission,
                            onRequestMicPermission = {
                                pendingMicMode = "speak"
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            onToggleMic = viewModel::toggleSpeakMic,
                            onClearSpeechError = viewModel::clearSpeechError,
                            onInputChange = viewModel::updateInputText,
                            onClearInput = viewModel::clearSpeakInput,
                            onAnalyzeClick = viewModel::analyzeCurrentText,
                            onOpenSettings = { showSettingsSheet = true },
                            onSpeakText = viewModel::speakText,
                            onCopyText = copyToClipboard,
                            onPracticeBack = viewModel::practiceTranslationPhrase,
                            onStartLiveVoice = {
                                viewModel.selectTab(AppTab.COACH)
                                if (!viewModel.isSpeechRecognizerAvailable || hasMicPermission) {
                                    viewModel.startLiveCall()
                                } else {
                                    pendingMicMode = "live"
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                        )

                        AppTab.ACCENT -> AccentScreen(
                            accentState = accentState,
                            allProgress = accentProgress,
                            weakSounds = weakSounds,
                            activeVoice = activeVoice,
                            onSelectLanguage = viewModel::selectAccentLanguage,
                            onSelectTrack = viewModel::selectAccentTrack,
                            onSelectLevelFilter = viewModel::selectAccentLevelFilter,
                            onOpenVoicePicker = { showVoicePickerSheet = true },
                            onDrillWeakSound = viewModel::drillWeakSound,
                            onDismissWeakSound = viewModel::dismissWeakSound,
                            onOpenLesson = viewModel::openAccentLesson,
                        )

                        AppTab.COACH -> CoachScreen(
                            coachState = coachState,
                            cefrLevel = preferences.cefrLevel,
                            customScenarios = customScenarios,
                            speechState = speechState,
                            partialTranscriptFlow = viewModel.partialTranscript,
                            rmsLevelFlow = viewModel.rmsLevel,
                            activeUtteranceId = activeUtteranceId,
                            ttsSpeed = preferences.ttsSpeed,
                            isSpeechAvailable = viewModel.isSpeechRecognizerAvailable,
                            hasMicPermission = hasMicPermission,
                            onRequestMicPermissionForLive = {
                                pendingMicMode = "live"
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            onRequestMicPermissionForSingle = {
                                pendingMicMode = "coach_single"
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            onSelectPersona = viewModel::setCoachPersona,
                            onSelectScenario = viewModel::setCoachScenario,
                            onSelectCustomScenario = viewModel::selectCustomScenario,
                            onCreateCustomScenario = viewModel::createAndStartCustomScenario,
                            onDeleteCustomScenario = viewModel::deleteCustomScenario,
                            onSelectCefrLevel = viewModel::setCefrLevel,
                            onSelectLanguage = viewModel::setCoachLanguage,
                            onDraftChange = viewModel::updateCoachDraft,
                            onSendMessage = { suggestion -> viewModel.sendCoachMessage(suggestion) },
                            onToggleMic = viewModel::toggleCoachMic,
                            onToggleAutoSpeak = viewModel::toggleAutoSpeakReplies,
                            onCycleTtsSpeed = viewModel::cycleTtsSpeed,
                            onCycleTurnPatience = viewModel::cycleTurnPatienceMode,
                            onDoneSpeaking = viewModel::commitPendingUtterance,
                            onStartLiveCall = viewModel::startLiveCall,
                            onPauseLiveCall = viewModel::pauseLiveCall,
                            onReplayLastReply = viewModel::replayLastCoachReply,
                            onInterruptLiveCall = viewModel::interruptLiveCallAndSpeak,
                            onEndLiveCall = { viewModel.endLiveCall(showSummaryIfActive = true) },
                            onDismissSummary = viewModel::dismissSessionSummary,
                            onResetConversation = viewModel::resetCoachConversation,
                            onSpeakMessage = viewModel::speakText,
                            onSpeakSlowShadow = viewModel::speakSlowShadow,
                            onOpenShadowDrill = viewModel::openShadowDrill,
                            onToggleTranslateMessage = viewModel::toggleTranslateCoachMessage,
                            onCopyText = copyToClipboard,
                            liveTalkHistory = liveTalkHistory,
                            onToggleLiveTalkFavorite = viewModel::toggleLiveTalkFavorite,
                            onDeleteLiveTalk = viewModel::deleteLiveTalk,
                            onResumeLiveTalk = viewModel::resumeLiveTalk,
                        )

                        AppTab.PHRASEBOOK -> PhrasebookScreen(
                            sessions = phrasebookSessions,
                            liveTalks = liveTalkHistory,
                            cards = flashcards,
                            openCardsTabNonce = openCardsTabNonce,
                            activeUtteranceId = activeUtteranceId,
                            speechState = speechState,
                            scoringCardId = scoringCardId,
                            cardComparison = cardComparison,
                            isSpeechAvailable = viewModel.isSpeechRecognizerAvailable,
                            hasMicPermission = hasMicPermission,
                            onRequestMicPermissionForCard = {
                                pendingMicMode = "card_grade"
                                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            onStartVoiceGrade = { card ->
                                if (hasMicPermission) {
                                    viewModel.startVoiceGradeForCard(card)
                                } else {
                                    pendingCardForMic = card
                                    pendingMicMode = "card_grade"
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            onStopVoiceGrade = viewModel::stopVoiceGrade,
                            onReviewCard = viewModel::reviewFlashcard,
                            onAddManualCard = viewModel::addManualFlashcard,
                            onDeleteCard = viewModel::deleteFlashcard,
                            onImportFromHistory = viewModel::importFlashcardsFromHistory,
                            onAddPhraseToCards = viewModel::addPhraseToFlashcards,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onDeleteSession = viewModel::deleteSession,
                            onPracticeAgain = viewModel::loadSessionIntoStudio,
                            onToggleLiveTalkFavorite = viewModel::toggleLiveTalkFavorite,
                            onDeleteLiveTalk = viewModel::deleteLiveTalk,
                            onResumeLiveTalk = viewModel::resumeLiveTalk,
                            onSpeakText = viewModel::speakText,
                            onSpeakSlow = viewModel::speakSlowShadow,
                            onOpenShadowDrill = viewModel::openShadowDrill,
                        )

                        AppTab.PROGRESS -> ProgressScreen(
                            snapshot = progressSnapshot,
                            onReviewFlashcards = viewModel::openPhrasebookCardsTab,
                            onPracticeInCoach = { viewModel.selectTab(AppTab.COACH) },
                        )
                    }
                }
            }
        }
    }

    if (showSettingsSheet) {
        SettingsBottomSheet(
            preferences = preferences,
            currentUser = currentUser,
            syncStatus = cloudSyncStatus,
            onSyncNow = { viewModel.syncNow(silent = false) },
            onSignOut = {
                showSettingsSheet = false
                viewModel.endLiveCall(showSummaryIfActive = false)
                signOutGoogle(
                    credentialManager = credentialManager,
                    scope = scope,
                )
            },
            onDismiss = { showSettingsSheet = false },
            onSelectSourceLanguage = viewModel::setSourceLanguage,
            onToggleTargetLanguage = viewModel::toggleTargetLanguage,
            onSelectCoachStyle = viewModel::setCoachStyle,
            onSelectCefrLevel = viewModel::setCefrLevel,
            onSelectDailyGoal = viewModel::setDailyGoalMinutes,
            onToggleReminder = { enabled ->
                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    !ReminderHelper.hasNotificationPermission(context)
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    viewModel.setReminder(enabled, preferences.reminderHour, preferences.reminderMinute)
                }
            },
            onSelectReminderTime = { hour, minute ->
                viewModel.setReminder(preferences.reminderEnabled, hour, minute)
            },
            onSetAutoAnalyze = viewModel::setAutoAnalyze,
            onSetAutoSpeak = viewModel::setAutoSpeak,
            onSetTtsSpeed = viewModel::setTtsSpeed,
            onSelectThemeMode = viewModel::setThemeMode,
            onOpenVoicePicker = {
                showSettingsSheet = false
                showVoicePickerSheet = true
            },
        )
    }

    shadowDrill?.let { drill ->
        ShadowingDrillSheet(
            targetPhrase = drill.targetPhrase,
            language = drill.language,
            stressCue = drill.stressCue,
            activeUtteranceId = activeUtteranceId,
            loadingUtteranceId = aiVoiceLoadingUtteranceId,
            speechState = speechState,
            isScoringSpeech = drill.isScoringSpeech,
            comparison = drill.comparison,
            isSpeechAvailable = viewModel.isSpeechRecognizerAvailable,
            hasMicPermission = hasMicPermission,
            onRequestMicPermission = {
                pendingMicMode = "shadow_score"
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            onRequestMicPermissionForRecord = {
                pendingMicMode = "shadow_record"
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            onPlayNatural = {
                viewModel.speakText(drill.targetPhrase, drill.language.bcp47, "shadow_drill_nat")
            },
            onPlaySlow = {
                viewModel.speakSlowShadow(drill.targetPhrase, drill.language.bcp47, "shadow_drill_slow")
            },
            onStartScoreSpeech = viewModel::startShadowSpeechScore,
            onStopScoreSpeech = viewModel::stopShadowSpeechScore,
            onDismiss = viewModel::dismissShadowDrill,
        )
    }

    accentState.activeLesson?.let { lessonState ->
        AccentLessonSheet(
            state = lessonState,
            activeVoice = activeVoice,
            activeUtteranceId = activeUtteranceId,
            loadingUtteranceId = aiVoiceLoadingUtteranceId,
            hasMicPermission = hasMicPermission,
            onRequestMicPermission = {
                pendingMicMode = "accent"
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            },
            onOpenVoicePicker = { showVoicePickerSheet = true },
            onSelectItem = viewModel::selectAccentDrillItem,
            onPlayModel = { text, utteranceId ->
                viewModel.speakText(text, lessonState.language.bcp47, utteranceId)
            },
            onPlaySlow = { text, utteranceId ->
                viewModel.speakSlowShadow(text, lessonState.language.bcp47, utteranceId)
            },
            onStopAudio = viewModel::stopAllSpeechPlayback,
            onSubmitAudio = viewModel::evaluateAccentRecording,
            onRetryLoadContent = viewModel::retryAccentLessonLoad,
            onClearEvaluation = viewModel::clearAccentEvaluation,
            onNextLesson = viewModel::advanceToNextAccentLesson,
            onDismiss = viewModel::closeAccentLesson,
        )
    }

    if (showVoicePickerSheet) {
        val previewLang = if (selectedTab == AppTab.ACCENT) {
            accentState.selectedLanguage
        } else {
            preferences.sourceLanguage
        }
        VoicePickerSheet(
            selectedVoice = activeVoice,
            useAiVoice = preferences.useAiVoice,
            englishRegion = preferences.englishRegion,
            previewLanguage = previewLang,
            activeUtteranceId = activeUtteranceId,
            loadingUtteranceId = aiVoiceLoadingUtteranceId,
            onSelectVoice = { viewModel.setAiVoiceId(it.id) },
            onToggleUseAiVoice = viewModel::setUseAiVoice,
            onSelectEnglishRegion = viewModel::setEnglishRegion,
            onPreviewVoice = viewModel::previewVoice,
            onDismiss = { showVoicePickerSheet = false },
        )
    }
}
