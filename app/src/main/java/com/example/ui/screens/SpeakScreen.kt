package com.example.ui.screens

import com.example.ui.components.AppIcons
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.SpeechAnalysisResult
import com.example.model.UserPreferences
import com.example.speech.SpeechRecognitionState
import com.example.ui.AnalysisUiState
import com.example.ui.SpeakUiState
import com.example.ui.components.CorrectionDiffRow
import com.example.ui.components.FluencyScoreBadge
import com.example.ui.components.LiveWaveformStrip
import com.example.ui.components.TranslationCard
import com.example.ui.components.VoiceRecordButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.FluentTheme
import com.example.ui.theme.FrauncesFamily
import kotlinx.coroutines.flow.StateFlow

private val SAMPLE_PHRASES = listOf(
    "I go to the store yesterday and buyed fresh coffee.",
    "Could you help me find the nearest train station?",
    "We are very excite to meet your team tomorrow morning.",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpeakScreen(
    speakState: SpeakUiState,
    preferences: UserPreferences,
    speechState: SpeechRecognitionState,
    partialTranscriptFlow: StateFlow<String>,
    rmsLevelFlow: StateFlow<Float>,
    activeUtteranceId: String?,
    isSpeechAvailable: Boolean,
    hasMicPermission: Boolean,
    onRequestMicPermission: () -> Unit,
    onToggleMic: () -> Unit,
    onClearSpeechError: () -> Unit,
    onInputChange: (String) -> Unit,
    onClearInput: () -> Unit,
    onAnalyzeClick: () -> Unit,
    onOpenSettings: () -> Unit,
    onSpeakText: (text: String, langCode: String, utteranceId: String) -> Unit,
    onCopyText: (String) -> Unit,
    onPracticeBack: (phrase: String, langCode: String) -> Unit,
    onStartLiveVoice: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    val isListening = speakState.isSpeechTargetActive &&
        (speechState is SpeechRecognitionState.Listening || speechState is SpeechRecognitionState.Starting)
    val isProcessingSpeech = speakState.isSpeechTargetActive &&
        speechState is SpeechRecognitionState.Processing
    val isAnalyzing = speakState.analysisState is AnalysisUiState.Loading

    Box(
        contentAlignment = Alignment.TopCenter,
        modifier = modifier.fillMaxSize(),
    ) {
        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
        ) {
            // 1. Editorial Hero Banner with Quick Live Voice Entry
            item(key = "hero_banner") {
                SpeakHeroBanner(onStartLiveVoice = onStartLiveVoice)
            }

            // 2. Language Controls Strip
            item(key = "language_strip") {
                LanguageControlStrip(
                    preferences = preferences,
                    onClick = onOpenSettings,
                )
            }

            // 3. Permission or Availability Notice (graceful, non-blocking)
            if (!isSpeechAvailable) {
                item(key = "speech_unavailable") {
                    NoticeBanner(
                        icon = AppIcons.MicOff,
                        text = stringResource(R.string.speech_unavailable_banner),
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else if (!hasMicPermission) {
                item(key = "mic_permission_card") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = AppIcons.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = stringResource(R.string.permission_rationale_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = stringResource(R.string.permission_rationale_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.88f),
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Button(
                                onClick = onRequestMicPermission,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary,
                                    contentColor = Color.White,
                                ),
                                modifier = Modifier.testTag("grant_mic_permission_button"),
                            ) {
                                Text(stringResource(R.string.permission_grant_button))
                            }
                        }
                    }
                }
            }

            // 4. Speech Capture & Input Studio Card
            item(key = "input_studio") {
                ElevatedCard(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    ),
                    elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        // Top row: Live status pill + Clear button
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = when {
                                    isListening -> FluentTheme.colors.recordingContainer
                                    isProcessingSpeech -> MaterialTheme.colorScheme.primaryContainer
                                    else -> MaterialTheme.colorScheme.surfaceContainer
                                },
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                ) {
                                    Icon(
                                        imageVector = if (isListening) AppIcons.GraphicEq else AppIcons.AutoAwesome,
                                        contentDescription = null,
                                        tint = when {
                                            isListening -> FluentTheme.colors.recording
                                            isProcessingSpeech -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Text(
                                        text = when {
                                            isListening -> stringResource(R.string.mic_listening)
                                            isProcessingSpeech -> stringResource(R.string.mic_processing)
                                            else -> "${preferences.sourceLanguage.badge} ${preferences.sourceLanguage.displayName} · ${preferences.coachStyle.label}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = when {
                                            isListening -> FluentTheme.colors.onRecordingContainer
                                            isProcessingSpeech -> MaterialTheme.colorScheme.onPrimaryContainer
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.weight(1f))

                            if (speakState.inputText.isNotEmpty() || speakState.analysisState !is AnalysisUiState.Idle) {
                                IconButton(
                                    onClick = onClearInput,
                                    modifier = Modifier.testTag("clear_input_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Clear,
                                        contentDescription = stringResource(R.string.clear_text),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        SpeakSpeechTextField(
                            inputText = speakState.inputText,
                            isListening = isListening,
                            partialTranscriptFlow = partialTranscriptFlow,
                            onInputChange = onInputChange,
                            onDone = {
                                keyboard?.hide()
                                if (speakState.inputText.isNotBlank()) onAnalyzeClick()
                            },
                        )

                        AnimatedVisibility(visible = isListening) {
                            Column {
                                Spacer(modifier = Modifier.height(10.dp))
                                LiveWaveformStrip(rmsLevelFlow = rmsLevelFlow)
                            }
                        }

                        if (speakState.isSpeechTargetActive && speechState is SpeechRecognitionState.Error) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(FluentTheme.colors.warningContainer)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Info,
                                    contentDescription = null,
                                    tint = FluentTheme.colors.onWarningContainer,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = speechState.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = FluentTheme.colors.onWarningContainer,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = onClearSpeechError) {
                                    Text("OK")
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Action Controls: Mic Orb + Check & Translate Button
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (isSpeechAvailable) {
                                VoiceRecordButton(
                                    isListening = isListening,
                                    isProcessing = isProcessingSpeech,
                                    rmsLevelFlow = rmsLevelFlow,
                                    onClick = {
                                        keyboard?.hide()
                                        if (hasMicPermission) {
                                            onToggleMic()
                                        } else {
                                            onRequestMicPermission()
                                        }
                                    },
                                )
                            }

                            Button(
                                onClick = {
                                    keyboard?.hide()
                                    onAnalyzeClick()
                                },
                                enabled = speakState.inputText.isNotBlank() && !isAnalyzing && !isListening,
                                shape = RoundedCornerShape(16.dp),
                                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .testTag("analyze_button"),
                            ) {
                                if (isAnalyzing) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = stringResource(R.string.analyzing_status),
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                } else {
                                    Icon(
                                        imageVector = AppIcons.Translate,
                                        contentDescription = null,
                                        modifier = Modifier.size(19.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.analyze_button),
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }

                        // Quick starter prompts for one-tap exploration
                        if (speakState.inputText.isBlank() && speakState.analysisState is AnalysisUiState.Idle) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "Try a sample phrase:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                SAMPLE_PHRASES.forEach { sample ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainer,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { onInputChange(sample) },
                                    ) {
                                        Text(
                                            text = "\"$sample\"",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Real-Time Error State
            if (speakState.analysisState is AnalysisUiState.Error) {
                item(key = "analysis_error") {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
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
                                    text = speakState.analysisState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(onClick = onAnalyzeClick) {
                                Text(stringResource(R.string.retry))
                            }
                        }
                    }
                }
            }

            // 6. Analysis & Real-Time Multi-Language Translations
            if (speakState.analysisState is AnalysisUiState.Success) {
                val result = speakState.analysisState.result

                item(key = "corrected_card") {
                    CorrectedResultCard(
                        result = result,
                        isSpeaking = activeUtteranceId == "corrected_${result.timestampMs}",
                        onListen = {
                            onSpeakText(
                                result.correctedText,
                                result.sourceLanguageCode,
                                "corrected_${result.timestampMs}",
                            )
                        },
                        onCopy = { onCopyText(result.correctedText) },
                    )
                }

                // Corrections diff list
                if (result.corrections.isNotEmpty()) {
                    item(key = "corrections_header") {
                        SectionHeader(
                            title = stringResource(R.string.result_corrections_header),
                            badge = "${result.corrections.size}",
                        )
                    }
                    itemsIndexed(
                        items = result.corrections,
                        key = { index, it -> "corr_${index}_${it.original}_${it.corrected}" },
                    ) { _, correction ->
                        CorrectionDiffRow(correction = correction)
                    }
                }

                // Coach insight + pronunciation hints
                if (result.coachTip.isNotBlank() || result.pronunciationHints.isNotEmpty()) {
                    item(key = "coach_insight") {
                        CoachInsightCard(
                            coachStyleLabel = preferences.coachStyle.label,
                            tip = result.coachTip,
                            hints = result.pronunciationHints,
                        )
                    }
                }

                // Simultaneous Multi-Language Translations
                if (result.translations.isNotEmpty()) {
                    item(key = "translations_header") {
                        SectionHeader(
                            title = stringResource(R.string.result_translations_header),
                            badge = "${result.translations.size}",
                        )
                    }
                    itemsIndexed(
                        items = result.translations,
                        key = { index, it -> "tr_${index}_${it.languageCode}" },
                    ) { _, translation ->
                        val utteranceId = "tr_${translation.languageCode}_${result.timestampMs}"
                        TranslationCard(
                            translation = translation,
                            isSpeaking = activeUtteranceId == utteranceId,
                            onListen = {
                                onSpeakText(translation.text, translation.languageCode, utteranceId)
                            },
                            onCopy = { onCopyText(translation.text) },
                            onPracticeBack = {
                                onPracticeBack(translation.text, translation.languageCode)
                            },
                        )
                    }
                }

                item(key = "saved_footer") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = FluentTheme.colors.success,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.save_to_phrasebook),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun SpeakHeroBanner(
    onStartLiveVoice: () -> Unit,
) {
    val stage = FluentTheme.stage
    val scrimBrush = remember(stage) {
        Brush.horizontalGradient(
            colors = listOf(
                stage.heroScrimStart,
                stage.heroScrimMid,
                stage.heroScrimEnd,
            ),
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 176.dp)
            .clip(RoundedCornerShape(24.dp)),
    ) {
        Image(
            painter = painterResource(R.drawable.img_coach_hero),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize(),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(scrimBrush),
        )
        Column(
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
        ) {
            Text(
                text = stringResource(R.string.hero_eyebrow),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 10.sp,
                    letterSpacing = 1.4.sp,
                ),
                color = stage.accentCoralSoft,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.hero_title),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = FrauncesFamily,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 29.sp,
                ),
                color = stage.onSurface,
            )
            Spacer(modifier = Modifier.height(12.dp))
            Surface(
                onClick = onStartLiveVoice,
                shape = RoundedCornerShape(99.dp),
                color = stage.accentCoral,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("hero_live_voice_button"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.RecordVoiceOver,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.hero_start_live_cta),
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun SpeakSpeechTextField(
    inputText: String,
    isListening: Boolean,
    partialTranscriptFlow: StateFlow<String>,
    onInputChange: (String) -> Unit,
    onDone: () -> Unit,
) {
    val displayText = if (isListening) {
        val partialTranscript by partialTranscriptFlow.collectAsStateWithLifecycle()
        partialTranscript.ifBlank { inputText }
    } else {
        inputText
    }
    OutlinedTextField(
        value = displayText,
        onValueChange = { if (!isListening) onInputChange(it) },
        placeholder = {
            Text(
                text = stringResource(R.string.input_placeholder),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
        },
        textStyle = MaterialTheme.typography.headlineSmall.copy(
            fontSize = 20.sp,
            lineHeight = 29.sp,
            color = MaterialTheme.colorScheme.onSurface,
        ),
        minLines = 3,
        maxLines = 6,
        shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.5f),
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.5f),
        ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("speech_text_input"),
    )
}

@Composable
private fun LanguageControlStrip(
    preferences: UserPreferences,
    onClick: () -> Unit,
) {
    val activeTargets = remember(preferences.sourceLanguage, preferences.targetLanguages) {
        preferences.targetLanguages
            .filter { it != preferences.sourceLanguage }
            .ifEmpty {
                listOf(
                    com.example.model.SpeechLanguage.SPANISH,
                    com.example.model.SpeechLanguage.FRENCH,
                ).filter { it != preferences.sourceLanguage }
            }
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("language_strip_button"),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
        ) {
            Text(
                text = preferences.sourceLanguage.badge,
                fontSize = 20.sp,
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${stringResource(R.string.speaking_in_label)} ${preferences.sourceLanguage.displayName}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.translate_to_label, activeTargets.size) +
                        " · " + activeTargets.joinToString(" ") { it.badge },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = AppIcons.Tune,
                contentDescription = stringResource(R.string.settings_content_desc),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

@Composable
private fun CorrectedResultCard(
    result: SpeechAnalysisResult,
    isSpeaking: Boolean,
    onListen: () -> Unit,
    onCopy: () -> Unit,
) {
    ElevatedCard(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.result_corrected_header),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f),
                )
                FluencyScoreBadge(score = result.fluencyScore)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = result.correctedText,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontSize = 21.sp,
                    lineHeight = 30.sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )

            if (!result.hasChanges && result.corrections.isEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = FluentTheme.colors.successContainer,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = FluentTheme.colors.success,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = stringResource(R.string.result_perfect_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = FluentTheme.colors.onSuccessContainer,
                        )
                    }
                }
            }

            if (result.naturalAlternative.isNotBlank() &&
                !result.naturalAlternative.equals(result.correctedText, ignoreCase = true)
            ) {
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.result_natural_header),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "\"${result.naturalAlternative}\"",
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontStyle = FontStyle.Italic,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(onClick = onListen) {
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
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CoachInsightCard(
    coachStyleLabel: String,
    tip: String,
    hints: List<com.example.model.PronunciationHint>,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.img_coach_avatar),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape),
                )
                Column {
                    Text(
                        text = stringResource(R.string.result_coach_tip_header),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                    Text(
                        text = coachStyleLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            if (tip.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = tip,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            if (hints.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.result_pronunciation_header),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    hints.forEach { hint ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Text(
                                text = "${hint.word}  ·  ${hint.stressGuide}",
                                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    badge: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp, start = 4.dp),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}

@Composable
private fun NoticeBanner(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    containerColor: Color,
    contentColor: Color,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(12.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor,
            )
        }
    }
}
