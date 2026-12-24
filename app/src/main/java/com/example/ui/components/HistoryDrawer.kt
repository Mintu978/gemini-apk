package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppMode
import com.example.data.model.ChatThreadSummary
import com.example.ui.theme.GeminiChipBg
import com.example.ui.theme.GeminiChipBorder
import com.example.ui.theme.GeminiDivider
import com.example.ui.theme.GeminiDrawerBg
import com.example.ui.theme.GeminiGlowBlue
import com.example.ui.theme.GeminiInputBg
import com.example.ui.theme.GeminiPrimaryBlue
import com.example.ui.theme.GeminiSoftBlue
import com.example.ui.theme.GeminiTextPrimary
import com.example.ui.theme.GeminiTextSecondary
import com.example.ui.theme.GeminiTextTertiary
import com.example.ui.theme.GeminiUserBubble
import java.util.Calendar

@Composable
fun ChatHistoryDrawerSheet(
    threads: List<ChatThreadSummary>,
    activeThreadId: Long?,
    searchQuery: String,
    notesCount: Int,
    onSearchChange: (String) -> Unit,
    onNewChat: () -> Unit,
    onOpenThread: (ChatThreadSummary) -> Unit,
    onDeleteThread: (Long) -> Unit,
    onOpenNotes: () -> Unit,
    modifier: Modifier = Modifier
) {
    val grouped = remember(threads) { groupByRecency(threads) }

    ModalDrawerSheet(
        drawerContainerColor = GeminiDrawerBg,
        drawerContentColor = GeminiTextPrimary,
        modifier = modifier.width(304.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Drawer brand header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                GeminiSparkIcon(size = 22.dp)
                Text(
                    text = stringResource(R.string.brand_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = GeminiTextPrimary
                )
            }

            // New Chat action
            Surface(
                onClick = onNewChat,
                color = GeminiInputBg,
                shape = RoundedCornerShape(14.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, GeminiChipBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("drawer_new_chat_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.EditNote,
                        contentDescription = null,
                        tint = GeminiSoftBlue,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.drawer_new_chat),
                        style = MaterialTheme.typography.labelLarge,
                        color = GeminiTextPrimary
                    )
                }
            }

            // Local Notes quick entry
            Surface(
                onClick = onOpenNotes,
                color = GeminiChipBg,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("drawer_notes_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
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
                            tint = GeminiPrimaryBlue,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = stringResource(R.string.drawer_local_notes),
                            style = MaterialTheme.typography.labelLarge,
                            color = GeminiTextPrimary
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(GeminiGlowBlue.copy(alpha = 0.7f))
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = notesCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = GeminiSoftBlue
                        )
                    }
                }
            }

            // Search chats box
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GeminiInputBg.copy(alpha = 0.8f))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = GeminiTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
                Box(modifier = Modifier.weight(1f)) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = stringResource(R.string.drawer_search_placeholder),
                            style = MaterialTheme.typography.bodyMedium,
                            color = GeminiTextTertiary
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = GeminiTextPrimary),
                        cursorBrush = SolidColor(GeminiPrimaryBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("drawer_search_input")
                    )
                }
            }

            HorizontalDivider(color = GeminiDivider, thickness = 1.dp)

            if (threads.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.drawer_empty_history),
                        style = MaterialTheme.typography.bodyMedium,
                        color = GeminiTextTertiary
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    grouped.forEach { (sectionTitle, itemsInSection) ->
                        item(key = "header_$sectionTitle") {
                            Text(
                                text = sectionTitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = GeminiTextTertiary,
                                modifier = Modifier.padding(start = 8.dp, top = 8.dp, bottom = 4.dp)
                            )
                        }
                        items(itemsInSection, key = { it.id }) { thread ->
                            val isSelected = thread.id == activeThreadId
                            HistoryRow(
                                thread = thread,
                                isSelected = isSelected,
                                onClick = { onOpenThread(thread) },
                                onDelete = { onDeleteThread(thread.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(
    thread: ChatThreadSummary,
    isSelected: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (isSelected) GeminiUserBubble else androidx.compose.ui.graphics.Color.Transparent)
            .clickable(onClick = onClick)
            .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp)
            .testTag("history_thread_${thread.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (thread.lastMode == AppMode.TASK) Icons.Rounded.Bolt else Icons.Outlined.ChatBubbleOutline,
            contentDescription = null,
            tint = if (isSelected) GeminiSoftBlue else GeminiTextSecondary,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = thread.title,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isSelected) GeminiTextPrimary else GeminiTextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (thread.messageCount > 0) {
                Text(
                    text = "${thread.messageCount} msgs",
                    style = MaterialTheme.typography.labelSmall,
                    color = GeminiTextTertiary
                )
            }
        }
        IconButton(onClick = onDelete) {
            Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = stringResource(R.string.cd_delete_chat),
                tint = GeminiTextTertiary,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

private fun groupByRecency(threads: List<ChatThreadSummary>): List<Pair<String, List<ChatThreadSummary>>> {
    val startOfToday = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val startOfYesterday = startOfToday - 24L * 60L * 60L * 1000L

    val today = mutableListOf<ChatThreadSummary>()
    val yesterday = mutableListOf<ChatThreadSummary>()
    val earlier = mutableListOf<ChatThreadSummary>()

    threads.forEach { t ->
        when {
            t.updatedAt >= startOfToday -> today.add(t)
            t.updatedAt >= startOfYesterday -> yesterday.add(t)
            else -> earlier.add(t)
        }
    }

    return buildList {
        if (today.isNotEmpty()) add("Today" to today)
        if (yesterday.isNotEmpty()) add("Yesterday" to yesterday)
        if (earlier.isNotEmpty()) add("Earlier" to earlier)
    }
}
