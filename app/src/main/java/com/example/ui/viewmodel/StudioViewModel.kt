package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.firebase.StudioRepository
import com.example.data.model.ApiDiagnostic
import com.example.data.model.AppLanguage
import com.example.data.model.BackendException
import com.example.data.model.BackendHealth
import com.example.data.model.BuilderProposal
import com.example.data.model.ChatActionType
import com.example.data.model.ChatApiMessage
import com.example.data.model.ChatMessage
import com.example.data.model.ClaudeModelInfo
import com.example.data.model.CodeProject
import com.example.data.model.ConsoleLogEntry
import com.example.data.model.Conversation
import com.example.data.model.DebugAnalysisResult
import com.example.data.model.OpenEditorTab
import com.example.data.model.ProjectFile
import com.example.data.model.ProjectTemplateType
import com.example.data.model.StudioSection
import com.example.data.model.StudioThemeMode
import com.example.data.model.UiState
import com.example.data.network.MyraaBackendClient
import com.example.data.parser.AiCodeParser
import com.example.data.templates.ProjectTemplates
import com.example.data.templates.StarterTemplate
import com.example.data.zip.ProjectZipManager
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.InputStream
import java.io.OutputStream

@OptIn(ExperimentalCoroutinesApi::class)
class StudioViewModel(
    private val repository: StudioRepository,
    private val backendClient: MyraaBackendClient,
    private val currentUserId: String,
    private val userDisplayName: String,
    private val userEmail: String,
) : ViewModel() {

    val backendUrl: String = BuildConfig.MYRAA_BACKEND_URL
    val accountEmail: String = userEmail
    val accountName: String = userDisplayName.ifBlank { userEmail.substringBefore('@').ifBlank { "Developer" } }

    // Navigation
    private val _currentSection = MutableStateFlow(StudioSection.AI_CHAT)
    val currentSection: StateFlow<StudioSection> = _currentSection.asStateFlow()

    // Preferences
    private val _language = MutableStateFlow(AppLanguage.ENGLISH)
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _themeMode = MutableStateFlow(StudioThemeMode.CYBER_DARK)
    val themeMode: StateFlow<StudioThemeMode> = _themeMode.asStateFlow()

    private val _selectedModel = MutableStateFlow("")
    val selectedModel: StateFlow<String> = _selectedModel.asStateFlow()

    // Backend Health & Models
    private val _healthState = MutableStateFlow<BackendHealth?>(null)
    val healthState: StateFlow<BackendHealth?> = _healthState.asStateFlow()

    private val _isCheckingHealth = MutableStateFlow(false)
    val isCheckingHealth: StateFlow<Boolean> = _isCheckingHealth.asStateFlow()

    private val _healthError = MutableStateFlow<String?>(null)
    val healthError: StateFlow<String?> = _healthError.asStateFlow()

    private val _availableModels = MutableStateFlow<List<ClaudeModelInfo>>(emptyList())
    val availableModels: StateFlow<List<ClaudeModelInfo>> = _availableModels.asStateFlow()

    private val _diagnostics = MutableStateFlow<List<ApiDiagnostic>>(emptyList())
    val diagnostics: StateFlow<List<ApiDiagnostic>> = _diagnostics.asStateFlow()

    private val _totalInputTokens = MutableStateFlow(0L)
    val totalInputTokens: StateFlow<Long> = _totalInputTokens.asStateFlow()

    private val _totalOutputTokens = MutableStateFlow(0L)
    val totalOutputTokens: StateFlow<Long> = _totalOutputTokens.asStateFlow()

    // Firestore-backed streams with Two-Tier CancellationException unwrapping
    val projectsState: StateFlow<UiState<List<CodeProject>>> = repository.observeProjects(currentUserId)
        .map<List<CodeProject>, UiState<List<CodeProject>>> { UiState.Success(it) }
        .catch { error -> handleStreamError(error, "projects") { emit(UiState.Error(it)) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val conversationsState: StateFlow<UiState<List<Conversation>>> = repository.observeConversations(currentUserId)
        .map<List<Conversation>, UiState<List<Conversation>>> { UiState.Success(it) }
        .catch { error -> handleStreamError(error, "conversations") { emit(UiState.Error(it)) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _activeProjectId = MutableStateFlow<String?>(null)
    val activeProjectId: StateFlow<String?> = _activeProjectId.asStateFlow()

    val activeProjectFilesState: StateFlow<UiState<List<ProjectFile>>> = _activeProjectId
        .flatMapLatest { pid ->
            if (pid.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else repository.observeProjectFiles(currentUserId, pid)
                .map<List<ProjectFile>, UiState<List<ProjectFile>>> { UiState.Success(it) }
                .catch { error -> handleStreamError(error, "project files") { emit(UiState.Error(it)) } }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    val activeMessagesState: StateFlow<UiState<List<ChatMessage>>> = _activeConversationId
        .flatMapLatest { cid ->
            if (cid.isNullOrBlank()) flowOf(UiState.Success(emptyList()))
            else repository.observeMessages(currentUserId, cid)
                .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                .catch { error -> handleStreamError(error, "messages") { emit(UiState.Error(it)) } }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    // Editor Tabs
    private val _openTabs = MutableStateFlow<List<OpenEditorTab>>(emptyList())
    val openTabs: StateFlow<List<OpenEditorTab>> = _openTabs.asStateFlow()

    private val _activeTabFileId = MutableStateFlow<String?>(null)
    val activeTabFileId: StateFlow<String?> = _activeTabFileId.asStateFlow()

    private val _isSavingFile = MutableStateFlow(false)
    val isSavingFile: StateFlow<Boolean> = _isSavingFile.asStateFlow()

    // AI Chat state
    private val _isSendingChat = MutableStateFlow(false)
    val isSendingChat: StateFlow<Boolean> = _isSendingChat.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _selectedChatAction = MutableStateFlow(ChatActionType.CHAT)
    val selectedChatAction: StateFlow<ChatActionType> = _selectedChatAction.asStateFlow()

    private val _sessionExpiredFlag = MutableStateFlow(false)
    val sessionExpiredFlag: StateFlow<Boolean> = _sessionExpiredFlag.asStateFlow()

    private val _sessionExpiredMessage = MutableStateFlow<String?>(null)
    val sessionExpiredMessage: StateFlow<String?> = _sessionExpiredMessage.asStateFlow()

    // AI Project Builder state
    private val _isBuildingProject = MutableStateFlow(false)
    val isBuildingProject: StateFlow<Boolean> = _isBuildingProject.asStateFlow()

    private val _builderProposal = MutableStateFlow<BuilderProposal?>(null)
    val builderProposal: StateFlow<BuilderProposal?> = _builderProposal.asStateFlow()

    private val _builderError = MutableStateFlow<String?>(null)
    val builderError: StateFlow<String?> = _builderError.asStateFlow()

    // AI Debugger state
    private val _isDebugging = MutableStateFlow(false)
    val isDebugging: StateFlow<Boolean> = _isDebugging.asStateFlow()

    private val _debugCodeInput = MutableStateFlow("")
    val debugCodeInput: StateFlow<String> = _debugCodeInput.asStateFlow()

    private val _debugErrorInput = MutableStateFlow("")
    val debugErrorInput: StateFlow<String> = _debugErrorInput.asStateFlow()

    private val _debugTargetFileId = MutableStateFlow<String?>(null)
    val debugTargetFileId: StateFlow<String?> = _debugTargetFileId.asStateFlow()

    private val _debugTargetFilePath = MutableStateFlow<String?>(null)
    val debugTargetFilePath: StateFlow<String?> = _debugTargetFilePath.asStateFlow()

    private val _debugResult = MutableStateFlow<DebugAnalysisResult?>(null)
    val debugResult: StateFlow<DebugAnalysisResult?> = _debugResult.asStateFlow()

    private val _debugError = MutableStateFlow<String?>(null)
    val debugError: StateFlow<String?> = _debugError.asStateFlow()

    // Live Preview console logs & refresh counter
    private val _consoleLogs = MutableStateFlow<List<ConsoleLogEntry>>(emptyList())
    val consoleLogs: StateFlow<List<ConsoleLogEntry>> = _consoleLogs.asStateFlow()

    private val _previewRefreshKey = MutableStateFlow(0)
    val previewRefreshKey: StateFlow<Int> = _previewRefreshKey.asStateFlow()

    // Transient UI events
    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    private val _navigateToSignIn = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val navigateToSignIn: SharedFlow<String> = _navigateToSignIn.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureProfile(displayName = accountName)
        }
        viewModelScope.launch {
            repository.observeProfile(currentUserId)
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    Log.w("StudioVM", "Profile stream error", fe ?: error)
                }
                .collect { profile ->
                    if (profile != null) {
                        _language.value = AppLanguage.fromCode(profile.language)
                        _themeMode.value = StudioThemeMode.fromKey(profile.themeMode)
                        if (profile.selectedModel.isNotBlank() && _selectedModel.value.isBlank()) {
                            _selectedModel.value = profile.selectedModel
                        }
                    }
                }
        }
        refreshBackendStatus()
    }

    fun navigateTo(section: StudioSection) {
        _currentSection.value = section
    }

    fun setLanguage(lang: AppLanguage) {
        _language.value = lang
        viewModelScope.launch {
            repository.updatePreferences(language = lang)
        }
    }

    fun setThemeMode(mode: StudioThemeMode) {
        _themeMode.value = mode
        viewModelScope.launch {
            repository.updatePreferences(themeMode = mode)
        }
    }

    fun setSelectedModel(modelId: String) {
        _selectedModel.value = modelId
        viewModelScope.launch {
            repository.updatePreferences(selectedModel = modelId)
        }
    }

    fun setChatAction(action: ChatActionType) {
        _selectedChatAction.value = action
    }

    fun clearSessionExpiredFlag() {
        _sessionExpiredFlag.value = false
        _sessionExpiredMessage.value = null
    }

    fun refreshBackendStatus() {
        if (_isCheckingHealth.value) return
        viewModelScope.launch {
            _isCheckingHealth.value = true
            _healthError.value = null
            val healthRes = backendClient.checkHealth()
            healthRes.onSuccess { h ->
                clearSessionExpiredFlag()
                _healthState.value = h
                recordDiagnostic("/api/health", "200 ${h.statusText}", h.latencyMs, h.configuredModel.orEmpty())
                if (_selectedModel.value.isBlank() && !h.configuredModel.isNullOrBlank()) {
                    _selectedModel.value = h.configuredModel
                }
            }.onFailure { err ->
                handleAuthFailureIfNeeded(err)
                val msg = err.localizedMessage ?: "Backend unreachable"
                _healthError.value = msg
                _healthState.value = BackendHealth(false, "offline", 0L, rawMessage = msg)
                recordDiagnostic("/api/health", "error", 0L, msg)
            }

            if (healthRes.exceptionOrNull() !is BackendException.NotAuthenticated &&
                healthRes.exceptionOrNull() !is BackendException.TokenRetrievalFailed
            ) {
                val modelsRes = backendClient.fetchModels()
                modelsRes.onSuccess { list ->
                    clearSessionExpiredFlag()
                    _availableModels.value = list
                    recordDiagnostic("/api/models", "200 (${list.size})", 0L)
                    if (_selectedModel.value.isBlank()) {
                        val default = list.firstOrNull { it.isDefault } ?: list.firstOrNull()
                        if (default != null) _selectedModel.value = default.id
                    }
                }.onFailure { err ->
                    handleAuthFailureIfNeeded(err)
                    recordDiagnostic("/api/models", "error", 0L, err.localizedMessage.orEmpty())
                }
            }
            _isCheckingHealth.value = false
        }
    }

    private fun handleAuthFailureIfNeeded(err: Throwable) {
        when {
            err is BackendException.ProjectMismatch -> {
                val msg = err.message ?: "Firebase project mismatch between app and backend."
                _toastEvents.tryEmit(msg)
            }
            err is BackendException.NotAuthenticated -> {
                val msg = err.message ?: "Please sign in with Google before using AI features."
                _sessionExpiredFlag.value = true
                _sessionExpiredMessage.value = msg
                _navigateToSignIn.tryEmit(msg)
            }
            err is BackendException.SessionExpired ||
                err is BackendException.TokenRetrievalFailed ||
                (err is BackendException && err.errorCode == "FIREBASE_AUTH_REQUIRED") -> {
                val msg = err.message ?: "Authentication required. Please sign in again."
                _sessionExpiredFlag.value = true
                _sessionExpiredMessage.value = msg
                _toastEvents.tryEmit(msg)
            }
        }
    }

    // -------- AI Chat --------

    fun startNewConversation() {
        _activeConversationId.value = null
        _chatError.value = null
        _currentSection.value = StudioSection.AI_CHAT
    }

    fun openConversation(conversationId: String) {
        _activeConversationId.value = conversationId
        _chatError.value = null
        _currentSection.value = StudioSection.AI_CHAT
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            repository.deleteConversation(conversationId)
                .onSuccess {
                    if (_activeConversationId.value == conversationId) {
                        _activeConversationId.value = null
                    }
                    emitToast(if (_language.value == AppLanguage.BENGALI) "চ্যাট মুছে ফেলা হয়েছে" else "Conversation deleted")
                }
                .onFailure { emitToast(it.localizedMessage ?: "Failed to delete conversation") }
        }
    }

    fun sendChatPrompt(rawPrompt: String, actionOverride: ChatActionType? = null) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty()) {
            _chatError.value = if (_language.value == AppLanguage.BENGALI) "অনুগ্রহ করে একটি মেসেজ লিখুন।" else "Please enter a prompt first."
            return
        }
        if (_isSendingChat.value) return // Prevent duplicate requests

        val action = actionOverride ?: _selectedChatAction.value
        val activeProject = (projectsState.value as? UiState.Success)?.data
            ?.firstOrNull { it.id == _activeProjectId.value }
        val activeFile = _openTabs.value.firstOrNull { it.fileId == _activeTabFileId.value }

        val fullPrompt = when (action) {
            ChatActionType.EXPLAIN -> "Explain clearly:\n\n$prompt"
            ChatActionType.GENERATE -> "Generate clean, complete, production-ready code for:\n\n$prompt"
            ChatActionType.FIX -> "Identify bugs and fix this code/issue, showing the corrected code:\n\n$prompt"
            ChatActionType.REFACTOR -> "Refactor for clarity, modularity, and best practices:\n\n$prompt"
            ChatActionType.DEBUG -> "Debug this error and provide a clear fix:\n\n$prompt"
            ChatActionType.BUILDER -> "Design the project structure and complete files for:\n\n$prompt"
            ChatActionType.CHAT -> prompt
        }

        val lang = _language.value
        val systemPrompt = buildString {
            append("You are MYRAA Code Studio, a senior full-stack AI coding assistant powered by Claude. ")
            append("Respond in ${if (lang == AppLanguage.BENGALI) "Bengali (বাংলা) with English code identifiers" else "clear, concise English"}. ")
            append("Format every file/code snippet in fenced markdown code blocks using ```language:path/to/file when appropriate. ")
            append("Never invent or expose API keys or secrets. ")
            if (activeProject != null) {
                append("Active project: '${activeProject.name}'. ")
            }
            if (activeFile != null) {
                append("Currently open editor file: '${activeFile.path}'. ")
            }
        }

        viewModelScope.launch {
            _isSendingChat.value = true
            _chatError.value = null
            val modelToUse = _selectedModel.value.ifBlank { null }

            val convId = _activeConversationId.value ?: run {
                val created = repository.createConversation(
                    title = prompt.take(48),
                    model = modelToUse.orEmpty(),
                    projectId = activeProject?.id.orEmpty(),
                    language = lang,
                )
                created.getOrElse { err ->
                    _chatError.value = err.localizedMessage ?: "Could not create conversation."
                    _isSendingChat.value = false
                    return@launch
                }.also { _activeConversationId.value = it }
            }

            // Build multi-turn history from current loaded messages
            val existingMsgs = (activeMessagesState.value as? UiState.Success)?.data.orEmpty()
            val apiHistory = existingMsgs.takeLast(14).map {
                ChatApiMessage(role = it.role, content = it.content)
            } + ChatApiMessage(role = "user", content = fullPrompt)

            // Save user message first
            repository.appendMessage(
                conversationId = convId,
                role = "user",
                content = prompt,
                actionType = action.key,
                model = modelToUse.orEmpty(),
                newTitleIfFirst = prompt.take(48),
            )

            val response = backendClient.sendChat(
                messages = apiHistory,
                systemPrompt = systemPrompt,
                model = modelToUse,
                language = lang,
            )

            response.onSuccess { res ->
                if (res.model.isNotBlank() && _selectedModel.value.isBlank()) {
                    _selectedModel.value = res.model
                }
                clearSessionExpiredFlag()
                _totalInputTokens.update { it + res.usage.inputTokens }
                _totalOutputTokens.update { it + res.usage.outputTokens }
                recordDiagnostic(
                    "/api/chat",
                    "200 OK",
                    res.latencyMs,
                    "model=${res.model.ifBlank { "default" }} tokens=${res.usage.totalTokens}",
                )
                repository.appendMessage(
                    conversationId = convId,
                    role = "assistant",
                    content = res.reply,
                    actionType = action.key,
                    model = res.model,
                    inputTokens = res.usage.inputTokens,
                    outputTokens = res.usage.outputTokens,
                )
            }.onFailure { err ->
                handleAuthFailureIfNeeded(err)
                val friendly = err.localizedMessage ?: "Failed to reach Claude backend."
                _chatError.value = friendly
                recordDiagnostic("/api/chat", "error", 0L, friendly)
            }

            _isSendingChat.value = false
        }
    }

    // -------- AI Project Builder --------

    fun runProjectBuilder(description: String) {
        val desc = description.trim()
        if (desc.isEmpty()) {
            _builderError.value = if (_language.value == AppLanguage.BENGALI) "অ্যাপের বিবরণ লিখুন।" else "Describe the app you want to build."
            return
        }
        if (_isBuildingProject.value) return

        val existingFiles = (activeProjectFilesState.value as? UiState.Success)?.data.orEmpty()
        val existingListSummary = if (existingFiles.isNotEmpty()) {
            "Existing project files: ${existingFiles.joinToString(", ") { it.path }}. Preserve working features and only propose necessary changes."
        } else {
            "Creating a fresh web project (HTML/CSS/JS)."
        }

        val langInstruction = if (_language.value == AppLanguage.BENGALI) {
            "Write the summary field in Bengali (বাংলা)."
        } else {
            "Write the summary field in concise English."
        }

        val systemPrompt = """
            You are MYRAA AI Project Builder. Respond ONLY with a valid JSON code block:
            ```json
            {
              "projectName": "Short App Name",
              "summary": "Brief explanation of architecture and generated files",
              "files": [
                { "path": "index.html", "language": "html", "content": "..." },
                { "path": "style.css", "language": "css", "content": "..." },
                { "path": "app.js", "language": "javascript", "content": "..." }
              ]
            }
            ```
            Always include mobile-responsive HTML/CSS/JS that runs standalone without build tools, plus a README.md.
            Never include API keys, secrets, or .env files.
            $existingListSummary
            $langInstruction
        """.trimIndent()

        viewModelScope.launch {
            _isBuildingProject.value = true
            _builderError.value = null
            _builderProposal.value = null
            val res = backendClient.sendChat(
                messages = listOf(ChatApiMessage("user", "Build this application:\n\n$desc")),
                systemPrompt = systemPrompt,
                model = _selectedModel.value.ifBlank { null },
                language = _language.value,
                maxTokens = 6144,
            )
            res.onSuccess { apiRes ->
                clearSessionExpiredFlag()
                _totalInputTokens.update { it + apiRes.usage.inputTokens }
                _totalOutputTokens.update { it + apiRes.usage.outputTokens }
                recordDiagnostic("/api/chat (builder)", "200 OK", apiRes.latencyMs, apiRes.model)
                val proposal = AiCodeParser.parseBuilderProposal(
                    rawResponse = apiRes.reply,
                    fallbackProjectName = desc.take(36),
                    existingFiles = existingFiles,
                    model = apiRes.model,
                    inputTokens = apiRes.usage.inputTokens,
                    outputTokens = apiRes.usage.outputTokens,
                )
                if (proposal.files.isEmpty()) {
                    _builderError.value = "Claude responded, but no structured source files were detected. Try describing specific HTML/CSS/JS features."
                } else {
                    _builderProposal.value = proposal
                }
            }.onFailure { err ->
                handleAuthFailureIfNeeded(err)
                val msg = err.localizedMessage ?: "Builder request failed."
                _builderError.value = msg
                recordDiagnostic("/api/chat (builder)", "error", 0L, msg)
            }
            _isBuildingProject.value = false
        }
    }

    fun toggleProposalFileSelection(index: Int) {
        _builderProposal.update { prop ->
            prop ?: return@update null
            val updated = prop.files.mapIndexed { i, item ->
                if (i == index) item.copy(selected = !item.selected) else item
            }
            prop.copy(files = updated)
        }
    }

    fun dismissBuilderProposal() {
        _builderProposal.value = null
    }

    fun applyBuilderProposal(createNewProject: Boolean) {
        val proposal = _builderProposal.value ?: return
        val selectedFiles = proposal.files.filter { it.selected }
        if (selectedFiles.isEmpty()) {
            emitToast("Select at least one file to apply.")
            return
        }

        viewModelScope.launch {
            if (createNewProject || _activeProjectId.value.isNullOrBlank()) {
                val entry = selectedFiles.firstOrNull { it.path.endsWith(".html", true) }?.path ?: "index.html"
                repository.createProjectWithFiles(
                    name = proposal.projectName.ifBlank { "AI Built App" },
                    description = proposal.summary.take(300),
                    templateType = ProjectTemplateType.BLANK,
                    entryFile = entry,
                    initialFiles = selectedFiles.map { Triple(it.path, it.language, it.content) },
                ).onSuccess { newProjectId ->
                    _activeProjectId.value = newProjectId
                    _openTabs.value = emptyList()
                    _builderProposal.value = null
                    _currentSection.value = StudioSection.CODE_EDITOR
                    emitToast("Created '${proposal.projectName}' with ${selectedFiles.size} files.")
                }.onFailure {
                    emitToast(it.localizedMessage ?: "Failed to create project.")
                }
            } else {
                val pid = _activeProjectId.value!!
                var appliedCount = 0
                selectedFiles.forEach { change ->
                    val r = repository.upsertProjectFile(
                        projectId = pid,
                        existingFileId = change.existingFileId,
                        filePath = change.path,
                        language = change.language,
                        content = change.content,
                    )
                    if (r.isSuccess) appliedCount++
                }
                _builderProposal.value = null
                _currentSection.value = StudioSection.CODE_EDITOR
                emitToast("Applied $appliedCount approved file change(s).")
            }
        }
    }

    // -------- AI Debugger --------

    fun updateDebugCode(code: String) {
        _debugCodeInput.value = code
    }

    fun updateDebugError(err: String) {
        _debugErrorInput.value = err
    }

    fun loadFileIntoDebugger(file: ProjectFile) {
        _debugCodeInput.value = file.content
        _debugTargetFileId.value = file.id
        _debugTargetFilePath.value = file.path
        _debugResult.value = null
        _debugError.value = null
        _currentSection.value = StudioSection.AI_DEBUGGER
    }

    fun loadCodeSnippetIntoDebugger(code: String, errorMsg: String = "", fileId: String? = null, filePath: String? = null) {
        _debugCodeInput.value = code
        if (errorMsg.isNotBlank()) _debugErrorInput.value = errorMsg
        _debugTargetFileId.value = fileId
        _debugTargetFilePath.value = filePath
        _debugResult.value = null
        _debugError.value = null
        _currentSection.value = StudioSection.AI_DEBUGGER
    }

    fun clearDebugTarget() {
        _debugTargetFileId.value = null
        _debugTargetFilePath.value = null
    }

    fun runAiDebugger() {
        val code = _debugCodeInput.value.trim()
        val errText = _debugErrorInput.value.trim()
        if (code.isEmpty() && errText.isEmpty()) {
            _debugError.value = if (_language.value == AppLanguage.BENGALI) "কোড অথবা এরর মেসেজ দিন।" else "Paste code or an error message to analyze."
            return
        }
        if (_isDebugging.value) return

        val lang = _language.value
        val systemPrompt = buildString {
            append("You are MYRAA AI Debugger. ")
            append(
                if (lang == AppLanguage.BENGALI)
                    "Explain the root cause and solution clearly in simple Bengali (বাংলা). "
                else
                    "Explain the root cause and solution clearly in simple English. "
            )
            append("Structure your response with: 1) Likely Cause, 2) How to Fix It, and 3) the complete corrected code inside a single fenced code block.")
        }

        val userMsg = buildString {
            if (errText.isNotBlank()) appendLine("Error Message:\n$errText\n")
            if (_debugTargetFilePath.value != null) appendLine("File: ${_debugTargetFilePath.value}\n")
            if (code.isNotBlank()) appendLine("Source Code:\n```\n$code\n```")
        }

        viewModelScope.launch {
            _isDebugging.value = true
            _debugError.value = null
            _debugResult.value = null
            val res = backendClient.sendChat(
                messages = listOf(ChatApiMessage("user", userMsg)),
                systemPrompt = systemPrompt,
                model = _selectedModel.value.ifBlank { null },
                language = lang,
            )
            res.onSuccess { apiRes ->
                clearSessionExpiredFlag()
                _totalInputTokens.update { it + apiRes.usage.inputTokens }
                _totalOutputTokens.update { it + apiRes.usage.outputTokens }
                recordDiagnostic("/api/chat (debug)", "200 OK", apiRes.latencyMs, apiRes.model)
                val extracted = AiCodeParser.extractFirstCodeBlock(apiRes.reply)
                _debugResult.value = DebugAnalysisResult(
                    rawExplanation = apiRes.reply,
                    fixedCode = extracted?.second,
                    fixedLanguage = extracted?.first ?: _debugTargetFilePath.value?.let { StudioRepository.detectLanguage(it) } ?: "javascript",
                    originalCode = code,
                    targetFileId = _debugTargetFileId.value,
                    targetFilePath = _debugTargetFilePath.value,
                    model = apiRes.model,
                    inputTokens = apiRes.usage.inputTokens,
                    outputTokens = apiRes.usage.outputTokens,
                )
            }.onFailure { err ->
                handleAuthFailureIfNeeded(err)
                _debugError.value = err.localizedMessage ?: "Debugger request failed."
                recordDiagnostic("/api/chat (debug)", "error", 0L, err.localizedMessage.orEmpty())
            }
            _isDebugging.value = false
        }
    }

    fun applyDebugFixToProject() {
        val result = _debugResult.value ?: return
        val fixed = result.fixedCode ?: return
        val pid = _activeProjectId.value
        val fid = result.targetFileId
        if (pid.isNullOrBlank() || fid.isNullOrBlank()) {
            emitToast("No target project file linked. Copy the code or open a file first.")
            return
        }
        viewModelScope.launch {
            val filePath = result.targetFilePath ?: "fixed.js"
            repository.upsertProjectFile(
                projectId = pid,
                existingFileId = fid,
                filePath = filePath,
                language = result.fixedLanguage,
                content = fixed,
            ).onSuccess {
                _openTabs.update { tabs ->
                    tabs.map {
                        if (it.fileId == fid) it.copy(savedContent = fixed, draftContent = fixed) else it
                    }
                }
                _debugCodeInput.value = fixed
                _currentSection.value = StudioSection.CODE_EDITOR
                emitToast("Applied fix to $filePath")
            }.onFailure {
                emitToast(it.localizedMessage ?: "Failed to save fix.")
            }
        }
    }

    // -------- Projects & Templates --------

    fun selectProject(projectId: String, openSection: StudioSection = StudioSection.CODE_EDITOR) {
        if (_activeProjectId.value != projectId) {
            _activeProjectId.value = projectId
            _openTabs.value = emptyList()
            _activeTabFileId.value = null
            _consoleLogs.value = emptyList()
        }
        _currentSection.value = openSection
    }

    fun createBlankProject(name: String, description: String) {
        val clean = name.trim().ifBlank { "Untitled App" }
        viewModelScope.launch {
            repository.createProjectWithFiles(
                name = clean,
                description = description.trim(),
                templateType = ProjectTemplateType.BLANK,
                entryFile = "index.html",
                initialFiles = ProjectTemplates.blankFiles(clean),
            ).onSuccess { id ->
                _activeProjectId.value = id
                _openTabs.value = emptyList()
                _currentSection.value = StudioSection.CODE_EDITOR
                emitToast("Created project '$clean'")
            }.onFailure {
                emitToast(it.localizedMessage ?: "Failed to create project.")
            }
        }
    }

    fun cloneTemplate(template: StarterTemplate) {
        viewModelScope.launch {
            repository.createProjectWithFiles(
                name = template.name,
                description = template.description,
                templateType = template.type,
                entryFile = template.entryFile,
                initialFiles = template.files,
            ).onSuccess { id ->
                _activeProjectId.value = id
                _openTabs.value = emptyList()
                _currentSection.value = StudioSection.CODE_EDITOR
                emitToast("Created '${template.name}' from template")
            }.onFailure {
                emitToast(it.localizedMessage ?: "Failed to clone template.")
            }
        }
    }

    fun renameProject(projectId: String, newName: String) {
        viewModelScope.launch {
            repository.renameProject(projectId, newName)
                .onSuccess { emitToast("Project renamed") }
                .onFailure { emitToast(it.localizedMessage ?: "Failed to rename project") }
        }
    }

    fun deleteProject(projectId: String) {
        viewModelScope.launch {
            repository.deleteProject(projectId)
                .onSuccess {
                    if (_activeProjectId.value == projectId) {
                        _activeProjectId.value = null
                        _openTabs.value = emptyList()
                        _activeTabFileId.value = null
                    }
                    emitToast("Project deleted")
                }
                .onFailure { emitToast(it.localizedMessage ?: "Failed to delete project") }
        }
    }

    fun importProjectZip(inputStream: InputStream, fallbackName: String) {
        viewModelScope.launch {
            ProjectZipManager.importProjectFromZip(inputStream, fallbackName)
                .onSuccess { imported ->
                    val entry = imported.files.firstOrNull { it.first.endsWith("index.html", true) }?.first
                        ?: imported.files.firstOrNull { it.first.endsWith(".html", true) }?.first
                        ?: imported.files.first().first
                    repository.createProjectWithFiles(
                        name = imported.suggestedName,
                        description = "Imported from ZIP (${imported.files.size} files)",
                        templateType = ProjectTemplateType.BLANK,
                        entryFile = entry,
                        initialFiles = imported.files,
                    ).onSuccess { id ->
                        _activeProjectId.value = id
                        _openTabs.value = emptyList()
                        _currentSection.value = StudioSection.CODE_EDITOR
                        val skippedNote = if (imported.skippedSecretCount > 0) " (${imported.skippedSecretCount} secret file(s) skipped)" else ""
                        emitToast("Imported '${imported.suggestedName}'$skippedNote")
                    }.onFailure {
                        emitToast(it.localizedMessage ?: "Failed to save imported project.")
                    }
                }
                .onFailure {
                    emitToast(it.localizedMessage ?: "Invalid ZIP archive.")
                }
        }
    }

    fun exportProjectZip(project: CodeProject, outputStream: OutputStream) {
        viewModelScope.launch {
            val files = if (_activeProjectId.value == project.id) {
                (activeProjectFilesState.value as? UiState.Success)?.data
                    ?: repository.getProjectFilesOnce(project.id).getOrElse { emptyList() }
            } else {
                repository.getProjectFilesOnce(project.id).getOrElse {
                    emitToast(it.localizedMessage ?: "Failed to load project files for export.")
                    return@launch
                }
            }
            if (files.isEmpty()) {
                emitToast("This project has no files to export yet.")
                return@launch
            }
            ProjectZipManager.exportProjectToZip(project, files, outputStream)
                .onSuccess { count ->
                    emitToast("Exported $count files (with README.md, secrets excluded).")
                }
                .onFailure {
                    emitToast(it.localizedMessage ?: "ZIP export failed.")
                }
        }
    }

    // -------- Code Editor Tabs & File CRUD --------

    fun openFileInEditor(file: ProjectFile) {
        val current = _openTabs.value
        if (current.none { it.fileId == file.id }) {
            _openTabs.value = current + OpenEditorTab(
                fileId = file.id,
                path = file.path,
                language = file.language,
                savedContent = file.content,
                draftContent = file.content,
            )
        }
        _activeTabFileId.value = file.id
        _currentSection.value = StudioSection.CODE_EDITOR
    }

    fun closeTab(fileId: String) {
        val updated = _openTabs.value.filterNot { it.fileId == fileId }
        _openTabs.value = updated
        if (_activeTabFileId.value == fileId) {
            _activeTabFileId.value = updated.lastOrNull()?.fileId
        }
    }

    fun selectTab(fileId: String) {
        _activeTabFileId.value = fileId
    }

    fun updateActiveTabContent(newContent: String) {
        val fid = _activeTabFileId.value ?: return
        _openTabs.update { tabs ->
            tabs.map { tab ->
                if (tab.fileId == fid && tab.draftContent != newContent) {
                    val newUndo = (tab.undoStack + tab.draftContent).takeLast(30)
                    tab.copy(draftContent = newContent, undoStack = newUndo, redoStack = emptyList())
                } else tab
            }
        }
    }

    fun undoActiveTab() {
        val fid = _activeTabFileId.value ?: return
        _openTabs.update { tabs ->
            tabs.map { tab ->
                if (tab.fileId == fid && tab.undoStack.isNotEmpty()) {
                    val prev = tab.undoStack.last()
                    tab.copy(
                        draftContent = prev,
                        undoStack = tab.undoStack.dropLast(1),
                        redoStack = (tab.redoStack + tab.draftContent).takeLast(30),
                    )
                } else tab
            }
        }
    }

    fun redoActiveTab() {
        val fid = _activeTabFileId.value ?: return
        _openTabs.update { tabs ->
            tabs.map { tab ->
                if (tab.fileId == fid && tab.redoStack.isNotEmpty()) {
                    val next = tab.redoStack.last()
                    tab.copy(
                        draftContent = next,
                        undoStack = (tab.undoStack + tab.draftContent).takeLast(30),
                        redoStack = tab.redoStack.dropLast(1),
                    )
                } else tab
            }
        }
    }

    fun saveActiveTab() {
        val pid = _activeProjectId.value ?: return
        val tab = _openTabs.value.firstOrNull { it.fileId == _activeTabFileId.value } ?: return
        if (_isSavingFile.value) return
        viewModelScope.launch {
            _isSavingFile.value = true
            repository.upsertProjectFile(
                projectId = pid,
                existingFileId = tab.fileId,
                filePath = tab.path,
                language = tab.language,
                content = tab.draftContent,
            ).onSuccess {
                _openTabs.update { list ->
                    list.map { if (it.fileId == tab.fileId) it.copy(savedContent = tab.draftContent) else it }
                }
                _previewRefreshKey.update { it + 1 }
                emitToast("Saved ${tab.fileName}")
            }.onFailure {
                emitToast(it.localizedMessage ?: "Failed to save file.")
            }
            _isSavingFile.value = false
        }
    }

    fun createNewFile(path: String, initialContent: String = "") {
        val pid = _activeProjectId.value ?: run {
            emitToast("Select or create a project first.")
            return
        }
        val cleanPath = StudioRepository.sanitizeRelativePath(path)
        if (cleanPath.isEmpty()) {
            emitToast("Enter a valid file name (e.g., script.js or css/theme.css).")
            return
        }
        val lang = StudioRepository.detectLanguage(cleanPath)
        viewModelScope.launch {
            repository.upsertProjectFile(pid, null, cleanPath, lang, initialContent)
                .onSuccess { newId ->
                    _openTabs.update { tabs ->
                        tabs + OpenEditorTab(
                            fileId = newId,
                            path = cleanPath,
                            language = lang,
                            savedContent = initialContent,
                            draftContent = initialContent,
                        )
                    }
                    _activeTabFileId.value = newId
                    emitToast("Created $cleanPath")
                }
                .onFailure { emitToast(it.localizedMessage ?: "Failed to create file.") }
        }
    }

    fun renameFile(file: ProjectFile, newPath: String) {
        val pid = _activeProjectId.value ?: return
        val cleanPath = StudioRepository.sanitizeRelativePath(newPath)
        if (cleanPath.isEmpty()) return
        val newLang = StudioRepository.detectLanguage(cleanPath)
        viewModelScope.launch {
            repository.upsertProjectFile(pid, file.id, cleanPath, newLang, file.content)
                .onSuccess {
                    _openTabs.update { tabs ->
                        tabs.map {
                            if (it.fileId == file.id) it.copy(path = cleanPath, language = newLang) else it
                        }
                    }
                    emitToast("Renamed to $cleanPath")
                }
                .onFailure { emitToast(it.localizedMessage ?: "Failed to rename file.") }
        }
    }

    fun deleteFile(file: ProjectFile) {
        val pid = _activeProjectId.value ?: return
        viewModelScope.launch {
            repository.deleteProjectFile(pid, file.id)
                .onSuccess {
                    closeTab(file.id)
                    emitToast("Deleted ${file.fileName}")
                }
                .onFailure { emitToast(it.localizedMessage ?: "Failed to delete file.") }
        }
    }

    fun saveChatCodeToProject(suggestedPath: String, language: String, code: String) {
        val pid = _activeProjectId.value
        if (pid.isNullOrBlank()) {
            // Create a quick project if none is selected
            viewModelScope.launch {
                val safePath = StudioRepository.sanitizeRelativePath(suggestedPath)
                    .ifBlank { if (language == "html") "index.html" else "snippet.${extFromLang(language)}" }
                repository.createProjectWithFiles(
                    name = "AI Snippet Project",
                    description = "Saved from MYRAA AI Chat",
                    templateType = ProjectTemplateType.BLANK,
                    entryFile = if (safePath.endsWith(".html")) safePath else "index.html",
                    initialFiles = listOf(Triple(safePath, language, code)),
                ).onSuccess { newPid ->
                    _activeProjectId.value = newPid
                    _currentSection.value = StudioSection.CODE_EDITOR
                    emitToast("Saved $safePath to new project")
                }.onFailure { emitToast(it.localizedMessage ?: "Save failed") }
            }
            return
        }
        val existingFiles = (activeProjectFilesState.value as? UiState.Success)?.data.orEmpty()
        val safePath = StudioRepository.sanitizeRelativePath(suggestedPath)
            .ifBlank { "ai_output.${extFromLang(language)}" }
        val existing = existingFiles.firstOrNull { it.path.equals(safePath, ignoreCase = true) }
        viewModelScope.launch {
            repository.upsertProjectFile(pid, existing?.id, safePath, language, code)
                .onSuccess { fileId ->
                    _openTabs.update { tabs ->
                        if (tabs.any { it.fileId == fileId }) {
                            tabs.map { if (it.fileId == fileId) it.copy(savedContent = code, draftContent = code) else it }
                        } else {
                            tabs + OpenEditorTab(fileId, safePath, language, code, code)
                        }
                    }
                    _activeTabFileId.value = fileId
                    _currentSection.value = StudioSection.CODE_EDITOR
                    emitToast("Saved to $safePath")
                }
                .onFailure { emitToast(it.localizedMessage ?: "Failed to save snippet") }
        }
    }

    // -------- Live Preview --------

    fun triggerPreviewRefresh() {
        _consoleLogs.value = emptyList()
        _previewRefreshKey.update { it + 1 }
    }

    fun addConsoleLog(entry: ConsoleLogEntry) {
        _consoleLogs.update { (it + entry).takeLast(80) }
    }

    fun clearConsoleLogs() {
        _consoleLogs.value = emptyList()
    }

    // -------- Helpers --------

    private fun recordDiagnostic(endpoint: String, status: String, latencyMs: Long, detail: String = "") {
        _diagnostics.update { list ->
            (listOf(ApiDiagnostic(endpoint, status, latencyMs, detail.take(120))) + list).take(15)
        }
    }

    private suspend fun handleStreamError(
        error: Throwable,
        label: String,
        emitError: suspend (String) -> Unit,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w("StudioVM", "Error observing $label", rootError)
        emitError(rootError.message ?: "Failed to load $label.")
    }

    private fun emitToast(message: String) {
        _toastEvents.tryEmit(message)
    }

    private fun extFromLang(lang: String): String = when (lang.lowercase()) {
        "html", "htm" -> "html"
        "css" -> "css"
        "javascript", "js" -> "js"
        "typescript", "ts" -> "ts"
        "kotlin" -> "kt"
        "python" -> "py"
        "json" -> "json"
        "markdown", "md" -> "md"
        else -> "txt"
    }
}
