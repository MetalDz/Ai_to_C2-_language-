package com.example.ui.components

import com.example.ui.components.AppIcons
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.model.ShadowingComparison
import com.example.model.SpeechLanguage
import com.example.speech.SpeechRecognitionState
import com.example.speech.VoiceRecorderManager
import com.example.ui.theme.FluentTheme
import com.example.ui.theme.FrauncesFamily
import kotlinx.coroutines.flow.StateFlow

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShadowingDrillSheet(
    targetPhrase: String,
    language: SpeechLanguage,
    stressCue: String,
    activeUtteranceId: String?,
    loadingUtteranceId: String? = null,
    speechState: SpeechRecognitionState,
    isScoringSpeech: Boolean,
    comparison: ShadowingComparison?,
    isSpeechAvailable: Boolean,
    hasMicPermission: Boolean,
    onRequestMicPermission: () -> Unit,
    onRequestMicPermissionForRecord: () -> Unit = onRequestMicPermission,
    onPlayNatural: () -> Unit,
    onPlaySlow: () -> Unit,
    onStartScoreSpeech: () -> Unit,
    onStopScoreSpeech: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val recorder = remember(context) { VoiceRecorderManager(context.applicationContext) }
    val isRecording by recorder.isRecording.collectAsStateWithLifecycle()
    val isPlayingBack by recorder.isPlayingBack.collectAsStateWithLifecycle()
    val hasRecording by recorder.hasRecording.collectAsStateWithLifecycle()
    val recorderError by recorder.errorMessage.collectAsStateWithLifecycle()

    DisposableEffect(recorder) {
        onDispose { recorder.destroy() }
    }

    val isNaturalPlaying = activeUtteranceId == "shadow_drill_nat"
    val isSlowPlaying = activeUtteranceId == "shadow_drill_slow"
    val isNaturalLoading = loadingUtteranceId == "shadow_drill_nat"
    val isSlowLoading = loadingUtteranceId == "shadow_drill_slow"
    val isListeningForScore = isScoringSpeech &&
        (speechState is SpeechRecognitionState.Listening || speechState is SpeechRecognitionState.Starting)

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.shadow_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.shadow_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = AppIcons.Close,
                        contentDescription = stringResource(R.string.close_content_desc),
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Target phrase card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "${language.badge} ${language.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = targetPhrase,
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FrauncesFamily),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (stressCue.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stressCue,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Model voice controls
            Text(
                text = stringResource(R.string.shadow_model_section),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedButton(
                    onClick = {
                        recorder.stopRecording()
                        recorder.stopPlayback()
                        onPlayNatural()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("shadow_drill_natural_btn"),
                ) {
                    if (isNaturalLoading) {
                        androidx.compose.material3.CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp),
                        )
                    } else {
                        Icon(
                            imageVector = if (isNaturalPlaying) AppIcons.Stop else AppIcons.AutoMirroredVolumeUp,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.coach_play_natural), maxLines = 1)
                }

                OutlinedButton(
                    onClick = {
                        recorder.stopRecording()
                        recorder.stopPlayback()
                        onPlaySlow()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("shadow_drill_slow_btn"),
                ) {
                    if (isSlowLoading) {
                        androidx.compose.material3.CircularProgressIndicator(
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
                    Text(stringResource(R.string.coach_play_slow), maxLines = 1)
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(14.dp))

            // Side-by-side recording section
            Text(
                text = stringResource(R.string.shadow_your_take_section),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(8.dp))

            if (isRecording) {
                ShadowRecordingMeter(
                    amplitudeFlow = recorder.amplitude,
                    elapsedSecondsFlow = recorder.elapsedSeconds,
                )
                Spacer(modifier = Modifier.height(10.dp))
            }

            if (isPlayingBack) {
                ShadowPlaybackBar(progressFlow = recorder.playbackProgress)
                Spacer(modifier = Modifier.height(10.dp))
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Button(
                    onClick = {
                        if (!hasMicPermission) {
                            onRequestMicPermissionForRecord()
                        } else if (isRecording) {
                            recorder.stopRecording()
                        } else {
                            if (isListeningForScore) onStopScoreSpeech()
                            recorder.startRecording()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRecording) FluentTheme.colors.recording else MaterialTheme.colorScheme.primary,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("shadow_drill_record_btn"),
                ) {
                    Icon(
                        imageVector = if (isRecording) AppIcons.Stop else AppIcons.Mic,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(if (isRecording) R.string.shadow_stop_button else R.string.shadow_record_button),
                        maxLines = 1,
                    )
                }

                OutlinedButton(
                    onClick = { recorder.togglePlayback() },
                    enabled = hasRecording && !isRecording,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("shadow_drill_play_mine_btn"),
                ) {
                    Icon(
                        imageVector = if (isPlayingBack) AppIcons.Stop else AppIcons.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(if (isPlayingBack) R.string.shadow_stop_mine else R.string.shadow_play_mine),
                        maxLines = 1,
                    )
                }
            }

            recorderError?.let { err ->
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = err,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            if (isSpeechAvailable) {
                Spacer(modifier = Modifier.height(14.dp))
                Button(
                    onClick = {
                        if (!hasMicPermission) {
                            onRequestMicPermission()
                        } else if (isListeningForScore) {
                            onStopScoreSpeech()
                        } else {
                            recorder.stopRecording()
                            recorder.stopPlayback()
                            onStartScoreSpeech()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isListeningForScore) FluentTheme.colors.recording else MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = if (isListeningForScore) androidx.compose.ui.graphics.Color.White else MaterialTheme.colorScheme.onSecondaryContainer,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("shadow_drill_score_btn"),
                ) {
                    Icon(
                        imageVector = if (isListeningForScore) AppIcons.Stop else AppIcons.GraphicEq,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(if (isListeningForScore) R.string.cards_listening else R.string.shadow_check_speech),
                    )
                }
            }

            AnimatedVisibility(visible = comparison != null) {
                comparison?.let { comp ->
                    Spacer(modifier = Modifier.height(14.dp))
                    ShadowComparisonCard(comparison = comp)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShadowComparisonCard(
    comparison: ShadowingComparison,
    modifier: Modifier = Modifier,
) {
    val isGreat = comparison.accuracyScore >= 85
    val badgeBg = if (isGreat) FluentTheme.colors.successContainer else FluentTheme.colors.warningContainer
    val badgeFg = if (isGreat) FluentTheme.colors.onSuccessContainer else FluentTheme.colors.onWarningContainer

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (isGreat) {
                    Icon(
                        imageVector = AppIcons.CheckCircle,
                        contentDescription = null,
                        tint = badgeFg,
                        modifier = Modifier.size(18.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = badgeBg,
                ) {
                    Text(
                        text = stringResource(R.string.cards_accuracy_score, comparison.accuracyScore),
                        style = MaterialTheme.typography.labelMedium,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                comparison.words.forEach { w ->
                    val bg = if (w.matched) FluentTheme.colors.successContainer else MaterialTheme.colorScheme.errorContainer
                    val fg = if (w.matched) FluentTheme.colors.onSuccessContainer else MaterialTheme.colorScheme.onErrorContainer
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = bg,
                    ) {
                        Text(
                            text = w.word,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                            color = fg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (comparison.missedWords.isEmpty()) {
                    stringResource(R.string.shadow_perfect_match)
                } else {
                    stringResource(R.string.shadow_missed_words, comparison.missedWords.joinToString(", "))
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ShadowRecordingMeter(
    amplitudeFlow: StateFlow<Float>,
    elapsedSecondsFlow: StateFlow<Int>,
) {
    val amplitude by amplitudeFlow.collectAsStateWithLifecycle()
    val elapsedSeconds by elapsedSecondsFlow.collectAsStateWithLifecycle()
    val barColor = FluentTheme.colors.recording
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = barColor.copy(alpha = 0.12f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(26.dp),
            ) {
                val bars = 18
                val gap = 4.dp.toPx()
                val barW = ((size.width - gap * (bars - 1)) / bars).coerceAtLeast(2.dp.toPx())
                val midY = size.height / 2f
                for (i in 0 until bars) {
                    val dist = kotlin.math.abs(i - bars / 2f) / (bars / 2f)
                    val factor = ((1f - dist * 0.6f) * amplitude).coerceIn(0.14f, 0.96f)
                    val h = size.height * factor
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(i * (barW + gap), midY - h / 2f),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(barW / 2f, barW / 2f),
                    )
                }
            }
            Text(
                text = formatElapsed(elapsedSeconds.toLong()),
                style = MaterialTheme.typography.labelLarge,
                color = barColor,
            )
        }
    }
}

@Composable
private fun ShadowPlaybackBar(
    progressFlow: StateFlow<Float>,
) {
    val playbackProgress by progressFlow.collectAsStateWithLifecycle()
    LinearProgressIndicator(
        progress = { playbackProgress },
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(99.dp)),
    )
}
