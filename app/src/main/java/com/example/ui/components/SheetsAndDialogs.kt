package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AttachFile
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.model.AppMode
import com.example.data.model.AppSettings
import com.example.data.model.AppUpdateInfo
import com.example.data.model.GeminiModelOption
import com.example.data.model.LocalNoteUi
import com.example.data.model.PersonaPreset
import com.example.data.model.ThinkingBudgetOption
import com.example.ui.viewmodel.UpdateUiState
import com.example.util.ImageCompressor
import com.example.util.IntentActions
import com.example.ui.theme.GeminiBlack
import com.example.ui.theme.GeminiChipBg
import com.example.ui.theme.GeminiChipBorder
import com.example.ui.theme.GeminiDivider
import com.example.ui.theme.GeminiErrorRed
import com.example.ui.theme.GeminiGlowBlue
import com.example.ui.theme.GeminiInputBg
import com.example.ui.theme.GeminiPrimaryBlue
import com.example.ui.theme.GeminiSoftBlue
import com.example.ui.theme.GeminiSuccess
import com.example.ui.theme.GeminiSurface
import com.example.ui.theme.GeminiTextPrimary
import com.example.ui.theme.GeminiTextSecondary
import com.example.ui.theme.GeminiTextTertiary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AttachmentPickerSheet(
    currentMode: AppMode,
    onSelectMode: (AppMode) -> Unit,
    onDismiss: () -> Unit,
    onPickImage: () -> Unit,
    onOpenCamera: () -> Unit,
    onPickTextFile: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GeminiSurface,
        contentColor = GeminiTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Mode",
                style = MaterialTheme.typography.labelLarge,
                color = GeminiTextSecondary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AppMode.entries.forEach { option ->
                    val selected = option == currentMode
                    Surface(
                        onClick = {
                            onSelectMode(option)
                            onDismiss()
                        },
                        color = if (selected) GeminiTextPrimary else GeminiInputBg,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, if (selected) GeminiTextPrimary else GeminiChipBorder),
                        modifier = Modifier.testTag("mode_toggle_${option.name.lowercase()}")
                    ) {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                            ),
                            color = if (selected) GeminiBlack else GeminiTextPrimary,
                            modifier = Modifier.padding(horizontal = 15.dp, vertical = 9.dp)
                        )
                    }
                }
            }
            HorizontalDivider(color = GeminiDivider, modifier = Modifier.padding(vertical = 2.dp))
            Text(
                text = stringResource(R.string.attach_sheet_title),
                style = MaterialTheme.typography.titleMedium,
                color = GeminiTextPrimary
            )
            AttachmentOptionRow(
                icon = Icons.Outlined.PhotoLibrary,
                title = "Photos (multi-select)",
                subtitle = "Compressed to ≤1024px to save RAM",
                tag = "attach_option_gallery",
                onClick = {
                    onDismiss()
                    onPickImage()
                }
            )
            AttachmentOptionRow(
                icon = Icons.Outlined.CameraAlt,
                title = stringResource(R.string.attach_camera),
                subtitle = stringResource(R.string.attach_camera_desc),
                tag = "attach_option_camera",
                onClick = {
                    onDismiss()
                    onOpenCamera()
                }
            )
            AttachmentOptionRow(
                icon = Icons.Outlined.AttachFile,
                title = "Files, docs, code & media",
                subtitle = "Select multiple PDFs, text, audio, video, or binaries",
                tag = "attach_option_file",
                onClick = {
                    onDismiss()
                    onPickTextFile()
                }
            )
        }
    }
}

@Composable
private fun AttachmentOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = GeminiInputBg,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, GeminiChipBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(GeminiGlowBlue.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = GeminiSoftBlue,
                    modifier = Modifier.size(21.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.titleSmall, color = GeminiTextPrimary)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = GeminiTextSecondary)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSettingsSheet(
    settings: AppSettings,
    updateState: UpdateUiState,
    notesCount: Int,
    onDismiss: () -> Unit,
    onSelectDefaultModel: (GeminiModelOption) -> Unit,
    onSelectThinkingBudget: (ThinkingBudgetOption) -> Unit,
    onToggleSearchGrounding: (Boolean) -> Unit,
    onToggleStreaming: (Boolean) -> Unit,
    onToggleFollowUps: (Boolean) -> Unit,
    onToggleAutoSpeakVoice: (Boolean) -> Unit,
    onSelectPersona: (PersonaPreset) -> Unit,
    onSaveCustomPrompt: (String) -> Unit,
    onToggleAutoCheckUpdates: (Boolean) -> Unit,
    onSaveGithubRepo: (String) -> Unit,
    onCheckUpdates: (String) -> Unit,
    onDownloadUpdate: (AppUpdateInfo) -> Unit,
    onInstallUpdate: (String) -> Unit,
    onOpenNotes: () -> Unit,
    onClearHistoryClick: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var customDraft by remember(settings.customSystemInstruction) {
        mutableStateOf(settings.customSystemInstruction)
    }
    var repoDraft by remember(settings.githubRepo) {
        mutableStateOf(settings.githubRepo)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GeminiSurface,
        contentColor = GeminiTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineSmall,
                color = GeminiTextPrimary
            )

            // Firebase AI Logic status pill (no API key dialog needed!)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(GeminiChipBg)
                    .border(1.dp, GeminiChipBorder, RoundedCornerShape(14.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = GeminiSuccess,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.settings_ai_status_title),
                        style = MaterialTheme.typography.titleSmall,
                        color = GeminiTextPrimary
                    )
                    Text(
                        text = stringResource(R.string.settings_ai_status_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = GeminiTextSecondary
                    )
                }
            }

            // Default model selector
            Text(
                text = stringResource(R.string.settings_default_model),
                style = MaterialTheme.typography.labelLarge,
                color = GeminiTextSecondary
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                GeminiModelOption.entries.forEach { option ->
                    val selected = option == settings.defaultModel
                    Surface(
                        onClick = { onSelectDefaultModel(option) },
                        color = if (selected) GeminiGlowBlue.copy(alpha = 0.5f) else GeminiInputBg,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(
                            1.dp,
                            if (selected) GeminiPrimaryBlue else GeminiChipBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = option.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = GeminiTextPrimary
                                )
                                Text(
                                    text = option.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = GeminiTextSecondary
                                )
                            }
                            Text(
                                text = option.badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) GeminiSoftBlue else GeminiTextTertiary
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = GeminiDivider)

            Text(
                text = "Thinking budget (Think mode)",
                style = MaterialTheme.typography.labelLarge,
                color = GeminiTextSecondary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThinkingBudgetOption.entries.forEach { option ->
                    val active = option == settings.thinkingBudget
                    Surface(
                        onClick = { onSelectThinkingBudget(option) },
                        color = if (active) GeminiGlowBlue else GeminiChipBg,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, if (active) GeminiPrimaryBlue else GeminiChipBorder)
                    ) {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) GeminiTextPrimary else GeminiTextSecondary,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = GeminiDivider)

            // Toggles
            SettingsSwitchRow(
                title = stringResource(R.string.settings_search_grounding),
                subtitle = stringResource(R.string.settings_search_grounding_desc),
                checked = settings.searchGroundingEnabled,
                onCheckedChange = onToggleSearchGrounding
            )
            SettingsSwitchRow(
                title = stringResource(R.string.settings_streaming),
                subtitle = stringResource(R.string.settings_streaming_desc),
                checked = settings.streamingEnabled,
                onCheckedChange = onToggleStreaming
            )
            SettingsSwitchRow(
                title = stringResource(R.string.settings_follow_ups),
                subtitle = stringResource(R.string.settings_follow_ups_desc),
                checked = settings.followUpsEnabled,
                onCheckedChange = onToggleFollowUps
            )
            SettingsSwitchRow(
                title = "Auto-speak in Voice mode",
                subtitle = "Read replies aloud automatically using native TTS",
                checked = settings.autoSpeakVoiceMode,
                onCheckedChange = onToggleAutoSpeakVoice
            )

            HorizontalDivider(color = GeminiDivider)

            // Assistant persona presets
            Text(
                text = stringResource(R.string.settings_persona),
                style = MaterialTheme.typography.labelLarge,
                color = GeminiTextSecondary
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PersonaPreset.entries.forEach { preset ->
                    val active = preset == settings.personaPreset
                    Surface(
                        onClick = { onSelectPersona(preset) },
                        color = if (active) GeminiGlowBlue else GeminiChipBg,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, if (active) GeminiPrimaryBlue else GeminiChipBorder)
                    ) {
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (active) GeminiTextPrimary else GeminiTextSecondary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                        )
                    }
                }
            }

            if (settings.personaPreset == PersonaPreset.CUSTOM) {
                OutlinedTextField(
                    value = customDraft,
                    onValueChange = { customDraft = it },
                    label = { Text(stringResource(R.string.settings_custom_prompt)) },
                    minLines = 2,
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GeminiPrimaryBlue,
                        unfocusedBorderColor = GeminiChipBorder,
                        focusedTextColor = GeminiTextPrimary,
                        unfocusedTextColor = GeminiTextPrimary,
                        focusedLabelColor = GeminiSoftBlue,
                        unfocusedLabelColor = GeminiTextSecondary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onSaveCustomPrompt(customDraft) },
                    colors = ButtonDefaults.buttonColors(containerColor = GeminiSoftBlue, contentColor = GeminiBlack),
                    modifier = Modifier.align(Alignment.End)
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }

            HorizontalDivider(color = GeminiDivider)

            // GitHub Releases Auto-Update section
            AppUpdatesSection(
                repoDraft = repoDraft,
                autoCheckEnabled = settings.autoCheckUpdates,
                updateState = updateState,
                onRepoDraftChange = { repoDraft = it },
                onToggleAutoCheck = onToggleAutoCheckUpdates,
                onSaveRepo = { onSaveGithubRepo(repoDraft) },
                onCheckNow = {
                    onSaveGithubRepo(repoDraft)
                    onCheckUpdates(repoDraft)
                },
                onDownload = onDownloadUpdate,
                onInstall = onInstallUpdate
            )

            // Low-RAM summary info
            Text(
                text = "Active context: last 12 messages • full Markdown formatting • images compressed to ≤1024px",
                style = MaterialTheme.typography.labelSmall,
                color = GeminiTextTertiary
            )

            HorizontalDivider(color = GeminiDivider)

            // Quick Actions
            Surface(
                onClick = {
                    onDismiss()
                    onOpenNotes()
                },
                color = GeminiInputBg,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.StickyNote2,
                            contentDescription = null,
                            tint = GeminiSoftBlue,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = stringResource(R.string.settings_manage_notes),
                            style = MaterialTheme.typography.titleSmall,
                            color = GeminiTextPrimary
                        )
                    }
                    Text(
                        text = "$notesCount saved",
                        style = MaterialTheme.typography.labelMedium,
                        color = GeminiTextSecondary
                    )
                }
            }

            Surface(
                onClick = {
                    onDismiss()
                    onClearHistoryClick()
                },
                color = GeminiChipBg,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, GeminiErrorRed.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = GeminiErrorRed,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.settings_clear_history),
                        style = MaterialTheme.typography.titleSmall,
                        color = GeminiErrorRed
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = GeminiTextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = GeminiTextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = GeminiBlack,
                checkedTrackColor = GeminiSoftBlue,
                uncheckedThumbColor = GeminiTextSecondary,
                uncheckedTrackColor = GeminiInputBg
            )
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LocalNotesSheet(
    notes: List<LocalNoteUi>,
    onDismiss: () -> Unit,
    onAddNote: (String, String) -> Unit,
    onDeleteNote: (Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showEditor by remember { mutableStateOf(false) }
    var titleDraft by remember { mutableStateOf("") }
    var contentDraft by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GeminiSurface,
        contentColor = GeminiTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.notes_sheet_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = GeminiTextPrimary
                )
                IconButton(onClick = { showEditor = !showEditor }) {
                    Icon(
                        imageVector = Icons.Outlined.Add,
                        contentDescription = "Add note",
                        tint = GeminiSoftBlue
                    )
                }
            }

            if (showEditor) {
                OutlinedTextField(
                    value = titleDraft,
                    onValueChange = { titleDraft = it },
                    label = { Text("Title") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GeminiPrimaryBlue,
                        unfocusedBorderColor = GeminiChipBorder,
                        focusedTextColor = GeminiTextPrimary,
                        unfocusedTextColor = GeminiTextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = contentDraft,
                    onValueChange = { contentDraft = it },
                    label = { Text("Note") },
                    minLines = 2,
                    maxLines = 4,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = GeminiPrimaryBlue,
                        unfocusedBorderColor = GeminiChipBorder,
                        focusedTextColor = GeminiTextPrimary,
                        unfocusedTextColor = GeminiTextPrimary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = {
                        showEditor = false
                        titleDraft = ""
                        contentDraft = ""
                    }) {
                        Text(stringResource(R.string.action_cancel), color = GeminiTextSecondary)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Button(
                        onClick = {
                            onAddNote(titleDraft, contentDraft)
                            showEditor = false
                            titleDraft = ""
                            contentDraft = ""
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = GeminiSoftBlue, contentColor = GeminiBlack)
                    ) {
                        Text(stringResource(R.string.action_save))
                    }
                }
            }

            if (notes.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.notes_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = GeminiTextSecondary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(notes, key = { it.id }) { note ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(GeminiInputBg)
                                .border(1.dp, GeminiChipBorder, RoundedCornerShape(14.dp))
                                .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = note.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = GeminiTextPrimary
                                )
                                if (note.content.isNotBlank()) {
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = note.content,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = GeminiTextSecondary
                                    )
                                }
                            }
                            IconButton(onClick = { onDeleteNote(note.id) }) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = stringResource(R.string.cd_delete_note),
                                    tint = GeminiTextTertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ConfirmClearHistoryDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = GeminiSurface,
        titleContentColor = GeminiTextPrimary,
        textContentColor = GeminiTextSecondary,
        title = { Text(stringResource(R.string.confirm_clear_title)) },
        text = { Text(stringResource(R.string.confirm_clear_desc)) },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel), color = GeminiTextSecondary)
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.action_clear), color = GeminiErrorRed)
            }
        }
    )
}

@Composable
private fun AppUpdatesSection(
    repoDraft: String,
    autoCheckEnabled: Boolean,
    updateState: UpdateUiState,
    onRepoDraftChange: (String) -> Unit,
    onToggleAutoCheck: (Boolean) -> Unit,
    onSaveRepo: () -> Unit,
    onCheckNow: () -> Unit,
    onDownload: (AppUpdateInfo) -> Unit,
    onInstall: (String) -> Unit
) {
    val commitSuffix = BuildConfig.GIT_COMMIT_SHA.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.SystemUpdate,
                    contentDescription = null,
                    tint = GeminiSoftBlue,
                    modifier = Modifier.size(19.dp)
                )
                Text(
                    text = stringResource(R.string.settings_updates_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = GeminiTextSecondary
                )
            }
            Text(
                text = "v${BuildConfig.VERSION_NAME}$commitSuffix",
                style = MaterialTheme.typography.labelSmall,
                color = GeminiTextTertiary
            )
        }

        SettingsSwitchRow(
            title = stringResource(R.string.settings_auto_update_check),
            subtitle = stringResource(R.string.settings_auto_update_desc),
            checked = autoCheckEnabled,
            onCheckedChange = onToggleAutoCheck
        )

        OutlinedTextField(
            value = repoDraft,
            onValueChange = onRepoDraftChange,
            label = { Text(stringResource(R.string.settings_repo_label)) },
            placeholder = { Text("username/gemini-lite") },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = GeminiPrimaryBlue,
                unfocusedBorderColor = GeminiChipBorder,
                focusedTextColor = GeminiTextPrimary,
                unfocusedTextColor = GeminiTextPrimary,
                focusedLabelColor = GeminiSoftBlue,
                unfocusedLabelColor = GeminiTextSecondary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("settings_github_repo_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onSaveRepo,
                border = BorderStroke(1.dp, GeminiChipBorder),
                modifier = Modifier.testTag("settings_save_repo_button")
            ) {
                Text(stringResource(R.string.action_save), color = GeminiTextPrimary)
            }
            Button(
                onClick = onCheckNow,
                enabled = updateState !is UpdateUiState.Checking && updateState !is UpdateUiState.Downloading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = GeminiSoftBlue,
                    contentColor = GeminiBlack
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("settings_check_updates_button")
            ) {
                if (updateState is UpdateUiState.Checking) {
                    CircularProgressIndicator(
                        color = GeminiBlack,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(stringResource(R.string.settings_check_updates))
            }
        }

        when (updateState) {
            UpdateUiState.Idle -> Unit
            UpdateUiState.Checking -> {
                Text(
                    text = "Checking GitHub Releases…",
                    style = MaterialTheme.typography.bodySmall,
                    color = GeminiTextSecondary
                )
            }
            is UpdateUiState.UpToDate -> {
                val tail = updateState.latestTag?.let { " (latest: $it)" }.orEmpty()
                Text(
                    text = "You're up to date on v${updateState.currentVersion}$tail.",
                    style = MaterialTheme.typography.bodySmall,
                    color = GeminiSuccess
                )
            }
            is UpdateUiState.UpdateAvailable -> {
                val context = LocalContext.current
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(GeminiGlowBlue.copy(alpha = 0.35f))
                        .border(1.dp, GeminiPrimaryBlue.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "New build: ${updateState.info.tagName}",
                                style = MaterialTheme.typography.titleSmall,
                                color = GeminiTextPrimary
                            )
                            val sizeText = if (updateState.info.apkSizeBytes > 0L) {
                                ImageCompressor.formatBytes(updateState.info.apkSizeBytes)
                            } else {
                                "APK ready"
                            }
                            Text(
                                text = sizeText,
                                style = MaterialTheme.typography.bodySmall,
                                color = GeminiTextSecondary
                            )
                        }
                        Button(
                            onClick = { onDownload(updateState.info) },
                            colors = ButtonDefaults.buttonColors(containerColor = GeminiSoftBlue, contentColor = GeminiBlack)
                        ) {
                            Text(stringResource(R.string.action_download_update))
                        }
                    }
                    TextButton(
                        onClick = { IntentActions.openUrl(context, updateState.info.downloadUrl) },
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Download in browser", color = GeminiSoftBlue)
                    }
                }
            }
            is UpdateUiState.Downloading -> {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Downloading ${updateState.info.tagName}… ${(updateState.progress * 100).toInt()}%",
                        style = MaterialTheme.typography.bodySmall,
                        color = GeminiSoftBlue
                    )
                    LinearProgressIndicator(
                        progress = { updateState.progress.coerceIn(0f, 1f) },
                        color = GeminiPrimaryBlue,
                        trackColor = GeminiChipBg,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            is UpdateUiState.ReadyToInstall -> {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${updateState.info.tagName} ready to install",
                        style = MaterialTheme.typography.bodySmall,
                        color = GeminiSuccess,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { onInstall(updateState.apkPath) },
                        colors = ButtonDefaults.buttonColors(containerColor = GeminiSoftBlue, contentColor = GeminiBlack)
                    ) {
                        Text(stringResource(R.string.action_install_update))
                    }
                }
            }
            is UpdateUiState.Error -> {
                Text(
                    text = updateState.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = GeminiErrorRed
                )
            }
        }
    }
}

@Composable
fun AppUpdateAvailableDialog(
    updateState: UpdateUiState,
    onDismiss: () -> Unit,
    onDownload: (AppUpdateInfo) -> Unit,
    onInstall: (String) -> Unit
) {
    when (updateState) {
        is UpdateUiState.UpdateAvailable -> {
            val info = updateState.info
            val sizeLabel = if (info.apkSizeBytes > 0L) ImageCompressor.formatBytes(info.apkSizeBytes) else "APK"
            val commitLabel = info.commitSha?.let { " • commit $it" }.orEmpty()
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = GeminiSurface,
                titleContentColor = GeminiTextPrimary,
                textContentColor = GeminiTextSecondary,
                icon = {
                    Icon(
                        imageVector = Icons.Outlined.SystemUpdate,
                        contentDescription = null,
                        tint = GeminiSoftBlue
                    )
                },
                title = { Text("Update available (${info.tagName})") },
                text = {
                    val context = LocalContext.current
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "${info.apkName} ($sizeLabel$commitLabel)",
                            style = MaterialTheme.typography.labelMedium,
                            color = GeminiSoftBlue
                        )
                        if (info.releaseNotes.isNotBlank()) {
                            Text(
                                text = info.releaseNotes.take(360),
                                style = MaterialTheme.typography.bodySmall,
                                color = GeminiTextSecondary
                            )
                        }
                        TextButton(
                            onClick = { IntentActions.openUrl(context, info.downloadUrl) },
                            modifier = Modifier.testTag("dialog_download_browser_button")
                        ) {
                            Text("Open APK link in browser", color = GeminiSoftBlue)
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.action_later), color = GeminiTextSecondary)
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { onDownload(info) },
                        colors = ButtonDefaults.buttonColors(containerColor = GeminiSoftBlue, contentColor = GeminiBlack),
                        modifier = Modifier.testTag("dialog_download_update_button")
                    ) {
                        Text(stringResource(R.string.action_download_update))
                    }
                }
            )
        }
        is UpdateUiState.Downloading -> {
            AlertDialog(
                onDismissRequest = {},
                containerColor = GeminiSurface,
                titleContentColor = GeminiTextPrimary,
                textContentColor = GeminiTextSecondary,
                title = { Text("Downloading ${updateState.info.tagName}…") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        LinearProgressIndicator(
                            progress = { updateState.progress.coerceIn(0f, 1f) },
                            color = GeminiPrimaryBlue,
                            trackColor = GeminiChipBg,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "${(updateState.progress * 100).toInt()}% complete",
                            style = MaterialTheme.typography.bodySmall,
                            color = GeminiTextSecondary
                        )
                    }
                },
                confirmButton = {}
            )
        }
        is UpdateUiState.ReadyToInstall -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = GeminiSurface,
                titleContentColor = GeminiTextPrimary,
                textContentColor = GeminiTextSecondary,
                title = { Text("Ready to install ${updateState.info.tagName}") },
                text = {
                    val context = LocalContext.current
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("The latest APK finished downloading. Tap Install to update Gemini Lite.")
                        Text(
                            text = "If Android says \"App not installed\", uninstall the previous copy once (different signing key) and install again.",
                            style = MaterialTheme.typography.bodySmall,
                            color = GeminiTextTertiary
                        )
                        TextButton(
                            onClick = { IntentActions.openUrl(context, updateState.info.downloadUrl) }
                        ) {
                            Text("Open APK link in browser", color = GeminiSoftBlue)
                        }
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.action_later), color = GeminiTextSecondary)
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { onInstall(updateState.apkPath) },
                        colors = ButtonDefaults.buttonColors(containerColor = GeminiSoftBlue, contentColor = GeminiBlack),
                        modifier = Modifier.testTag("dialog_install_update_button")
                    ) {
                        Text(stringResource(R.string.action_install_update))
                    }
                }
            )
        }
        else -> Unit
    }
}
