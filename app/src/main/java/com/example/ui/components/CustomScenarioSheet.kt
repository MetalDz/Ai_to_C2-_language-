package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CefrLevel
import com.example.model.SpeechLanguage

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreateCustomScenarioSheet(
    initialLanguage: SpeechLanguage,
    initialLevel: CefrLevel,
    onSave: (title: String, contextPrompt: String, starterPrompt: String, language: SpeechLanguage, level: CefrLevel) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by remember { mutableStateOf("") }
    var contextPrompt by remember { mutableStateOf("") }
    var starterPrompt by remember { mutableStateOf("") }
    var selectedLanguage by remember { mutableStateOf(initialLanguage) }
    var selectedLevel by remember { mutableStateOf(initialLevel) }
    var showError by remember { mutableStateOf(false) }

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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.custom_scenario_title),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.close_content_desc),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it.take(80)
                    showError = false
                },
                label = { Text(stringResource(R.string.custom_scenario_name_label)) },
                placeholder = { Text(stringResource(R.string.custom_scenario_name_hint)) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_scenario_title_input"),
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = contextPrompt,
                onValueChange = {
                    contextPrompt = it.take(800)
                    showError = false
                },
                label = { Text(stringResource(R.string.custom_scenario_context_label)) },
                placeholder = { Text(stringResource(R.string.custom_scenario_context_hint)) },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_scenario_context_input"),
            )

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = starterPrompt,
                onValueChange = {
                    starterPrompt = it.take(400)
                    showError = false
                },
                label = { Text(stringResource(R.string.custom_scenario_starter_label)) },
                placeholder = { Text(stringResource(R.string.custom_scenario_starter_hint)) },
                minLines = 2,
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("custom_scenario_starter_input"),
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = stringResource(R.string.coach_language_label),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                SpeechLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = lang == selectedLanguage,
                        onClick = { selectedLanguage = lang },
                        label = { Text("${lang.badge} ${lang.shortCode}", style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = stringResource(R.string.coach_level_label),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                CefrLevel.entries.forEach { level ->
                    FilterChip(
                        selected = level == selectedLevel,
                        onClick = { selectedLevel = level },
                        label = { Text("${level.code} · ${level.label}", style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }

            if (showError) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.custom_scenario_empty_error),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = {
                    if (title.isBlank() || contextPrompt.isBlank() || starterPrompt.isBlank()) {
                        showError = true
                    } else {
                        onSave(title.trim(), contextPrompt.trim(), starterPrompt.trim(), selectedLanguage, selectedLevel)
                    }
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("custom_scenario_save_button"),
            ) {
                Text(stringResource(R.string.custom_scenario_save))
            }
        }
    }
}
