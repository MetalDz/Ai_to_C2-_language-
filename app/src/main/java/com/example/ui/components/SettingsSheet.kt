package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.AiVoiceProfile
import com.example.model.CefrLevel
import com.example.model.CloudSyncStatus
import com.example.model.CoachStyle
import com.example.model.SpeechLanguage
import com.example.model.ThemeMode
import com.example.model.UserPreferences
import com.google.firebase.auth.FirebaseUser

private val GOAL_OPTIONS = listOf(5, 10, 15, 20)
private val REMINDER_TIME_PRESETS = listOf(
    Triple(8, 0, "8:00 AM"),
    Triple(12, 30, "12:30 PM"),
    Triple(18, 0, "6:00 PM"),
    Triple(21, 0, "9:00 PM"),
)
private val TTS_SPEED_OPTIONS = listOf(
    0.75f to "0.75× Slow",
    1.0f to "1.0× Normal",
    1.15f to "1.15× Brisk",
)

@Composable
fun GoogleAccountAvatar(
    user: FirebaseUser?,
    size: Dp = 32.dp,
    modifier: Modifier = Modifier,
) {
    val photoUrl = user?.photoUrl
    val initial = (user?.displayName?.firstOrNull() ?: user?.email?.firstOrNull() ?: 'F')
        .uppercaseChar()
        .toString()

    if (photoUrl != null) {
        AsyncImage(
            model = photoUrl,
            contentDescription = stringResource(R.string.account_avatar_content_desc),
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(CircleShape),
        )
    } else {
        Box(
            contentAlignment = Alignment.Center,
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
        ) {
            Text(
                text = initial,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsBottomSheet(
    preferences: UserPreferences,
    currentUser: FirebaseUser?,
    syncStatus: CloudSyncStatus,
    onSyncNow: () -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit,
    onSelectSourceLanguage: (SpeechLanguage) -> Unit,
    onToggleTargetLanguage: (SpeechLanguage) -> Unit,
    onSelectCoachStyle: (CoachStyle) -> Unit,
    onSelectCefrLevel: (CefrLevel) -> Unit,
    onSelectDailyGoal: (Int) -> Unit,
    onToggleReminder: (Boolean) -> Unit,
    onSelectReminderTime: (Int, Int) -> Unit,
    onSetAutoAnalyze: (Boolean) -> Unit,
    onSetAutoSpeak: (Boolean) -> Unit,
    onSetTtsSpeed: (Float) -> Unit,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onOpenVoicePicker: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showSignOutConfirm by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = AppIcons.Close,
                        contentDescription = stringResource(R.string.close_content_desc),
                    )
                }
            }

            if (currentUser != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.account_section_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            GoogleAccountAvatar(user = currentUser, size = 44.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = currentUser.displayName?.takeIf { it.isNotBlank() }
                                        ?: stringResource(R.string.account_default_name),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (!currentUser.email.isNullOrBlank()) {
                                    Text(
                                        text = currentUser.email.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    text = stringResource(R.string.account_signed_in_badge),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedButton(
                            onClick = { showSignOutConfirm = true },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("sign_out_button"),
                        ) {
                            Icon(
                                imageVector = AppIcons.AutoMirroredLogout,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(text = stringResource(R.string.account_sign_out))
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                CloudSyncCard(
                    syncStatus = syncStatus,
                    onSyncNow = onSyncNow,
                )
                Spacer(modifier = Modifier.height(18.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Source Language
            Text(
                text = stringResource(R.string.settings_source_language),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SpeechLanguage.entries.forEach { lang ->
                    val selected = lang == preferences.sourceLanguage
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectSourceLanguage(lang) },
                        label = { Text("${lang.badge} ${lang.displayName}") },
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
                        modifier = Modifier.testTag("source_lang_${lang.shortCode.lowercase()}"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Target Languages (Multi-select)
            Text(
                text = stringResource(R.string.settings_target_languages),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                SpeechLanguage.entries.forEach { lang ->
                    val selected = lang in preferences.targetLanguages
                    val isSource = lang == preferences.sourceLanguage
                    FilterChip(
                        selected = selected,
                        enabled = !isSource,
                        onClick = { onToggleTargetLanguage(lang) },
                        label = { Text("${lang.badge} ${lang.displayName}") },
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
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        modifier = Modifier.testTag("target_lang_${lang.shortCode.lowercase()}"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(16.dp))

            // Coaching Style
            Text(
                text = stringResource(R.string.settings_coach_style),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                CoachStyle.entries.forEach { style ->
                    FilterChip(
                        selected = style == preferences.coachStyle,
                        onClick = { onSelectCoachStyle(style) },
                        label = { Text(style.label) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // CEFR Proficiency Level
            Text(
                text = stringResource(R.string.settings_cefr_level),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                CefrLevel.entries.forEach { level ->
                    FilterChip(
                        selected = level == preferences.cefrLevel,
                        onClick = { onSelectCefrLevel(level) },
                        label = { Text("${level.code} · ${level.label}") },
                        modifier = Modifier.testTag("settings_cefr_${level.code.lowercase()}"),
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(16.dp))

            // Daily Goal & Reminders
            Text(
                text = stringResource(R.string.settings_goals_reminders),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.settings_daily_goal),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                GOAL_OPTIONS.forEach { mins ->
                    FilterChip(
                        selected = preferences.dailyGoalMinutes == mins,
                        onClick = { onSelectDailyGoal(mins) },
                        label = { Text("$mins min") },
                        modifier = Modifier.testTag("settings_goal_$mins"),
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            SettingSwitchRow(
                title = stringResource(R.string.settings_reminder_toggle),
                subtitle = stringResource(R.string.settings_reminder_desc),
                checked = preferences.reminderEnabled,
                onCheckedChange = onToggleReminder,
            )
            if (preferences.reminderEnabled) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.NotificationsActive,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = stringResource(R.string.settings_reminder_time),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    REMINDER_TIME_PRESETS.forEach { (hour, minute, label) ->
                        val selected = preferences.reminderHour == hour && preferences.reminderMinute == minute
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectReminderTime(hour, minute) },
                            label = { Text(label) },
                            modifier = Modifier.testTag("settings_reminder_${hour}_$minute"),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(16.dp))

            // Speech & Audio
            Text(
                text = stringResource(R.string.settings_speech_options),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(8.dp))

            SettingSwitchRow(
                title = stringResource(R.string.settings_auto_analyze),
                subtitle = stringResource(R.string.settings_auto_analyze_desc),
                checked = preferences.autoAnalyzeAfterSpeech,
                onCheckedChange = onSetAutoAnalyze,
            )

            Spacer(modifier = Modifier.height(8.dp))

            SettingSwitchRow(
                title = stringResource(R.string.settings_auto_speak),
                subtitle = stringResource(R.string.settings_auto_speak_desc),
                checked = preferences.autoSpeakFirstTranslation,
                onCheckedChange = onSetAutoSpeak,
            )

            Spacer(modifier = Modifier.height(14.dp))

            val activeVoice = remember(preferences.aiVoiceId) { AiVoiceProfile.fromId(preferences.aiVoiceId) }
            Surface(
                onClick = onOpenVoicePicker,
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_ai_voice_card"),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    Icon(
                        imageVector = AppIcons.RecordVoiceOver,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_ai_voice_title),
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val modeLabel = if (preferences.useAiVoice) "AI Studio" else "Offline"
                        val regionSuffix = if (preferences.englishRegion.englishBcp47 != null) " · ${preferences.englishRegion.shortBadge}" else ""
                        Text(
                            text = "${activeVoice.displayName} (${activeVoice.gender.label} · ${activeVoice.styleLabel}) · $modeLabel$regionSuffix",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = stringResource(R.string.settings_ai_voice_change),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.settings_tts_speed),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(8.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                TTS_SPEED_OPTIONS.forEachIndexed { index, (rate, label) ->
                    val selected = kotlin.math.abs(preferences.ttsSpeed - rate) < 0.08f
                    SegmentedButton(
                        selected = selected,
                        onClick = { onSetTtsSpeed(rate) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = TTS_SPEED_OPTIONS.size),
                    ) {
                        Text(label, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.settings_appearance),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(8.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = preferences.themeMode == mode,
                        onClick = { onSelectThemeMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = ThemeMode.entries.size,
                        ),
                    ) {
                        Text(mode.label, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }

    if (showSignOutConfirm) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirm = false },
            title = { Text(stringResource(R.string.account_sign_out_confirm_title)) },
            text = { Text(stringResource(R.string.account_sign_out_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        showSignOutConfirm = false
                        onSignOut()
                    },
                    modifier = Modifier.testTag("confirm_sign_out_button"),
                ) {
                    Text(
                        text = stringResource(R.string.account_sign_out),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirm = false }) {
                    Text(stringResource(R.string.account_cancel))
                }
            },
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
            .padding(vertical = 6.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
        )
    }
}

@Composable
private fun CloudSyncCard(
    syncStatus: CloudSyncStatus,
    onSyncNow: () -> Unit,
) {
    val (statusText, isError, isSyncing) = when (syncStatus) {
        is CloudSyncStatus.Idle -> Triple(stringResource(R.string.settings_sync_idle), false, false)
        is CloudSyncStatus.Syncing -> Triple(stringResource(R.string.settings_sync_syncing), false, true)
        is CloudSyncStatus.Synced -> Triple(stringResource(R.string.settings_sync_synced), false, false)
        is CloudSyncStatus.Error -> Triple(syncStatus.message, true, false)
    }

    Text(
        text = stringResource(R.string.settings_sync_title),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
        ) {
            if (isSyncing) {
                CircularProgressIndicator(
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(20.dp),
                )
            } else {
                Icon(
                    imageVector = when {
                        isError -> AppIcons.CloudOff
                        syncStatus is CloudSyncStatus.Synced -> AppIcons.CloudDone
                        else -> AppIcons.Sync
                    },
                    contentDescription = null,
                    tint = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = onSyncNow,
                enabled = !isSyncing,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("settings_sync_now_button"),
            ) {
                Text(
                    text = stringResource(R.string.settings_sync_now),
                    style = MaterialTheme.typography.labelMedium,
                )
            }
        }
    }
}

