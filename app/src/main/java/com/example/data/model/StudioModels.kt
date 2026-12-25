package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class StudioSection(val labelEn: String, val labelBn: String) {
    AI_CHAT("AI Chat", "AI চ্যাট"),
    CODE_EDITOR("Code Editor", "কোড এডিটর"),
    PROJECTS("Projects", "প্রজেক্টস"),
    AI_DEBUGGER("AI Debugger", "AI ডিবাগার"),
    LIVE_PREVIEW("Live Preview", "লাইভ প্রিভিউ"),
    TEMPLATES("Templates", "টেমপ্লেটস"),
    CHAT_HISTORY("Chat History", "চ্যাট হিস্ট্রি"),
    SETTINGS("Settings", "সেটিংস"),
}

enum class AppLanguage(val code: String, val displayName: String, val nativeName: String) {
    ENGLISH("en", "English", "English"),
    BENGALI("bn", "Bengali", "বাংলা");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: ENGLISH
    }
}

enum class StudioThemeMode(val key: String, val displayName: String) {
    CYBER_DARK("cyber_dark", "Cyber Dark"),
    MIDNIGHT_BLUE("midnight_blue", "Midnight Blue"),
    VIOLET_PULSE("violet_pulse", "Violet Pulse");

    companion object {
        fun fromKey(key: String?): StudioThemeMode =
            entries.firstOrNull { it.key == key } ?: CYBER_DARK
    }
}

enum class ProjectTemplateType(val label: String) {
    BLANK("Blank"),
    LANDING("Landing Page"),
    PORTFOLIO("Portfolio"),
    DASHBOARD("Dashboard"),
    GAME("Arcade Game"),
    CALCULATOR("Calculator"),
    TODO("Task Manager"),
    CHAT_UI("Chat UI");

    companion object {
        fun fromName(raw: String?): ProjectTemplateType =
            entries.firstOrNull { it.name == raw } ?: BLANK
    }
}

enum class ChatActionType(val key: String, val labelEn: String, val labelBn: String) {
    CHAT("chat", "Chat", "চ্যাট"),
    EXPLAIN("explain", "Explain", "ব্যাখ্যা"),
    GENERATE("generate", "Generate", "তৈরি করুন"),
    FIX("fix", "Fix", "ফিক্স"),
    REFACTOR("refactor", "Refactor", "রিফ্যাক্টর"),
    DEBUG("debug", "Debug", "ডিবাগ"),
    BUILDER("builder", "Build App", "অ্যাপ তৈরি"),
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val language: String = "en",
    val themeMode: String = "cyber_dark",
    val selectedModel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CodeProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val templateType: String = "BLANK",
    val entryFile: String = "index.html",
    val fileCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ProjectFile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val path: String = "",
    val language: String = "html",
    val content: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val fileName: String get() = path.substringAfterLast('/')
    val folderPath: String get() = if (path.contains('/')) path.substringBeforeLast('/') else ""
}

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val model: String = "",
    val projectId: String = "",
    val language: String = "en",
    val messageCount: Long = 0L,
    val lastMessagePreview: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val conversationId: String = "",
    val role: String = "user",
    val content: String = "",
    val actionType: String = "chat",
    val model: String = "",
    val inputTokens: Long = 0L,
    val outputTokens: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class ProposedFileChange(
    val path: String,
    val language: String,
    val content: String,
    val existingFileId: String? = null,
    val existingContent: String? = null,
    val selected: Boolean = true,
) {
    val isOverwrite: Boolean get() = existingFileId != null
}

data class BuilderProposal(
    val summary: String,
    val projectName: String,
    val rawResponse: String,
    val files: List<ProposedFileChange>,
    val model: String = "",
    val inputTokens: Long = 0L,
    val outputTokens: Long = 0L,
)

data class DebugAnalysisResult(
    val rawExplanation: String,
    val fixedCode: String?,
    val fixedLanguage: String,
    val originalCode: String,
    val targetFileId: String?,
    val targetFilePath: String?,
    val model: String = "",
    val inputTokens: Long = 0L,
    val outputTokens: Long = 0L,
)

data class ConsoleLogEntry(
    val level: String,
    val message: String,
    val source: String = "",
    val line: Int = 0,
    val timestampMs: Long = System.currentTimeMillis(),
)

data class OpenEditorTab(
    val fileId: String,
    val path: String,
    val language: String,
    val savedContent: String,
    val draftContent: String,
    val undoStack: List<String> = emptyList(),
    val redoStack: List<String> = emptyList(),
) {
    val isDirty: Boolean get() = draftContent != savedContent
    val fileName: String get() = path.substringAfterLast('/')
}

data class ApiDiagnostic(
    val endpoint: String,
    val status: String,
    val latencyMs: Long = 0L,
    val detail: String = "",
    val timestampMs: Long = System.currentTimeMillis(),
)
