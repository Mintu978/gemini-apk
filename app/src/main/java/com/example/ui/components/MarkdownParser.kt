package com.example.ui.components

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import com.example.ui.theme.CodeComment
import com.example.ui.theme.CodeKeyword
import com.example.ui.theme.CodeNumber
import com.example.ui.theme.CodePlain
import com.example.ui.theme.CodeString
import com.example.ui.theme.CodeType
import com.example.ui.theme.GeminiInlineCodeBg
import com.example.ui.theme.GeminiPrimaryBlue
import com.example.ui.theme.GeminiSoftBlue
import com.example.ui.theme.GeminiTextPrimary
import com.example.ui.theme.JetBrainsMono
import com.example.util.TextSanitizer

internal sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
    data class ListItem(
        val text: String,
        val marker: String,
        val indentLevel: Int,
        val isTask: Boolean = false,
        val isChecked: Boolean = false
    ) : MdBlock
    data class CodeBlock(val language: String, val code: String) : MdBlock
    data class Table(
        val headers: List<String>,
        val alignments: List<TextAlign>,
        val rows: List<List<String>>
    ) : MdBlock
    data class Quote(val text: String) : MdBlock
    data object Divider : MdBlock
}

private val HEADING_REGEX = Regex("^(#{1,6})\\s+(.*)$")
private val TASK_ITEM_REGEX = Regex("^[-*+]\\s+\\[([ xX])]\\s+(.*)$")
private val BULLET_REGEX = Regex("^[-*+•]\\s+(.*)$")
private val ORDERED_REGEX = Regex("^(\\d+[.)]|[a-zA-Z]\\.)\\s+(.*)$")
private val DIVIDER_REGEX = Regex("^(-{3,}|\\*{3,}|_{3,})$")

internal fun parseMarkdownBlocks(raw: String): List<MdBlock> {
    val sanitized = TextSanitizer.stripEmojis(raw).replace("\r\n", "\n")
    val lines = sanitized.lines()
    val blocks = mutableListOf<MdBlock>()
    var i = 0
    val paragraphBuffer = mutableListOf<String>()

    fun flushParagraph() {
        if (paragraphBuffer.isNotEmpty()) {
            blocks.add(MdBlock.Paragraph(paragraphBuffer.joinToString("\n")))
            paragraphBuffer.clear()
        }
    }

    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()

        // Fenced code block (``` or ~~~)
        if (trimmed.startsWith("```") || trimmed.startsWith("~~~")) {
            flushParagraph()
            val fence = if (trimmed.startsWith("```")) "```" else "~~~"
            val lang = trimmed.removePrefix(fence).trim().substringBefore(' ')
            val codeLines = mutableListOf<String>()
            i++
            while (i < lines.size && !lines[i].trim().startsWith(fence)) {
                codeLines.add(lines[i])
                i++
            }
            blocks.add(MdBlock.CodeBlock(lang, codeLines.joinToString("\n")))
            i++
            continue
        }

        // Blank line
        if (trimmed.isEmpty()) {
            flushParagraph()
            i++
            continue
        }

        // Horizontal divider
        if (DIVIDER_REGEX.matches(trimmed)) {
            flushParagraph()
            blocks.add(MdBlock.Divider)
            i++
            continue
        }

        // Heading (H1-H6)
        val headingMatch = HEADING_REGEX.find(trimmed)
        if (headingMatch != null) {
            flushParagraph()
            val level = headingMatch.groupValues[1].length
            blocks.add(MdBlock.Heading(level, headingMatch.groupValues[2].trim()))
            i++
            continue
        }

        // GitHub-flavored Markdown table (header | separator | rows)
        if (trimmed.contains("|") && i + 1 < lines.size && isTableSeparator(lines[i + 1])) {
            flushParagraph()
            val headers = splitTableRow(trimmed)
            val alignments = parseTableAlignments(lines[i + 1], headers.size)
            i += 2
            val rows = mutableListOf<List<String>>()
            while (i < lines.size && lines[i].trim().contains("|") && lines[i].isNotBlank()) {
                rows.add(splitTableRow(lines[i].trim()))
                i++
            }
            blocks.add(MdBlock.Table(headers, alignments, rows))
            continue
        }

        // Multi-line blockquote merged into one callout block
        if (trimmed.startsWith(">")) {
            flushParagraph()
            val quoteLines = mutableListOf<String>()
            while (i < lines.size && lines[i].trim().startsWith(">")) {
                val content = lines[i].trim().removePrefix(">").removePrefix(" ")
                quoteLines.add(content)
                i++
            }
            blocks.add(MdBlock.Quote(quoteLines.joinToString("\n").trim()))
            continue
        }

        // Indentation level for nested lists (2 spaces or 1 tab = 1 level, capped at depth 3)
        val indentLevel = computeIndentLevel(line)

        // Task checklist item (- [ ] / - [x])
        val taskMatch = TASK_ITEM_REGEX.find(trimmed)
        if (taskMatch != null) {
            flushParagraph()
            val checked = taskMatch.groupValues[1].equals("x", ignoreCase = true)
            blocks.add(
                MdBlock.ListItem(
                    text = taskMatch.groupValues[2],
                    marker = "",
                    indentLevel = indentLevel,
                    isTask = true,
                    isChecked = checked
                )
            )
            i++
            continue
        }

        // Unordered list item
        val bulletMatch = BULLET_REGEX.find(trimmed)
        if (bulletMatch != null) {
            flushParagraph()
            val marker = when (indentLevel) {
                0 -> "\u2022"
                1 -> "\u25E6"
                else -> "\u25AA"
            }
            blocks.add(MdBlock.ListItem(bulletMatch.groupValues[1], marker, indentLevel))
            i++
            continue
        }

        // Ordered list item
        val orderedMatch = ORDERED_REGEX.find(trimmed)
        if (orderedMatch != null) {
            flushParagraph()
            blocks.add(MdBlock.ListItem(orderedMatch.groupValues[2], orderedMatch.groupValues[1], indentLevel))
            i++
            continue
        }

        paragraphBuffer.add(line)
        i++
    }
    flushParagraph()
    return blocks
}

private fun computeIndentLevel(line: String): Int {
    var spaces = 0
    for (ch in line) {
        when (ch) {
            ' ' -> spaces += 1
            '\t' -> spaces += 2
            else -> break
        }
    }
    return (spaces / 2).coerceIn(0, 3)
}

private fun isTableSeparator(line: String): Boolean {
    val trimmed = line.trim().removePrefix("|").removeSuffix("|")
    if (!trimmed.contains("-")) return false
    return trimmed.split("|").all { cell ->
        val c = cell.trim()
        c.isNotEmpty() && c.all { it == '-' || it == ':' || it == ' ' }
    }
}

private fun parseTableAlignments(separatorLine: String, columnCount: Int): List<TextAlign> {
    val cells = separatorLine.trim().removePrefix("|").removeSuffix("|").split("|")
    return List(columnCount.coerceAtLeast(1)) { idx ->
        val cell = cells.getOrNull(idx)?.trim().orEmpty()
        when {
            cell.startsWith(":") && cell.endsWith(":") -> TextAlign.Center
            cell.endsWith(":") -> TextAlign.End
            else -> TextAlign.Start
        }
    }
}

private fun splitTableRow(line: String): List<String> =
    line.trim()
        .removePrefix("|")
        .removeSuffix("|")
        .split(Regex("(?<!\\\\)\\|"))
        .map { it.replace("\\|", "|").trim() }

internal fun parseInlineMarkdown(
    text: String,
    baseStyle: SpanStyle? = null
): AnnotatedString = buildAnnotatedString {
    appendInlineMarkdown(this, text, baseStyle)
}

private fun appendInlineMarkdown(
    builder: AnnotatedString.Builder,
    text: String,
    activeStyle: SpanStyle?
) {
    fun merge(extra: SpanStyle): SpanStyle =
        if (activeStyle == null) extra else activeStyle.merge(extra)

    var i = 0
    while (i < text.length) {
        when {
            // Bold + italic (***text***)
            text.startsWith("***", i) -> {
                val end = text.indexOf("***", i + 3)
                if (end != -1) {
                    val style = merge(SpanStyle(fontWeight = FontWeight.SemiBold, fontStyle = FontStyle.Italic, color = GeminiTextPrimary))
                    builder.withStyle(style) {
                        appendInlineMarkdown(builder, text.substring(i + 3, end), style)
                    }
                    i = end + 3
                } else {
                    builder.append(text[i])
                    i++
                }
            }

            // Bold (**text** or __text__)
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end != -1) {
                    val style = merge(SpanStyle(fontWeight = FontWeight.SemiBold, color = GeminiTextPrimary))
                    builder.withStyle(style) {
                        appendInlineMarkdown(builder, text.substring(i + 2, end), style)
                    }
                    i = end + 2
                } else {
                    builder.append(text[i])
                    i++
                }
            }

            text.startsWith("__", i) -> {
                val end = text.indexOf("__", i + 2)
                if (end != -1) {
                    val style = merge(SpanStyle(fontWeight = FontWeight.SemiBold, color = GeminiTextPrimary))
                    builder.withStyle(style) {
                        appendInlineMarkdown(builder, text.substring(i + 2, end), style)
                    }
                    i = end + 2
                } else {
                    builder.append(text[i])
                    i++
                }
            }

            // Strikethrough (~~text~~)
            text.startsWith("~~", i) -> {
                val end = text.indexOf("~~", i + 2)
                if (end != -1) {
                    val style = merge(SpanStyle(textDecoration = TextDecoration.LineThrough))
                    builder.withStyle(style) {
                        appendInlineMarkdown(builder, text.substring(i + 2, end), style)
                    }
                    i = end + 2
                } else {
                    builder.append(text[i])
                    i++
                }
            }

            // Inline code (`code`)
            text[i] == '`' -> {
                val end = text.indexOf('`', i + 1)
                if (end != -1) {
                    builder.withStyle(
                        merge(
                            SpanStyle(
                                fontFamily = JetBrainsMono,
                                fontSize = 14.sp,
                                color = GeminiTextPrimary.copy(alpha = 0.88f),
                                background = GeminiInlineCodeBg
                            )
                        )
                    ) {
                        builder.append(" ${text.substring(i + 1, end)} ")
                    }
                    i = end + 1
                } else {
                    builder.append(text[i])
                    i++
                }
            }

            // Italic (*text*)
            text[i] == '*' && i + 1 < text.length && text[i + 1] != ' ' -> {
                val end = text.indexOf('*', i + 1)
                if (end != -1 && end > i + 1) {
                    val style = merge(SpanStyle(fontStyle = FontStyle.Italic))
                    builder.withStyle(style) {
                        appendInlineMarkdown(builder, text.substring(i + 1, end), style)
                    }
                    i = end + 1
                } else {
                    builder.append(text[i])
                    i++
                }
            }

            // Italic (_text_) with boundary guard so snake_case is preserved
            text[i] == '_' &&
                (i == 0 || !text[i - 1].isLetterOrDigit()) &&
                i + 1 < text.length &&
                text[i + 1] != ' ' -> {
                val end = findClosingUnderscore(text, i + 1)
                if (end != -1 && end > i + 1) {
                    val style = merge(SpanStyle(fontStyle = FontStyle.Italic))
                    builder.withStyle(style) {
                        appendInlineMarkdown(builder, text.substring(i + 1, end), style)
                    }
                    i = end + 1
                } else {
                    builder.append(text[i])
                    i++
                }
            }

            // Markdown link ([label](https://...))
            text[i] == '[' -> {
                val closeBracket = text.indexOf(']', i + 1)
                if (closeBracket != -1 && closeBracket + 1 < text.length && text[closeBracket + 1] == '(') {
                    val closeParen = text.indexOf(')', closeBracket + 2)
                    if (closeParen != -1) {
                        val label = text.substring(i + 1, closeBracket)
                        val url = text.substring(closeBracket + 2, closeParen).trim()
                        val linkStyle = SpanStyle(
                            color = GeminiPrimaryBlue,
                            fontWeight = FontWeight.Medium,
                            textDecoration = TextDecoration.Underline
                        )
                        if (url.startsWith("https://") || url.startsWith("http://")) {
                            builder.withLink(
                                LinkAnnotation.Url(
                                    url = url,
                                    styles = TextLinkStyles(style = linkStyle)
                                )
                            ) {
                                builder.append(label)
                            }
                        } else {
                            builder.withStyle(linkStyle) {
                                builder.append(label)
                            }
                        }
                        i = closeParen + 1
                    } else {
                        builder.append(text[i])
                        i++
                    }
                } else {
                    builder.append(text[i])
                    i++
                }
            }

            else -> {
                builder.append(text[i])
                i++
            }
        }
    }
}

private fun findClosingUnderscore(text: String, start: Int): Int {
    var idx = text.indexOf('_', start)
    while (idx != -1) {
        val nextIsWord = idx + 1 < text.length && text[idx + 1].isLetterOrDigit()
        if (!nextIsWord && text[idx - 1] != ' ') return idx
        idx = text.indexOf('_', idx + 1)
    }
    return -1
}

private val CODE_KEYWORDS = setOf(
    "fun", "val", "var", "class", "object", "interface", "sealed", "data", "enum", "override",
    "return", "if", "else", "when", "for", "while", "do", "in", "is", "as", "import", "package",
    "private", "public", "protected", "internal", "suspend", "companion", "init", "by", "lazy",
    "true", "false", "null", "try", "catch", "finally", "throw", "this", "super",
    "def", "lambda", "async", "await", "function", "const", "let", "export", "from", "new",
    "elif", "pass", "yield", "none", "and", "or", "not", "with", "type", "fn", "mut", "impl",
    "struct", "match", "pub", "use", "mod", "func", "defer", "go", "chan", "range", "switch",
    "case", "break", "continue", "default", "static", "final", "void", "extends", "implements",
    "select", "where", "insert", "update", "delete", "create", "table", "into", "values",
    "join", "left", "right", "inner", "order", "group", "having", "limit", "distinct", "set"
)

private val CODE_TOKEN_REGEX = Regex(
    "(/\\*[\\s\\S]*?\\*/|//[^\\n]*|#[^\\n]*|--[^\\n]*)|(\"\"\"[\\s\\S]*?\"\"\"|\"([^\"\\\\]|\\\\.)*\"|'([^'\\\\]|\\\\.)*')|(@[A-Za-z_][A-Za-z0-9_]*)|\\b(\\d+(?:\\.\\d+)?)\\b|\\b([A-Za-z_][A-Za-z0-9_]*)\\b"
)

internal fun highlightCode(code: String): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    for (match in CODE_TOKEN_REGEX.findAll(code)) {
        if (match.range.first > cursor) {
            withStyle(SpanStyle(color = CodePlain)) {
                append(code.substring(cursor, match.range.first))
            }
        }
        val token = match.value
        val color = when {
            match.groupValues[1].isNotEmpty() -> CodeComment
            match.groupValues[2].isNotEmpty() -> CodeString
            match.groupValues[5].isNotEmpty() -> CodeType
            match.groupValues[6].isNotEmpty() -> CodeNumber
            token.lowercase() in CODE_KEYWORDS -> CodeKeyword
            token.first().isUpperCase() -> CodeType
            else -> CodePlain
        }
        withStyle(SpanStyle(color = color)) {
            append(token)
        }
        cursor = match.range.last + 1
    }
    if (cursor < code.length) {
        withStyle(SpanStyle(color = CodePlain)) {
            append(code.substring(cursor))
        }
    }
}
