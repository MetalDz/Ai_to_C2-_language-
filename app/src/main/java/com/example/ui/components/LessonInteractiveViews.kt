package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.GrammarFillExercise
import com.example.model.GrammarRuleCard
import com.example.model.ListeningQuizItem
import com.example.model.WeakSoundRecord
import com.example.ui.theme.FluentTheme
import com.example.ui.theme.JetBrainsMonoFamily

@Composable
fun GrammarRuleBannerCard(
    rule: GrammarRuleCard,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = AppIcons.School,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = rule.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            if (rule.pattern.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                ) {
                    Text(
                        text = rule.pattern,
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFamily),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
            }
            if (rule.explanation.isNotBlank()) {
                Text(
                    text = rule.explanation,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (rule.correctExample.isNotBlank() || rule.commonMistake.isNotBlank()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (rule.correctExample.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = FluentTheme.colors.successContainer.copy(alpha = 0.7f),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = "✓ ${rule.correctExample}",
                                style = MaterialTheme.typography.labelSmall,
                                color = FluentTheme.colors.onSuccessContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            )
                        }
                    }
                    if (rule.commonMistake.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = "✕ ${rule.commonMistake}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GrammarExerciseStepCard(
    exercises: List<GrammarFillExercise>,
    onPracticeSpoken: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (exercises.isEmpty()) return
    var index by remember(exercises) { mutableIntStateOf(0) }
    val selectedByIdx = remember(exercises) { mutableStateMapOf<Int, String>() }
    val current = exercises.getOrNull(index) ?: return
    val chosen = selectedByIdx[index]
    val isCorrect = chosen != null && chosen.equals(current.correctOption, ignoreCase = true)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "GRAMMAR CHECK · ${index + 1}/${exercises.size}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    exercises.indices.forEach { i ->
                        val answered = selectedByIdx[i]
                        val dotColor = when {
                            i == index -> MaterialTheme.colorScheme.primary
                            answered != null && answered.equals(exercises[i].correctOption, ignoreCase = true) ->
                                FluentTheme.colors.success
                            answered != null -> MaterialTheme.colorScheme.error
                            else -> MaterialTheme.colorScheme.outlineVariant
                        }
                        Surface(
                            shape = CircleShape,
                            color = dotColor,
                            modifier = Modifier.size(10.dp),
                        ) {}
                    }
                }
            }

            Text(
                text = current.prompt,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            val renderedSentence = if (chosen != null) {
                current.blankSentence.replace("___", chosen)
            } else {
                current.blankSentence
            }
            Text(
                text = renderedSentence,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                current.options.forEach { option ->
                    val isPicked = chosen == option
                    FilterChip(
                        selected = isPicked,
                        onClick = { selectedByIdx[index] = option },
                        label = {
                            Text(
                                text = option,
                                style = MaterialTheme.typography.labelLarge,
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("grammar_opt_${index}_${option.lowercase()}"),
                    )
                }
            }

            AnimatedVisibility(visible = chosen != null) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isCorrect) {
                            FluentTheme.colors.successContainer.copy(alpha = 0.7f)
                        } else {
                            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.padding(10.dp),
                        ) {
                            Text(
                                text = if (isCorrect) "Nice! Exact match." else "Answer: ${current.correctOption}",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (isCorrect) {
                                    FluentTheme.colors.onSuccessContainer
                                } else {
                                    MaterialTheme.colorScheme.onErrorContainer
                                },
                            )
                            if (current.explanation.isNotBlank()) {
                                Text(
                                    text = current.explanation,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isCorrect) {
                                        FluentTheme.colors.onSuccessContainer
                                    } else {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    },
                                )
                            }
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedButton(
                            onClick = { onPracticeSpoken(current.spokenTarget) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("grammar_listen_target"),
                        ) {
                            Icon(
                                imageVector = AppIcons.AutoMirroredVolumeUp,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Hear it", maxLines = 1)
                        }
                        if (index < exercises.lastIndex) {
                            Button(
                                onClick = { index += 1 },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("grammar_next_exercise"),
                            ) {
                                Text("Next", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ListeningQuizStepCard(
    items: List<ListeningQuizItem>,
    activeUtteranceId: String?,
    onPlayText: (text: String, utteranceId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    var index by remember(items) { mutableIntStateOf(0) }
    val answers = remember(items) { mutableStateMapOf<Int, Boolean>() } // true = picked A, false = picked B
    val current = items.getOrNull(index) ?: return
    val mysteryText = if (current.targetIsA) current.audioTextA else current.audioTextB
    val mysteryId = "listen_mystery_${current.id}"
    val playAId = "listen_a_${current.id}"
    val playBId = "listen_b_${current.id}"
    val pickedA = answers[index]
    val answered = pickedA != null
    val correct = answered && pickedA == current.targetIsA
    val scoreSoFar = answers.entries.count { (i, picked) -> items.getOrNull(i)?.targetIsA == picked }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "EAR TRAINING · ${index + 1}/${items.size}",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = "$scoreSoFar/${answers.size} right",
                    style = MaterialTheme.typography.labelSmall,
                    color = FluentTheme.colors.success,
                )
            }

            Text(
                text = current.focusContrast,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.secondary,
            )

            Text(
                text = current.promptLabel,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )

            Button(
                onClick = { onPlayText(mysteryText, mysteryId) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("listening_play_mystery"),
            ) {
                Icon(
                    imageVector = if (activeUtteranceId == mysteryId) AppIcons.Stop else AppIcons.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (activeUtteranceId == mysteryId) "Stop Mystery Clip" else "Play Mystery Sound",
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                val pickAColor = when {
                    !answered -> MaterialTheme.colorScheme.surface
                    pickedA == true && current.targetIsA -> FluentTheme.colors.successContainer
                    pickedA == true && !current.targetIsA -> MaterialTheme.colorScheme.errorContainer
                    current.targetIsA -> FluentTheme.colors.successContainer.copy(alpha = 0.55f)
                    else -> MaterialTheme.colorScheme.surface
                }
                val pickBColor = when {
                    !answered -> MaterialTheme.colorScheme.surface
                    pickedA == false && !current.targetIsA -> FluentTheme.colors.successContainer
                    pickedA == false && current.targetIsA -> MaterialTheme.colorScheme.errorContainer
                    !current.targetIsA -> FluentTheme.colors.successContainer.copy(alpha = 0.55f)
                    else -> MaterialTheme.colorScheme.surface
                }

                Surface(
                    onClick = { answers[index] = true },
                    shape = RoundedCornerShape(14.dp),
                    color = pickAColor,
                    border = BorderStroke(
                        width = if (pickedA == true) 1.5.dp else 1.dp,
                        color = if (pickedA == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("listening_choice_a"),
                ) {
                    Text(
                        text = current.optionALabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp),
                    )
                }

                Surface(
                    onClick = { answers[index] = false },
                    shape = RoundedCornerShape(14.dp),
                    color = pickBColor,
                    border = BorderStroke(
                        width = if (pickedA == false) 1.5.dp else 1.dp,
                        color = if (pickedA == false) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .testTag("listening_choice_b"),
                ) {
                    Text(
                        text = current.optionBLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            AnimatedVisibility(visible = answered) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (correct) "Sharp ear! ${current.explanation}" else "Good try — ${current.explanation}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (correct) FluentTheme.colors.onSuccessContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedButton(
                            onClick = { onPlayText(current.audioTextA, playAId) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                        ) {
                            Text("Hear A", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onPlayText(current.audioTextB, playBId) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp),
                        ) {
                            Text("Hear B", maxLines = 1)
                        }
                        if (index < items.lastIndex) {
                            Button(
                                onClick = { index += 1 },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("listening_next_quiz"),
                            ) {
                                Text("Next", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PitchRhythmContourChart(
    targetContour: List<Int>,
    spokenContour: List<Int>,
    modifier: Modifier = Modifier,
) {
    if (targetContour.size < 2 && spokenContour.size < 2) return
    val modelColor = MaterialTheme.colorScheme.outline
    val userColor = MaterialTheme.colorScheme.primary
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "Pitch & Rhythm Contour",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    LegendDot(color = modelColor, label = "Model")
                    LegendDot(color = userColor, label = "You")
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .drawWithCache {
                        val h = size.height
                        val w = size.width
                        val padV = 8.dp.toPx()
                        val usableH = (h - padV * 2f).coerceAtLeast(1f)
                        val gridStroke = 1.dp.toPx()
                        val dotRadius = 3.dp.toPx()
                        val modelStroke = Stroke(
                            width = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
                        )
                        val userStroke = Stroke(
                            width = 3.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                        )

                        fun buildSmooth(points: List<Int>): Pair<Path, List<Offset>> {
                            val path = Path()
                            if (points.size < 2) return path to emptyList()
                            val stepX = w / (points.size - 1).coerceAtLeast(1)
                            val coords = points.mapIndexed { idx, value ->
                                val norm = ((value.coerceIn(10, 100) - 10) / 90f)
                                Offset(x = idx * stepX, y = padV + usableH * (1f - norm))
                            }
                            path.moveTo(coords.first().x, coords.first().y)
                            for (i in 0 until coords.lastIndex) {
                                val p0 = coords[i]
                                val p1 = coords[i + 1]
                                val midX = (p0.x + p1.x) / 2f
                                path.cubicTo(midX, p0.y, midX, p1.y, p1.x, p1.y)
                            }
                            return path to coords
                        }

                        val targetPath = if (targetContour.size >= 2) buildSmooth(targetContour).first else null
                        val spokenData = if (spokenContour.size >= 2) buildSmooth(spokenContour) else null

                        onDrawBehind {
                            drawLine(
                                color = gridColor,
                                start = Offset(0f, h / 2f),
                                end = Offset(w, h / 2f),
                                strokeWidth = gridStroke,
                            )
                            if (targetPath != null) {
                                drawPath(
                                    path = targetPath,
                                    color = modelColor,
                                    style = modelStroke,
                                )
                            }
                            if (spokenData != null) {
                                drawPath(
                                    path = spokenData.first,
                                    color = userColor,
                                    style = userStroke,
                                )
                                spokenData.second.forEach { pt ->
                                    drawCircle(
                                        color = userColor,
                                        radius = dotRadius,
                                        center = pt,
                                    )
                                }
                            }
                        }
                    },
            )
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Surface(shape = CircleShape, color = color, modifier = Modifier.size(7.dp)) {}
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun WeakSoundQueueCard(
    weakSounds: List<WeakSoundRecord>,
    onDrillSound: (WeakSoundRecord) -> Unit,
    onDismissSound: (WeakSoundRecord) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (weakSounds.isEmpty()) return
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = FluentTheme.colors.warningContainer.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, FluentTheme.colors.warning.copy(alpha = 0.35f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = AppIcons.AutoAwesome,
                    contentDescription = null,
                    tint = FluentTheme.colors.onWarningContainer,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Fix My Accent (${weakSounds.size})",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = FluentTheme.colors.onWarningContainer,
                    modifier = Modifier.weight(1f),
                )
            }
            weakSounds.take(4).forEach { record ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${record.soundLabel} · ${record.bestScore}%",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (record.tip.isNotBlank()) {
                                Text(
                                    text = record.tip,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { onDrillSound(record) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("weak_sound_drill_${record.id}"),
                        ) {
                            Text("Drill", maxLines = 1)
                        }
                        IconButton(onClick = { onDismissSound(record) }) {
                            Icon(
                                imageVector = AppIcons.Close,
                                contentDescription = "Dismiss sound",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}
