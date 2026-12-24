package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CanvasDocument
import com.example.ui.theme.CodePlain
import com.example.ui.theme.GeminiChipBg
import com.example.ui.theme.GeminiChipBorder
import com.example.ui.theme.GeminiCodeBg
import com.example.ui.theme.GeminiDivider
import com.example.ui.theme.GeminiGlowBlue
import com.example.ui.theme.GeminiPrimaryBlue
import com.example.ui.theme.GeminiSoftBlue
import com.example.ui.theme.GeminiSurface
import com.example.ui.theme.GeminiTextPrimary
import com.example.ui.theme.GeminiTextSecondary
import com.example.ui.theme.JetBrainsMono

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CanvasDraftSheet(
    document: CanvasDocument,
    onDismiss: () -> Unit,
    onCopy: (String) -> Unit,
    onShare: (String, String) -> Unit,
    onExport: (CanvasDocument) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showRaw by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = GeminiSurface,
        contentColor = GeminiTextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = document.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = GeminiTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onCopy(document.content) }) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = "Copy draft",
                            tint = GeminiSoftBlue,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(onClick = { onShare(document.title, document.content) }) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = "Share draft",
                            tint = GeminiSoftBlue,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    IconButton(onClick = { onExport(document) }) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = "Export file",
                            tint = GeminiSoftBlue,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DraftTabChip(label = "Formatted", selected = !showRaw) { showRaw = false }
                DraftTabChip(label = "Raw Source", selected = showRaw) { showRaw = true }
            }

            HorizontalDivider(color = GeminiDivider)

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 240.dp, max = 480.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (showRaw) GeminiCodeBg else GeminiChipBg)
                    .border(1.dp, GeminiChipBorder, RoundedCornerShape(14.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp)
            ) {
                if (showRaw) {
                    SelectionContainer {
                        Text(
                            text = document.content,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = JetBrainsMono,
                                fontSize = 12.5.sp,
                                lineHeight = 19.sp
                            ),
                            color = CodePlain
                        )
                    }
                } else {
                    MarkdownText(markdown = document.content, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun DraftTabChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = if (selected) GeminiGlowBlue else GeminiChipBg,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, if (selected) GeminiPrimaryBlue else GeminiChipBorder)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) GeminiTextPrimary else GeminiTextSecondary,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        )
    }
}
