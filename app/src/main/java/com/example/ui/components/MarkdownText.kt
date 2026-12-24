package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.GeminiChipBg
import com.example.ui.theme.GeminiChipBorder
import com.example.ui.theme.GeminiCodeBg
import com.example.ui.theme.GeminiCodeHeaderBg
import com.example.ui.theme.GeminiDivider
import com.example.ui.theme.GeminiInputBg
import com.example.ui.theme.GeminiPrimaryBlue
import com.example.ui.theme.GeminiSoftBlue
import com.example.ui.theme.GeminiSuccess
import com.example.ui.theme.GeminiTextPrimary
import com.example.ui.theme.GeminiTextSecondary
import com.example.ui.theme.GeminiTextTertiary
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.fontFamilyForText
import kotlinx.coroutines.delay

@Composable
fun MarkdownText(
    markdown: String,
    modifier: Modifier = Modifier
) {
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }
    SelectionContainer(modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth()) {
            blocks.forEachIndexed { index, block ->
                val prev = blocks.getOrNull(index - 1)
                val topGap: Dp = when {
                    index == 0 -> 0.dp
                    block is MdBlock.Heading && block.level <= 2 -> 18.dp
                    block is MdBlock.Heading -> 14.dp
                    block is MdBlock.CodeBlock || block is MdBlock.Table -> 12.dp
                    block is MdBlock.Divider -> 12.dp
                    block is MdBlock.Quote -> 10.dp
                    block is MdBlock.ListItem && prev is MdBlock.ListItem -> 8.dp
                    else -> 12.dp
                }

                if (topGap > 0.dp) {
                    Spacer(modifier = Modifier.height(topGap))
                }

                when (block) {
                    is MdBlock.Heading -> HeadingBlock(block)
                    is MdBlock.Paragraph -> Text(
                        text = parseInlineMarkdown(block.text),
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = fontFamilyForText(block.text),
                            fontSize = 16.5.sp,
                            lineHeight = 25.5.sp,
                            letterSpacing = 0.sp
                        ),
                        color = GeminiTextPrimary,
                        modifier = Modifier.fillMaxWidth()
                    )
                    is MdBlock.ListItem -> ListItemBlock(block)
                    is MdBlock.Quote -> QuoteBlock(block)
                    is MdBlock.CodeBlock -> CodeBlockCard(language = block.language, code = block.code)
                    is MdBlock.Table -> MarkdownTable(
                        headers = block.headers,
                        alignments = block.alignments,
                        rows = block.rows
                    )
                    MdBlock.Divider -> HorizontalDivider(
                        color = GeminiDivider,
                        thickness = 1.dp,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeadingBlock(block: MdBlock.Heading) {
    val family = fontFamilyForText(block.text)
    val style = when (block.level) {
        1 -> MaterialTheme.typography.headlineSmall.copy(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = 21.sp,
            lineHeight = 28.sp
        )
        2 -> MaterialTheme.typography.titleLarge.copy(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = 18.5.sp,
            lineHeight = 25.sp
        )
        3 -> MaterialTheme.typography.titleMedium.copy(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = 16.5.sp,
            lineHeight = 23.sp
        )
        else -> MaterialTheme.typography.titleSmall.copy(
            fontFamily = family,
            fontWeight = FontWeight.SemiBold,
            fontSize = 15.sp,
            lineHeight = 21.sp
        )
    }
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = parseInlineMarkdown(block.text),
            style = style,
            color = GeminiTextPrimary
        )
    }
}

@Composable
private fun ListItemBlock(block: MdBlock.ListItem) {
    val startPad = (2 + block.indentLevel * 18).dp
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = startPad),
        verticalAlignment = Alignment.Top
    ) {
        if (block.isTask) {
            Icon(
                imageVector = if (block.isChecked) {
                    Icons.Outlined.CheckBox
                } else {
                    Icons.Outlined.CheckBoxOutlineBlank
                },
                contentDescription = if (block.isChecked) "Completed" else "Not completed",
                tint = if (block.isChecked) GeminiSuccess else GeminiTextSecondary,
                modifier = Modifier
                    .padding(top = 4.dp, end = 8.dp)
                    .size(16.dp)
            )
        } else {
            val isOrdered = block.marker.any { it.isLetterOrDigit() }
            Text(
                text = block.marker,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (isOrdered) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = 16.5.sp,
                    lineHeight = 25.5.sp
                ),
                color = GeminiTextPrimary.copy(alpha = 0.85f),
                modifier = Modifier.width(if (block.marker.length > 2) 28.dp else if (isOrdered) 24.dp else 18.dp)
            )
        }
        Text(
            text = parseInlineMarkdown(block.text),
            style = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = fontFamilyForText(block.text),
                fontSize = 16.5.sp,
                lineHeight = 25.5.sp,
                letterSpacing = 0.sp
            ),
            color = GeminiTextPrimary,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun QuoteBlock(block: MdBlock.Quote) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(topEnd = 10.dp, bottomEnd = 10.dp))
            .background(GeminiChipBg.copy(alpha = 0.65f))
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(GeminiPrimaryBlue.copy(alpha = 0.8f))
        )
        Text(
            text = parseInlineMarkdown(block.text),
            style = MaterialTheme.typography.bodyMedium.copy(
                lineHeight = 22.sp
            ),
            color = GeminiTextSecondary,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        )
    }
}

@Composable
private fun CodeBlockCard(
    language: String,
    code: String
) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }
    val highlighted = remember(code, language) { highlightCode(code) }
    val lineCount = remember(code) { if (code.isEmpty()) 0 else code.count { it == '\n' } + 1 }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1800)
            copied = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(GeminiCodeBg)
            .border(1.dp, GeminiChipBorder, RoundedCornerShape(14.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(GeminiCodeHeaderBg)
                .padding(start = 14.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = language.ifBlank { "text" }.lowercase(),
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                    color = GeminiTextSecondary
                )
                if (lineCount > 3) {
                    Text(
                        text = "$lineCount lines",
                        style = MaterialTheme.typography.labelSmall,
                        color = GeminiTextTertiary
                    )
                }
            }
            IconButton(
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("code", code))
                    copied = true
                    Toast.makeText(context, "Code copied", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier.semantics { contentDescription = "Copy code" }
            ) {
                Icon(
                    imageVector = if (copied) Icons.Outlined.Check else Icons.Outlined.ContentCopy,
                    contentDescription = if (copied) "Copied" else "Copy code",
                    tint = if (copied) GeminiSuccess else GeminiTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(14.dp)
        ) {
            Text(
                text = highlighted,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontFamily = JetBrainsMono,
                    fontSize = 13.sp,
                    lineHeight = 20.sp
                )
            )
        }
    }
}

@Composable
private fun MarkdownTable(
    headers: List<String>,
    alignments: List<TextAlign>,
    rows: List<List<String>>
) {
    val colCount = headers.size.coerceAtLeast(1)
    val columnWidths = remember(headers, rows) {
        List(colCount) { col ->
            val maxChars = maxOf(
                headers.getOrNull(col)?.length ?: 0,
                rows.maxOfOrNull { it.getOrNull(col)?.length ?: 0 } ?: 0
            )
            // Proportional column sizing so compact columns stay tight and dense data breathes
            (maxChars * 7.8f + 24f).dp.coerceIn(92.dp, 260.dp)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .border(1.dp, GeminiChipBorder, RoundedCornerShape(12.dp))
            .horizontalScroll(rememberScrollState())
    ) {
        Column {
            Row(
                modifier = Modifier
                    .background(GeminiCodeHeaderBg)
                    .padding(vertical = 10.dp, horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                for (c in 0 until colCount) {
                    Text(
                        text = parseInlineMarkdown(headers.getOrElse(c) { "" }),
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = GeminiSoftBlue,
                        textAlign = alignments.getOrElse(c) { TextAlign.Start },
                        modifier = Modifier
                            .width(columnWidths[c])
                            .padding(end = if (c == colCount - 1) 0.dp else 14.dp)
                    )
                }
            }
            rows.forEachIndexed { idx, row ->
                HorizontalDivider(color = GeminiDivider, thickness = 1.dp)
                Row(
                    modifier = Modifier
                        .background(if (idx % 2 == 0) GeminiCodeBg else GeminiInputBg.copy(alpha = 0.45f))
                        .padding(vertical = 9.dp, horizontal = 12.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    for (c in 0 until colCount) {
                        Text(
                            text = parseInlineMarkdown(row.getOrElse(c) { "" }),
                            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                            color = GeminiTextPrimary,
                            textAlign = alignments.getOrElse(c) { TextAlign.Start },
                            modifier = Modifier
                                .width(columnWidths[c])
                                .padding(end = if (c == colCount - 1) 0.dp else 14.dp)
                        )
                    }
                }
            }
        }
    }
}
