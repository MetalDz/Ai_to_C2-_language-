package com.example.ui.screens

import com.example.ui.components.AppIcons
import android.text.format.DateUtils
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.LiveTalkEntity
import com.example.data.local.PracticeSessionEntity
import com.example.data.local.toAnalysisResult
import com.example.model.FlashcardItem
import com.example.model.FlashcardReviewRating
import com.example.model.ShadowingComparison
import com.example.model.SpeechLanguage
import com.example.speech.SpeechRecognitionState
import com.example.ui.components.FlashcardsSection
import com.example.ui.components.FluencyScoreBadge
import com.example.ui.components.LiveTalkHistoryList
import com.example.ui.theme.FluentTheme
import com.example.ui.theme.FrauncesFamily

private enum class PhrasebookSection {
    PHRASES,
    LIVE_TALKS,
    CARDS,
}

private class PhraseSearchEntry(
    val entity: PracticeSessionEntity,
    val haystack: String,
)

@Composable
fun PhrasebookScreen(
    sessions: List<PracticeSessionEntity>,
    liveTalks: List<LiveTalkEntity>,
    cards: List<FlashcardItem>,
    openCardsTabNonce: Int,
    activeUtteranceId: String?,
    speechState: SpeechRecognitionState,
    scoringCardId: String?,
    cardComparison: ShadowingComparison?,
    isSpeechAvailable: Boolean,
    hasMicPermission: Boolean,
    onRequestMicPermissionForCard: () -> Unit,
    onStartVoiceGrade: (FlashcardItem) -> Unit,
    onStopVoiceGrade: () -> Unit,
    onReviewCard: (FlashcardItem, FlashcardReviewRating, Int?) -> Unit,
    onAddManualCard: (prompt: String, targetPhrase: String, lang: SpeechLanguage) -> Unit,
    onDeleteCard: (String) -> Unit,
    onImportFromHistory: () -> Unit,
    onAddPhraseToCards: (PracticeSessionEntity) -> Unit,
    onToggleFavorite: (PracticeSessionEntity) -> Unit,
    onDeleteSession: (Long) -> Unit,
    onPracticeAgain: (PracticeSessionEntity) -> Unit,
    onToggleLiveTalkFavorite: (LiveTalkEntity) -> Unit,
    onDeleteLiveTalk: (Long) -> Unit,
    onResumeLiveTalk: (LiveTalkEntity) -> Unit,
    onSpeakText: (text: String, langCode: String, utteranceId: String) -> Unit,
    onSpeakSlow: (text: String, langCode: String, utteranceId: String) -> Unit,
    onOpenShadowDrill: (targetPhrase: String, language: SpeechLanguage, stressCue: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeSection by remember { mutableStateOf(PhrasebookSection.PHRASES) }
    var searchQuery by remember { mutableStateOf("") }
    var favoritesOnly by remember { mutableStateOf(false) }
    var expandedId by remember { mutableStateOf<Long?>(null) }

    LaunchedEffect(openCardsTabNonce) {
        if (openCardsTabNonce > 0) {
            activeSection = PhrasebookSection.CARDS
        }
    }

    val searchIndex = remember(sessions) {
        sessions.map { item ->
            val translations = item.toAnalysisResult().translations
            val haystack = buildString {
                append(item.originalText).append('\n')
                append(item.correctedText).append('\n')
                translations.forEach { tr ->
                    append(tr.text).append('\n')
                    append(tr.languageName).append('\n')
                    append(tr.phoneticGuide).append('\n')
                }
            }.lowercase()
            PhraseSearchEntry(item, haystack)
        }
    }
    val favCount = remember(sessions) { sessions.count { it.isFavorite } }

    val filtered by remember(searchIndex, searchQuery, favoritesOnly) {
        derivedStateOf {
            val needle = searchQuery.trim().lowercase()
            searchIndex.mapNotNull { entry ->
                val matchesFav = !favoritesOnly || entry.entity.isFavorite
                val matchesQuery = needle.isEmpty() || entry.haystack.contains(needle)
                if (matchesFav && matchesQuery) entry.entity else null
            }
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
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 2.dp),
            ) {
                PhrasebookSection.entries.forEachIndexed { index, section ->
                    SegmentedButton(
                        selected = activeSection == section,
                        onClick = { activeSection = section },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = PhrasebookSection.entries.size,
                        ),
                        modifier = Modifier.testTag("phrasebook_section_${section.name.lowercase()}"),
                    ) {
                        val label = when (section) {
                            PhrasebookSection.PHRASES ->
                                "${stringResource(R.string.phrasebook_tab_phrases)} (${sessions.size})"
                            PhrasebookSection.LIVE_TALKS ->
                                "${stringResource(R.string.phrasebook_tab_talks)} (${liveTalks.size})"
                            PhrasebookSection.CARDS ->
                                "${stringResource(R.string.phrasebook_tab_cards)} (${cards.size})"
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (activeSection == PhrasebookSection.LIVE_TALKS) {
                LiveTalkHistoryList(
                    talks = liveTalks,
                    activeUtteranceId = activeUtteranceId,
                    onToggleFavorite = onToggleLiveTalkFavorite,
                    onDeleteTalk = onDeleteLiveTalk,
                    onResumeTalk = onResumeLiveTalk,
                    onSpeakText = onSpeakText,
                    modifier = Modifier.weight(1f),
                )
            } else if (activeSection == PhrasebookSection.CARDS) {
                FlashcardsSection(
                    cards = cards,
                    activeUtteranceId = activeUtteranceId,
                    speechState = speechState,
                    isScoringCardId = scoringCardId,
                    cardComparison = cardComparison,
                    isSpeechAvailable = isSpeechAvailable,
                    hasMicPermission = hasMicPermission,
                    onRequestMicPermission = onRequestMicPermissionForCard,
                    onStartVoiceGrade = onStartVoiceGrade,
                    onStopVoiceGrade = onStopVoiceGrade,
                    onReviewCard = onReviewCard,
                    onAddManualCard = onAddManualCard,
                    onDeleteCard = onDeleteCard,
                    onImportFromHistory = onImportFromHistory,
                    onSpeakText = onSpeakText,
                    onSpeakSlow = onSpeakSlow,
                    onOpenShadowDrill = onOpenShadowDrill,
                    modifier = Modifier.weight(1f),
                )
            } else {
            // Search & Filters
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(stringResource(R.string.phrasebook_search_placeholder))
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
                        .testTag("phrasebook_search_input"),
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !favoritesOnly,
                        onClick = { favoritesOnly = false },
                        label = { Text("${stringResource(R.string.phrasebook_all)} (${sessions.size})") },
                    )
                    FilterChip(
                        selected = favoritesOnly,
                        onClick = { favoritesOnly = true },
                        label = {
                            Text("${stringResource(R.string.phrasebook_favorites)} ($favCount)")
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (favoritesOnly) Icons.Rounded.Star else AppIcons.StarOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                }
            }

            if (sessions.isEmpty()) {
                EmptyPhrasebookState(modifier = Modifier.weight(1f))
            } else if (filtered.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(32.dp),
                ) {
                    Text(
                        text = stringResource(R.string.phrasebook_no_results),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    ) { entity ->
                        PhrasebookItemCard(
                            entity = entity,
                            isExpanded = expandedId == entity.id,
                            activeUtteranceId = activeUtteranceId,
                            onToggleExpand = {
                                expandedId = if (expandedId == entity.id) null else entity.id
                            },
                            onToggleFavorite = { onToggleFavorite(entity) },
                            onDelete = {
                                if (expandedId == entity.id) expandedId = null
                                onDeleteSession(entity.id)
                            },
                            onPracticeAgain = { onPracticeAgain(entity) },
                            onAddToCards = { onAddPhraseToCards(entity) },
                            onOpenShadowDrill = {
                                val lang = SpeechLanguage.fromCode(entity.sourceLanguageCode)
                                onOpenShadowDrill(entity.correctedText, lang, "")
                            },
                            onSpeakText = onSpeakText,
                        )
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun EmptyPhrasebookState(modifier: Modifier = Modifier) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp),
    ) {
        Image(
            painter = painterResource(R.drawable.img_empty_phrasebook),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth(0.75f)
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(24.dp)),
        )
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = stringResource(R.string.phrasebook_empty_title),
            style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FrauncesFamily),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.phrasebook_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun PhrasebookItemCard(
    entity: PracticeSessionEntity,
    isExpanded: Boolean,
    activeUtteranceId: String?,
    onToggleExpand: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDelete: () -> Unit,
    onPracticeAgain: () -> Unit,
    onAddToCards: () -> Unit,
    onOpenShadowDrill: () -> Unit,
    onSpeakText: (text: String, langCode: String, utteranceId: String) -> Unit,
) {
    val parsed = remember(entity.id, entity.translationsJson, entity.correctionsJson) {
        entity.toAnalysisResult()
    }
    val langBadges = remember(parsed.translations) {
        parsed.translations.joinToString(" ") {
            SpeechLanguage.fromCode(it.languageCode).badge
        }
    }
    val sourceLang = remember(entity.sourceLanguageCode) {
        SpeechLanguage.fromCode(entity.sourceLanguageCode)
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
            .clickable(onClick = onToggleExpand),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "${sourceLang.badge} ${sourceLang.shortCode} · $relTime",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                FluencyScoreBadge(score = entity.fluencyScore)
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (entity.isFavorite) Icons.Rounded.Star else AppIcons.StarOutline,
                        contentDescription = stringResource(R.string.favorite_content_desc),
                        tint = if (entity.isFavorite) FluentTheme.colors.warning else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Text(
                text = entity.correctedText,
                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FrauncesFamily),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = if (isExpanded) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis,
            )

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "${parsed.translations.size} translations  $langBadges",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    imageVector = if (isExpanded) AppIcons.ExpandLess else AppIcons.ExpandMore,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(10.dp))

                    parsed.translations.forEach { tr ->
                        val lang = SpeechLanguage.fromCode(tr.languageCode)
                        val uttId = "pb_${entity.id}_${tr.languageCode}"
                        val speaking = activeUtteranceId == uttId
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${lang.badge} ${tr.languageName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                    Text(
                                        text = tr.text,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (tr.phoneticGuide.isNotBlank()) {
                                        Text(
                                            text = tr.phoneticGuide,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onSpeakText(tr.text, tr.languageCode, uttId) },
                                ) {
                                    Icon(
                                        imageVector = if (speaking) AppIcons.Stop else AppIcons.AutoMirroredVolumeUp,
                                        contentDescription = stringResource(R.string.listen_content_desc),
                                        tint = if (speaking) FluentTheme.colors.recording else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedButton(
                            onClick = onPracticeAgain,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.phrasebook_practice_again),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = AppIcons.DeleteOutline,
                                contentDescription = stringResource(R.string.delete_content_desc),
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        OutlinedButton(
                            onClick = onAddToCards,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Icon(
                                imageVector = AppIcons.Style,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.cards_save_to_cards),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenShadowDrill,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                        ) {
                            Icon(
                                imageVector = AppIcons.Mic,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.shadow_button_short),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
