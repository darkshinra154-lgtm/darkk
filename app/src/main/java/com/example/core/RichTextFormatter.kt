package com.example.core

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration

/**
 * Pure Kotlin WhatsApp-style rich text formatter.
 * Supports: *bold*, _italic_, ~strike~, `monospace`, > quote lines, and bullet lists.
 * Also safely extracts http/https URLs without HTML injection.
 */
object RichTextFormatter {

    private val URL_REGEX = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)
    private val TOKEN_REGEX = Regex("""(\*[^*\n]+\*|_[^_\n]+_|~[^~\n]+~|`[^`\n]+`|https?://[^\s<>"]+)""")

    data class PlainParseResult(
        val text: String,
        val boldRanges: List<IntRange>,
        val italicRanges: List<IntRange>,
        val strikeRanges: List<IntRange>,
        val monoRanges: List<IntRange>,
        val urls: List<String>
    )

    fun extractUrls(raw: String): List<String> =
        URL_REGEX.findAll(raw).map { it.value.trimEnd('.', ',', ';', ')', ']') }.distinct().toList()

    /**
     * Parses formatting tokens into pure ranges (unit-testable without Compose runtime).
     */
    fun parseTokens(raw: String): PlainParseResult {
        val sb = StringBuilder()
        val bold = mutableListOf<IntRange>()
        val italic = mutableListOf<IntRange>()
        val strike = mutableListOf<IntRange>()
        val mono = mutableListOf<IntRange>()
        val urls = mutableListOf<String>()

        val lines = raw.split('\n')
        lines.forEachIndexed { lineIdx, rawLine ->
            if (lineIdx > 0) sb.append('\n')
            val line = when {
                rawLine.startsWith("> ") -> "▎ ${rawLine.removePrefix("> ")}"
                rawLine.startsWith("- ") || rawLine.startsWith("* ") -> "• ${rawLine.substring(2)}"
                else -> rawLine
            }
            var cursor = 0
            for (match in TOKEN_REGEX.findAll(line)) {
                if (match.range.first > cursor) {
                    sb.append(line.substring(cursor, match.range.first))
                }
                val token = match.value
                val start = sb.length
                when {
                    token.startsWith("http://", ignoreCase = true) || token.startsWith("https://", ignoreCase = true) -> {
                        val cleaned = token.trimEnd('.', ',', ';', ')', ']')
                        sb.append(token)
                        urls.add(cleaned)
                    }
                    token.length >= 3 && token.startsWith("*") && token.endsWith("*") -> {
                        sb.append(token.substring(1, token.length - 1))
                        bold.add(start until sb.length)
                    }
                    token.length >= 3 && token.startsWith("_") && token.endsWith("_") -> {
                        sb.append(token.substring(1, token.length - 1))
                        italic.add(start until sb.length)
                    }
                    token.length >= 3 && token.startsWith("~") && token.endsWith("~") -> {
                        sb.append(token.substring(1, token.length - 1))
                        strike.add(start until sb.length)
                    }
                    token.length >= 3 && token.startsWith("`") && token.endsWith("`") -> {
                        sb.append(token.substring(1, token.length - 1))
                        mono.add(start until sb.length)
                    }
                    else -> sb.append(token)
                }
                cursor = match.range.last + 1
            }
            if (cursor < line.length) sb.append(line.substring(cursor))
        }
        return PlainParseResult(
            text = sb.toString(),
            boldRanges = bold,
            italicRanges = italic,
            strikeRanges = strike,
            monoRanges = mono,
            urls = urls.distinct()
        )
    }

    fun format(
        raw: String,
        linkColor: Color,
        monoBackground: Color = Color.White.copy(alpha = 0.08f)
    ): AnnotatedString {
        if (raw.isEmpty()) return AnnotatedString("")
        val parsed = parseTokens(raw)
        return buildAnnotatedString {
            append(parsed.text)
            parsed.boldRanges.forEach { range ->
                if (!range.isEmpty()) {
                    addStyle(SpanStyle(fontWeight = FontWeight.Bold), range.first, range.last + 1)
                }
            }
            parsed.italicRanges.forEach { range ->
                if (!range.isEmpty()) {
                    addStyle(SpanStyle(fontStyle = FontStyle.Italic), range.first, range.last + 1)
                }
            }
            parsed.strikeRanges.forEach { range ->
                if (!range.isEmpty()) {
                    addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), range.first, range.last + 1)
                }
            }
            parsed.monoRanges.forEach { range ->
                if (!range.isEmpty()) {
                    addStyle(
                        SpanStyle(fontFamily = FontFamily.Monospace, background = monoBackground),
                        range.first,
                        range.last + 1
                    )
                }
            }
            URL_REGEX.findAll(parsed.text).forEach { m ->
                addStyle(
                    SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline),
                    m.range.first,
                    m.range.last + 1
                )
            }
        }
    }
}
