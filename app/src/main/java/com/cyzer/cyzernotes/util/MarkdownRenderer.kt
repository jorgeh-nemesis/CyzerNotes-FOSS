package com.cyzer.cyzernotes.util

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import com.cyzer.cyzernotes.ui.theme.JetBrainsMonoFontFamily

/** Small, dependency-free Markdown renderer used by the plain-note preview. */
object MarkdownRenderer {
    private val token = Regex(
        "(\\*\\*[^*]+\\*\\*|__[^_]+__|\\*[^*]+\\*|_[^_]+_|~~[^~]+~~|`[^`]+`|\\[[^]]+\\]\\([^)]+\\))"
    )

    fun render(text: String, codeColor: Color = Color(0xFF00CF6A)): AnnotatedString {
        return buildAnnotatedString {
            var inCode = false
            text.lines().forEachIndexed { index, raw ->
                val line = raw.trimEnd()
                val trimmed = line.trimStart()
                if (trimmed.startsWith("```")) {
                    inCode = !inCode
                    return@forEachIndexed
                }
                if (inCode) {
                    withStyle(SpanStyle(fontFamily = JetBrainsMonoFontFamily, color = codeColor)) {
                        append(line)
                    }
                    if (index < text.lines().lastIndex) append("\n")
                    return@forEachIndexed
                }
                when {
                    trimmed.startsWith("### ") -> {
                        withStyle(SpanStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold)) {
                            appendInline(trimmed.removePrefix("### "), codeColor)
                        }
                    }
                    trimmed.startsWith("## ") -> {
                        withStyle(SpanStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold)) {
                            appendInline(trimmed.removePrefix("## "), codeColor)
                        }
                    }
                    trimmed.startsWith("# ") -> {
                        withStyle(SpanStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold)) {
                            appendInline(trimmed.removePrefix("# "), codeColor)
                        }
                    }
                    trimmed.startsWith("> ") -> {
                        withStyle(SpanStyle(color = Color(0xFF8A929A), fontStyle = FontStyle.Italic)) {
                            append("│ ")
                            appendInline(trimmed.removePrefix("> "), codeColor)
                        }
                    }
                    Regex("^[-*+] \\[ \\] ").containsMatchIn(trimmed) -> {
                        append("☐ ")
                        appendInline(trimmed.replaceFirst(Regex("^[-*+] \\[ \\] "), ""), codeColor)
                    }
                    Regex("^[-*+] \\[[xX]\\] ").containsMatchIn(trimmed) -> {
                        append("☑ ")
                        appendInline(trimmed.replaceFirst(Regex("^[-*+] \\[[xX]\\] "), ""), codeColor)
                    }
                    Regex("^[-*+] ").containsMatchIn(trimmed) -> {
                        append("• ")
                        appendInline(trimmed.replaceFirst(Regex("^[-*+] "), ""), codeColor)
                    }
                    Regex("^\\d+\\. ").containsMatchIn(trimmed) -> {
                        val marker = Regex("^\\d+\\. ").find(trimmed)?.value ?: ""
                        append(marker)
                        appendInline(trimmed.removePrefix(marker), codeColor)
                    }
                    else -> appendInline(line, codeColor)
                }
                if (index < text.lines().lastIndex) append("\n")
            }
        }
    }

    private fun AnnotatedString.Builder.appendInline(text: String, codeColor: Color) {
        var last = 0
        token.findAll(text).forEach { match ->
            if (match.range.first > last) append(text.substring(last, match.range.first))
            val raw = match.value
            when {
                raw.startsWith("**") -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(raw.removeSurrounding("**"))
                }
                raw.startsWith("__") -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(raw.removeSurrounding("__"))
                }
                raw.startsWith("~~") -> withStyle(SpanStyle(textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough)) {
                    append(raw.removeSurrounding("~~"))
                }
                raw.startsWith("`") -> withStyle(SpanStyle(fontFamily = JetBrainsMonoFontFamily, color = codeColor)) {
                    append(raw.removeSurrounding("`"))
                }
                raw.startsWith("[") && raw.contains("](") -> {
                    val label = raw.substringAfter('[').substringBefore("]")
                    withStyle(SpanStyle(color = codeColor, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline)) {
                        append(label)
                    }
                }
                raw.startsWith("*") -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(raw.removeSurrounding("*"))
                }
                raw.startsWith("_") -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(raw.removeSurrounding("_"))
                }
                else -> append(raw)
            }
            last = match.range.last + 1
        }
        if (last < text.length) append(text.substring(last))
    }
}
