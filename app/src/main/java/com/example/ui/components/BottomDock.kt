package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.VideoFile
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AppMode
import com.example.data.model.AttachmentType
import com.example.data.model.PendingAttachment
import com.example.data.model.ThinkingBudgetOption
import com.example.ui.theme.GeminiBlack
import com.example.ui.theme.GeminiChipBg
import com.example.ui.theme.GeminiChipBorder
import com.example.ui.theme.GeminiInputBg
import com.example.ui.theme.GeminiPrimaryBlue
import com.example.ui.theme.GeminiSoftBlue
import com.example.ui.theme.GeminiTextPrimary
import com.example.ui.theme.GeminiTextSecondary
import com.example.ui.theme.GeminiWarning
import com.example.ui.theme.fontFamilyForText
import com.example.util.ImageCompressor
import java.io.File

@Composable
fun GeminiBottomDock(
    mode: AppMode,
    thinkingBudget: ThinkingBudgetOption,
    composerText: String,
    attachments: List<PendingAttachment>,
    isGenerating: Boolean,
    onModeChange: (AppMode) -> Unit,
    onThinkingBudgetChange: (ThinkingBudgetOption) -> Unit,
    onTextChange: (String) -> Unit,
    onAttachClick: () -> Unit,
    onRemoveAttachment: (String) -> Unit,
    onVoiceClick: () -> Unit,
    onSendClick: () -> Unit,
    onStopClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val canSend = (composerText.isNotBlank() || attachments.isNotEmpty()) && attachments.none { it.isPreparing }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Only show a compact mode pill when a non-Chat mode is active, keeping default Chat identical to the reference screenshots.
        if (mode != AppMode.CHAT) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val icon = when (mode) {
                    AppMode.TASK -> Icons.Rounded.Bolt
                    AppMode.THINK -> Icons.Outlined.Psychology
                    AppMode.SEARCH -> Icons.Outlined.Public
                    AppMode.CANVAS -> Icons.Outlined.Description
                    AppMode.VOICE -> Icons.Outlined.GraphicEq
                    AppMode.CHAT -> Icons.Rounded.Add
                }
                Surface(
                    onClick = { onModeChange(AppMode.CHAT) },
                    color = GeminiChipBg,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, GeminiChipBorder),
                    modifier = Modifier.testTag("active_mode_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = GeminiSoftBlue,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (mode == AppMode.THINK) "Think • ${thinkingBudget.label}" else mode.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = GeminiTextPrimary
                        )
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = "Switch back to Chat",
                            tint = GeminiTextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                if (mode == AppMode.THINK) {
                    ThinkingBudgetOption.entries.forEach { option ->
                        val active = option == thinkingBudget
                        Surface(
                            onClick = { onThinkingBudgetChange(option) },
                            color = if (active) GeminiInputBg else GeminiBlack,
                            shape = RoundedCornerShape(50),
                            border = BorderStroke(1.dp, if (active) GeminiSoftBlue else GeminiChipBorder)
                        ) {
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) GeminiTextPrimary else GeminiTextSecondary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }

        // Scrollable multi-file attachment strip (hidden when empty)
        if (attachments.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                attachments.forEach { attachment ->
                    AttachmentPreviewChip(
                        attachment = attachment,
                        onRemove = { onRemoveAttachment(attachment.id) }
                    )
                }
            }
        }

        // Minimal full-width pill input bar matching the reference Gemini screenshots (#1E1F20, + / Ask Gemini / mic)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(GeminiInputBg)
                .padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            IconButton(
                onClick = onAttachClick,
                modifier = Modifier.testTag("input_attach_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = stringResource(R.string.cd_attach),
                    tint = GeminiTextPrimary,
                    modifier = Modifier.size(26.dp)
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = 13.dp, horizontal = 4.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (composerText.isEmpty()) {
                    Text(
                        text = mode.shortHint,
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontSize = 16.5.sp,
                            fontWeight = FontWeight.Normal
                        ),
                        color = GeminiTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = composerText,
                    onValueChange = onTextChange,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = fontFamilyForText(composerText),
                        fontSize = 16.5.sp,
                        lineHeight = 23.sp,
                        color = GeminiTextPrimary
                    ),
                    cursorBrush = SolidColor(GeminiTextPrimary),
                    maxLines = 5,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        imeAction = ImeAction.Send
                    ),
                    keyboardActions = KeyboardActions(
                        onSend = { if (canSend && !isGenerating) onSendClick() }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_input_field")
                )
            }

            val actionState = when {
                isGenerating -> 2
                canSend -> 1
                else -> 0
            }
            AnimatedContent(
                targetState = actionState,
                transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(150)) },
                label = "composerAction"
            ) { state ->
                when (state) {
                    2 -> IconButton(
                        onClick = onStopClick,
                        modifier = Modifier.testTag("stop_generation_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(GeminiTextPrimary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = stringResource(R.string.cd_stop_generating),
                                tint = GeminiBlack,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    1 -> IconButton(
                        onClick = onSendClick,
                        modifier = Modifier.testTag("send_message_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(GeminiTextPrimary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = stringResource(R.string.cd_send_message),
                                tint = GeminiBlack,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }

                    else -> IconButton(
                        onClick = onVoiceClick,
                        modifier = Modifier.testTag("voice_input_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Mic,
                            contentDescription = stringResource(R.string.cd_voice_input),
                            tint = if (mode == AppMode.VOICE) GeminiSoftBlue else GeminiTextPrimary,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AttachmentPreviewChip(
    attachment: PendingAttachment,
    onRemove: () -> Unit
) {
    val sizeLabel = if (attachment.sizeBytes > 0L) ImageCompressor.formatBytes(attachment.sizeBytes) else "…"
    val typeLabel = when {
        attachment.type == AttachmentType.IMAGE -> "Image"
        attachment.mimeType.startsWith("audio/") -> "Audio"
        attachment.mimeType.startsWith("video/") -> "Video"
        attachment.type == AttachmentType.TEXT_FILE -> "Text"
        attachment.mimeType == "application/pdf" -> "PDF"
        else -> "File"
    }
    Column(
        modifier = Modifier
            .width(196.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(GeminiInputBg)
            .border(
                1.dp,
                if (attachment.warning != null) GeminiWarning.copy(alpha = 0.6f) else GeminiChipBorder,
                RoundedCornerShape(14.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, top = 5.dp, bottom = 5.dp, end = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (attachment.type == AttachmentType.IMAGE && !attachment.filePath.isNullOrBlank()) {
                AsyncImage(
                    model = File(attachment.filePath),
                    contentDescription = attachment.displayName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(10.dp))
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(GeminiChipBg),
                    contentAlignment = Alignment.Center
                ) {
                    val icon = when {
                        attachment.mimeType.startsWith("audio/") -> Icons.Outlined.AudioFile
                        attachment.mimeType.startsWith("video/") -> Icons.Outlined.VideoFile
                        attachment.type == AttachmentType.TEXT_FILE -> Icons.Outlined.Description
                        else -> Icons.AutoMirrored.Outlined.InsertDriveFile
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = GeminiSoftBlue,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = attachment.displayName,
                    style = MaterialTheme.typography.labelMedium,
                    color = GeminiTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = attachment.warning ?: "$typeLabel • $sizeLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (attachment.warning != null) GeminiWarning else GeminiTextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.cd_remove_attachment),
                    tint = GeminiTextSecondary,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
        if (attachment.isPreparing && attachment.uploadProgress != null) {
            LinearProgressIndicator(
                progress = { attachment.uploadProgress.coerceIn(0f, 1f) },
                color = GeminiPrimaryBlue,
                trackColor = GeminiChipBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
            )
        }
    }
}
