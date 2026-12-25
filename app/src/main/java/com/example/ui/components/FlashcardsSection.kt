package com.example.ui.components

import com.example.ui.components.AppIcons
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.FlashcardItem
import com.example.model.FlashcardReviewRating
import com.example.model.ShadowingComparison
import com.example.model.Sm2Scheduler
import com.example.model.SpeechLanguage
import com.example.speech.SpeechRecognitionState
import com.example.ui.theme.FluentTheme
import com.example.ui.theme.FrauncesFamily

@Composable
fun FlashcardsSection(
    cards: List<FlashcardItem>,
    activeUtteranceId: String?,
    speechState: SpeechRecognitionState,
    isScoringCardId: String?,
    cardComparison: ShadowingComparison?,
    isSpeechAvailable: Boolean,
    hasMicPermission: Boolean,
    onRequestMicPermission: () -> Unit,
    onStartVoiceGrade: (FlashcardItem) -> Unit,
    onStopVoiceGrade: () -> Unit,
    onReviewCard: (FlashcardItem, FlashcardReviewRating, Int?) -> Unit,
    onAddManualCard: (prompt: String, targetPhrase: String, lang: SpeechLanguage) -> Unit,
    onDeleteCard: (String) -> Unit,
    onImportFromHistory: () -> Unit,
    onSpeakText: (text: String, langCode: String, utteranceId: String) -> Unit,
    onSpeakSlow: (text: String, langCode: String, utteranceId: String) -> Unit,
    onOpenShadowDrill: (target: String, lang: SpeechLanguage, cue: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCreateSheet by remember { mutableStateOf(false) }
    var revealAnswerForId by remember { mutableStateOf<String?>(null) }

    val nowMs = remember(cards.size, cards.firstOrNull()?.dueAtMs) { System.currentTimeMillis() }
    val dueCards = remember(cards, nowMs) { cards.filter { it.dueAtMs <= nowMs }.sortedBy { it.dueAtMs } }
    val upcomingCards = remember(cards, nowMs) { cards.filter { it.dueAtMs > nowMs }.sortedBy { it.dueAtMs } }
    val activeCard = dueCards.firstOrNull()

    Column(modifier = modifier.fillMaxWidth()) {
        // Header row: counts + Import + Add
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            Text(
                text = stringResource(R.string.cards_due_header, dueCards.size, cards.size),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = onImportFromHistory,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("cards_import_button"),
            ) {
                Icon(
                    imageVector = AppIcons.AutoAwesome,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Import", style = MaterialTheme.typography.labelLarge)
            }
            Button(
                onClick = { showCreateSheet = true },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("cards_add_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Add", style = MaterialTheme.typography.labelLarge)
            }
        }

        if (cards.isEmpty()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp),
            ) {
                Icon(
                    imageVector = AppIcons.Style,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.6f),
                    modifier = Modifier.size(56.dp),
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.cards_empty_title),
                    style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FrauncesFamily),
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.cards_empty_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onImportFromHistory,
                    modifier = Modifier.height(48.dp),
                ) {
                    Icon(AppIcons.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.cards_import_history))
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
            ) {
                if (activeCard != null) {
                    item(key = "active_${activeCard.id}") {
                        val isRevealed = revealAnswerForId == activeCard.id ||
                            (cardComparison != null && cardComparison.targetPhrase == activeCard.targetPhrase)
                        val isListening = isScoringCardId == activeCard.id &&
                            (speechState is SpeechRecognitionState.Listening || speechState is SpeechRecognitionState.Starting)
                        val activeComp = cardComparison?.takeIf { it.targetPhrase == activeCard.targetPhrase }

                        ActiveReviewCard(
                            card = activeCard,
                            isRevealed = isRevealed,
                            isListening = isListening,
                            activeUtteranceId = activeUtteranceId,
                            comparison = activeComp,
                            isSpeechAvailable = isSpeechAvailable,
                            onReveal = { revealAnswerForId = activeCard.id },
                            onToggleVoiceGrade = {
                                if (isListening) {
                                    onStopVoiceGrade()
                                } else {
                                    revealAnswerForId = activeCard.id
                                    onStartVoiceGrade(activeCard)
                                }
                            },
                            onSpeakNatural = {
                                onSpeakText(activeCard.targetPhrase, activeCard.languageCode, "card_${activeCard.id}_nat")
                            },
                            onSpeakSlow = {
                                onSpeakSlow(activeCard.targetPhrase, activeCard.languageCode, "card_${activeCard.id}_slow")
                            },
                            onShadowDrill = {
                                onOpenShadowDrill(activeCard.targetPhrase, activeCard.language, activeCard.hint.orEmpty())
                            },
                            onRate = { rating ->
                                revealAnswerForId = null
                                onReviewCard(activeCard, rating, activeComp?.accuracyScore)
                            },
                        )
                    }
                } else {
                    item(key = "all_caught_up") {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = FluentTheme.colors.successContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(20.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = FluentTheme.colors.onSuccessContainer,
                                    modifier = Modifier.size(32.dp),
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = stringResource(R.string.cards_all_caught_up),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = FluentTheme.colors.onSuccessContainer,
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.cards_all_caught_up_body),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = FluentTheme.colors.onSuccessContainer.copy(alpha = 0.88f),
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                }

                if (upcomingCards.isNotEmpty() || dueCards.size > 1) {
                    item(key = "deck_header") {
                        Text(
                            text = "Deck (${cards.size})",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }

                items(
                    items = (dueCards.drop(1) + upcomingCards),
                    key = { it.id },
                ) { card ->
                    val dueDays = ((card.dueAtMs - nowMs) / 86_400_000L).coerceAtLeast(0L)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${card.language.badge} ${card.language.shortCode} · " +
                                        if (card.dueAtMs <= nowMs) "Due now" else stringResource(R.string.cards_next_review, dueDays.coerceAtLeast(1)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (card.dueAtMs <= nowMs) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = card.targetPhrase,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = card.prompt,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(
                                onClick = { onSpeakText(card.targetPhrase, card.languageCode, "deck_${card.id}") },
                            ) {
                                Icon(
                                    imageVector = if (activeUtteranceId == "deck_${card.id}") AppIcons.Stop else AppIcons.AutoMirroredVolumeUp,
                                    contentDescription = stringResource(R.string.listen_content_desc),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            IconButton(onClick = { onDeleteCard(card.id) }) {
                                Icon(
                                    imageVector = AppIcons.DeleteOutline,
                                    contentDescription = stringResource(R.string.delete_content_desc),
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateSheet) {
        CreateFlashcardSheet(
            onSave = { prompt, target, lang ->
                onAddManualCard(prompt, target, lang)
                showCreateSheet = false
            },
            onDismiss = { showCreateSheet = false },
        )
    }
}

@Composable
private fun ActiveReviewCard(
    card: FlashcardItem,
    isRevealed: Boolean,
    isListening: Boolean,
    activeUtteranceId: String?,
    comparison: ShadowingComparison?,
    isSpeechAvailable: Boolean,
    onReveal: () -> Unit,
    onToggleVoiceGrade: () -> Unit,
    onSpeakNatural: () -> Unit,
    onSpeakSlow: () -> Unit,
    onShadowDrill: () -> Unit,
    onRate: (FlashcardReviewRating) -> Unit,
) {
    val recommended = comparison?.let { Sm2Scheduler.ratingForScore(it.accuracyScore) }
    ElevatedCard(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = "${card.language.badge} ${card.language.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = if (card.repetitions == 0) "New" else "${card.intervalDays}d interval",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.cards_say_it_label),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = card.prompt,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = FrauncesFamily),
                color = MaterialTheme.colorScheme.onSurface,
            )

            AnimatedVisibility(visible = isRevealed) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = card.targetPhrase,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    if (!card.hint.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = card.hint,
                            style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onSpeakNatural,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Icon(
                                imageVector = if (activeUtteranceId == "card_${card.id}_nat") AppIcons.Stop else AppIcons.AutoMirroredVolumeUp,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.listen_content_desc), style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onSpeakSlow,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Icon(AppIcons.Speed, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.coach_play_slow), style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = onShadowDrill,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            modifier = Modifier.height(48.dp),
                        ) {
                            Text(stringResource(R.string.shadow_button_short), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }

            if (comparison != null) {
                Spacer(modifier = Modifier.height(12.dp))
                ShadowComparisonCard(comparison = comparison)
            }

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (!isRevealed) {
                    OutlinedButton(
                        onClick = onReveal,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("card_reveal_button"),
                    ) {
                        Text(stringResource(R.string.cards_reveal_answer))
                    }
                }
                if (isSpeechAvailable) {
                    Button(
                        onClick = onToggleVoiceGrade,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isListening) FluentTheme.colors.recording else MaterialTheme.colorScheme.primary,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("card_speak_grade_button"),
                    ) {
                        Icon(
                            imageVector = if (isListening) AppIcons.Stop else AppIcons.Mic,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(if (isListening) R.string.cards_listening else R.string.cards_speak_answer),
                            maxLines = 1,
                        )
                    }
                }
            }

            if (isRevealed) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    FlashcardReviewRating.entries.forEach { rating ->
                        val isRecommended = rating == recommended
                        val bg = when {
                            rating == FlashcardReviewRating.AGAIN && isRecommended -> MaterialTheme.colorScheme.errorContainer
                            isRecommended -> FluentTheme.colors.successContainer
                            else -> MaterialTheme.colorScheme.surfaceContainerLow
                        }
                        val fg = when {
                            rating == FlashcardReviewRating.AGAIN && isRecommended -> MaterialTheme.colorScheme.onErrorContainer
                            isRecommended -> FluentTheme.colors.onSuccessContainer
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        Surface(
                            onClick = { onRate(rating) },
                            shape = RoundedCornerShape(12.dp),
                            color = bg,
                            border = BorderStroke(
                                1.dp,
                                if (isRecommended) fg.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("card_rate_${rating.name.lowercase()}"),
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Text(
                                    text = rating.label,
                                    style = MaterialTheme.typography.labelMedium,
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CreateFlashcardSheet(
    onSave: (prompt: String, targetPhrase: String, lang: SpeechLanguage) -> Unit,
    onDismiss: () -> Unit,
) {
    var prompt by remember { mutableStateOf("") }
    var target by remember { mutableStateOf("") }
    var language by remember { mutableStateOf(SpeechLanguage.ENGLISH) }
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
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.cards_new_title),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.close_content_desc))
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = prompt,
                onValueChange = { prompt = it.take(1000) },
                label = { Text(stringResource(R.string.cards_prompt_label)) },
                singleLine = false,
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = target,
                onValueChange = { target = it.take(1000) },
                label = { Text(stringResource(R.string.cards_target_label)) },
                singleLine = false,
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(modifier = Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SpeechLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = lang == language,
                        onClick = { language = lang },
                        label = { Text("${lang.badge} ${lang.shortCode}", style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = {
                    if (prompt.isNotBlank() && target.isNotBlank()) {
                        onSave(prompt.trim(), target.trim(), language)
                    }
                },
                enabled = prompt.isNotBlank() && target.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Text(stringResource(R.string.cards_save))
            }
        }
    }
}
