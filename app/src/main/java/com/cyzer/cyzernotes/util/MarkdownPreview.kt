package com.cyzer.cyzernotes.util

/**
 * Strips common Markdown markers for a clean card preview.
 */
fun stripMarkdown(text: String?): String {
    if (text.isNullOrBlank()) return ""
    return text
        .replace(Regex("^#+\\s+", RegexOption.MULTILINE), "") // Headers
        .replace(Regex("[*_~`]", RegexOption.MULTILINE), "")  // Style markers
        .replace(Regex("^\\s*[-*+]\\s+", RegexOption.MULTILINE), "") // Unordered lists
        .replace(Regex("^\\s*\\d+\\.\\s+", RegexOption.MULTILINE), "") // Ordered lists
        .replace(Regex("^>\\s*", RegexOption.MULTILINE), "") // Blockquotes
        .replace(Regex("\\[(.*?)]\\(.*?\\)"), "$1") // Links
        .trim()
}
