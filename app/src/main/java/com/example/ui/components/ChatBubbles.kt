package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.automirrored.rounded.KeyboardReturn
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.AppMode
import com.example.data.model.AttachmentType
import com.example.data.model.ChatMessageUi
import com.example.data.model.GroundingSource
import com.example.data.model.SavedAttachmentMeta
import com.example.data.model.ToolExecutionLog
import com.example.ui.theme.GeminiBlack
import com.example.ui.theme.GeminiChipBg
import com.example.ui.theme.GeminiChipBorder
import com.example.ui.theme.GeminiEditBorderBlue
import com.example.ui.theme.GeminiErrorRed
import com.example.ui.theme.GeminiFollowUpCard
import com.example.ui.theme.GeminiInputBg
import com.example.ui.theme.GeminiPrimaryBlue
import com.example.ui.theme.GeminiSoftBlue
import com.example.ui.theme.GeminiSourcePillBg
import com.example.ui.theme.GeminiSuccess
import com.example.ui.theme.GeminiSurface
import com.example.ui.theme.GeminiTextPrimary
import com.example.ui.theme.GeminiTextSecondary
import com.example.ui.theme.GeminiTextTertiary
import com.example.ui.theme.GeminiUserBubble
import com.example.ui.theme.fontFamilyForText
import com.example.util.IntentActions
import com.example.util.TextSanitizer
import java.io.File

@Composable
fun UserMessageBubble(
    message: ChatMessageUi,
    isEditing: Boolean,
    onStartEdit: () -> Unit,
    onCancelEdit: () -> Unit,
    onSubmitEdit: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (isEditing) {
        InlinePromptEditor(
            initialText = message.text,
            onCancel = onCancelEdit,
            onUpdate = onSubmitEdit,
            modifier = modifier
        )
        return
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.End
    ) {
        Column(
            modifier = Modifier.widthIn(max = 312.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val allAttachments = if (message.attachments.isNotEmpty()) {
                message.attachments
            } else {
                buildList {
                    if (!message.imagePath.isNullOrBlank()) {
                        add(SavedAttachmentMeta("Image", AttachmentType.IMAGE, "image/jpeg", 0L, message.imagePath))
                    }
                    if (!message.attachmentName.isNullOrBlank()) {
                        add(SavedAttachmentMeta(message.attachmentName, AttachmentType.TEXT_FILE, "text/plain", 0L))
                    }
                }
            }

            if (allAttachments.isNotEmpty()) {
                val imageItems = allAttachments.filter {
                    it.type == AttachmentType.IMAGE && !it.filePath.isNullOrBlank() && File(it.filePath).exists()
                }
                if (imageItems.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        imageItems.forEach { img ->
                            AsyncImage(
                                model = File(img.filePath!!),
                                contentDescription = img.displayName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(
                                        width = if (imageItems.size == 1) 210.dp else 120.dp,
                                        height = if (imageItems.size == 1) 160.dp else 100.dp
                                    )
                                    .clip(RoundedCornerShape(18.dp))
                                    .border(1.dp, GeminiChipBorder, RoundedCornerShape(18.dp))
                            )
                        }
                    }
                }

                val otherItems = allAttachments.filter { it.type != AttachmentType.IMAGE }
                if (otherItems.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        otherItems.forEach { att ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(GeminiChipBg)
                                    .border(1.dp, GeminiChipBorder, RoundedCornerShape(14.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = when {
                                        att.mimeType.startsWith("audio/") -> Icons.Outlined.AudioFile
                                        att.type == AttachmentType.TEXT_FILE -> Icons.Outlined.Description
                                        else -> Icons.AutoMirrored.Outlined.InsertDriveFile
                                    },
                                    contentDescription = null,
                                    tint = GeminiSoftBlue,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = att.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = GeminiTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 150.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Soft dark rounded pill bubble; tap directly to edit inline like the reference Gemini app.
            Surface(
                onClick = onStartEdit,
                color = GeminiUserBubble,
                shape = RoundedCornerShape(26.dp),
                modifier = Modifier.testTag("user_bubble_${message.id}")
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = fontFamilyForText(message.text),
                        fontSize = 16.sp,
                        lineHeight = 23.sp
                    ),
                    color = GeminiTextPrimary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 13.dp)
                )
            }
        }
    }
}

@Composable
private fun InlinePromptEditor(
    initialText: String,
    onCancel: () -> Unit,
    onUpdate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var draft by remember(initialText) { mutableStateOf(initialText) }
    val canUpdate = draft.isNotBlank() && draft.trim() != initialText.trim()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(GeminiBlack)
                .border(1.2.dp, GeminiEditBorderBlue, RoundedCornerShape(26.dp))
                .padding(horizontal = 18.dp, vertical = 13.dp)
        ) {
            BasicTextField(
                value = draft,
                onValueChange = { draft = it },
                textStyle = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = fontFamilyForText(draft),
                    fontSize = 16.sp,
                    lineHeight = 23.sp,
                    color = GeminiTextPrimary
                ),
                cursorBrush = SolidColor(GeminiTextPrimary),
                maxLines = 8,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("inline_edit_input")
            )
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = onCancel,
                modifier = Modifier.testTag("inline_edit_cancel")
            ) {
                Text(
                    text = "Cancel",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    color = GeminiTextPrimary
                )
            }
            Surface(
                onClick = { if (canUpdate) onUpdate(draft.trim()) },
                enabled = canUpdate,
                color = if (canUpdate) GeminiTextPrimary else GeminiInputBg,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("inline_edit_update")
            ) {
                Text(
                    text = "Update",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    color = if (canUpdate) GeminiBlack else GeminiTextTertiary,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssistantMessageItem(
    message: ChatMessageUi,
    isLatest: Boolean,
    isSpeaking: Boolean,
    feedbackState: Int,
    onThumbsUp: () -> Unit,
    onThumbsDown: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onSpeakToggle: () -> Unit,
    onRegenerate: () -> Unit,
    onFollowUpClick: (String) -> Unit,
    onOpenCanvas: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var thoughtExpanded by remember(message.id) { mutableStateOf(false) }
    var showMoreMenu by remember(message.id) { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Collapsible Thought / Reasoning block (only shown when Think mode emits thoughts)
        if (!message.thoughtText.isNullOrBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(GeminiChipBg)
                    .border(1.dp, GeminiChipBorder, RoundedCornerShape(14.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clickable { thoughtExpanded = !thoughtExpanded }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Psychology,
                            contentDescription = null,
                            tint = GeminiSoftBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (message.isStreaming) "Reasoning…" else "Show thinking",
                            style = MaterialTheme.typography.labelMedium,
                            color = GeminiSoftBlue
                        )
                    }
                    Icon(
                        imageVector = if (thoughtExpanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                        contentDescription = if (thoughtExpanded) "Collapse reasoning" else "Expand reasoning",
                        tint = GeminiTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                AnimatedVisibility(visible = thoughtExpanded) {
                    Text(
                        text = TextSanitizer.stripEmojis(message.thoughtText),
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = fontFamilyForText(message.thoughtText)
                        ),
                        color = GeminiTextSecondary,
                        modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
                    )
                }
            }
        }

        // Task Agent tool execution badges
        if (message.toolLogs.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                message.toolLogs.forEach { log -> ToolExecutionCard(log) }
            }
        }

        // Pure direct text response on OLED black (zero avatar/badge clutter above it)
        if (message.isThinking && message.text.isBlank()) {
            ThinkingPulseRow(
                label = if (message.mode == AppMode.THINK || message.modelBadge?.contains("Think") == true) {
                    "Thinking deeply…"
                } else {
                    "Thinking…"
                }
            )
        } else if (message.text.isNotBlank()) {
            if (message.mode == AppMode.CANVAS && !message.isStreaming) {
                CanvasDraftCard(
                    title = message.canvasTitle ?: "Canvas Draft",
                    preview = message.text.lines().take(5).joinToString("\n"),
                    onOpenCanvas = onOpenCanvas,
                    onCopy = onCopy
                )
            } else {
                MarkdownText(markdown = message.text, modifier = Modifier.fillMaxWidth())
            }
        }

        // Compact muted inline grounding source pills matching screenshot 5 ("History Guessing Game", "Time and Date")
        if (message.sources.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                message.sources.forEach { source ->
                    SourceChip(
                        source = source,
                        onClick = { IntentActions.openUrl(context, source.url) }
                    )
                }
            }
        }

        // Follow-up heading + dark rounded cards with right-aligned curved return arrows (Screenshots 1 & 2)
        if (isLatest && !message.isStreaming && message.followUps.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            val heading = TextSanitizer.stripEmojis(
                message.followUpHeading?.takeIf { it.isNotBlank() } ?: "A few ways we can jump in:"
            )
            Text(
                text = heading,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = fontFamilyForText(heading),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 18.sp,
                    lineHeight = 24.sp
                ),
                color = GeminiTextPrimary
            )
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                message.followUps.forEachIndexed { idx, question ->
                    val cleanQ = TextSanitizer.stripEmojis(question)
                    Surface(
                        onClick = { onFollowUpClick(cleanQ) },
                        color = GeminiFollowUpCard,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("follow_up_chip_$idx")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 17.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = cleanQ,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = fontFamilyForText(cleanQ),
                                    fontSize = 15.sp,
                                    lineHeight = 21.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = GeminiTextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 14.dp)
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardReturn,
                                contentDescription = null,
                                tint = GeminiTextPrimary.copy(alpha = 0.85f),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Exact minimal action bar matching Screenshot 1: 👍 👎 ↻ ⇧ ⧉ •••
        if (!message.isStreaming && message.text.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(0.dp)
            ) {
                IconButton(
                    onClick = onThumbsUp,
                    modifier = Modifier.testTag("action_thumbs_up")
                ) {
                    Icon(
                        imageVector = if (feedbackState == 1) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                        contentDescription = "Good response",
                        tint = if (feedbackState == 1) GeminiTextPrimary else GeminiTextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = onThumbsDown,
                    modifier = Modifier.testTag("action_thumbs_down")
                ) {
                    Icon(
                        imageVector = if (feedbackState == -1) Icons.Filled.ThumbDown else Icons.Outlined.ThumbDown,
                        contentDescription = "Bad response",
                        tint = if (feedbackState == -1) GeminiTextPrimary else GeminiTextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                if (isLatest) {
                    IconButton(
                        onClick = onRegenerate,
                        modifier = Modifier.testTag("action_regenerate_response")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Regenerate response",
                            tint = GeminiTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.testTag("action_share_response")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.FileUpload,
                        contentDescription = "Share response",
                        tint = GeminiTextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onCopy,
                    modifier = Modifier.testTag("action_copy_response")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = "Copy response",
                        tint = GeminiTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Box {
                    IconButton(
                        onClick = { showMoreMenu = true },
                        modifier = Modifier.testTag("action_more_response")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MoreHoriz,
                            contentDescription = "More options",
                            tint = GeminiTextSecondary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showMoreMenu,
                        onDismissRequest = { showMoreMenu = false },
                        containerColor = GeminiSurface
                    ) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (isSpeaking) "Stop reading" else "Read aloud",
                                    color = GeminiTextPrimary
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = if (isSpeaking) Icons.Outlined.StopCircle else Icons.AutoMirrored.Outlined.VolumeUp,
                                    contentDescription = null,
                                    tint = if (isSpeaking) GeminiPrimaryBlue else GeminiTextSecondary
                                )
                            },
                            onClick = {
                                showMoreMenu = false
                                onSpeakToggle()
                            }
                        )
                        if (message.text.length > 200 || message.text.contains("```") || message.mode == AppMode.CANVAS) {
                            DropdownMenuItem(
                                text = { Text("Open in Canvas", color = GeminiTextPrimary) },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.OpenInFull,
                                        contentDescription = null,
                                        tint = GeminiTextSecondary
                                    )
                                },
                                onClick = {
                                    showMoreMenu = false
                                    onOpenCanvas()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CanvasDraftCard(
    title: String,
    preview: String,
    onOpenCanvas: () -> Unit,
    onCopy: () -> Unit
) {
    Surface(
        onClick = onOpenCanvas,
        color = GeminiInputBg,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, GeminiChipBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("canvas_draft_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Description,
                        contentDescription = null,
                        tint = GeminiSoftBlue,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = GeminiTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onCopy) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = "Copy draft",
                            tint = GeminiTextSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
                    IconButton(onClick = onOpenCanvas) {
                        Icon(
                            imageVector = Icons.Outlined.OpenInFull,
                            contentDescription = "Open Canvas",
                            tint = GeminiSoftBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Text(
                text = preview,
                style = MaterialTheme.typography.bodySmall,
                color = GeminiTextSecondary,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Tap to inspect, copy, or export",
                style = MaterialTheme.typography.labelSmall,
                color = GeminiSoftBlue
            )
        }
    }
}

@Composable
private fun ToolExecutionCard(log: ToolExecutionLog) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(GeminiChipBg)
            .border(
                1.dp,
                if (log.success) GeminiChipBorder else GeminiErrorRed.copy(alpha = 0.45f),
                RoundedCornerShape(14.dp)
            )
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (log.success) Icons.Outlined.CheckCircle else Icons.Outlined.ErrorOutline,
            contentDescription = null,
            tint = if (log.success) GeminiSuccess else GeminiErrorRed,
            modifier = Modifier.size(17.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = GeminiSoftBlue,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    text = log.summary,
                    style = MaterialTheme.typography.labelLarge,
                    color = GeminiTextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (log.detail.isNotBlank()) {
                Text(
                    text = log.detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = GeminiTextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SourceChip(
    source: GroundingSource,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = GeminiSourcePillBg,
        shape = RoundedCornerShape(50),
        modifier = Modifier.minimumInteractiveComponentSize()
    ) {
        Text(
            text = source.title,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Normal
            ),
            color = GeminiTextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .widthIn(max = 200.dp)
                .padding(horizontal = 11.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun ThinkingPulseRow(label: String) {
    val transition = rememberInfiniteTransition(label = "thinking")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseAlpha"
    )
    Row(
        modifier = Modifier
            .alpha(alpha)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(GeminiPrimaryBlue)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = GeminiTextSecondary
        )
    }
}
