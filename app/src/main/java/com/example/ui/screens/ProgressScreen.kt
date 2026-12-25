package com.example.ui.screens

import com.example.ui.components.AppIcons
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DailyTrendPoint
import com.example.model.ProgressSnapshot
import com.example.ui.theme.FluentTheme
import com.example.ui.theme.FrauncesFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProgressScreen(
    snapshot: ProgressSnapshot,
    onReviewFlashcards: () -> Unit,
    onPracticeInCoach: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val stage = FluentTheme.stage
    val goalProgress by animateFloatAsState(
        targetValue = (snapshot.todayMinutes.toFloat() / snapshot.dailyGoalMinutes.coerceAtLeast(1)).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 700),
        label = "goal_ring",
    )

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
        ) {
            item(key = "progress_header") {
                Text(
                    text = stringResource(R.string.progress_title),
                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = FrauncesFamily),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            // Hero Streak + Daily Goal Ring card
            item(key = "streak_goal_card") {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = stage.background,
                    shadowElevation = 3.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.padding(18.dp),
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(96.dp),
                        ) {
                            Canvas(modifier = Modifier.size(96.dp)) {
                                val stroke = 10.dp.toPx()
                                val inset = stroke / 2f
                                val arcSize = Size(size.width - stroke, size.height - stroke)
                                drawArc(
                                    color = Color.White.copy(alpha = 0.16f),
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                                )
                                drawArc(
                                    color = stage.accentCyan,
                                    startAngle = -90f,
                                    sweepAngle = 360f * goalProgress,
                                    useCenter = false,
                                    topLeft = Offset(inset, inset),
                                    size = arcSize,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "${snapshot.todayMinutes}m",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = stage.onSurface,
                                )
                                Text(
                                    text = "/ ${snapshot.dailyGoalMinutes}m",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = stage.onSurfaceMuted,
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = AppIcons.LocalFireDepartment,
                                    contentDescription = null,
                                    tint = stage.accentAmber,
                                    modifier = Modifier.size(22.dp),
                                )
                                Text(
                                    text = if (snapshot.currentStreakDays > 0) {
                                        stringResource(R.string.progress_streak_days, snapshot.currentStreakDays)
                                    } else {
                                        stringResource(R.string.progress_streak_start)
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = stage.onSurface,
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = buildString {
                                    append(stringResource(R.string.progress_best_streak, snapshot.bestStreakDays))
                                    if (snapshot.todayMinutes >= snapshot.dailyGoalMinutes) {
                                        append(" · ")
                                        append(stringResource(R.string.progress_goal_done))
                                    }
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = stage.onSurfaceMuted,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = Color.White.copy(alpha = 0.14f),
                                ) {
                                    Text(
                                        text = stringResource(R.string.progress_cards_due, snapshot.dueFlashcardsCount),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = stage.accentAmberSoft,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = Color.White.copy(alpha = 0.14f),
                                ) {
                                    Text(
                                        text = stringResource(R.string.progress_cards_mastered, snapshot.masteredFlashcardsCount),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = stage.accentMint,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Quick Actions
            item(key = "progress_actions") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Button(
                        onClick = onReviewFlashcards,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("progress_review_cards_btn"),
                    ) {
                        Icon(AppIcons.Style, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.progress_review_cards), maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onPracticeInCoach,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("progress_practice_coach_btn"),
                    ) {
                        Icon(AppIcons.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.progress_practice_coach), maxLines = 1)
                    }
                }
            }

            // KPI row
            item(key = "kpi_row") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    ProgressKpiTile(
                        label = stringResource(R.string.progress_kpi_turns),
                        value = snapshot.totalTurns.toString(),
                        modifier = Modifier.weight(1f),
                    )
                    ProgressKpiTile(
                        label = stringResource(R.string.progress_kpi_fluency),
                        value = snapshot.averageFluency?.let { "$it%" } ?: "—",
                        modifier = Modifier.weight(1f),
                    )
                    ProgressKpiTile(
                        label = stringResource(R.string.progress_kpi_words),
                        value = snapshot.totalWords.toString(),
                        modifier = Modifier.weight(1f),
                    )
                    ProgressKpiTile(
                        label = stringResource(R.string.progress_kpi_minutes),
                        value = snapshot.totalMinutes.toString(),
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // 7-day fluency chart
            item(key = "trend_chart") {
                ElevatedCard(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.progress_trend_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        val hasScores = snapshot.trendPoints.any { it.avgFluency != null }
                        if (!hasScores) {
                            Text(
                                text = stringResource(R.string.progress_trend_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            FluencyTrendChart(points = snapshot.trendPoints)
                        }
                    }
                }
            }

            // Recurring weak spots
            item(key = "weak_spots") {
                ElevatedCard(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = stringResource(R.string.progress_weak_spots_title),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        if (snapshot.weakSpots.isEmpty()) {
                            Text(
                                text = stringResource(R.string.progress_weak_spots_empty),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                snapshot.weakSpots.forEach { spot ->
                                    val isAccent = spot.kind == "accent"
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.padding(12.dp),
                                        ) {
                                            Icon(
                                                imageVector = if (isAccent) AppIcons.RecordVoiceOver else AppIcons.AutoAwesome,
                                                contentDescription = null,
                                                tint = if (isAccent) FluentTheme.colors.warning else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp),
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = "${spot.label} · ${stringResource(if (isAccent) R.string.progress_weak_spot_accent else R.string.progress_weak_spot_category)}",
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                )
                                                if (spot.examplePhrase.isNotBlank()) {
                                                    Text(
                                                        text = spot.examplePhrase,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                    )
                                                }
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(99.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                            ) {
                                                Text(
                                                    text = "${spot.count}×",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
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

            // Language Breakdown
            if (snapshot.languageBreakdown.isNotEmpty()) {
                item(key = "language_breakdown") {
                    val maxCount = snapshot.languageBreakdown.maxOf { it.sessionCount }.coerceAtLeast(1)
                    ElevatedCard(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(16.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.progress_languages_title),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            snapshot.languageBreakdown.forEach { item ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = "${item.language.badge} ${item.language.displayName}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Text(
                                            text = buildString {
                                                append("${item.sessionCount}")
                                                item.avgFluency?.let { append(" · $it%") }
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { item.sessionCount.toFloat() / maxCount },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(99.dp)),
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
private fun ProgressKpiTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp),
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun FluencyTrendChart(
    points: List<DailyTrendPoint>,
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val dotHaloColor = MaterialTheme.colorScheme.surfaceContainerLowest
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    val fillBrush = remember(lineColor) {
        Brush.verticalGradient(
            colors = listOf(
                lineColor.copy(alpha = 0.25f),
                lineColor.copy(alpha = 0.02f),
            ),
        )
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp),
        ) {
            val topPad = 14.dp.toPx()
            val bottomPad = 14.dp.toPx()
            val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)
            val stepX = if (points.size > 1) size.width / (points.size - 1) else size.width

            // Horizontal reference lines (50%, 75%, 100%)
            listOf(0f, 0.5f, 1f).forEach { frac ->
                val y = topPad + chartH * frac
                drawLine(
                    color = gridColor,
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.dp.toPx(),
                )
            }

            val coords = points.mapIndexedNotNull { idx, pt ->
                val score = pt.avgFluency ?: return@mapIndexedNotNull null
                val x = idx * stepX
                val norm = ((score - 40f) / 60f).coerceIn(0f, 1f)
                val y = topPad + chartH * (1f - norm)
                Offset(x, y)
            }

            if (coords.size >= 2) {
                val fillPath = Path().apply {
                    moveTo(coords.first().x, size.height - bottomPad)
                    coords.forEach { lineTo(it.x, it.y) }
                    lineTo(coords.last().x, size.height - bottomPad)
                    close()
                }
                drawPath(path = fillPath, brush = fillBrush)

                val linePath = Path().apply {
                    moveTo(coords.first().x, coords.first().y)
                    for (i in 1 until coords.size) {
                        lineTo(coords[i].x, coords[i].y)
                    }
                }
                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            coords.forEach { c ->
                drawCircle(color = dotHaloColor, radius = 5.5.dp.toPx(), center = c)
                drawCircle(color = lineColor, radius = 3.5.dp.toPx(), center = c)
            }
        }

        Spacer(modifier = Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            points.forEach { pt ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = pt.avgFluency?.let { "$it%" } ?: "—",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (pt.avgFluency != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.outline,
                    )
                    Text(
                        text = pt.dayLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
