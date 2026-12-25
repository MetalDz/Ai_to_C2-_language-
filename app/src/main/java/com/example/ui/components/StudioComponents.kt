package com.example.ui.components

import com.example.ui.components.AppIcons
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.GrammarCorrection
import com.example.model.SpeechLanguage
import com.example.model.TranslationResult
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.FluentTheme
import com.example.ui.theme.FrauncesFamily
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.sin

@Composable
fun FluentBrandWordmark(modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val accent = MaterialTheme.colorScheme.secondary
    val ink = MaterialTheme.colorScheme.onSurface

    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = primary, fontWeight = FontWeight.Bold)) {
                append(stringResource(R.string.brand_ai))
            }
            withStyle(SpanStyle(color = accent, fontWeight = FontWeight.Bold)) {
                append(stringResource(R.string.brand_slash))
            }
            withStyle(
                SpanStyle(
                    color = ink,
                    fontFamily = FrauncesFamily,
                    fontWeight = FontWeight.Medium,
                    fontStyle = FontStyle.Italic,
                ),
            ) {
                append(stringResource(R.string.brand_human))
            }
        },
        style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp),
        modifier = modifier,
    )
}

@Composable
fun VoiceRecordButton(
    isListening: Boolean,
    isProcessing: Boolean,
    rmsLevelFlow: StateFlow<Float>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor by animateColorAsState(
        targetValue = when {
            isListening -> FluentTheme.colors.recording
            isProcessing -> MaterialTheme.colorScheme.primaryContainer
            else -> MaterialTheme.colorScheme.primary
        },
        animationSpec = tween(220),
        label = "mic_color",
    )

    val contentColor by animateColorAsState(
        targetValue = when {
            isListening -> Color.White
            isProcessing -> MaterialTheme.colorScheme.onPrimaryContainer
            else -> MaterialTheme.colorScheme.onPrimary
        },
        animationSpec = tween(220),
        label = "mic_icon_color",
    )

    val desc = when {
        isListening -> stringResource(R.string.mic_listening)
        isProcessing -> stringResource(R.string.mic_processing)
        else -> stringResource(R.string.mic_tap_to_speak)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(64.dp)
            .semantics { contentDescription = desc },
    ) {
        if (isListening) {
            ListeningPulseHalo(
                rmsLevelFlow = rmsLevelFlow,
                haloColor = FluentTheme.colors.recording,
            )
        }

        Surface(
            shape = CircleShape,
            color = containerColor,
            contentColor = contentColor,
            shadowElevation = if (isListening) 6.dp else 3.dp,
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .clickable(
                    enabled = !isProcessing,
                    role = Role.Button,
                    onClick = onClick,
                )
                .testTag("mic_record_button"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = when {
                        isListening -> AppIcons.Stop
                        isProcessing -> AppIcons.GraphicEq
                        else -> AppIcons.Mic
                    },
                    contentDescription = null,
                    modifier = Modifier.size(26.dp),
                )
            }
        }
    }
}

@Composable
private fun ListeningPulseHalo(
    rmsLevelFlow: StateFlow<Float>,
    haloColor: Color,
) {
    val rmsLevel by rmsLevelFlow.collectAsStateWithLifecycle()
    val animatedRms by animateFloatAsState(
        targetValue = rmsLevel.coerceIn(0.08f, 1f),
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "rms_anim",
    )
    val infiniteTransition = rememberInfiniteTransition(label = "mic_pulse")
    val pulsePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulse_phase",
    )
    Canvas(modifier = Modifier.size(64.dp)) {
        val baseRadius = size.minDimension * 0.44f
        val maxExpand = size.minDimension * 0.16f + (animatedRms * 10.dp.toPx())
        val radius1 = baseRadius + pulsePhase * maxExpand
        val alpha1 = (1f - pulsePhase) * 0.35f
        drawCircle(
            color = haloColor.copy(alpha = alpha1),
            radius = radius1.coerceAtMost(size.minDimension * 0.56f),
        )
    }
}

@Composable
fun LiveWaveformStrip(
    rmsLevelFlow: StateFlow<Float>,
    modifier: Modifier = Modifier,
    barColor: Color = FluentTheme.colors.recording,
) {
    val rmsLevel by rmsLevelFlow.collectAsStateWithLifecycle()
    val infiniteTransition = rememberInfiniteTransition(label = "wave_strip")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "wave_phase",
    )

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(28.dp),
    ) {
        val barCount = 24
        val gap = 4.dp.toPx()
        val barWidth = (size.width - gap * (barCount - 1)) / barCount
        val centerY = size.height / 2f
        val energy = 0.25f + (rmsLevel.coerceIn(0f, 1f) * 0.75f)

        for (i in 0 until barCount) {
            val x = i * (barWidth + gap)
            val norm = i.toFloat() / barCount
            val envelope = sin(norm * Math.PI).toFloat()
            val wave = ((sin(phase + i * 0.55f) + 1f) * 0.5f)
            val barHeight = (size.height * (0.16f + 0.76f * envelope * wave * energy))
                .coerceIn(4.dp.toPx(), size.height)
            drawRoundRect(
                color = barColor.copy(alpha = 0.45f + 0.55f * envelope),
                topLeft = Offset(x, centerY - barHeight / 2f),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

@Composable
fun FluencyScoreBadge(
    score: Int,
    modifier: Modifier = Modifier,
) {
    val (bg, fg) = when {
        score >= 90 -> FluentTheme.colors.successContainer to FluentTheme.colors.onSuccessContainer
        score >= 70 -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        else -> FluentTheme.colors.warningContainer to FluentTheme.colors.onWarningContainer
    }
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = bg,
        modifier = modifier,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            if (score >= 90) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(13.dp),
                )
            }
            Text(
                text = stringResource(R.string.result_fluency_score, score),
                style = MaterialTheme.typography.labelMedium,
                color = fg,
            )
        }
    }
}

@Composable
fun CorrectionDiffRow(
    correction: GrammarCorrection,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = correction.category.uppercase(),
                        style = MaterialTheme.typography.labelMedium.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = correction.original,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            textDecoration = TextDecoration.LineThrough,
                        ),
                        color = FluentTheme.colors.recording,
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = correction.corrected,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = FluentTheme.colors.success,
                    )
                }
            }
            if (correction.explanation.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = correction.explanation,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun TranslationCard(
    translation: TranslationResult,
    isSpeaking: Boolean,
    onListen: () -> Unit,
    onCopy: () -> Unit,
    onPracticeBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val lang = SpeechLanguage.fromCode(translation.languageCode)
    val accentBrush = Brush.horizontalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
            Color.Transparent,
        ),
    )

    ElevatedCard(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(accentBrush)
                .padding(start = 16.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(text = lang.badge, fontSize = 18.sp)
                    Column {
                        Text(
                            text = translation.languageName.ifBlank { lang.displayName },
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        if (translation.toneNote.isNotBlank()) {
                            Text(
                                text = translation.toneNote,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onListen,
                    modifier = Modifier.testTag("tts_button_${lang.shortCode.lowercase()}"),
                ) {
                    Icon(
                        imageVector = if (isSpeaking) AppIcons.Stop else AppIcons.AutoMirroredVolumeUp,
                        contentDescription = stringResource(R.string.listen_content_desc),
                        tint = if (isSpeaking) FluentTheme.colors.recording else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }

                IconButton(onClick = onCopy) {
                    Icon(
                        imageVector = AppIcons.ContentCopy,
                        contentDescription = stringResource(R.string.copy_content_desc),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }

                if (onPracticeBack != null) {
                    IconButton(onClick = onPracticeBack) {
                        Icon(
                            imageVector = AppIcons.SwapHoriz,
                            contentDescription = stringResource(R.string.swap_language_content_desc),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = translation.text,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 19.sp,
                    lineHeight = 27.sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(end = 10.dp),
            )

            if (translation.phoneticGuide.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = translation.phoneticGuide,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontSize = 12.sp,
                        letterSpacing = 0.2.sp,
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(end = 10.dp),
                )
            }
        }
    }
}
