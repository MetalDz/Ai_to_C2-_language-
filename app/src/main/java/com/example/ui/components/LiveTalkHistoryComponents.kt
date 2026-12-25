package com.example.ui.components

import com.example.ui.components.AppIcons
import android.text.format.DateUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.LiveTalkEntity
import com.example.model.CoachMessage
import com.example.ui.theme.FluentTheme
import com.example.ui.theme.FrauncesFamily

private enum class TalkHistoryFilter {
    ALL,
    LIVE_VOICE,
    FAVORITES,
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveTalkHistorySheet(
    talks: List<LiveTalkEntity>,
    activeUtteranceId: String?,
    onToggleFavorite: (LiveTalkEntity) -> Unit,
    onDeleteTalk: (Long) -> Unit,
    onResumeTalk: (LiveTalkEntity) -> Unit,
    onSpeakText: (text: String, langCode: String, utteranceId: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 380.dp, max = 660.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, bottom = 4.dp),
            ) {
                Icon(
                    imageVector = AppIcons.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.live_history_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FrauncesFamily),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("live_history_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close_content_desc),
                    )
                }
            }

            LiveTalkHistoryList(
                talks = talks,
                activeUtteranceId = activeUtteranceId,
                onToggleFavorite = onToggleFavorite,
                onDeleteTalk = onDeleteTalk,
                onResumeTalk = { talk ->
                    onDismiss()
                    onResumeTalk(talk)
                },
                onSpeakText = onSpeakText,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

private class TalkSearchEntry(
    val entity: LiveTalkEntity,
    val haystack: String,
)

@Composable
fun LiveTalkHistoryList(
    talks: List<LiveTalkEntity>,
    activeUtteranceId: String?,
    onToggleFavorite: (LiveTalkEntity) -> Unit,
    onDeleteTalk: (Long) -> Unit,
    onResumeTalk: (LiveTalkEntity) -> Unit,
    onSpeakText: (text: String, langCode: String, utteranceId: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(TalkHistoryFilter.ALL) }
    var expandedId by remember { mutableStateOf<Long?>(null) }

    val searchIndex = remember(talks) {
        talks.map { talk ->
            val haystack = buildString {
                append(talk.title).append('\n')
                append(talk.scenarioLabel).append('\n')
                append(talk.language.displayName).append('\n')
                talk.toCoachMessages().forEach { msg ->
                    append(msg.text).append('\n')
                    msg.translationText?.let { append(it).append('\n') }
                }
            }.lowercase()
            TalkSearchEntry(talk, haystack)
        }
    }
    val voiceCount = remember(talks) { talks.count { it.isLiveVoice } }
    val favCount = remember(talks) { talks.count { it.isFavorite } }

    val filtered by remember(searchIndex, searchQuery, filter) {
        derivedStateOf {
            val needle = searchQuery.trim().lowercase()
            searchIndex.mapNotNull { entry ->
                val talk = entry.entity
                val matchesFilter = when (filter) {
                    TalkHistoryFilter.ALL -> true
                    TalkHistoryFilter.LIVE_VOICE -> talk.isLiveVoice
                    TalkHistoryFilter.FAVORITES -> talk.isFavorite
                }
                val matchesQuery = needle.isEmpty() || entry.haystack.contains(needle)
                if (matchesFilter && matchesQuery) talk else null
            }
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        text = stringResource(R.string.live_history_search_placeholder),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                    )
                },
                trailingIcon = if (searchQuery.isNotEmpty()) {
                    {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Clear,
                                contentDescription = stringResource(R.string.clear_text),
                            )
                        }
                    }
                } else {
                    null
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("live_history_search_input"),
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                FilterChip(
                    selected = filter == TalkHistoryFilter.ALL,
                    onClick = { filter = TalkHistoryFilter.ALL },
                    label = {
                        Text("${stringResource(R.string.live_history_filter_all)} (${talks.size})")
                    },
                )
                FilterChip(
                    selected = filter == TalkHistoryFilter.LIVE_VOICE,
                    onClick = { filter = TalkHistoryFilter.LIVE_VOICE },
                    label = {
                        Text("${stringResource(R.string.live_history_filter_voice)} ($voiceCount)")
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = AppIcons.RecordVoiceOver,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                )
                FilterChip(
                    selected = filter == TalkHistoryFilter.FAVORITES,
                    onClick = { filter = TalkHistoryFilter.FAVORITES },
                    label = {
                        Text("${stringResource(R.string.live_history_filter_favorites)} ($favCount)")
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = if (filter == TalkHistoryFilter.FAVORITES) {
                                Icons.Rounded.Star
                            } else {
                                AppIcons.StarOutline
                            },
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                )
            }
        }

        if (talks.isEmpty()) {
            EmptyLiveTalkHistoryState(modifier = Modifier.weight(1f))
        } else if (filtered.isEmpty()) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(32.dp),
            ) {
                Text(
                    text = stringResource(R.string.live_history_no_results),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                items(
                    items = filtered,
                    key = { it.id },
                ) { talk ->
                    LiveTalkHistoryCard(
                        entity = talk,
                        isExpanded = expandedId == talk.id,
                        activeUtteranceId = activeUtteranceId,
                        onToggleExpand = {
                            expandedId = if (expandedId == talk.id) null else talk.id
                        },
                        onToggleFavorite = { onToggleFavorite(talk) },
                        onDelete = {
                            if (expandedId == talk.id) expandedId = null
                            onDeleteTalk(talk.id)
                        },
                        onResume = { onResumeTalk(talk) },
                        onSpeakText = onSpeakText,
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyLiveTalkHistoryState(modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 24.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
            modifier = Modifier.size(72.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = AppIcons.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp),
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.live_history_empty_title),
            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FrauncesFamily),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.live_history_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun LiveTalkHistoryCard(
    entity: LiveTalkEntity,
    isExpanded: Boolean,
    activeUtteranceId: String?,
    onToggleExpand: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
    onResume: () -> Unit,
    onSpeakText: (text: String, langCode: String, utteranceId: String) -> Unit,
) {
    val language = entity.language
    val messages = remember(entity.id, entity.messagesJson, isExpanded) {
        if (isExpanded) entity.toCoachMessages() else emptyList()
    }
    val relTime = remember(entity.timestampMs) {
        DateUtils.getRelativeTimeSpanString(
            entity.timestampMs,
            System.currentTimeMillis(),
            DateUtils.MINUTE_IN_MILLIS,
        ).toString()
    }

    ElevatedCard(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleExpand)
            .testTag("live_talk_card_${entity.id}"),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (entity.isLiveVoice) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.secondaryContainer
                    },
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    ) {
                        Icon(
                            imageVector = if (entity.isLiveVoice) {
                                AppIcons.RecordVoiceOver
                            } else {
                                AppIcons.AutoMirroredChat
                            },
                            contentDescription = null,
                            tint = if (entity.isLiveVoice) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = stringResource(
                                if (entity.isLiveVoice) {
                                    R.string.live_history_voice_badge
                                } else {
                                    R.string.live_history_chat_badge
                                },
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (entity.isLiveVoice) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                        )
                    }
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "${language.badge} ${language.shortCode} · $relTime",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                entity.averageFluency?.let { score ->
                    FluencyScoreBadge(score = score)
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (entity.isFavorite) Icons.Rounded.Star else AppIcons.StarOutline,
                        contentDescription = stringResource(R.string.favorite_content_desc),
                        tint = if (entity.isFavorite) {
                            FluentTheme.colors.warning
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = entity.title,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = FrauncesFamily),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = if (isExpanded) 3 else 2,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = entity.scenarioLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "  ·  ${entity.persona.title}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.weight(1f))
                if (entity.durationSeconds > 0L) {
                    Icon(
                        imageVector = AppIcons.Timer,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(13.dp),
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = formatElapsed(entity.durationSeconds),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    text = stringResource(R.string.live_history_turns_format, entity.turnCount),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = if (isExpanded) AppIcons.ExpandLess else AppIcons.ExpandMore,
                    contentDescription = stringResource(
                        if (isExpanded) R.string.live_history_hide_transcript
                        else R.string.live_history_transcript,
                    ),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(10.dp))

                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        messages.forEach { msg ->
                            HistoryTranscriptRow(
                                message = msg,
                                talkId = entity.id,
                                langCode = language.bcp47,
                                personaLabel = entity.persona.title,
                                activeUtteranceId = activeUtteranceId,
                                onSpeakText = onSpeakText,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Button(
                            onClick = onResume,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("live_talk_resume_${entity.id}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.live_history_resume))
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("live_talk_delete_${entity.id}"),
                        ) {
                            Icon(
                                imageVector = AppIcons.DeleteOutline,
                                contentDescription = stringResource(R.string.delete_content_desc),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryTranscriptRow(
    message: CoachMessage,
    talkId: Long,
    langCode: String,
    personaLabel: String,
    activeUtteranceId: String?,
    onSpeakText: (text: String, langCode: String, utteranceId: String) -> Unit,
) {
    val uttId = "hist_${talkId}_${message.id}"
    val isSpeaking = activeUtteranceId == uttId

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (message.isUser) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.Top,
            modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (message.isUser) "You" else personaLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (message.isUser) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                message.feedback?.let { fb ->
                    if (fb.recast.isNotBlank() && !fb.recast.equals(message.text.trim(), ignoreCase = true)) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = AppIcons.AutoAwesome,
                                contentDescription = null,
                                tint = FluentTheme.colors.success,
                                modifier = Modifier.size(12.dp),
                            )
                            Text(
                                text = "${stringResource(R.string.coach_better_way)} ${fb.recast}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontStyle = FontStyle.Italic,
                                ),
                                color = FluentTheme.colors.success,
                            )
                        }
                    }
                    if (fb.accentFocusWord.isNotBlank() || fb.intonationCue.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        val cue = buildString {
                            append(stringResource(R.string.coach_accent_focus))
                            append(": ")
                            if (fb.accentFocusWord.isNotBlank()) {
                                append(fb.accentFocusWord)
                                if (fb.stressGuide.isNotBlank()) append(" (${fb.stressGuide})")
                            }
                            if (fb.intonationCue.isNotBlank()) {
                                if (fb.accentFocusWord.isNotBlank()) append(" · ")
                                append(fb.intonationCue)
                            }
                        }
                        Text(
                            text = cue,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            IconButton(
                onClick = { onSpeakText(message.text, langCode, uttId) },
            ) {
                Icon(
                    imageVector = if (isSpeaking) AppIcons.Stop else AppIcons.AutoMirroredVolumeUp,
                    contentDescription = stringResource(R.string.listen_content_desc),
                    tint = if (isSpeaking) {
                        FluentTheme.colors.recording
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
