package com.example.data.parser

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.example.ui.theme.SyntaxAttribute
import com.example.ui.theme.SyntaxComment
import com.example.ui.theme.SyntaxFunction
import com.example.ui.theme.SyntaxKeyword
import com.example.ui.theme.SyntaxNumber
import com.example.ui.theme.SyntaxPlain
import com.example.ui.theme.SyntaxString
import com.example.ui.theme.SyntaxTag

object SyntaxHighlighter {
    private val jsKeywords = setOf(
        "const", "let", "var", "function", "return", "if", "else", "for", "while", "do",
        "switch", "case", "break", "continue", "class", "extends", "new", "this", "super",
        "import", "export", "default", "from", "async", "await", "try", "catch", "finally",
        "throw", "typeof", "instanceof", "in", "of", "true", "false", "null", "undefined",
        "interface", "type", "enum", "implements", "public", "private", "protected", "void",
        "fun", "val", "object", "data", "sealed", "when", "override", "package", "def", "elif", "lambda"
    )

    private val commentRegex = Regex("//.*|/\\*[\\s\\S]*?\\*/|<!--([\\s\\S]*?)-->|#.*")
    private val stringRegex = Regex("\"(?:\\\\.|[^\"\\\\])*\"|'(?:\\\\.|[^'\\\\])*'|`(?:\\\\.|[^`\\\\])*`")
    private val htmlTagRegex = Regex("</?[a-zA-Z][a-zA-Z0-9-]*")
    private val htmlAttrRegex = Regex("\\b[a-zA-Z-]+(?=\\s*=)")
    private val cssPropRegex = Regex("\\b[a-z-]+(?=\\s*:)")
    private val numberRegex = Regex("\\b\\d+(?:\\.\\d+)?(?:px|em|rem|%|vh|vw|ms|s|deg|L|f)?\\b")
    private val wordRegex = Regex("\\b[A-Za-z_][A-Za-z0-9_]*\\b")
    private val fnCallRegex = Regex("\\b([a-zA-Z_][a-zA-Z0-9_]*)\\s*(?=\\()")

    fun highlight(code: String, language: String): AnnotatedString {
        if (code.isEmpty()) return AnnotatedString("")
        // Skip ultra-large files to preserve 60fps typing on mobile
        if (code.length > 25_000) return AnnotatedString(code)

        val lang = language.lowercase()
        return buildAnnotatedString {
            append(code)
            addStyle(SpanStyle(color = SyntaxPlain), 0, code.length)

            val kwStyle = SpanStyle(color = SyntaxKeyword, fontWeight = FontWeight.Medium)
            val strStyle = SpanStyle(color = SyntaxString)
            val numStyle = SpanStyle(color = SyntaxNumber)
            val fnStyle = SpanStyle(color = SyntaxFunction)
            val tagStyle = SpanStyle(color = SyntaxTag, fontWeight = FontWeight.Medium)
            val attrStyle = SpanStyle(color = SyntaxAttribute)
            val commentStyle = SpanStyle(color = SyntaxComment)

            when (lang) {
                "html", "htm", "xml", "svg" -> {
                    htmlTagRegex.findAll(code).forEach { addStyle(tagStyle, it.range.first, it.range.last + 1) }
                    htmlAttrRegex.findAll(code).forEach { addStyle(attrStyle, it.range.first, it.range.last + 1) }
                }
                "css", "scss" -> {
                    cssPropRegex.findAll(code).forEach { addStyle(attrStyle, it.range.first, it.range.last + 1) }
                    numberRegex.findAll(code).forEach { addStyle(numStyle, it.range.first, it.range.last + 1) }
                    wordRegex.findAll(code).forEach { match ->
                        if (match.value in jsKeywords) addStyle(kwStyle, match.range.first, match.range.last + 1)
                    }
                }
                "json" -> {
                    Regex("\"[^\"]+\"(?=\\s*:)").findAll(code).forEach {
                        addStyle(attrStyle, it.range.first, it.range.last + 1)
                    }
                    numberRegex.findAll(code).forEach { addStyle(numStyle, it.range.first, it.range.last + 1) }
                    Regex("\\b(true|false|null)\\b").findAll(code).forEach {
                        addStyle(kwStyle, it.range.first, it.range.last + 1)
                    }
                }
                "markdown", "md" -> {
                    Regex("^#{1,6}.*$", RegexOption.MULTILINE).findAll(code).forEach {
                        addStyle(kwStyle, it.range.first, it.range.last + 1)
                    }
                    Regex("`[^`]+`").findAll(code).forEach {
                        addStyle(attrStyle, it.range.first, it.range.last + 1)
                    }
                }
                else -> {
                    fnCallRegex.findAll(code).forEach { m ->
                        val g = m.groups[1] ?: return@forEach
                        addStyle(fnStyle, g.range.first, g.range.last + 1)
                    }
                    numberRegex.findAll(code).forEach { addStyle(numStyle, it.range.first, it.range.last + 1) }
                    wordRegex.findAll(code).forEach { match ->
                        if (match.value in jsKeywords) addStyle(kwStyle, match.range.first, match.range.last + 1)
                    }
                }
            }

            // Apply strings & comments last so they override inner tokens
            stringRegex.findAll(code).forEach { match ->
                if (!(lang == "json" && code.getOrNull(match.range.last + 1) == ':')) {
                    addStyle(strStyle, match.range.first, match.range.last + 1)
                }
            }
            if (lang != "json") {
                commentRegex.findAll(code).forEach { match ->
                    if (match.value.startsWith("#") && lang != "python" && lang != "bash" && lang != "sh") {
                        return@forEach
                    }
                    addStyle(commentStyle, match.range.first, match.range.last + 1)
                }
            }
        }
    }
}
