package com.example.ui.screens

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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.AccentCurriculum
import com.example.model.AccentLesson
import com.example.model.AccentLessonProgress
import com.example.model.AccentLevel
import com.example.model.AccentStageSummary
import com.example.model.AccentStudioState
import com.example.model.AiVoiceProfile
import com.example.model.LessonTrack
import com.example.model.SpeechLanguage
import com.example.model.WeakSoundRecord
import com.example.ui.components.AppIcons
import com.example.ui.components.WeakSoundQueueCard
import com.example.ui.theme.FluentTheme
import com.example.ui.theme.FrauncesFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccentScreen(
    accentState: AccentStudioState,
    allProgress: List<AccentLessonProgress>,
    weakSounds: List<WeakSoundRecord>,
    activeVoice: AiVoiceProfile,
    onSelectLanguage: (SpeechLanguage) -> Unit,
    onSelectTrack: (LessonTrack) -> Unit,
    onSelectLevelFilter: (AccentLevel) -> Unit,
    onOpenVoicePicker: () -> Unit,
    onDrillWeakSound: (WeakSoundRecord) -> Unit,
    onDismissWeakSound: (WeakSoundRecord) -> Unit,
    onOpenLesson: (AccentLesson) -> Unit,
    modifier: Modifier = Modifier,
) {
    val language = accentState.selectedLanguage
    val track = accentState.selectedTrack
    val progressByLesson = remember(allProgress, language) {
        AccentCurriculum.progressMapForLanguage(allProgress, language)
    }
    val trackLessons = remember(track) {
        AccentCurriculum.lessonsForTrack(track)
    }
    val stageSummaries = remember(progressByLesson, track) {
        AccentCurriculum.stageSummaries(progressByLesson, track)
    }
    val currentLevel = remember(progressByLesson, track) {
        AccentCurriculum.currentLevel(progressByLesson, track)
    }
    val nextLesson = remember(progressByLesson, track) {
        AccentCurriculum.recommendedNextLesson(progressByLesson, track)
    }
    val averageScore = remember(progressByLesson) {
        AccentCurriculum.averageBestScore(progressByLesson)
    }
    val completedTotal = remember(stageSummaries) {
        stageSummaries.sumOf { it.completedCount }
    }
    val totalLessons = trackLessons.size
    val selectedLevelLessons = remember(accentState.selectedLevelFilter, track) {
        AccentCurriculum.lessonsFor(accentState.selectedLevelFilter, track)
    }
    val selectedSummary = stageSummaries.firstOrNull { it.level == accentState.selectedLevelFilter }
    val languageWeakSounds = remember(weakSounds, language) {
        weakSounds.filter { it.languageCode.equals(language.bcp47, ignoreCase = true) }
    }
    val trackStats = remember(progressByLesson) {
        LessonTrack.entries.associateWith { itemTrack ->
            val lessons = AccentCurriculum.lessonsForTrack(itemTrack)
            val done = lessons.count { progressByLesson[it.id]?.completed == true }
            done to lessons.size
        }
    }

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
            item(key = "accent_hero") {
                AccentHeroCard(
                    currentLevel = currentLevel,
                    completedTotal = completedTotal,
                    totalLessons = totalLessons,
                    averageScore = averageScore,
                    nextLesson = nextLesson,
                    onContinueClick = { onOpenLesson(nextLesson) },
                )
            }

            item(key = "accent_track_strip") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.accent_tracks_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Surface(
                            onClick = onOpenVoicePicker,
                            shape = RoundedCornerShape(99.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("accent_voice_picker_pill"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Icon(
                                    imageVector = AppIcons.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "${activeVoice.displayName} · ${activeVoice.gender.label}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    softWrap = false,
                                )
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        LessonTrack.entries.forEach { itemTrack ->
                            val selected = itemTrack == track
                            val (trackDone, trackAll) = trackStats[itemTrack] ?: (0 to 0)
                            Surface(
                                onClick = { onSelectTrack(itemTrack) },
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("accent_track_${itemTrack.name.lowercase()}"),
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                ) {
                                    Text(
                                        text = itemTrack.label,
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        },
                                        softWrap = false,
                                    )
                                    Text(
                                        text = "$trackDone/$trackAll · ${itemTrack.badge}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        softWrap = false,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (languageWeakSounds.isNotEmpty()) {
                item(key = "accent_weak_sounds") {
                    WeakSoundQueueCard(
                        weakSounds = languageWeakSounds,
                        onDrillSound = onDrillWeakSound,
                        onDismissSound = onDismissWeakSound,
                    )
                }
            }

            item(key = "accent_language_strip") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.accent_language_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        SpeechLanguage.entries.forEach { lang ->
                            val selected = lang == language
                            Surface(
                                onClick = { onSelectLanguage(lang) },
                                shape = RoundedCornerShape(99.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                },
                                border = if (selected) {
                                    null
                                } else {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                },
                                modifier = Modifier.testTag("accent_lang_${lang.shortCode.lowercase()}"),
                            ) {
                                Text(
                                    text = "${lang.badge} ${lang.displayName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }
                }
            }

            item(key = "accent_roadmap_strip") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.accent_roadmap_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.accent_total_progress, completedTotal, totalLessons),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                    ) {
                        stageSummaries.forEach { summary ->
                            AccentStageChip(
                                summary = summary,
                                isSelected = summary.level == accentState.selectedLevelFilter,
                                isCurrent = summary.level == currentLevel,
                                onClick = { onSelectLevelFilter(summary.level) },
                            )
                        }
                    }
                }
            }

            item(key = "accent_stage_header") {
                val lvl = accentState.selectedLevelFilter
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(14.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primary,
                        ) {
                            Text(
                                text = lvl.code,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = lvl.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = lvl.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (selectedSummary != null) {
                            Text(
                                text = "${selectedSummary.completedCount}/${selectedSummary.totalCount}",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            itemsIndexed(
                items = selectedLevelLessons,
                key = { _, lesson -> lesson.id },
            ) { idx, lesson ->
                val progress = progressByLesson[lesson.id]
                val unlocked = AccentCurriculum.isLessonUnlocked(lesson, progressByLesson)
                val isNext = lesson.id == nextLesson.id && progress?.completed != true
                AccentLessonPathCard(
                    lesson = lesson,
                    progress = progress,
                    isUnlocked = unlocked,
                    isNextUp = isNext,
                    showConnectorTop = idx > 0,
                    showConnectorBottom = idx < selectedLevelLessons.lastIndex,
                    onClick = { if (unlocked) onOpenLesson(lesson) },
                )
            }

            item(key = "accent_bottom_tip") {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp),
                    ) {
                        Icon(
                            imageVector = AppIcons.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(R.string.accent_how_it_works),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccentHeroCard(
    currentLevel: AccentLevel,
    completedTotal: Int,
    totalLessons: Int,
    averageScore: Int?,
    nextLesson: AccentLesson,
    onContinueClick: () -> Unit,
) {
    val stage = FluentTheme.stage
    val gradient = remember(stage) {
        Brush.verticalGradient(listOf(stage.background, stage.backgroundDeep))
    }
    val progressRatio = if (totalLessons == 0) 0f else completedTotal.toFloat() / totalLessons
    val animatedProgress by animateFloatAsState(
        targetValue = progressRatio.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 700),
        label = "accent_path_ring",
    )

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = stage.backgroundDeep,
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .background(gradient)
                .padding(18.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(86.dp),
                ) {
                    Canvas(modifier = Modifier.size(86.dp)) {
                        val stroke = 8.dp.toPx()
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
                            color = stage.accentMint,
                            startAngle = -90f,
                            sweepAngle = 360f * animatedProgress.coerceAtLeast(0.03f),
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = currentLevel.code,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = FrauncesFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = stage.onSurface,
                        )
                        Text(
                            text = "to C2",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = stage.onSurfaceMuted,
                        )
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = stringResource(R.string.accent_eyebrow),
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.sp),
                        color = stage.accentCyan,
                    )
                    Text(
                        text = stringResource(R.string.accent_hero_title),
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FrauncesFamily),
                        color = stage.onSurface,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = Color.White.copy(alpha = 0.10f),
                        ) {
                            Text(
                                text = "$completedTotal / $totalLessons passed",
                                style = MaterialTheme.typography.labelSmall,
                                color = stage.accentMint,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                            )
                        }
                        if (averageScore != null) {
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = Color.White.copy(alpha = 0.10f),
                            ) {
                                Text(
                                    text = "$averageScore% avg",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = stage.accentAmber,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onContinueClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = stage.accentCyan,
                    contentColor = stage.onAccentDark,
                ),
                shape = RoundedCornerShape(99.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("accent_continue_button"),
            ) {
                Icon(
                    imageVector = AppIcons.PlayArrow,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${nextLesson.level.code} · ${nextLesson.title}",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = AppIcons.AutoMirroredArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun AccentStageChip(
    summary: AccentStageSummary,
    isSelected: Boolean,
    isCurrent: Boolean,
    onClick: () -> Unit,
) {
    val bgColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        summary.isComplete -> FluentTheme.colors.successContainer
        isCurrent -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerLow
    }
    val contentColor = when {
        isSelected -> MaterialTheme.colorScheme.onPrimary
        summary.isComplete -> FluentTheme.colors.onSuccessContainer
        isCurrent -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = if (isSelected) null else BorderStroke(
            width = if (isCurrent) 1.5.dp else 1.dp,
            color = if (isCurrent) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.testTag("accent_stage_${summary.level.code.lowercase()}"),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = summary.level.code,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = contentColor,
                    softWrap = false,
                )
                if (summary.isComplete) {
                    Icon(
                        imageVector = AppIcons.CheckCircle,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
            Text(
                text = "${summary.completedCount}/${summary.totalCount}",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = contentColor.copy(alpha = 0.85f),
                softWrap = false,
            )
        }
    }
}

@Composable
private fun AccentLessonPathCard(
    lesson: AccentLesson,
    progress: AccentLessonProgress?,
    isUnlocked: Boolean,
    isNextUp: Boolean,
    showConnectorTop: Boolean,
    showConnectorBottom: Boolean,
    onClick: () -> Unit,
) {
    val completed = progress?.completed == true
    val mastered = (progress?.bestScore ?: 0) >= lesson.masteryScore
    val nodeColor = when {
        mastered -> FluentTheme.colors.success
        completed -> MaterialTheme.colorScheme.primary
        isNextUp -> FluentTheme.colors.recording
        isUnlocked -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }
    val nodeIconColor = when {
        mastered || completed || isNextUp -> Color.White
        isUnlocked -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        // Left timeline milestone node
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(36.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(14.dp)
                    .background(
                        if (showConnectorTop) MaterialTheme.colorScheme.outlineVariant else Color.Transparent,
                    ),
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(nodeColor),
            ) {
                when {
                    completed -> Icon(
                        imageVector = AppIcons.CheckCircle,
                        contentDescription = stringResource(R.string.accent_lesson_completed_desc),
                        tint = nodeIconColor,
                        modifier = Modifier.size(18.dp),
                    )
                    !isUnlocked -> Icon(
                        imageVector = AppIcons.Lock,
                        contentDescription = stringResource(R.string.accent_lesson_locked_desc),
                        tint = nodeIconColor,
                        modifier = Modifier.size(16.dp),
                    )
                    else -> Text(
                        text = "${lesson.orderIndex + 1}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = nodeIconColor,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(14.dp)
                    .background(
                        if (showConnectorBottom) MaterialTheme.colorScheme.outlineVariant else Color.Transparent,
                    ),
            )
        }

        // Lesson Card
        Surface(
            onClick = onClick,
            enabled = isUnlocked,
            shape = RoundedCornerShape(18.dp),
            color = when {
                isNextUp -> MaterialTheme.colorScheme.surfaceContainerLowest
                isUnlocked -> MaterialTheme.colorScheme.surfaceContainerLowest
                else -> MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.65f)
            },
            border = BorderStroke(
                width = if (isNextUp) 1.5.dp else 1.dp,
                color = when {
                    isNextUp -> MaterialTheme.colorScheme.primary
                    mastered -> FluentTheme.colors.success.copy(alpha = 0.45f)
                    else -> MaterialTheme.colorScheme.outlineVariant
                },
            ),
            shadowElevation = if (isNextUp) 2.dp else 0.dp,
            modifier = Modifier
                .weight(1f)
                .testTag("accent_lesson_${lesson.id}"),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = lesson.focusSkill.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                letterSpacing = 0.7.sp,
                            ),
                            color = if (isUnlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (isNextUp) {
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                            ) {
                                Text(
                                    text = stringResource(R.string.accent_next_badge),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp),
                                )
                            }
                        }
                    }
                    Text(
                        text = lesson.title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (isUnlocked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = lesson.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                when {
                    progress != null && progress.bestScore > 0 -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (mastered) {
                                FluentTheme.colors.successContainer
                            } else if (completed) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                FluentTheme.colors.warningContainer
                            },
                        ) {
                            Text(
                                text = "${progress.bestScore}%",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (mastered) {
                                    FluentTheme.colors.onSuccessContainer
                                } else if (completed) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    FluentTheme.colors.onWarningContainer
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                    isUnlocked -> {
                        Icon(
                            imageVector = AppIcons.AutoMirroredArrowForward,
                            contentDescription = stringResource(R.string.accent_start_lesson_desc),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
