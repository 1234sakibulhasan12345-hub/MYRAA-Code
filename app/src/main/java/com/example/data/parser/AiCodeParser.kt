package com.example.data.parser

import com.example.data.firebase.StudioRepository
import com.example.data.model.BuilderProposal
import com.example.data.model.ProjectFile
import com.example.data.model.ProposedFileChange
import org.json.JSONObject

sealed interface MessageSegment {
    data class Text(val content: String) : MessageSegment
    data class Code(val language: String, val filename: String?, val code: String) : MessageSegment
}

object AiCodeParser {
    private val codeFenceRegex = Regex(
        pattern = "```([a-zA-Z0-9_+#.:\\-/]*)\\s*\\n([\\s\\S]*?)```",
        option = RegexOption.MULTILINE
    )

    fun parseMessageSegments(markdown: String): List<MessageSegment> {
        val segments = mutableListOf<MessageSegment>()
        var lastIndex = 0
        codeFenceRegex.findAll(markdown).forEach { match ->
            if (match.range.first > lastIndex) {
                val prose = markdown.substring(lastIndex, match.range.first).trim()
                if (prose.isNotEmpty()) segments.add(MessageSegment.Text(prose))
            }
            val header = match.groupValues[1].trim()
            val code = match.groupValues[2].trimEnd()
            val (lang, filename) = parseFenceHeader(header)
            val inferredFile = filename ?: inferFilenameFromFirstLine(code)
            segments.add(MessageSegment.Code(lang, inferredFile, code))
            lastIndex = match.range.last + 1
        }
        if (lastIndex < markdown.length) {
            val tail = markdown.substring(lastIndex).trim()
            if (tail.isNotEmpty()) segments.add(MessageSegment.Text(tail))
        }
        if (segments.isEmpty() && markdown.isNotBlank()) {
            segments.add(MessageSegment.Text(markdown.trim()))
        }
        return segments
    }

    private fun parseFenceHeader(header: String): Pair<String, String?> {
        if (header.contains(':')) {
            val lang = header.substringBefore(':').lowercase().ifBlank { "plaintext" }
            val file = header.substringAfter(':').trim().takeIf { it.isNotBlank() }
            return lang to file?.let { StudioRepository.sanitizeRelativePath(it) }
        }
        if (header.contains('.') && !header.startsWith(".")) {
            val clean = StudioRepository.sanitizeRelativePath(header)
            return StudioRepository.detectLanguage(clean) to clean
        }
        return header.lowercase().ifBlank { "plaintext" } to null
    }

    private fun inferFilenameFromFirstLine(code: String): String? {
        val firstLine = code.lineSequence().firstOrNull()?.trim().orEmpty()
        val commentPathRegex = Regex("^(?://|/\\*|<!--|#)\\s*(?:file|path)?:?\\s*([a-zA-Z0-9_\\-./]+\\.[a-zA-Z0-9]+)", RegexOption.IGNORE_CASE)
        val match = commentPathRegex.find(firstLine)
        return match?.groupValues?.getOrNull(1)?.let { StudioRepository.sanitizeRelativePath(it) }
    }

    fun parseBuilderProposal(
        rawResponse: String,
        fallbackProjectName: String,
        existingFiles: List<ProjectFile>,
        model: String,
        inputTokens: Long,
        outputTokens: Long,
    ): BuilderProposal {
        val proposed = mutableListOf<ProposedFileChange>()

        // Strategy 1: JSON block with "files": [{ "path", "content", "language" }]
        val jsonMatch = Regex("```json\\s*\\n([\\s\\S]*?)```").find(rawResponse)
        val candidateJson = jsonMatch?.groupValues?.get(1) ?: rawResponse.trim().takeIf { it.startsWith("{") }
        if (candidateJson != null) {
            try {
                val obj = JSONObject(candidateJson)
                val filesArr = obj.optJSONArray("files")
                if (filesArr != null) {
                    val summary = obj.optString("summary").ifBlank { "Generated project structure." }
                    val projName = obj.optString("projectName").ifBlank { fallbackProjectName }
                    for (i in 0 until filesArr.length()) {
                        val f = filesArr.optJSONObject(i) ?: continue
                        val path = StudioRepository.sanitizeRelativePath(f.optString("path"))
                        val content = f.optString("content")
                        if (path.isNotBlank() && content.isNotBlank()) {
                            val lang = f.optString("language").ifBlank { StudioRepository.detectLanguage(path) }
                            val matchExisting = existingFiles.firstOrNull { it.path.equals(path, ignoreCase = true) }
                            proposed.add(
                                ProposedFileChange(
                                    path = path,
                                    language = lang,
                                    content = content,
                                    existingFileId = matchExisting?.id,
                                    existingContent = matchExisting?.content,
                                    selected = true,
                                )
                            )
                        }
                    }
                    if (proposed.isNotEmpty()) {
                        return BuilderProposal(
                            summary = summary,
                            projectName = projName.take(80),
                            rawResponse = rawResponse,
                            files = proposed,
                            model = model,
                            inputTokens = inputTokens,
                            outputTokens = outputTokens,
                        )
                    }
                }
            } catch (_: Exception) {
                // Fall back to fenced code block extraction
            }
        }

        // Strategy 2: Extract fenced code blocks with inferred filenames
        val segments = parseMessageSegments(rawResponse)
        val usedPaths = mutableSetOf<String>()
        var htmlCount = 0
        var cssCount = 0
        var jsCount = 0

        segments.filterIsInstance<MessageSegment.Code>().forEach { codeSeg ->
            val path = codeSeg.filename ?: when (codeSeg.language) {
                "html", "htm" -> if (htmlCount++ == 0) "index.html" else "page_$htmlCount.html"
                "css" -> if (cssCount++ == 0) "style.css" else "style_$cssCount.css"
                "javascript", "js" -> if (jsCount++ == 0) "app.js" else "script_$jsCount.js"
                "markdown", "md" -> "README.md"
                "json" -> "package.json"
                else -> "file_${usedPaths.size + 1}.${extForLang(codeSeg.language)}"
            }
            if (usedPaths.add(path)) {
                val matchExisting = existingFiles.firstOrNull { it.path.equals(path, ignoreCase = true) }
                proposed.add(
                    ProposedFileChange(
                        path = path,
                        language = StudioRepository.detectLanguage(path),
                        content = codeSeg.code,
                        existingFileId = matchExisting?.id,
                        existingContent = matchExisting?.content,
                        selected = true,
                    )
                )
            }
        }

        val summaryText = segments.filterIsInstance<MessageSegment.Text>()
            .firstOrNull()?.content?.take(280)
            ?: "Review the generated files below before applying."

        return BuilderProposal(
            summary = summaryText,
            projectName = fallbackProjectName.take(80),
            rawResponse = rawResponse,
            files = proposed,
            model = model,
            inputTokens = inputTokens,
            outputTokens = outputTokens,
        )
    }

    fun extractFirstCodeBlock(markdown: String): Pair<String, String>? {
        val code = parseMessageSegments(markdown)
            .filterIsInstance<MessageSegment.Code>()
            .lastOrNull() ?: return null
        return code.language to code.code
    }

    private fun extForLang(lang: String): String = when (lang.lowercase()) {
        "kotlin" -> "kt"
        "python" -> "py"
        "typescript" -> "ts"
        "java" -> "java"
        "xml" -> "xml"
        else -> "txt"
    }
}
