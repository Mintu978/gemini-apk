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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.InsertDriveFile
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.AppMode
import com.example.data.model.AttachmentType
import com.example.data.model.ChatMessageUi
import com.example.data.model.GroundingSource
import com.example.data.model.SavedAttachmentMeta
import com.example.data.model.ToolExecutionLog
import com.example.ui.theme.GeminiChipBg
import com.example.ui.theme.GeminiChipBorder
import com.example.ui.theme.GeminiErrorRed
import com.example.ui.theme.GeminiGlowBlue
import com.example.ui.theme.GeminiInputBg
import com.example.ui.theme.GeminiPrimaryBlue
import com.example.ui.theme.GeminiSoftBlue
import com.example.ui.theme.GeminiSuccess
import com.example.ui.theme.GeminiTextPrimary
import com.example.ui.theme.GeminiTextSecondary
import com.example.ui.theme.GeminiTextTertiary
import com.example.ui.theme.GeminiUserBubble
import com.example.util.ImageCompressor
import com.example.util.IntentActions
import java.io.File

@Composable
fun UserMessageBubble(
    message: ChatMessageUi,
    onEditPrompt: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.End
    ) {
        Column(
            modifier = Modifier.widthIn(max = 310.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Render all attached images/files cleanly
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
                val imageItems = allAttachments.filter { it.type == AttachmentType.IMAGE && !it.filePath.isNullOrBlank() && File(it.filePath).exists() }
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
                                    .size(width = if (imageItems.size == 1) 210.dp else 120.dp, height = if (imageItems.size == 1) 160.dp else 100.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.dp, GeminiChipBorder, RoundedCornerShape(16.dp))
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
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(GeminiChipBg)
                                    .border(1.dp, GeminiChipBorder, RoundedCornerShape(12.dp))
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

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(onClick = { onEditPrompt(message.text) }) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = "Edit prompt",
                        tint = GeminiTextTertiary,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Surface(
                    color = GeminiUserBubble,
                    shape = RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp)
                ) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = GeminiTextPrimary,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun AssistantMessageItem(
    message: ChatMessageUi,
    isLatest: Boolean,
    isSpeaking: Boolean,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onSpeakToggle: () -> Unit,
    onRegenerate: () -> Unit,
    onFollowUpClick: (String) -> Unit,
    onOpenCanvas: () -> Unit,
    onSaveImage: (String) -> Unit,
    onShareImage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var thoughtExpanded by remember(message.id) { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(GeminiChipBg)
                    .border(1.dp, GeminiChipBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                GeminiSparkIcon(size = 15.dp)
            }
            message.modelBadge?.takeIf { it.isNotBlank() }?.let { badge ->
                Text(
                    text = badge,
                    style = MaterialTheme.typography.labelMedium,
                    color = GeminiTextSecondary
                )
            }
        }

        // Collapsible Thought / Reasoning block
        if (!message.thoughtText.isNullOrBlank()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GeminiChipBg.copy(alpha = 0.8f))
                    .border(1.dp, GeminiChipBorder, RoundedCornerShape(12.dp))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { thoughtExpanded = !thoughtExpanded }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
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
                        text = message.thoughtText,
                        style = MaterialTheme.typography.bodySmall,
                        color = GeminiTextSecondary,
                        modifier = Modifier
                            .padding(start = 12.dp, end = 12.dp, bottom = 10.dp)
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

        // Image generation shimmer loading card
        if (message.mode == AppMode.IMAGE && message.isStreaming && message.generatedImagePath == null) {
            ImageGeneratingCard(statusText = message.text.ifBlank { "Generating image (may take 30–60s)…" })
        } else if (!message.generatedImagePath.isNullOrBlank() && File(message.generatedImagePath).exists()) {
            GeneratedImageCard(
                filePath = message.generatedImagePath,
                onSave = { onSaveImage(message.generatedImagePath) },
                onShare = { onShareImage(message.generatedImagePath) }
            )
            if (message.text.isNotBlank()) {
                MarkdownText(markdown = message.text, modifier = Modifier.fillMaxWidth())
            }
        } else if (message.isThinking && message.text.isBlank()) {
            ThinkingPulseRow(
                label = if (message.mode == AppMode.THINK || message.modelBadge?.contains("Think") == true) {
                    "Thinking deeply…"
                } else {
                    "Thinking…"
                }
            )
        } else if (message.text.isNotBlank()) {
            // Canvas drafting mode card with Open Canvas preview sheet button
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

        // Grounding web sources
        if (message.sources.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                message.sources.forEach { source ->
                    SourceChip(
                        source = source,
                        onClick = { IntentActions.openUrl(context, source.url) }
                    )
                }
            }
        }

        // Action row (only after streaming finishes)
        if (!message.isStreaming && message.text.isNotBlank()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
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
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.testTag("action_share_response")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = "Share response",
                        tint = GeminiTextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onSpeakToggle,
                    modifier = Modifier.testTag("action_speak_response")
                ) {
                    Icon(
                        imageVector = if (isSpeaking) Icons.Outlined.StopCircle else Icons.AutoMirrored.Outlined.VolumeUp,
                        contentDescription = if (isSpeaking) "Stop reading" else "Read aloud",
                        tint = if (isSpeaking) GeminiPrimaryBlue else GeminiTextSecondary,
                        modifier = Modifier.size(19.dp)
                    )
                }
                if (message.text.length > 260 || message.text.contains("```")) {
                    IconButton(
                        onClick = onOpenCanvas,
                        modifier = Modifier.testTag("action_open_canvas")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.OpenInFull,
                            contentDescription = "Open in Canvas",
                            tint = GeminiTextSecondary,
                            modifier = Modifier.size(17.dp)
                        )
                    }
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
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }

        // Follow-up suggestions on latest message
        if (isLatest && !message.isStreaming && message.followUps.isNotEmpty()) {
            Spacer(modifier = Modifier.height(2.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                message.followUps.forEachIndexed { idx, question ->
                    Surface(
                        onClick = { onFollowUpClick(question) },
                        color = GeminiChipBg.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, GeminiChipBorder),
                        modifier = Modifier.testTag("follow_up_chip_$idx")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = GeminiPrimaryBlue,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = question,
                                style = MaterialTheme.typography.bodyMedium,
                                color = GeminiTextPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImageGeneratingCard(statusText: String) {
    val pulse = rememberInfiniteTransition(label = "imgPulse")
    val alpha by pulse.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "imgAlpha"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(18.dp))
            .background(GeminiGlowBlue.copy(alpha = 0.35f * alpha))
            .border(1.dp, GeminiChipBorder, RoundedCornerShape(18.dp)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(24.dp)
        ) {
            CircularProgressIndicator(
                color = GeminiSoftBlue,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(28.dp)
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = GeminiTextSecondary
            )
        }
    }
}

@Composable
private fun GeneratedImageCard(
    filePath: String,
    onSave: () -> Unit,
    onShare: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(GeminiChipBg)
            .border(1.dp, GeminiChipBorder, RoundedCornerShape(18.dp))
    ) {
        AsyncImage(
            model = File(filePath),
            contentDescription = "Generated image",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End
        ) {
            IconButton(onClick = onSave) {
                Icon(
                    imageVector = Icons.Outlined.Download,
                    contentDescription = "Save image to gallery",
                    tint = GeminiSoftBlue,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onShare) {
                Icon(
                    imageVector = Icons.Outlined.Share,
                    contentDescription = "Share image",
                    tint = GeminiSoftBlue,
                    modifier = Modifier.size(19.dp)
                )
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
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, GeminiPrimaryBlue.copy(alpha = 0.4f)),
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
                text = "Tap to inspect, edit-copy, or export",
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
            .clip(RoundedCornerShape(12.dp))
            .background(GeminiChipBg)
            .border(
                1.dp,
                if (log.success) GeminiChipBorder else GeminiErrorRed.copy(alpha = 0.45f),
                RoundedCornerShape(12.dp)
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
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(GeminiChipBg)
            .border(1.dp, GeminiChipBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = Icons.Outlined.Public,
            contentDescription = null,
            tint = GeminiPrimaryBlue,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = source.title,
            style = MaterialTheme.typography.labelMedium,
            color = GeminiSoftBlue,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 180.dp)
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
            color = GeminiSoftBlue
        )
    }
}
