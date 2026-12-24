package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.ChatMessageUi
import com.example.data.model.GroundingSource
import com.example.data.model.ToolExecutionLog
import com.example.ui.theme.GeminiChipBg
import com.example.ui.theme.GeminiChipBorder
import com.example.ui.theme.GeminiErrorRed
import com.example.ui.theme.GeminiPrimaryBlue
import com.example.ui.theme.GeminiSoftBlue
import com.example.ui.theme.GeminiSuccess
import com.example.ui.theme.GeminiTextPrimary
import com.example.ui.theme.GeminiTextSecondary
import com.example.ui.theme.GeminiTextTertiary
import com.example.ui.theme.GeminiUserBubble
import com.example.util.IntentActions
import java.io.File

@Composable
fun UserMessageBubble(
    message: ChatMessageUi,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.End
    ) {
        Column(
            modifier = Modifier.widthIn(max = 300.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!message.imagePath.isNullOrBlank() && File(message.imagePath).exists()) {
                AsyncImage(
                    model = File(message.imagePath),
                    contentDescription = "Attached image",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 210.dp, height = 160.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .border(1.dp, GeminiChipBorder, RoundedCornerShape(18.dp))
                )
            }
            if (!message.attachmentName.isNullOrBlank()) {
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
                        imageVector = Icons.Outlined.Description,
                        contentDescription = null,
                        tint = GeminiSoftBlue,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = message.attachmentName,
                        style = MaterialTheme.typography.labelMedium,
                        color = GeminiTextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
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
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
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

        // Task Agent tool execution badges
        if (message.toolLogs.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                message.toolLogs.forEach { log ->
                    ToolExecutionCard(log)
                }
            }
        }

        // Thinking / streaming state
        if (message.isThinking && message.text.isBlank()) {
            ThinkingPulseRow(label = if (message.modelBadge?.contains("High Thinking") == true) "Thinking deeply…" else "Thinking…")
        } else if (message.text.isNotBlank()) {
            MarkdownText(
                markdown = message.text,
                modifier = Modifier.fillMaxWidth()
            )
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
                        imageVector = if (isSpeaking) Icons.Outlined.StopCircle else Icons.Outlined.VolumeUp,
                        contentDescription = if (isSpeaking) "Stop reading" else "Read aloud",
                        tint = if (isSpeaking) GeminiPrimaryBlue else GeminiTextSecondary,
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
                        border = androidx.compose.foundation.BorderStroke(1.dp, GeminiChipBorder),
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
