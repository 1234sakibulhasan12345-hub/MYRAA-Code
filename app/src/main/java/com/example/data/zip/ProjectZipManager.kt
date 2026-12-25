package com.example.data.zip

import com.example.data.firebase.StudioRepository
import com.example.data.model.CodeProject
import com.example.data.model.ProjectFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object ProjectZipManager {
    private const val MAX_IMPORT_FILES = 120
    private const val MAX_SINGLE_FILE_BYTES = 280_000
    private const val MAX_TOTAL_BYTES = 4_000_000

    private val blockedSecretPatterns = listOf(
        ".env",
        "google-services.json",
        "serviceaccount",
        "service-account",
        "firebase-adminsdk",
        ".keystore",
        ".jks",
        ".pem",
        ".key",
        ".p12",
        "id_rsa",
        "secrets.properties",
        "local.properties",
    )

    fun isSecretFilename(path: String): Boolean {
        val lower = path.lowercase()
        val fileName = lower.substringAfterLast('/')
        return blockedSecretPatterns.any { pattern ->
            fileName == pattern || fileName.endsWith(pattern) || fileName.startsWith(".env.")
        } && fileName != ".env.example"
    }

    suspend fun exportProjectToZip(
        project: CodeProject,
        files: List<ProjectFile>,
        outputStream: OutputStream,
    ): Result<Int> = withContext(Dispatchers.IO) {
        try {
            var written = 0
            val usedPaths = mutableSetOf<String>()
            ZipOutputStream(outputStream.buffered()).use { zos ->
                files.forEach { file ->
                    val safePath = StudioRepository.sanitizeRelativePath(file.path)
                    if (safePath.isNotEmpty() && !isSecretFilename(safePath) && usedPaths.add(safePath)) {
                        zos.putNextEntry(ZipEntry(safePath))
                        zos.write(file.content.toByteArray(Charsets.UTF_8))
                        zos.closeEntry()
                        written++
                    }
                }
                if (usedPaths.none { it.equals("README.md", ignoreCase = true) }) {
                    val readme = buildString {
                        appendLine("# ${project.name}")
                        appendLine()
                        if (project.description.isNotBlank()) {
                            appendLine(project.description)
                            appendLine()
                        }
                        appendLine("Exported from MYRAA Code Studio.")
                        appendLine()
                        appendLine("## Files")
                        usedPaths.sorted().forEach { appendLine("- `$it`") }
                        appendLine()
                        appendLine("Open `${project.entryFile}` in any modern browser to preview.")
                    }
                    zos.putNextEntry(ZipEntry("README.md"))
                    zos.write(readme.toByteArray(Charsets.UTF_8))
                    zos.closeEntry()
                    written++
                }
            }
            Result.success(written)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    data class ImportedProjectData(
        val suggestedName: String,
        val files: List<Triple<String, String, String>>, // (path, language, content)
        val skippedSecretCount: Int,
        val skippedOversizedCount: Int,
    )

    suspend fun importProjectFromZip(
        inputStream: InputStream,
        fallbackName: String,
    ): Result<ImportedProjectData> = withContext(Dispatchers.IO) {
        try {
            val collected = mutableListOf<Triple<String, String, String>>()
            var skippedSecrets = 0
            var skippedOversized = 0
            var totalBytes = 0
            val seenPaths = mutableSetOf<String>()

            ZipInputStream(inputStream.buffered()).use { zis ->
                var entry = zis.nextEntry
                while (entry != null && collected.size < MAX_IMPORT_FILES) {
                    if (!entry.isDirectory) {
                        val rawName = entry.name.replace('\\', '/')
                        // Strict ZIP Slip guard
                        if (!rawName.contains("..") && !rawName.startsWith("/")) {
                            val cleanPath = StudioRepository.sanitizeRelativePath(rawName)
                            if (cleanPath.isNotEmpty() && !cleanPath.startsWith("__MACOSX/")) {
                                if (isSecretFilename(cleanPath)) {
                                    skippedSecrets++
                                } else {
                                    val buffer = ByteArrayOutputStream()
                                    val chunk = ByteArray(4096)
                                    var fileBytes = 0
                                    var oversized = false
                                    while (true) {
                                        val read = zis.read(chunk)
                                        if (read <= 0) break
                                        fileBytes += read
                                        totalBytes += read
                                        if (fileBytes > MAX_SINGLE_FILE_BYTES || totalBytes > MAX_TOTAL_BYTES) {
                                            oversized = true
                                            break
                                        }
                                        buffer.write(chunk, 0, read)
                                    }
                                    if (oversized) {
                                        skippedOversized++
                                    } else if (isLikelyTextFile(cleanPath) && seenPaths.add(cleanPath)) {
                                        val content = buffer.toString(Charsets.UTF_8.name())
                                        val lang = StudioRepository.detectLanguage(cleanPath)
                                        collected.add(Triple(cleanPath, lang, content))
                                    }
                                }
                            }
                        }
                    }
                    zis.closeEntry()
                    entry = zis.nextEntry
                }
            }

            if (collected.isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("No supported source files found in ZIP archive.")
                )
            }

            // Strip single common top-level wrapper folder if every file shares it
            val normalized = stripSingleRootFolder(collected)
            val cleanName = fallbackName.removeSuffix(".zip").trim().take(80).ifBlank { "Imported Project" }
            Result.success(
                ImportedProjectData(
                    suggestedName = cleanName,
                    files = normalized,
                    skippedSecretCount = skippedSecrets,
                    skippedOversizedCount = skippedOversized,
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun stripSingleRootFolder(
        files: List<Triple<String, String, String>>
    ): List<Triple<String, String, String>> {
        if (files.any { !it.first.contains('/') }) return files
        val firstSegments = files.map { it.first.substringBefore('/') }.distinct()
        return if (firstSegments.size == 1) {
            val prefix = "${firstSegments.first()}/"
            files.map { Triple(it.first.removePrefix(prefix), it.second, it.third) }
        } else {
            files
        }
    }

    private fun isLikelyTextFile(path: String): Boolean {
        val ext = path.substringAfterLast('.', "").lowercase()
        val allowed = setOf(
            "html", "htm", "css", "scss", "js", "mjs", "cjs", "jsx", "ts", "tsx",
            "json", "md", "txt", "svg", "xml", "kt", "kts", "java", "py", "sql", "yaml", "yml", "sh"
        )
        return ext in allowed || path.substringAfterLast('/').equals("README", ignoreCase = true)
    }
}
