package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import com.example.R
import com.example.model.AccentDrillItem
import com.example.model.AccentEvaluationResult
import com.example.model.AccentEvaluationState
import com.example.model.AccentLessonContentState
import com.example.model.AccentSoundIssue
import com.example.model.ActiveAccentLessonState
import com.example.model.AiVoiceProfile
import com.example.speech.VoiceRecorderManager
import com.example.ui.theme.FluentTheme
import com.example.ui.theme.FrauncesFamily

private const val MAX_RECORD_SECONDS = 20

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AccentLessonSheet(
    state: ActiveAccentLessonState,
    activeVoice: AiVoiceProfile,
    activeUtteranceId: String?,
    loadingUtteranceId: String? = null,
    hasMicPermission: Boolean,
    onRequestMicPermission: () -> Unit,
    onOpenVoicePicker: () -> Unit,
    onSelectItem: (Int) -> Unit,
    onPlayModel: (text: String, utteranceId: String) -> Unit,
    onPlaySlow: (text: String, utteranceId: String) -> Unit,
    onStopAudio: () -> Unit,
    onSubmitAudio: (audioBytes: ByteArray, item: AccentDrillItem, overrideText: String?) -> Unit,
    onRetryLoadContent: () -> Unit,
    onClearEvaluation: () -> Unit,
    onNextLesson: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val recorder = remember(context) { VoiceRecorderManager(context.applicationContext) }
    val isRecording by recorder.isRecording.collectAsStateWithLifecycle()
    val isPlayingBack by recorder.isPlayingBack.collectAsStateWithLifecycle()
    val hasRecording by recorder.hasRecording.collectAsStateWithLifecycle()
    val recorderError by recorder.errorMessage.collectAsStateWithLifecycle()
    var autoStopTriggered by remember { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(recorder, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                recorder.stopPlayback()
                recorder.stopRecording()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            recorder.destroy()
        }
    }

    // Clear previous take whenever the user switches to a different sound/item in this lesson
    LaunchedEffect(state.lesson.id, state.selectedItemIndex) {
        autoStopTriggered = false
        recorder.clearRecording()
    }

    // Safety auto-stop + async submit at 20s to keep inline audio payload tiny and snappy
    LaunchedEffect(isRecording) {
        if (!isRecording) {
            autoStopTriggered = false
            return@LaunchedEffect
        }
        recorder.elapsedSeconds.collect { secs ->
            if (secs >= MAX_RECORD_SECONDS && !autoStopTriggered) {
                autoStopTriggered = true
                val contentReady = state.contentState as? AccentLessonContentState.Ready
                val currentItem = contentReady?.content?.items?.getOrNull(state.selectedItemIndex)
                recorder.stopRecording()
                val bytes = recorder.readRecordingBytesAsync()
                if (bytes != null && currentItem != null) {
                    onSubmitAudio(bytes, currentItem, null)
                } else {
                    recorder.setErrorMessage("Recording was too short. Hold closer to the mic and try again.")
                }
            }
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = {
            onStopAudio()
            recorder.destroy()
            onDismiss()
        },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = state.lesson.level.code,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.lesson.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${state.language.badge} ${state.lesson.track.label} · Pass ${state.lesson.passScore}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Surface(
                    onClick = onOpenVoicePicker,
                    shape = RoundedCornerShape(99.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("accent_sheet_voice_button"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Icon(
                            imageVector = AppIcons.RecordVoiceOver,
                            contentDescription = stringResource(R.string.voice_picker_title),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = activeVoice.displayName,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                        )
                    }
                }
                IconButton(
                    onClick = {
                        recorder.destroy()
                        onDismiss()
                    },
                    modifier = Modifier.testTag("accent_lesson_close"),
                ) {
                    Icon(
                        imageVector = AppIcons.Close,
                        contentDescription = stringResource(R.string.close_content_desc),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            when (val cs = state.contentState) {
                is AccentLessonContentState.Loading -> {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(vertical = 40.dp, horizontal = 20.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(32.dp))
                            Text(
                                text = stringResource(R.string.accent_loading_lesson, state.language.displayName),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }

                is AccentLessonContentState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(18.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = AppIcons.ErrorOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                Text(
                                    text = cs.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                            }
                            Button(
                                onClick = onRetryLoadContent,
                                modifier = Modifier.testTag("accent_retry_load"),
                            ) {
                                Text(stringResource(R.string.retry))
                            }
                        }
                    }
                }

                is AccentLessonContentState.Ready -> {
                    val items = cs.content.items
                    val safeIndex = state.selectedItemIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
                    val activeItem = items.getOrNull(safeIndex) ?: return@Column

                    if (cs.content.coachIntro.isNotBlank()) {
                        Text(
                            text = cs.content.coachIntro,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    // Track-specific Grammar Rule & Interactive Check
                    cs.content.grammarRule?.let { rule ->
                        GrammarRuleBannerCard(rule = rule)
                        Spacer(modifier = Modifier.height(10.dp))
                    }
                    if (cs.content.grammarExercises.isNotEmpty()) {
                        GrammarExerciseStepCard(
                            exercises = cs.content.grammarExercises,
                            onPracticeSpoken = { spokenText ->
                                recorder.stopPlayback()
                                onPlayModel(spokenText, "grammar_target_model")
                            },
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    // Track-specific Ear-Training Minimal-Pair Quizzes
                    if (cs.content.listeningItems.isNotEmpty()) {
                        ListeningQuizStepCard(
                            items = cs.content.listeningItems,
                            activeUtteranceId = activeUtteranceId,
                            onPlayText = { text, id ->
                                recorder.stopPlayback()
                                onPlayModel(text, id)
                            },
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    // Sound / Drill Selector Strip (alphabet tiles for A0, step pills for A1-C2)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        items.forEachIndexed { idx, item ->
                            val selected = idx == safeIndex
                            Surface(
                                onClick = {
                                    recorder.stopRecording()
                                    recorder.stopPlayback()
                                    onSelectItem(idx)
                                    onPlayModel(item.speakText, "accent_model_${item.id}")
                                },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.testTag("accent_item_chip_$idx"),
                            ) {
                                Text(
                                    text = if (item.isSoundUnit) item.symbol else "${idx + 1}. ${item.symbol}",
                                    style = if (item.isSoundUnit) {
                                        MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    } else {
                                        MaterialTheme.typography.labelMedium
                                    },
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(
                                        horizontal = if (item.isSoundUnit) 16.dp else 12.dp,
                                        vertical = 10.dp,
                                    ),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Active Target Card
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.48f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(18.dp),
                        ) {
                            if (activeItem.isSoundUnit) {
                                Text(
                                    text = activeItem.symbol,
                                    style = MaterialTheme.typography.displayMedium.copy(
                                        fontFamily = FrauncesFamily,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    textAlign = TextAlign.Center,
                                )
                            }
                            Text(
                                text = activeItem.speakText,
                                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FrauncesFamily),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                            )
                            if (activeItem.ipa.isNotBlank() || activeItem.phoneticCue.isNotBlank()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    if (activeItem.ipa.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(99.dp),
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                        ) {
                                            Text(
                                                text = activeItem.ipa,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                    if (activeItem.phoneticCue.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(99.dp),
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                        ) {
                                            Text(
                                                text = activeItem.phoneticCue,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                            )
                                        }
                                    }
                                }
                            }
                            if (activeItem.mouthTip.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    ) {
                                        Icon(
                                            imageVector = AppIcons.RecordVoiceOver,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = activeItem.mouthTip,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(2.dp))
                            val natId = "accent_model_${activeItem.id}"
                            val slowId = "accent_slow_${activeItem.id}"
                            val isNatPlaying = activeUtteranceId == natId
                            val isSlowPlaying = activeUtteranceId == slowId
                            val isNatLoading = loadingUtteranceId == natId
                            val isSlowLoading = loadingUtteranceId == slowId
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        recorder.stopRecording()
                                        recorder.stopPlayback()
                                        onPlayModel(activeItem.speakText, natId)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("accent_play_natural"),
                                ) {
                                    if (isNatLoading) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = if (isNatPlaying) AppIcons.Stop else AppIcons.AutoMirroredVolumeUp,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.coach_play_natural),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                OutlinedButton(
                                    onClick = {
                                        recorder.stopRecording()
                                        recorder.stopPlayback()
                                        onPlaySlow(activeItem.speakText, slowId)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("accent_play_slow"),
                                ) {
                                    if (isSlowLoading) {
                                        CircularProgressIndicator(
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    } else {
                                        Icon(
                                            imageVector = if (isSlowPlaying) AppIcons.Stop else AppIcons.Speed,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.accent_slow_button),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Record & Check Accent Stage
                    val isAnalyzing = state.evaluationState is AccentEvaluationState.Analyzing
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(16.dp),
                        ) {
                            if (isRecording) {
                                AccentRecordingMeter(
                                    amplitudeFlow = recorder.amplitude,
                                    elapsedSecondsFlow = recorder.elapsedSeconds,
                                    barColor = FluentTheme.colors.recording,
                                )
                            } else if (isAnalyzing) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp))
                                Text(
                                    text = stringResource(R.string.accent_ai_analyzing),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    textAlign = TextAlign.Center,
                                )
                            }

                            if (!isAnalyzing) {
                                Button(
                                    onClick = {
                                        if (!hasMicPermission) {
                                            onRequestMicPermission()
                                        } else if (isRecording) {
                                            autoStopTriggered = true
                                            recorder.stopRecording()
                                            scope.launch {
                                                val bytes = recorder.readRecordingBytesAsync()
                                                if (bytes != null) {
                                                    onSubmitAudio(bytes, activeItem, null)
                                                } else {
                                                    recorder.setErrorMessage("Recording was too short. Speak clearly for at least a second and try again.")
                                                }
                                            }
                                        } else {
                                            autoStopTriggered = false
                                            onStopAudio()
                                            recorder.stopPlayback()
                                            onClearEvaluation()
                                            recorder.startRecording(
                                                fileName = "accent_take.m4a",
                                                compactForAi = true,
                                            )
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isRecording) {
                                            FluentTheme.colors.recording
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                        contentColor = if (isRecording) {
                                            Color.White
                                        } else {
                                            MaterialTheme.colorScheme.onPrimary
                                        },
                                    ),
                                    shape = RoundedCornerShape(99.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 52.dp)
                                        .testTag("accent_record_button"),
                                ) {
                                    Icon(
                                        imageVector = if (isRecording) AppIcons.Stop else AppIcons.Mic,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(
                                            when {
                                                !hasMicPermission -> R.string.permission_grant_button
                                                isRecording -> R.string.accent_stop_and_check
                                                else -> R.string.accent_tap_to_speak
                                            },
                                        ),
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }

                            if (hasRecording && !isRecording) {
                                OutlinedButton(
                                    onClick = { recorder.togglePlayback() },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag("accent_play_my_take"),
                                ) {
                                    Icon(
                                        imageVector = if (isPlayingBack) AppIcons.Stop else AppIcons.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(
                                            if (isPlayingBack) R.string.shadow_stop_mine else R.string.shadow_play_mine,
                                        ),
                                    )
                                }
                            }

                            if (recorderError != null) {
                                Text(
                                    text = recorderError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }

                    // Evaluation Error
                    if (state.evaluationState is AccentEvaluationState.Error) {
                        Spacer(modifier = Modifier.height(12.dp))
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(14.dp),
                            ) {
                                Text(
                                    text = state.evaluationState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                )
                                if (hasRecording) {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                val bytes = recorder.readRecordingBytesAsync()
                                                if (bytes != null) {
                                                    onSubmitAudio(bytes, activeItem, null)
                                                } else {
                                                    recorder.setErrorMessage("Recording is unavailable. Please record again.")
                                                }
                                            }
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text(stringResource(R.string.retry))
                                    }
                                }
                            }
                        }
                    }

                    // AI Accent Feedback Report
                    AnimatedVisibility(visible = state.evaluationState is AccentEvaluationState.Success) {
                        val success = state.evaluationState as? AccentEvaluationState.Success
                        if (success != null) {
                            Column(modifier = Modifier.padding(top = 14.dp)) {
                                AccentEvaluationReportCard(
                                    result = success.result,
                                    passScore = state.lesson.passScore,
                                    leveledUpTo = state.leveledUpTo?.code,
                                    onPlayRetryPhrase = { phrase, idx ->
                                        recorder.stopPlayback()
                                        onPlayModel(phrase, "accent_fix_$idx")
                                    },
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(14.dp))

                    // Bottom progression bar: Next Sound or Next Lesson -> C2!
                    val hasNextItem = safeIndex < items.lastIndex
                    val showNextLessonCta = state.passedInSession && state.isNextLessonAvailable
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (hasNextItem) {
                            OutlinedButton(
                                onClick = {
                                    recorder.clearRecording()
                                    onSelectItem(safeIndex + 1)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("accent_next_sound_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.accent_next_sound),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        if (showNextLessonCta) {
                            Button(
                                onClick = {
                                    recorder.clearRecording()
                                    onNextLesson()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = FluentTheme.colors.success,
                                    contentColor = Color.White,
                                ),
                                modifier = Modifier
                                    .weight(1.3f)
                                    .heightIn(min = 48.dp)
                                    .testTag("accent_next_lesson_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.accent_next_lesson),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Icon(
                                    imageVector = AppIcons.AutoMirroredArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else if (state.passedInSession && !state.isNextLessonAvailable) {
                            Button(
                                onClick = {
                                    recorder.destroy()
                                    onDismiss()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = FluentTheme.colors.success,
                                    contentColor = Color.White,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp),
                            ) {
                                Icon(
                                    imageVector = AppIcons.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.accent_c2_complete_cta))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccentEvaluationReportCard(
    result: AccentEvaluationResult,
    passScore: Int,
    leveledUpTo: String?,
    onPlayRetryPhrase: (String, Int) -> Unit,
) {
    val accentColor = when {
        result.overallScore >= 90 -> FluentTheme.colors.success
        result.passed -> MaterialTheme.colorScheme.primary
        else -> FluentTheme.colors.warning
    }
    val ringProgress by animateFloatAsState(
        targetValue = (result.overallScore / 100f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650),
        label = "accent_score_ring",
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (leveledUpTo != null) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = FluentTheme.colors.successContainer,
                border = BorderStroke(1.dp, FluentTheme.colors.success.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(12.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.AutoAwesome,
                        contentDescription = null,
                        tint = FluentTheme.colors.onSuccessContainer,
                    )
                    Text(
                        text = stringResource(R.string.accent_level_up_banner, leveledUpTo),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = FluentTheme.colors.onSuccessContainer,
                    )
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(16.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(72.dp),
                    ) {
                        Canvas(modifier = Modifier.size(72.dp)) {
                            val stroke = 7.dp.toPx()
                            val inset = stroke / 2f
                            val arcSize = Size(size.width - stroke, size.height - stroke)
                            drawArc(
                                color = accentColor.copy(alpha = 0.16f),
                                startAngle = -90f,
                                sweepAngle = 360f,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = stroke, cap = StrokeCap.Round),
                            )
                            drawArc(
                                color = accentColor,
                                startAngle = -90f,
                                sweepAngle = 360f * ringProgress,
                                useCenter = false,
                                topLeft = Offset(inset, inset),
                                size = arcSize,
                                style = Stroke(width = stroke, cap = StrokeCap.Round),
                            )
                        }
                        Text(
                            text = "${result.overallScore}",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = accentColor,
                        )
                    }

                    Column(
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            text = result.verdict,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (result.passed) {
                                stringResource(R.string.accent_passed_badge)
                            } else {
                                stringResource(R.string.accent_need_score, passScore)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = accentColor,
                        )
                        if (result.heardAs.isNotBlank()) {
                            Text(
                                text = stringResource(R.string.accent_heard_as, result.heardAs),
                                style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }

                // Sub-score bars
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    ScoreMeterRow(stringResource(R.string.accent_clarity_label), result.clarityScore, accentColor)
                    ScoreMeterRow(stringResource(R.string.accent_rhythm_label), result.rhythmScore, MaterialTheme.colorScheme.primary)
                    ScoreMeterRow(stringResource(R.string.accent_intonation_label), result.intonationScore, FluentTheme.colors.success)
                }

                if (result.targetContour.size >= 2 || result.spokenContour.size >= 2) {
                    PitchRhythmContourChart(
                        targetContour = result.targetContour,
                        spokenContour = result.spokenContour,
                    )
                }

                if (result.praisePoint.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = FluentTheme.colors.successContainer.copy(alpha = 0.65f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(10.dp),
                        ) {
                            Icon(
                                imageVector = AppIcons.CheckCircle,
                                contentDescription = null,
                                tint = FluentTheme.colors.onSuccessContainer,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = result.praisePoint,
                                style = MaterialTheme.typography.bodySmall,
                                color = FluentTheme.colors.onSuccessContainer,
                            )
                        }
                    }
                }

                if (result.drillTip.isNotBlank()) {
                    Text(
                        text = result.drillTip,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        if (result.corrections.isNotEmpty()) {
            Text(
                text = stringResource(R.string.accent_corrections_header),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            result.corrections.forEachIndexed { idx, issue ->
                AccentCorrectionCard(
                    issue = issue,
                    onPlayRetry = {
                        val phrase = issue.retryPhrase.ifBlank { issue.soundOrWord }
                        onPlayRetryPhrase(phrase, idx)
                    },
                )
            }
        }
    }
}

@Composable
private fun ScoreMeterRow(
    label: String,
    score: Int,
    color: Color,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(74.dp),
        )
        LinearProgressIndicator(
            progress = { (score / 100f).coerceIn(0f, 1f) },
            color = color,
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            modifier = Modifier
                .weight(1f)
                .height(6.dp)
                .clip(RoundedCornerShape(99.dp)),
        )
        Text(
            text = "$score%",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.width(34.dp),
            textAlign = TextAlign.End,
        )
    }
}

@Composable
private fun AccentCorrectionCard(
    issue: AccentSoundIssue,
    onPlayRetry: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = FluentTheme.colors.warningContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, FluentTheme.colors.warning.copy(alpha = 0.3f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(12.dp),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(3.dp),
                modifier = Modifier.weight(1f),
            ) {
                Text(
                    text = issue.soundOrWord,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = FluentTheme.colors.onWarningContainer,
                )
                if (issue.whatYouSaid.isNotBlank()) {
                    Text(
                        text = issue.whatYouSaid,
                        style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                        color = FluentTheme.colors.onWarningContainer.copy(alpha = 0.85f),
                    )
                }
                if (issue.mouthTip.isNotBlank()) {
                    Text(
                        text = issue.mouthTip,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            if (issue.retryPhrase.isNotBlank() || issue.soundOrWord.isNotBlank()) {
                IconButton(
                    onClick = onPlayRetry,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f)),
                ) {
                    Icon(
                        imageVector = AppIcons.AutoMirroredVolumeUp,
                        contentDescription = stringResource(R.string.listen_content_desc),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AccentRecordingMeter(
    amplitudeFlow: StateFlow<Float>,
    elapsedSecondsFlow: StateFlow<Int>,
    barColor: Color,
) {
    val amplitude by amplitudeFlow.collectAsStateWithLifecycle()
    val elapsedSeconds by elapsedSecondsFlow.collectAsStateWithLifecycle()
    AccentLiveBars(
        amplitude = amplitude,
        barColor = barColor,
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp),
    )
    Text(
        text = stringResource(R.string.accent_recording_timer, elapsedSeconds, MAX_RECORD_SECONDS),
        style = MaterialTheme.typography.labelMedium,
        color = barColor,
    )
}

@Composable
private fun AccentLiveBars(
    amplitude: Float,
    barColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val barCount = 16
        val gap = 4.dp.toPx()
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(3.dp.toPx())
        val centerY = size.height / 2f
        val safeAmp = amplitude.coerceIn(0.10f, 1f)
        for (i in 0 until barCount) {
            val distFromMid = kotlin.math.abs(i - (barCount - 1) / 2f) / (barCount / 2f)
            val wave = (1f - distFromMid * 0.55f) * safeAmp * (0.65f + (i % 3) * 0.16f)
            val h = (size.height * wave.coerceIn(0.16f, 0.95f))
            drawRoundRect(
                color = barColor.copy(alpha = 0.5f + 0.5f * (1f - distFromMid)),
                topLeft = Offset(i * (barWidth + gap), centerY - h / 2f),
                size = Size(barWidth, h),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}
