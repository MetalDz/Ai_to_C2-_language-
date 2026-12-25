package com.example.ui.screens

import com.example.ui.components.AppIcons
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.LiveTalkEntity
import com.example.model.CefrLevel
import com.example.model.CoachMessage
import com.example.model.CoachPersona
import com.example.model.CoachScenario
import com.example.model.CustomScenario
import com.example.model.LiveCallPhase
import com.example.model.SpeechLanguage
import com.example.speech.SpeechRecognitionState
import com.example.ui.CoachUiState
import com.example.ui.components.CreateCustomScenarioSheet
import com.example.ui.components.LiveConversationStage
import com.example.ui.components.LiveSessionSummarySheet
import com.example.ui.components.LiveTalkHistorySheet
import com.example.ui.components.LiveWaveformStrip
import com.example.ui.components.SuggestedRepliesStrip
import com.example.ui.components.TurnFeedbackBadge
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.FluentTheme
import kotlinx.coroutines.flow.StateFlow

@Composable
fun CoachScreen(
    coachState: CoachUiState,
    cefrLevel: CefrLevel,
    customScenarios: List<CustomScenario>,
    speechState: SpeechRecognitionState,
    partialTranscriptFlow: StateFlow<String>,
    rmsLevelFlow: StateFlow<Float>,
    activeUtteranceId: String?,
    ttsSpeed: Float,
    isSpeechAvailable: Boolean,
    hasMicPermission: Boolean,
    onRequestMicPermissionForLive: () -> Unit,
    onRequestMicPermissionForSingle: () -> Unit,
    onSelectPersona: (CoachPersona) -> Unit,
    onSelectScenario: (CoachScenario) -> Unit,
    onSelectCustomScenario: (CustomScenario) -> Unit,
    onCreateCustomScenario: (title: String, contextPrompt: String, starterPrompt: String, language: SpeechLanguage, level: CefrLevel) -> Unit,
    onDeleteCustomScenario: (String) -> Unit,
    onSelectCefrLevel: (CefrLevel) -> Unit,
    onSelectLanguage: (SpeechLanguage) -> Unit,
    onDraftChange: (String) -> Unit,
    onSendMessage: (String?) -> Unit,
    onToggleMic: () -> Unit,
    onToggleAutoSpeak: () -> Unit,
    onCycleTtsSpeed: () -> Unit,
    onCycleTurnPatience: () -> Unit,
    onDoneSpeaking: () -> Unit,
    onStartLiveCall: () -> Unit,
    onPauseLiveCall: () -> Unit,
    onReplayLastReply: () -> Unit,
    onInterruptLiveCall: () -> Unit,
    onEndLiveCall: () -> Unit,
    onDismissSummary: () -> Unit,
    onResetConversation: () -> Unit,
    onSpeakMessage: (text: String, langCode: String, utteranceId: String) -> Unit,
    onSpeakSlowShadow: (text: String, langCode: String, utteranceId: String) -> Unit,
    onOpenShadowDrill: (targetPhrase: String, language: SpeechLanguage, stressCue: String) -> Unit,
    onToggleTranslateMessage: (String) -> Unit,
    onCopyText: (String) -> Unit,
    liveTalkHistory: List<LiveTalkEntity>,
    onToggleLiveTalkFavorite: (LiveTalkEntity) -> Unit,
    onDeleteLiveTalk: (Long) -> Unit,
    onResumeLiveTalk: (LiveTalkEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val listState = rememberLazyListState()
    var showHistorySheet by remember { mutableStateOf(false) }
    var showSessionOptions by remember { mutableStateOf(false) }
    var showCreateScenarioSheet by remember { mutableStateOf(false) }
    val isLiveCall = coachState.liveCallPhase != LiveCallPhase.OFF
    val isListening = coachState.isMicListeningForCoach &&
        (speechState is SpeechRecognitionState.Listening || speechState is SpeechRecognitionState.Starting)

    LaunchedEffect(isLiveCall) {
        if (isLiveCall) showSessionOptions = false
    }

    LaunchedEffect(coachState.messages.size) {
        if (coachState.messages.isNotEmpty()) {
            listState.animateScrollToItem(coachState.messages.lastIndex)
        }
    }
    LaunchedEffect(coachState.messages.lastOrNull()?.text?.length) {
        if (coachState.messages.isNotEmpty() && coachState.messages.last().isStreaming) {
            listState.scrollToItem(coachState.messages.lastIndex)
        }
    }

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
        ) {
            // Compact, uncluttered Controls Header
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp),
            ) {
                // Row 1: Persona switcher + History + New Session
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.weight(1f)) {
                        CoachPersona.entries.forEachIndexed { index, persona ->
                            SegmentedButton(
                                selected = coachState.persona == persona,
                                onClick = { onSelectPersona(persona) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = CoachPersona.entries.size,
                                ),
                                modifier = Modifier.testTag("persona_${persona.name.lowercase()}"),
                            ) {
                                Text(
                                    text = persona.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { showHistorySheet = true },
                        modifier = Modifier.testTag("coach_history_button"),
                    ) {
                        Icon(
                            imageVector = AppIcons.History,
                            contentDescription = stringResource(R.string.coach_history_content_desc),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    IconButton(
                        onClick = onResetConversation,
                        modifier = Modifier.testTag("coach_reset_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.coach_new_session_content_desc),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                // Hide secondary setup bar while Live Voice Stage is expanded so the transcript has room
                AnimatedVisibility(
                    visible = !isLiveCall,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Spacer(modifier = Modifier.height(8.dp))

                        // Row 2: Balanced Primary Live Voice CTA + Collapsible Context Pill
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Button(
                                onClick = {
                                    if (isSpeechAvailable && !hasMicPermission) {
                                        onRequestMicPermissionForLive()
                                    } else {
                                        onStartLiveCall()
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("start_live_call_button"),
                            ) {
                                Icon(
                                    imageVector = AppIcons.RecordVoiceOver,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(7.dp))
                                Text(
                                    text = stringResource(R.string.coach_start_live),
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                )
                            }

                            Surface(
                                onClick = { showSessionOptions = !showSessionOptions },
                                shape = RoundedCornerShape(14.dp),
                                color = if (showSessionOptions) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                border = BorderStroke(
                                    1.dp,
                                    if (showSessionOptions) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("coach_session_options_toggle"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 12.dp),
                                ) {
                                    val activeScenarioLabel = coachState.activeCustomScenario?.title ?: coachState.scenario.label
                                    Text(
                                        text = "${coachState.practiceLanguage.badge} ${coachState.practiceLanguage.shortCode} · ${cefrLevel.code} · $activeScenarioLabel",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (showSessionOptions) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = if (showSessionOptions) {
                                            AppIcons.ExpandLess
                                        } else {
                                            AppIcons.ExpandMore
                                        },
                                        contentDescription = stringResource(
                                            if (showSessionOptions) R.string.coach_hide_options
                                            else R.string.coach_customize_session,
                                        ),
                                        tint = if (showSessionOptions) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }

                        // Expandable session setup tray (Language, Scenario, Auto-Speak)
                        AnimatedVisibility(
                            visible = showSessionOptions,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically(),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.coach_language_label),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.weight(1f),
                                        )
                                        FilterChip(
                                            selected = coachState.autoSpeakReplies,
                                            onClick = onToggleAutoSpeak,
                                            label = {
                                                Text(
                                                    text = stringResource(R.string.coach_auto_speak),
                                                    style = MaterialTheme.typography.labelSmall,
                                                )
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    imageVector = if (coachState.autoSpeakReplies) {
                                                        AppIcons.AutoMirroredVolumeUp
                                                    } else {
                                                        AppIcons.AutoMirroredVolumeOff
                                                    },
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            ),
                                            modifier = Modifier.testTag("coach_auto_speak_toggle"),
                                        )
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                    ) {
                                        SpeechLanguage.entries.forEach { lang ->
                                            FilterChip(
                                                selected = lang == coachState.practiceLanguage,
                                                onClick = { onSelectLanguage(lang) },
                                                label = {
                                                    Text(
                                                        text = "${lang.badge} ${lang.shortCode}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                    )
                                                },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                ),
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = stringResource(R.string.coach_level_label),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                    ) {
                                        CefrLevel.entries.forEach { level ->
                                            FilterChip(
                                                selected = level == cefrLevel,
                                                onClick = { onSelectCefrLevel(level) },
                                                label = {
                                                    Text(
                                                        text = "${level.code} · ${level.label}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                    )
                                                },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                                ),
                                                modifier = Modifier.testTag("coach_cefr_${level.code.lowercase()}"),
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = stringResource(R.string.coach_scenario_label),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                    ) {
                                        CoachScenario.entries.forEach { scenario ->
                                            FilterChip(
                                                selected = coachState.activeCustomScenario == null && scenario == coachState.scenario,
                                                onClick = {
                                                    onSelectScenario(scenario)
                                                    showSessionOptions = false
                                                },
                                                label = {
                                                    Text(
                                                        text = scenario.label,
                                                        style = MaterialTheme.typography.labelSmall,
                                                    )
                                                },
                                            )
                                        }
                                        customScenarios.forEach { custom ->
                                            val isSelected = coachState.activeCustomScenario?.id == custom.id
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                FilterChip(
                                                    selected = isSelected,
                                                    onClick = {
                                                        onSelectCustomScenario(custom)
                                                        showSessionOptions = false
                                                    },
                                                    label = {
                                                        Text(
                                                            text = custom.title,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                        )
                                                    },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                                    ),
                                                )
                                                if (isSelected) {
                                                    IconButton(
                                                        onClick = { onDeleteCustomScenario(custom.id) },
                                                        modifier = Modifier.testTag("delete_custom_scenario_button"),
                                                    ) {
                                                        Icon(
                                                            imageVector = AppIcons.DeleteOutline,
                                                            contentDescription = stringResource(R.string.custom_scenario_delete),
                                                            tint = MaterialTheme.colorScheme.error,
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        FilterChip(
                                            selected = false,
                                            onClick = { showCreateScenarioSheet = true },
                                            label = {
                                                Text(
                                                    text = stringResource(R.string.coach_add_custom_scenario),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            },
                                            modifier = Modifier.testTag("add_custom_scenario_chip"),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!isLiveCall) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                )
            }

            // Streamlined Live Voice Conversation Stage
            AnimatedVisibility(
                visible = isLiveCall,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                LiveConversationStage(
                    phase = coachState.liveCallPhase,
                    persona = coachState.persona,
                    language = coachState.practiceLanguage,
                    statusMessage = coachState.liveStatusMessage,
                    caption = coachState.liveCaption,
                    rmsLevelFlow = rmsLevelFlow,
                    partialTranscriptFlow = partialTranscriptFlow,
                    elapsedSeconds = coachState.liveElapsedSeconds,
                    turnCount = coachState.userTurnCount,
                    averageFluency = coachState.averageFluency,
                    lastFeedback = coachState.lastFeedback,
                    ttsSpeed = ttsSpeed,
                    turnPatienceMode = coachState.turnPatienceMode,
                    pendingUtterance = coachState.pendingUtterance,
                    sendCountdownProgress = coachState.sendCountdownProgress,
                    activeUtteranceId = activeUtteranceId,
                    onSpeakShadowNatural = { line ->
                        onSpeakMessage(line, coachState.practiceLanguage.bcp47, "live_shadow_nat")
                    },
                    onSpeakShadowSlow = { line ->
                        onSpeakSlowShadow(line, coachState.practiceLanguage.bcp47, "live_shadow_slow")
                    },
                    onOpenShadowDrill = { target, cue ->
                        onOpenShadowDrill(target, coachState.practiceLanguage, cue)
                    },
                    onCycleSpeed = onCycleTtsSpeed,
                    onCyclePatience = onCycleTurnPatience,
                    onDoneSpeaking = onDoneSpeaking,
                    onTapOrb = {
                        if (isSpeechAvailable && !hasMicPermission) {
                            onRequestMicPermissionForLive()
                        } else {
                            onInterruptLiveCall()
                        }
                    },
                    onPauseMic = onPauseLiveCall,
                    onReplayLastReply = onReplayLastReply,
                    onEndCall = onEndLiveCall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }

            // Messages Stream
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                items(
                    items = coachState.messages,
                    key = { it.id },
                ) { msg ->
                    val utteranceId = "coach_${msg.id}"
                    CoachMessageBubble(
                        message = msg,
                        persona = coachState.persona,
                        isSpeaking = activeUtteranceId == utteranceId,
                        activeUtteranceId = activeUtteranceId,
                        onListen = {
                            onSpeakMessage(msg.text, coachState.practiceLanguage.bcp47, utteranceId)
                        },
                        onSpeakShadowNatural = { line, uttId ->
                            onSpeakMessage(line, coachState.practiceLanguage.bcp47, uttId)
                        },
                        onSpeakShadowSlow = { line, uttId ->
                            onSpeakSlowShadow(line, coachState.practiceLanguage.bcp47, uttId)
                        },
                        onOpenShadowDrill = { target, cue ->
                            onOpenShadowDrill(target, coachState.practiceLanguage, cue)
                        },
                        onToggleTranslate = { onToggleTranslateMessage(msg.id) },
                        onCopy = { onCopyText(msg.text) },
                    )
                }

                if (coachState.errorMessage != null) {
                    item(key = "coach_error") {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = coachState.errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            }

            // Suggested Quick-Reply Chips (powered by live micro-coach)
            AnimatedVisibility(visible = coachState.suggestedReplies.isNotEmpty() && !coachState.isSending) {
                SuggestedRepliesStrip(
                    suggestions = coachState.suggestedReplies,
                    onSelectSuggestion = { suggestion -> onSendMessage(suggestion) },
                )
            }

            // Single-turn waveform strip outside full Live Call stage
            if (isListening && !isLiveCall) {
                CoachSingleTurnListeningStrip(
                    rmsLevelFlow = rmsLevelFlow,
                    partialTranscriptFlow = partialTranscriptFlow,
                )
            }

            // Composer Bar
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    if (isSpeechAvailable) {
                        Surface(
                            shape = CircleShape,
                            color = if (isListening) FluentTheme.colors.recording else MaterialTheme.colorScheme.primaryContainer,
                            contentColor = if (isListening) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                        ) {
                            IconButton(
                                onClick = {
                                    if (hasMicPermission) onToggleMic() else onRequestMicPermissionForSingle()
                                },
                                modifier = Modifier.testTag("coach_mic_button"),
                            ) {
                                Icon(
                                    imageVector = if (isListening) AppIcons.Stop else AppIcons.Mic,
                                    contentDescription = stringResource(
                                        if (isListening) R.string.mic_listening else R.string.mic_tap_to_speak,
                                    ),
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = coachState.draftText,
                        onValueChange = onDraftChange,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.coach_input_placeholder),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                        singleLine = false,
                        maxLines = 4,
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            focusedBorderColor = MaterialTheme.colorScheme.primary,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        ),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { onSendMessage(null) }),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("coach_text_input"),
                    )

                    Surface(
                        shape = CircleShape,
                        color = if (coachState.draftText.isNotBlank() && !coachState.isSending) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        contentColor = if (coachState.draftText.isNotBlank() && !coachState.isSending) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    ) {
                        IconButton(
                            onClick = { onSendMessage(null) },
                            enabled = coachState.draftText.isNotBlank() && !coachState.isSending,
                            modifier = Modifier.testTag("coach_send_button"),
                        ) {
                            if (coachState.isSending) {
                                CircularProgressIndicator(
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(18.dp),
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = stringResource(R.string.coach_send_content_desc),
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    coachState.sessionSummary?.let { summary ->
        LiveSessionSummarySheet(
            summary = summary,
            onContinueChatting = onDismissSummary,
            onStartNewSession = {
                onDismissSummary()
                onResetConversation()
            },
        )
    }

    if (showHistorySheet) {
        LiveTalkHistorySheet(
            talks = liveTalkHistory,
            activeUtteranceId = activeUtteranceId,
            onToggleFavorite = onToggleLiveTalkFavorite,
            onDeleteTalk = onDeleteLiveTalk,
            onResumeTalk = onResumeLiveTalk,
            onSpeakText = onSpeakMessage,
            onDismiss = { showHistorySheet = false },
        )
    }

    if (showCreateScenarioSheet) {
        CreateCustomScenarioSheet(
            initialLanguage = coachState.practiceLanguage,
            initialLevel = cefrLevel,
            onSave = { title, contextPrompt, starterPrompt, language, level ->
                showCreateScenarioSheet = false
                showSessionOptions = false
                onCreateCustomScenario(title, contextPrompt, starterPrompt, language, level)
            },
            onDismiss = { showCreateScenarioSheet = false },
        )
    }
}

@Composable
private fun CoachSingleTurnListeningStrip(
    rmsLevelFlow: StateFlow<Float>,
    partialTranscriptFlow: StateFlow<String>,
) {
    val partialTranscript by partialTranscriptFlow.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
        LiveWaveformStrip(rmsLevelFlow = rmsLevelFlow)
        if (partialTranscript.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = partialTranscript,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CoachMessageBubble(
    message: CoachMessage,
    persona: CoachPersona,
    isSpeaking: Boolean,
    activeUtteranceId: String?,
    onListen: () -> Unit,
    onSpeakShadowNatural: (String, String) -> Unit,
    onSpeakShadowSlow: (String, String) -> Unit,
    onOpenShadowDrill: (String, String) -> Unit,
    onToggleTranslate: () -> Unit,
    onCopy: () -> Unit,
) {
    Row(
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (!message.isUser) {
            Image(
                painter = painterResource(R.drawable.img_coach_avatar),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .size(32.dp)
                    .clip(CircleShape),
            )
            Spacer(modifier = Modifier.width(8.dp))
        }

        Column(
            horizontalAlignment = if (message.isUser) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 310.dp),
        ) {
            if (!message.isUser) {
                Text(
                    text = persona.title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 4.dp, bottom = 3.dp),
                )
            }

            Surface(
                shape = RoundedCornerShape(
                    topStart = if (message.isUser) 20.dp else 6.dp,
                    topEnd = if (message.isUser) 6.dp else 20.dp,
                    bottomStart = 20.dp,
                    bottomEnd = 20.dp,
                ),
                color = if (message.isUser) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.surfaceContainerLowest
                },
                border = if (message.isUser) {
                    null
                } else {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                },
                shadowElevation = if (message.isUser) 0.dp else 1.dp,
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    if (message.text.isBlank() && message.isStreaming) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = stringResource(R.string.coach_thinking),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (message.isUser) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )

                        AnimatedVisibility(visible = message.translationText != null) {
                            Column {
                                Spacer(modifier = Modifier.height(8.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = message.translationText.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontStyle = FontStyle.Italic,
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                }
            }

            // Inline turn feedback badge under user messages
            if (message.isUser && message.feedback != null) {
                Spacer(modifier = Modifier.height(4.dp))
                TurnFeedbackBadge(
                    feedback = message.feedback,
                    activeUtteranceId = activeUtteranceId,
                    utterancePrefix = "fb_${message.id}",
                    onSpeakShadowNatural = onSpeakShadowNatural,
                    onSpeakShadowSlow = onSpeakShadowSlow,
                    onOpenShadowDrill = onOpenShadowDrill,
                )
            }

            // Coach actions: Listen, Translate Peek, Copy
            if (!message.isUser && !message.isStreaming && message.text.isNotBlank()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = onListen) {
                        Icon(
                            imageVector = if (isSpeaking) AppIcons.Stop else AppIcons.AutoMirroredVolumeUp,
                            contentDescription = stringResource(R.string.listen_content_desc),
                            tint = if (isSpeaking) FluentTheme.colors.recording else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = onToggleTranslate) {
                        if (message.isTranslating) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp),
                            )
                        } else {
                            Icon(
                                imageVector = AppIcons.Translate,
                                contentDescription = stringResource(
                                    if (message.translationText != null) R.string.coach_hide_translation
                                    else R.string.coach_translate_peek,
                                ),
                                tint = if (message.translationText != null) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    IconButton(onClick = onCopy) {
                        Icon(
                            imageVector = AppIcons.ContentCopy,
                            contentDescription = stringResource(R.string.copy_content_desc),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}
