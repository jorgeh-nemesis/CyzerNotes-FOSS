package com.cyzer.cyzernotes.util

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** A text edit and the selection to apply after it. */
data class TextEdit(
    val text: String,
    val selectionStart: Int,
    val selectionEnd: Int = selectionStart,
)

object PlainTextTools {
    fun wrap(text: String, start: Int, end: Int, before: String, after: String = before): TextEdit {
        val s = start.coerceIn(0, text.length)
        val e = end.coerceIn(s, text.length)
        val selected = text.substring(s, e)
        val inserted = before + selected + after
        val next = text.substring(0, s) + inserted + text.substring(e)
        return if (selected.isEmpty()) {
            TextEdit(next, s + before.length)
        } else {
            TextEdit(next, s + before.length, s + before.length + selected.length)
        }
    }

    fun prefixLines(
        text: String,
        start: Int,
        end: Int,
        prefix: String,
        numbered: Boolean = false,
    ): TextEdit {
        val s = start.coerceIn(0, text.length)
        val e = end.coerceIn(s, text.length)
        val lineStart = text.lastIndexOf('\n', (s - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
        val lineEnd = text.indexOf('\n', e).let { if (it < 0) text.length else it }
        val block = text.substring(lineStart, lineEnd)
        val lines = block.split("\n")
        val prefixEmpty = lines.all { it.isEmpty() }
        val built = StringBuilder()
        lines.forEachIndexed { index, line ->
            if (line.isEmpty() && !prefixEmpty) {
                // Keep empty lines empty, as list editors usually do.
            } else {
                built.append(if (numbered) "${index + 1}. " else prefix).append(line)
            }
            if (index < lines.size - 1) built.append("\n")
        }
        val next = text.substring(0, lineStart) + built + text.substring(lineEnd)
        return TextEdit(next, lineStart, lineStart + built.length)
    }

    fun heading(text: String, start: Int, end: Int): TextEdit =
        prefixLines(text, start, end, "## ")

    fun bullet(text: String, start: Int, end: Int): TextEdit =
        prefixLines(text, start, end, "- ")

    fun numbered(text: String, start: Int, end: Int): TextEdit =
        prefixLines(text, start, end, "1. ", numbered = true)

    fun checklist(text: String, start: Int, end: Int): TextEdit =
        prefixLines(text, start, end, "- [ ] ")

    fun quote(text: String, start: Int, end: Int): TextEdit =
        prefixLines(text, start, end, "> ")

    fun link(text: String, start: Int, end: Int): TextEdit {
        val s = start.coerceIn(0, text.length)
        val e = end.coerceIn(s, text.length)
        val label = text.substring(s, e).ifBlank { "texto" }
        val inserted = "[$label](url)"
        val next = text.substring(0, s) + inserted + text.substring(e)
        val urlStart = s + 1 + label.length + 2
        return TextEdit(next, urlStart, urlStart + 3)
    }

    fun insertAtCursor(text: String, start: Int, end: Int, value: String): TextEdit {
        val s = start.coerceIn(0, text.length)
        val e = end.coerceIn(s, text.length)
        val next = text.substring(0, s) + value + text.substring(e)
        return TextEdit(next, s + value.length)
    }

    fun insertDateTime(text: String, start: Int, end: Int): TextEdit {
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
        return insertAtCursor(text, start, end, stamp)
    }

    enum class CaseMode { UPPER, LOWER, SENTENCE }

    fun changeCase(text: String, start: Int, end: Int, mode: CaseMode): TextEdit {
        val s = start.coerceIn(0, text.length)
        val e = end.coerceIn(s, text.length)
        val useWhole = s == e
        val from = if (useWhole) 0 else s
        val to = if (useWhole) text.length else e
        val source = text.substring(from, to)
        val target = when (mode) {
            CaseMode.UPPER -> source.uppercase(Locale.getDefault())
            CaseMode.LOWER -> source.lowercase(Locale.getDefault())
            CaseMode.SENTENCE -> source.lowercase(Locale.getDefault())
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        }
        val next = text.substring(0, from) + target + text.substring(to)
        return TextEdit(next, from, from + target.length)
    }

    fun trimSpaces(text: String, start: Int, end: Int): TextEdit {
        val s = start.coerceIn(0, text.length)
        val e = end.coerceIn(s, text.length)
        val useWhole = s == e
        val from = if (useWhole) 0 else s
        val to = if (useWhole) text.length else e
        val target = text.substring(from, to)
            .lines()
            .joinToString("\n") { it.trimEnd() }
            .replace(Regex("[ \t]{2,}"), " ")
        val next = text.substring(0, from) + target + text.substring(to)
        return TextEdit(next, from, from + target.length)
    }

    fun sortLines(text: String, start: Int, end: Int): TextEdit {
        val (from, to) = lineRange(text, start, end)
        val target = text.substring(from, to).lines().sorted().joinToString("\n")
        val next = text.substring(0, from) + target + text.substring(to)
        return TextEdit(next, from, from + target.length)
    }

    fun removeDuplicateLines(text: String, start: Int, end: Int): TextEdit {
        val (from, to) = lineRange(text, start, end)
        val target = text.substring(from, to).lines().distinct().joinToString("\n")
        val next = text.substring(0, from) + target + text.substring(to)
        return TextEdit(next, from, from + target.length)
    }

    fun removeBlankLines(text: String, start: Int, end: Int): TextEdit {
        val (from, to) = lineRange(text, start, end)
        val target = text.substring(from, to).lines().filter { it.isNotBlank() }.joinToString("\n")
        val next = text.substring(0, from) + target + text.substring(to)
        return TextEdit(next, from, from + target.length)
    }

    private fun lineRange(text: String, start: Int, end: Int): Pair<Int, Int> {
        val s = start.coerceIn(0, text.length)
        val e = end.coerceIn(s, text.length)
        if (s == e) return 0 to text.length
        val from = text.lastIndexOf('\n', (s - 1).coerceAtLeast(0)).let { if (it < 0) 0 else it + 1 }
        val to = text.indexOf('\n', e).let { if (it < 0) text.length else it }
        return from to to
    }

    fun wordCount(text: String): Int =
        text.trim().takeIf { it.isNotEmpty() }?.split(Regex("\\s+"))?.size ?: 0

    fun charCount(text: String): Int = text.length

    fun readingMinutes(text: String): Int {
        if (text.isBlank()) return 0
        return ((wordCount(text) + 199) / 200).coerceAtLeast(1)
    }

    fun findMatches(text: String, query: String, matchCase: Boolean): List<IntRange> {
        if (query.isEmpty()) return emptyList()
        val source = if (matchCase) text else text.lowercase(Locale.getDefault())
        val target = if (matchCase) query else query.lowercase(Locale.getDefault())
        val ranges = mutableListOf<IntRange>()
        var index = source.indexOf(target)
        while (index >= 0) {
            ranges += index until (index + target.length)
            index = source.indexOf(target, index + target.length.coerceAtLeast(1))
        }
        return ranges
    }

    fun replaceAll(text: String, query: String, replacement: String, matchCase: Boolean): String {
        if (query.isEmpty()) return text
        val regex = Regex(Regex.escape(query), if (matchCase) emptySet() else setOf(RegexOption.IGNORE_CASE))
        return regex.replace(text, Regex.escapeReplacement(replacement))
    }

    /**
     * Continues a Markdown list after Enter. Only applies to a single typed newline
     * at the cursor, so pasting multiple lines is never rewritten.
     */
    fun autoContinueList(oldText: String, newText: String): TextEdit? {
        if (newText.length != oldText.length + 1 || !newText.endsWith("\n")) return null
        val before = newText.dropLast(1)
        val line = before.substringAfterLast('\n')
        val match = Regex("^(\\s*)([-*+]\\s+\\[[ xX]\\]\\s+|[-*+]\\s+|\\d+\\.\\s+)(.*)$").find(line) ?: return null
        val indent = match.groupValues[1]
        val marker = match.groupValues[2]
        val content = match.groupValues[3]
        if (content.isBlank()) {
            // Enter on an empty list item exits the list and consumes the new line.
            val lineStart = before.length - line.length
            return TextEdit(newText.substring(0, lineStart), lineStart)
        }
        val nextMarker = when {
            marker.startsWith("- [") -> "- [ ] "
            marker.firstOrNull()?.isDigit() == true -> {
                val n = marker.trim().substringBefore('.').toIntOrNull() ?: 1
                "${n + 1}. "
            }
            marker.startsWith("-") -> "- "
            else -> "* "
        }
        return TextEdit(newText + indent + nextMarker, newText.length + indent.length + nextMarker.length)
    }
}
