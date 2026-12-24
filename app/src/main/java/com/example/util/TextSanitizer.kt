package com.example.util

/**
 * Removes Unicode emojis, emoticons, pictographs, variation selectors, ZWJ sequences,
 * and regional-indicator flag pairs while preserving normal text, indentation, code,
 * and standard typographic/mathematical symbols.
 */
object TextSanitizer {

    private val FENCE_REGEX = Regex("```")

    fun stripEmojis(input: String): String {
        if (input.isEmpty()) return input
        val sb = StringBuilder(input.length)
        var i = 0
        var removedAny = false
        while (i < input.length) {
            val cp = input.codePointAt(i)
            val charCount = Character.charCount(cp)
            if (isEmojiCodePoint(cp)) {
                removedAny = true
            } else {
                sb.appendCodePoint(cp)
            }
            i += charCount
        }
        if (!removedAny) return input
        return cleanLeftoverSpacesOutsideCode(sb.toString())
    }

    private fun isEmojiCodePoint(cp: Int): Boolean = when (cp) {
        // Variation selectors, zero-width joiner, keycap combining mark, tag characters
        0xFE0E, 0xFE0F, 0x200D, 0x20E3 -> true
        in 0xE0020..0xE007F -> true

        // Supplementary emoji & pictograph planes (includes skin tone modifiers 1F3FB..1F3FF
        // and regional indicator letters 1F1E6..1F1FF)
        in 0x1F000..0x1FAFF -> true

        // Miscellaneous Symbols and Dingbats (excludes standard bullets, arrows, math)
        in 0x2600..0x27BF -> true

        // Miscellaneous Technical emoji symbols (keep ceiling/floor/angle brackets)
        in 0x2300..0x2307,
        in 0x230C..0x2328,
        in 0x232B..0x23FF -> true

        // Selected BMP emoji symbols
        0x203C, 0x2049, 0x2122, 0x2139,
        in 0x2194..0x2199,
        0x21A9, 0x21AA,
        0x24C2,
        0x25AA, 0x25AB, 0x25B6, 0x25C0,
        in 0x25FB..0x25FE,
        in 0x2934..0x2935,
        in 0x2B05..0x2B07,
        0x2B1B, 0x2B1C, 0x2B50, 0x2B55,
        0x3030, 0x303D, 0x3297, 0x3299 -> true

        else -> false
    }

    private fun cleanLeftoverSpacesOutsideCode(text: String): String {
        val lines = text.split('\n')
        var inFence = false
        return lines.joinToString("\n") { line ->
            val trimmed = line.trimStart()
            if (FENCE_REGEX.containsMatchIn(trimmed) && trimmed.startsWith("```")) {
                inFence = !inFence
                line
            } else if (inFence) {
                line
            } else {
                // Clean orphan spaces left after stripping inline/prefix emojis inside prose
                // while preserving leading list indentation.
                val leadingLen = line.length - trimmed.length
                val leading = line.substring(0, leadingLen)
                val cleanedBody = trimmed
                    .replace(Regex("^(#{1,6})\\s{2,}"), "$1 ")
                    .replace(Regex("^([-*•]|\\d+\\.)\\s{2,}"), "$1 ")
                    .replace(Regex("(?<=\\S) {2,}(?=\\S)"), " ")
                    .trimEnd()
                leading + cleanedBody
            }
        }
    }
}
