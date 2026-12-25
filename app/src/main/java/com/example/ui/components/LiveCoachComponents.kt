package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.CheckCircle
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.CoachPersona
import com.example.model.LiveCallPhase
import com.example.model.LiveSessionSummary
import com.example.model.SpeechLanguage
import com.example.model.TurnFeedback
import com.example.model.TurnPatienceMode
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.FluentTheme
import com.example.ui.theme.FrauncesFamily
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale
import kotlin.math.sin

fun formatElapsed(seconds: Long): String {
    val safe = seconds.coerceAtLeast(0L)
    val mins = safe / 60
    val secs = safe % 60
    val mStr = if (mins < 10) "0$mins" else mins.toString()
    val sStr = if (secs < 10) "0$secs" else secs.toString()
    return "$mStr:$sStr"
}

@Composable
fun LiveConversationStage(
    phase: LiveCallPhase,
    persona: CoachPersona,
    language: SpeechLanguage,
    statusMessage: String,
    caption: String,
    rmsLevelFlow: StateFlow<Float>,
    partialTranscriptFlow: StateFlow<String>? = null,
    elapsedSeconds: Long,
    turnCount: Int,
    averageFluency: Int?,
    lastFeedback: TurnFeedback?,
    ttsSpeed: Float,
    turnPatienceMode: TurnPatienceMode,
    pendingUtterance: String,
    sendCountdownProgress: Float,
    activeUtteranceId: String?,
    onSpeakShadowNatural: (String) -> Unit,
    onSpeakShadowSlow: (String) -> Unit,
    onOpenShadowDrill: ((target: String, cue: String) -> Unit)? = null,
    onCycleSpeed: () -> Unit,
    onCyclePatience: () -> Unit,
    onDoneSpeaking: () -> Unit,
    onTapOrb: () -> Unit,
    onPauseMic: () -> Unit,
    onReplayLastReply: () -> Unit,
    onEndCall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val stage = FluentTheme.stage
    val accentColor by animateColorAsState(
        targetValue = when (phase) {
            LiveCallPhase.LISTENING -> FluentTheme.colors.recording
            LiveCallPhase.SPEAKING -> stage.accentCyan
            LiveCallPhase.THINKING -> stage.accentAmber
            LiveCallPhase.PAUSED -> stage.mutedSlate
            LiveCallPhase.OFF -> MaterialTheme.colorScheme.primary
        },
        animationSpec = tween(300),
        label = "live_accent",
    )

    val stageGradient = remember(stage) {
        Brush.verticalGradient(
            colors = listOf(stage.background, stage.backgroundDeep),
        )
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = stage.backgroundDeep,
        shadowElevation = 6.dp,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .background(stageGradient)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            // Top Telemetry Strip: LIVE badge + Timer + Turns + Fluency + Patience + Speed cycle
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = accentColor.copy(alpha = 0.22f),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(accentColor),
                        )
                        Text(
                            text = "${language.badge} ${language.shortCode}",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                            color = stage.onSurface,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = Color.White.copy(alpha = 0.08f),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = AppIcons.Timer,
                            contentDescription = null,
                            tint = stage.onSurfaceMuted,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = formatElapsed(elapsedSeconds),
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                            color = stage.onSurface,
                        )
                    }
                }

                if (turnCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = Color.White.copy(alpha = 0.08f),
                    ) {
                        Text(
                            text = if (averageFluency != null) "$turnCount · $averageFluency%" else "$turnCount turns",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                            color = stage.accentMint,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))

                // Inline Turn Patience Toggle (prevents AI from cutting you off!)
                Surface(
                    onClick = onCyclePatience,
                    shape = RoundedCornerShape(99.dp),
                    color = Color.White.copy(alpha = 0.12f),
                    modifier = Modifier.testTag("live_patience_chip"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    ) {
                        Icon(
                            imageVector = AppIcons.HourglassTop,
                            contentDescription = null,
                            tint = stage.accentAmber,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = turnPatienceMode.label,
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                            color = stage.onSurface,
                        )
                    }
                }

                // Inline Speech Speed Toggle
                Surface(
                    onClick = onCycleSpeed,
                    shape = RoundedCornerShape(99.dp),
                    color = Color.White.copy(alpha = 0.12f),
                    modifier = Modifier.testTag("live_speed_chip"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                    ) {
                        Icon(
                            imageVector = AppIcons.Speed,
                            contentDescription = null,
                            tint = stage.accentCyan,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = "${String.format(Locale.US, "%.2f", ttsSpeed).trimEnd('0').trimEnd('.')}×",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                            color = stage.onSurface,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Isolated Orb + Flanking Live Equalizer Bars
            LiveVoiceOrbRow(
                phase = phase,
                accentColor = accentColor,
                rmsLevelFlow = rmsLevelFlow,
                onTapOrb = onTapOrb,
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = "${persona.title} · $statusMessage",
                style = MaterialTheme.typography.labelMedium,
                color = accentColor,
                textAlign = TextAlign.Center,
            )

            LiveCaptionText(
                phase = phase,
                caption = caption,
                pendingUtterance = pendingUtterance,
                partialTranscriptFlow = partialTranscriptFlow,
            )

            if (sendCountdownProgress > 0f && phase == LiveCallPhase.LISTENING) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { sendCountdownProgress },
                    color = stage.accentAmber,
                    trackColor = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(99.dp)),
                )
            }

            // Live Micro-Coaching Recast & Accent Rhythm Pill
            val fb = lastFeedback
            if (fb != null && (fb.recast.isNotBlank() || fb.accentFocusWord.isNotBlank() || fb.shadowLine.isNotBlank())) {
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = stage.surface,
                    border = BorderStroke(1.dp, stage.accentCyan.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        if (fb.recast.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = AppIcons.AutoAwesome,
                                    contentDescription = null,
                                    tint = stage.accentMint,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = "${stringResource(R.string.coach_better_way)} \"${fb.recast}\"",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = stage.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = "${fb.score}%",
                                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                                    color = stage.accentMint,
                                )
                            }
                        }

                        if (fb.accentFocusWord.isNotBlank() || fb.intonationCue.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = AppIcons.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = stage.accentAmber,
                                    modifier = Modifier.size(14.dp),
                                )
                                val accentLine = buildString {
                                    if (fb.accentFocusWord.isNotBlank()) {
                                        append(fb.accentFocusWord)
                                        if (fb.stressGuide.isNotBlank()) {
                                            append(" · ${fb.stressGuide}")
                                        }
                                    }
                                    if (fb.intonationCue.isNotBlank()) {
                                        if (isNotEmpty()) append("  |  ")
                                        append(fb.intonationCue)
                                    }
                                }
                                Text(
                                    text = accentLine,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = stage.accentAmberSoft,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }

                        if (fb.shadowLine.isNotBlank()) {
                            val isNaturalPlaying = activeUtteranceId == "live_shadow_nat"
                            val isSlowPlaying = activeUtteranceId == "live_shadow_slow"
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "${stringResource(R.string.coach_shadow_prompt)} \"${fb.shadowLine}\"",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontStyle = FontStyle.Italic,
                                    ),
                                    color = stage.onSurfaceMuted,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                ) {
                                    Surface(
                                        onClick = { onSpeakShadowNatural(fb.shadowLine) },
                                        shape = RoundedCornerShape(99.dp),
                                        color = if (isNaturalPlaying) stage.accentCyan else Color.White.copy(alpha = 0.14f),
                                        modifier = Modifier.testTag("live_shadow_natural_button"),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        ) {
                                            Icon(
                                                imageVector = if (isNaturalPlaying) AppIcons.Stop else AppIcons.AutoMirroredVolumeUp,
                                                contentDescription = stringResource(R.string.coach_play_natural),
                                                tint = if (isNaturalPlaying) stage.onAccentDark else stage.onSurface,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                text = stringResource(R.string.coach_play_natural),
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                                color = if (isNaturalPlaying) stage.onAccentDark else stage.onSurface,
                                            )
                                        }
                                    }
                                    Surface(
                                        onClick = { onSpeakShadowSlow(fb.shadowLine) },
                                        shape = RoundedCornerShape(99.dp),
                                        color = if (isSlowPlaying) stage.accentAmber else Color.White.copy(alpha = 0.14f),
                                        modifier = Modifier.testTag("live_shadow_slow_button"),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        ) {
                                            Icon(
                                                imageVector = if (isSlowPlaying) AppIcons.Stop else AppIcons.Speed,
                                                contentDescription = stringResource(R.string.coach_play_slow_desc),
                                                tint = if (isSlowPlaying) stage.onAccentDark else stage.accentAmber,
                                                modifier = Modifier.size(14.dp),
                                            )
                                            Text(
                                                text = stringResource(R.string.coach_play_slow),
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                                color = if (isSlowPlaying) stage.onAccentDark else stage.onSurface,
                                            )
                                        }
                                    }
                                    if (onOpenShadowDrill != null) {
                                        val cue = listOfNotNull(
                                            fb.accentFocusWord.takeIf { it.isNotBlank() },
                                            fb.stressGuide.takeIf { it.isNotBlank() },
                                            fb.intonationCue.takeIf { it.isNotBlank() },
                                        ).joinToString(" · ")
                                        Surface(
                                            onClick = { onOpenShadowDrill(fb.shadowLine, cue) },
                                            shape = RoundedCornerShape(99.dp),
                                            color = stage.accentEmerald.copy(alpha = 0.30f),
                                            border = BorderStroke(1.dp, stage.accentMint.copy(alpha = 0.45f)),
                                            modifier = Modifier.testTag("live_shadow_drill_button"),
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                            ) {
                                                Icon(
                                                    imageVector = AppIcons.Mic,
                                                    contentDescription = stringResource(R.string.shadow_title),
                                                    tint = stage.accentMint,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                                Text(
                                                    text = stringResource(R.string.shadow_button_short),
                                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                                    color = stage.onSurface,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Action Controls: Pause/Replay + Primary Speak/Resume + End Live
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onReplayLastReply,
                    modifier = Modifier
                        .background(Color.White.copy(alpha = 0.10f), CircleShape)
                        .testTag("live_replay_button"),
                ) {
                    Icon(
                        imageVector = AppIcons.Replay,
                        contentDescription = stringResource(R.string.coach_replay_reply),
                        tint = stage.onSurface,
                        modifier = Modifier.size(20.dp),
                    )
                }

                if (phase == LiveCallPhase.LISTENING) {
                    IconButton(
                        onClick = onPauseMic,
                        modifier = Modifier
                            .background(Color.White.copy(alpha = 0.10f), CircleShape)
                            .testTag("live_pause_button"),
                    ) {
                        Icon(
                            imageVector = AppIcons.Pause,
                            contentDescription = stringResource(R.string.coach_pause_mic),
                            tint = stage.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }

                val hasPendingSpeech = pendingUtterance.isNotBlank() && phase == LiveCallPhase.LISTENING
                if (hasPendingSpeech) {
                    Button(
                        onClick = onDoneSpeaking,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = stage.accentEmerald,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(99.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("live_done_send_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.coach_done_speaking),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                } else {
                    OutlinedButton(
                        onClick = onTapOrb,
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.8f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = stage.onSurface),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("live_speak_button"),
                    ) {
                        Icon(
                            imageVector = AppIcons.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                if (phase == LiveCallPhase.PAUSED) R.string.coach_resume_listening
                                else R.string.coach_interrupt_speak,
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                IconButton(
                    onClick = onEndCall,
                    modifier = Modifier
                        .background(FluentTheme.colors.recording.copy(alpha = 0.90f), CircleShape)
                        .testTag("live_end_icon_button"),
                ) {
                    Icon(
                        imageVector = AppIcons.CallEnd,
                        contentDescription = stringResource(R.string.coach_end_live),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveCaptionText(
    phase: LiveCallPhase,
    caption: String,
    pendingUtterance: String,
    partialTranscriptFlow: StateFlow<String>?,
) {
    val displayCaption = if (phase == LiveCallPhase.LISTENING && partialTranscriptFlow != null) {
        val partialTranscript by partialTranscriptFlow.collectAsStateWithLifecycle()
        val pending = pendingUtterance.trim()
        val partial = partialTranscript.trim()
        when {
            pending.isBlank() -> partial
            partial.isBlank() || pending.equals(partial, ignoreCase = true) || pending.endsWith(partial, ignoreCase = true) -> pending
            else -> "$pending $partial"
        }
    } else {
        caption
    }

    if (displayCaption.isNotBlank()) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = displayCaption,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = FrauncesFamily,
                fontWeight = FontWeight.Normal,
            ),
            color = FluentTheme.stage.onSurface,
            textAlign = TextAlign.Center,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun LiveVoiceOrbRow(
    phase: LiveCallPhase,
    accentColor: Color,
    rmsLevelFlow: StateFlow<Float>,
    onTapOrb: () -> Unit,
) {
    val isActiveWave = phase == LiveCallPhase.LISTENING || phase == LiveCallPhase.SPEAKING
    val isThinking = phase == LiveCallPhase.THINKING

    val rmsLevel by rmsLevelFlow.collectAsStateWithLifecycle()
    val animatedRms by animateFloatAsState(
        targetValue = when (phase) {
            LiveCallPhase.LISTENING -> rmsLevel.coerceIn(0.14f, 1f)
            LiveCallPhase.SPEAKING -> 0.62f
            else -> 0.16f
        },
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 360f),
        label = "live_rms",
    )

    val pulse: Float
    val wavePhase: Float
    if (isActiveWave) {
        val waveTransition = rememberInfiniteTransition(label = "live_wave_anim")
        pulse = waveTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1500, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "live_pulse",
        ).value
        wavePhase = waveTransition.animateFloat(
            initialValue = 0f,
            targetValue = (Math.PI * 2).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(1000, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "live_wave_phase",
        ).value
    } else {
        pulse = 0f
        wavePhase = 0f
    }

    val sweepAngle = if (isThinking) {
        rememberInfiniteTransition(label = "live_spin_anim").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(1350, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "live_spin",
        ).value
    } else {
        0f
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = Modifier.fillMaxWidth(),
    ) {
        LiveSideBars(
            phase = phase,
            wavePhase = wavePhase,
            energy = animatedRms,
            accentColor = accentColor,
            mirror = false,
            modifier = Modifier
                .weight(1f)
                .height(34.dp),
        )

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onTapOrb)
                .testTag("live_voice_orb"),
        ) {
            Canvas(modifier = Modifier.size(72.dp)) {
                val centerRadius = size.minDimension * 0.34f
                if (isActiveWave) {
                    val r1 = centerRadius + (size.minDimension * 0.17f) * pulse * (0.7f + animatedRms * 0.45f)
                    drawCircle(
                        color = accentColor.copy(alpha = (1f - pulse) * 0.40f),
                        radius = r1.coerceAtMost(size.minDimension * 0.50f),
                    )
                    val p2 = (pulse + 0.5f) % 1f
                    val r2 = centerRadius + (size.minDimension * 0.17f) * p2 * (0.7f + animatedRms * 0.45f)
                    drawCircle(
                        color = accentColor.copy(alpha = (1f - p2) * 0.30f),
                        radius = r2.coerceAtMost(size.minDimension * 0.50f),
                    )
                } else if (isThinking) {
                    drawArc(
                        color = accentColor,
                        startAngle = sweepAngle,
                        sweepAngle = 115f,
                        useCenter = false,
                        style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
                    )
                }
                drawCircle(color = accentColor, radius = centerRadius)
            }

            Icon(
                imageVector = when (phase) {
                    LiveCallPhase.LISTENING -> AppIcons.Mic
                    LiveCallPhase.SPEAKING -> AppIcons.AutoMirroredVolumeUp
                    LiveCallPhase.THINKING -> AppIcons.GraphicEq
                    LiveCallPhase.PAUSED -> AppIcons.Mic
                    LiveCallPhase.OFF -> AppIcons.Mic
                },
                contentDescription = stringResource(R.string.coach_interrupt_speak),
                tint = FluentTheme.stage.onAccentDark,
                modifier = Modifier.size(22.dp),
            )
        }

        LiveSideBars(
            phase = phase,
            wavePhase = wavePhase,
            energy = animatedRms,
            accentColor = accentColor,
            mirror = true,
            modifier = Modifier
                .weight(1f)
                .height(34.dp),
        )
    }
}

@Composable
private fun LiveSideBars(
    phase: LiveCallPhase,
    wavePhase: Float,
    energy: Float,
    accentColor: Color,
    mirror: Boolean,
    modifier: Modifier = Modifier,
) {
    val active = phase == LiveCallPhase.LISTENING || phase == LiveCallPhase.SPEAKING
    Canvas(modifier = modifier.padding(horizontal = 8.dp)) {
        val barCount = 8
        val gap = 4.dp.toPx()
        val barWidth = ((size.width - gap * (barCount - 1)) / barCount).coerceAtLeast(2.dp.toPx())
        val centerY = size.height / 2f

        for (i in 0 until barCount) {
            val idx = if (mirror) i else (barCount - 1 - i)
            val falloff = 1f - (idx.toFloat() / barCount) * 0.7f
            val hFactor = if (active) {
                val wave = ((sin(wavePhase + idx * 0.75f) + 1f) * 0.5f)
                (0.18f + 0.78f * wave * energy * falloff).coerceIn(0.14f, 0.96f)
            } else {
                0.14f
            }
            val barHeight = size.height * hFactor
            val x = i * (barWidth + gap)
            drawRoundRect(
                color = accentColor.copy(alpha = if (active) 0.35f + 0.55f * falloff else 0.2f),
                topLeft = Offset(x, centerY - barHeight / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

@Composable
fun TurnFeedbackBadge(
    feedback: TurnFeedback,
    activeUtteranceId: String? = null,
    utterancePrefix: String = "fb",
    onSpeakShadowNatural: ((String, String) -> Unit)? = null,
    onSpeakShadowSlow: ((String, String) -> Unit)? = null,
    onOpenShadowDrill: ((target: String, cue: String) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val (bg, fg) = when {
        feedback.score >= 88 -> FluentTheme.colors.successContainer to FluentTheme.colors.onSuccessContainer
        feedback.score >= 70 -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        else -> FluentTheme.colors.warningContainer to FluentTheme.colors.onWarningContainer
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = bg.copy(alpha = 0.8f),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                if (feedback.score >= 88) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(13.dp),
                    )
                }
                Text(
                    text = "${feedback.score}% fluent",
                    style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                    color = fg,
                )
            }
            if (feedback.recast.isNotBlank()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "→ ${feedback.recast}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontStyle = FontStyle.Italic,
                    ),
                    color = fg,
                )
            }
            if (feedback.tip.isNotBlank()) {
                Text(
                    text = feedback.tip,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = fg.copy(alpha = 0.88f),
                )
            }
            if (feedback.accentFocusWord.isNotBlank() || feedback.intonationCue.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.RecordVoiceOver,
                        contentDescription = null,
                        tint = fg,
                        modifier = Modifier.size(12.dp),
                    )
                    val accentText = buildString {
                        append(stringResource(R.string.coach_accent_focus))
                        append(": ")
                        if (feedback.accentFocusWord.isNotBlank()) {
                            append(feedback.accentFocusWord)
                            if (feedback.stressGuide.isNotBlank()) append(" (${feedback.stressGuide})")
                        }
                        if (feedback.intonationCue.isNotBlank()) {
                            if (feedback.accentFocusWord.isNotBlank()) append(" · ")
                            append(feedback.intonationCue)
                        }
                    }
                    Text(
                        text = accentText,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = fg.copy(alpha = 0.92f),
                    )
                }
            }
            if (feedback.shadowLine.isNotBlank() && onSpeakShadowNatural != null && onSpeakShadowSlow != null) {
                val natId = "${utterancePrefix}_nat"
                val slowId = "${utterancePrefix}_slow"
                val natActive = activeUtteranceId == natId
                val slowActive = activeUtteranceId == slowId
                Spacer(modifier = Modifier.height(6.dp))
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "\"${feedback.shadowLine}\"",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            fontStyle = FontStyle.Italic,
                        ),
                        color = fg,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        Surface(
                            onClick = { onSpeakShadowNatural(feedback.shadowLine, natId) },
                            shape = RoundedCornerShape(99.dp),
                            color = if (natActive) fg.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Icon(
                                    imageVector = if (natActive) AppIcons.Stop else AppIcons.AutoMirroredVolumeUp,
                                    contentDescription = stringResource(R.string.coach_play_natural),
                                    tint = fg,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = stringResource(R.string.listen_content_desc),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = fg,
                                )
                            }
                        }
                        Surface(
                            onClick = { onSpeakShadowSlow(feedback.shadowLine, slowId) },
                            shape = RoundedCornerShape(99.dp),
                            color = if (slowActive) fg.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface.copy(alpha = 0.55f),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            ) {
                                Icon(
                                    imageVector = if (slowActive) AppIcons.Stop else AppIcons.Speed,
                                    contentDescription = stringResource(R.string.coach_play_slow_desc),
                                    tint = fg,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = stringResource(R.string.coach_play_slow),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = fg,
                                )
                            }
                        }
                        if (onOpenShadowDrill != null) {
                            val cue = listOfNotNull(
                                feedback.accentFocusWord.takeIf { it.isNotBlank() },
                                feedback.stressGuide.takeIf { it.isNotBlank() },
                                feedback.intonationCue.takeIf { it.isNotBlank() },
                            ).joinToString(" · ")
                            Surface(
                                onClick = { onOpenShadowDrill(feedback.shadowLine, cue) },
                                shape = RoundedCornerShape(99.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                ) {
                                    Icon(
                                        imageVector = AppIcons.Mic,
                                        contentDescription = stringResource(R.string.shadow_title),
                                        tint = fg,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.shadow_button_short),
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = fg,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SuggestedRepliesStrip(
    suggestions: List<String>,
    onSelectSuggestion: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (suggestions.isEmpty()) return
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp),
    ) {
        Text(
            text = stringResource(R.string.coach_suggested_replies),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 2.dp, bottom = 4.dp),
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            suggestions.forEach { reply ->
                Surface(
                    onClick = { onSelectSuggestion(reply) },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                ) {
                    Text(
                        text = reply,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveSessionSummarySheet(
    summary: LiveSessionSummary,
    onContinueChatting: () -> Unit,
    onStartNewSession: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onContinueChatting,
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
            Text(
                text = stringResource(R.string.coach_session_summary_title),
                style = MaterialTheme.typography.headlineMedium.copy(fontFamily = FrauncesFamily),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${summary.language.badge} ${summary.language.displayName} · ${summary.scenarioLabel}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(16.dp))

            // 4-Stat Grid
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                SummaryStatCard(
                    label = stringResource(R.string.coach_summary_turns),
                    value = "${summary.totalTurns}",
                    modifier = Modifier.weight(1f),
                )
                SummaryStatCard(
                    label = stringResource(R.string.coach_summary_fluency),
                    value = summary.averageFluency?.let { "$it%" } ?: "—",
                    highlight = true,
                    modifier = Modifier.weight(1f),
                )
                SummaryStatCard(
                    label = stringResource(R.string.coach_summary_words),
                    value = "${summary.wordsSpoken}",
                    modifier = Modifier.weight(1f),
                )
                SummaryStatCard(
                    label = stringResource(R.string.coach_summary_time),
                    value = formatElapsed(summary.durationSeconds),
                    modifier = Modifier.weight(1f),
                )
            }

            if (summary.highlights.isNotEmpty()) {
                Spacer(modifier = Modifier.height(20.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.coach_summary_highlights),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                summary.highlights.forEach { (original, better) ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = original,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    textDecoration = TextDecoration.LineThrough,
                                ),
                                color = FluentTheme.colors.recording,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = FluentTheme.colors.success,
                                    modifier = Modifier.size(14.dp),
                                )
                                Text(
                                    text = better,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = FluentTheme.colors.success,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                OutlinedButton(
                    onClick = onContinueChatting,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                ) {
                    Text(
                        text = stringResource(R.string.coach_summary_continue),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Button(
                    onClick = onStartNewSession,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                ) {
                    Text(
                        text = stringResource(R.string.coach_summary_new),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun SummaryStatCard(
    label: String,
    value: String,
    highlight: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (highlight) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = if (highlight) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = if (highlight) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}
