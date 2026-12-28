package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AiVoiceProfile
import com.example.model.RegionalAccent
import com.example.model.SpeechLanguage
import com.example.model.VoiceGender
import com.example.ui.theme.FluentTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun VoicePickerSheet(
    selectedVoice: AiVoiceProfile,
    useAiVoice: Boolean,
    englishRegion: RegionalAccent,
    previewLanguage: SpeechLanguage,
    activeUtteranceId: String?,
    loadingUtteranceId: String?,
    onSelectVoice: (AiVoiceProfile) -> Unit,
    onToggleUseAiVoice: (Boolean) -> Unit,
    onSelectEnglishRegion: (RegionalAccent) -> Unit,
    onPreviewVoice: (AiVoiceProfile, SpeechLanguage) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedGender by remember(selectedVoice.gender) { mutableStateOf(selectedVoice.gender) }
    val voices = remember(selectedGender) { AiVoiceProfile.forGender(selectedGender) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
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
                        text = stringResource(R.string.voice_picker_title),
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.voice_picker_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("voice_picker_close"),
                ) {
                    Icon(
                        imageVector = AppIcons.Close,
                        contentDescription = stringResource(R.string.close_content_desc),
                    )
                }
            }

            // AI Studio vs Offline Toggle Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.AutoAwesome,
                        contentDescription = null,
                        tint = if (useAiVoice) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (useAiVoice) {
                                stringResource(R.string.voice_engine_ai_title)
                            } else {
                                stringResource(R.string.voice_engine_device_title)
                            },
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (useAiVoice) {
                                stringResource(R.string.voice_engine_ai_desc)
                            } else {
                                stringResource(R.string.voice_engine_device_desc)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = useAiVoice,
                        onCheckedChange = onToggleUseAiVoice,
                        modifier = Modifier.testTag("voice_engine_switch"),
                    )
                }
            }

            // Gender Switcher (5 Male / 5 Female)
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                VoiceGender.entries.forEachIndexed { index, gender ->
                    val count = AiVoiceProfile.forGender(gender).size
                    SegmentedButton(
                        selected = selectedGender == gender,
                        onClick = { selectedGender = gender },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = VoiceGender.entries.size,
                        ),
                        modifier = Modifier.testTag("voice_gender_${gender.name.lowercase()}"),
                    ) {
                        Text(
                            text = "${gender.label} ($count)",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }

            // 5 Distinct Voices for the Selected Gender
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                voices.forEach { voice ->
                    val isSelected = voice == selectedVoice
                    val previewId = "voice_preview_${voice.id}"
                    val isPlaying = activeUtteranceId == previewId
                    val isLoading = loadingUtteranceId == previewId

                    Surface(
                        onClick = { onSelectVoice(voice) },
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        border = BorderStroke(
                            width = if (isSelected) 1.5.dp else 1.dp,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_option_${voice.id}"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else if (voice.gender == VoiceGender.MALE) {
                                    MaterialTheme.colorScheme.secondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.tertiaryContainer
                                },
                                modifier = Modifier.size(40.dp),
                            ) {
                                Icon(
                                    imageVector = if (isSelected) AppIcons.Check else AppIcons.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else if (voice.gender == VoiceGender.MALE) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    },
                                    modifier = Modifier.padding(10.dp),
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(
                                        text = voice.displayName,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(99.dp),
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHighest
                                        },
                                    ) {
                                        Text(
                                            text = voice.styleLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = voice.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }

                            IconButton(
                                onClick = {
                                    onSelectVoice(voice)
                                    onPreviewVoice(voice, previewLanguage)
                                },
                                modifier = Modifier.testTag("voice_preview_${voice.id}"),
                            ) {
                                when {
                                    isLoading -> CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    isPlaying -> Icon(
                                        imageVector = AppIcons.Stop,
                                        contentDescription = stringResource(R.string.voice_stop_preview),
                                        tint = FluentTheme.colors.recording,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    else -> Icon(
                                        imageVector = AppIcons.PlayArrow,
                                        contentDescription = stringResource(R.string.voice_preview_desc, voice.displayName),
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // English Regional Accent Picker
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.voice_english_region_title),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                RegionalAccent.entries.forEach { region ->
                    val selected = englishRegion == region
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectEnglishRegion(region) },
                        label = {
                            Text(
                                text = region.label,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        },
                        leadingIcon = if (selected) {
                            {
                                Icon(
                                    imageVector = AppIcons.Check,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        } else {
                            null
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("voice_region_${region.name.lowercase()}"),
                    )
                }
            }
            Spacer(modifier = Modifier.width(1.dp))
        }
    }
}
