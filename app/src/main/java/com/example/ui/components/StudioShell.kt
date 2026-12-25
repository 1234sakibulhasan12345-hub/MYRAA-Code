package com.example.ui.components

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.firebase.signOutUser
import com.example.data.model.AppLanguage
import com.example.data.model.StudioSection
import com.example.data.model.UiState
import com.example.ui.screens.AiChatScreen
import com.example.ui.screens.AiDebuggerScreen
import com.example.ui.screens.ChatHistoryScreen
import com.example.ui.screens.CodeEditorScreen
import com.example.ui.screens.LivePreviewScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TemplatesScreen
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.StatusError
import com.example.ui.viewmodel.StudioViewModel
import kotlinx.coroutines.launch

private fun iconForSection(section: StudioSection): ImageVector = when (section) {
    StudioSection.AI_CHAT -> Icons.Default.AutoAwesome
    StudioSection.CODE_EDITOR -> Icons.Default.Code
    StudioSection.PROJECTS -> Icons.Default.Folder
    StudioSection.AI_DEBUGGER -> Icons.Default.BugReport
    StudioSection.LIVE_PREVIEW -> Icons.Default.PlayArrow
    StudioSection.TEMPLATES -> Icons.Default.GridView
    StudioSection.CHAT_HISTORY -> Icons.Default.History
    StudioSection.SETTINGS -> Icons.Default.Settings
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudioShell(viewModel: StudioViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val snackbarHostState = remember { SnackbarHostState() }

    val currentSection by viewModel.currentSection.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val selectedModel by viewModel.selectedModel.collectAsStateWithLifecycle()
    val healthState by viewModel.healthState.collectAsStateWithLifecycle()
    val healthError by viewModel.healthError.collectAsStateWithLifecycle()
    val isCheckingHealth by viewModel.isCheckingHealth.collectAsStateWithLifecycle()
    val availableModels by viewModel.availableModels.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val totalInputTokens by viewModel.totalInputTokens.collectAsStateWithLifecycle()
    val totalOutputTokens by viewModel.totalOutputTokens.collectAsStateWithLifecycle()
    val sessionExpired by viewModel.sessionExpiredFlag.collectAsStateWithLifecycle()
    val sessionExpiredMessage by viewModel.sessionExpiredMessage.collectAsStateWithLifecycle()

    val projectsState by viewModel.projectsState.collectAsStateWithLifecycle()
    val activeProjectId by viewModel.activeProjectId.collectAsStateWithLifecycle()
    val activeProjectFilesState by viewModel.activeProjectFilesState.collectAsStateWithLifecycle()
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val activeMessagesState by viewModel.activeMessagesState.collectAsStateWithLifecycle()

    val openTabs by viewModel.openTabs.collectAsStateWithLifecycle()
    val activeTabFileId by viewModel.activeTabFileId.collectAsStateWithLifecycle()
    val isSavingFile by viewModel.isSavingFile.collectAsStateWithLifecycle()

    val isSendingChat by viewModel.isSendingChat.collectAsStateWithLifecycle()
    val chatError by viewModel.chatError.collectAsStateWithLifecycle()
    val selectedChatAction by viewModel.selectedChatAction.collectAsStateWithLifecycle()

    val isBuilding by viewModel.isBuildingProject.collectAsStateWithLifecycle()
    val builderProposal by viewModel.builderProposal.collectAsStateWithLifecycle()
    val builderError by viewModel.builderError.collectAsStateWithLifecycle()

    val isDebugging by viewModel.isDebugging.collectAsStateWithLifecycle()
    val debugCodeInput by viewModel.debugCodeInput.collectAsStateWithLifecycle()
    val debugErrorInput by viewModel.debugErrorInput.collectAsStateWithLifecycle()
    val debugTargetFilePath by viewModel.debugTargetFilePath.collectAsStateWithLifecycle()
    val debugResult by viewModel.debugResult.collectAsStateWithLifecycle()
    val debugError by viewModel.debugError.collectAsStateWithLifecycle()

    val consoleLogs by viewModel.consoleLogs.collectAsStateWithLifecycle()
    val previewRefreshKey by viewModel.previewRefreshKey.collectAsStateWithLifecycle()

    val activeProject = (projectsState as? UiState.Success)?.data
        ?.firstOrNull { it.id == activeProjectId }
    val isBn = language == AppLanguage.BENGALI

    LaunchedEffect(Unit) {
        viewModel.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Back button returns from secondary screens to AI Chat
    BackHandler(enabled = currentSection != StudioSection.AI_CHAT) {
        viewModel.navigateTo(StudioSection.AI_CHAT)
    }

    val performSignOut: () -> Unit = {
        signOutUser(credentialManager = credentialManager, scope = scope)
    }

    LaunchedEffect(Unit) {
        viewModel.navigateToSignIn.collect { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            viewModel.clearSessionExpiredFlag()
            performSignOut()
        }
    }

    val bottomPrimarySections = listOf(
        StudioSection.AI_CHAT,
        StudioSection.CODE_EDITOR,
        StudioSection.PROJECTS,
        StudioSection.LIVE_PREVIEW,
    )

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface,
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 18.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    ) {
                        MyraaLogoMark(size = 40.dp)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("MYRAA CODE", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text("STUDIO • CLAUDE", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(Modifier.height(10.dp))

                    StudioSection.entries.forEach { section ->
                        NavigationDrawerItem(
                            icon = { Icon(iconForSection(section), contentDescription = null) },
                            label = { Text(if (isBn) section.labelBn else section.labelEn) },
                            selected = currentSection == section,
                            onClick = {
                                viewModel.navigateTo(section)
                                scope.launch { drawerState.close() }
                            },
                            colors = NavigationDrawerItemDefaults.colors(
                                selectedContainerColor = NeonViolet.copy(alpha = 0.22f),
                                selectedIconColor = ElectricCyan,
                                selectedTextColor = ElectricCyan,
                            ),
                            modifier = Modifier.padding(vertical = 2.dp).testTag("drawer_${section.name.lowercase()}"),
                        )
                    }
                }
            }
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpanded = maxWidth >= 840.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = MaterialTheme.colorScheme.background,
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                        ),
                        navigationIcon = {
                            if (!isExpanded) {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("open_drawer_button"),
                                ) {
                                    Icon(Icons.Default.Menu, contentDescription = "Open navigation menu")
                                }
                            }
                        },
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                MyraaLogoMark(size = 28.dp)
                                Column {
                                    Text(
                                        text = if (isBn) currentSection.labelBn else currentSection.labelEn,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = activeProject?.name ?: "MYRAA CODE STUDIO",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ElectricCyan,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { viewModel.navigateTo(StudioSection.AI_DEBUGGER) },
                                modifier = Modifier.testTag("topbar_debugger_button"),
                            ) {
                                Icon(
                                    Icons.Default.BugReport,
                                    contentDescription = "AI Debugger",
                                    tint = if (currentSection == StudioSection.AI_DEBUGGER) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(
                                onClick = { viewModel.navigateTo(StudioSection.SETTINGS) },
                                modifier = Modifier.testTag("topbar_settings_button"),
                            ) {
                                Icon(
                                    Icons.Default.Settings,
                                    contentDescription = "Settings",
                                    tint = if (currentSection == StudioSection.SETTINGS) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        },
                    )
                },
                bottomBar = {
                    if (!isExpanded) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 3.dp,
                        ) {
                            bottomPrimarySections.forEach { section ->
                                NavigationBarItem(
                                    selected = currentSection == section,
                                    onClick = { viewModel.navigateTo(section) },
                                    icon = { Icon(iconForSection(section), contentDescription = null) },
                                    label = {
                                        Text(
                                            text = if (isBn) section.labelBn else section.labelEn.substringAfter(' ').ifBlank { section.labelEn },
                                            maxLines = 1,
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = ElectricCyan,
                                        selectedTextColor = ElectricCyan,
                                        indicatorColor = NeonViolet.copy(alpha = 0.25f),
                                    ),
                                    modifier = Modifier.testTag("bottom_nav_${section.name.lowercase()}"),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    if (isExpanded) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                        ) {
                            StudioSection.entries.forEach { section ->
                                NavigationRailItem(
                                    selected = currentSection == section,
                                    onClick = { viewModel.navigateTo(section) },
                                    icon = { Icon(iconForSection(section), contentDescription = null) },
                                    label = {
                                        Text(
                                            text = if (isBn) section.labelBn else section.labelEn,
                                            maxLines = 1,
                                        )
                                    },
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                        if (sessionExpired) {
                            Surface(
                                color = StatusError.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, StatusError.copy(alpha = 0.45f)),
                                shape = RoundedCornerShape(0.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = sessionExpiredMessage
                                            ?: "Session expired. Please sign in again.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StatusError,
                                        modifier = Modifier.weight(1f),
                                    )
                                    TextButton(onClick = {
                                        viewModel.clearSessionExpiredFlag()
                                        performSignOut()
                                    }) {
                                        Text("Sign In", color = Color.White)
                                    }
                                }
                            }
                        }

                        AnimatedContent(
                            targetState = currentSection,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "studio_section",
                            modifier = Modifier.fillMaxSize(),
                        ) { section ->
                            when (section) {
                                StudioSection.AI_CHAT -> AiChatScreen(
                                    messagesState = activeMessagesState,
                                    language = language,
                                    selectedAction = selectedChatAction,
                                    selectedModel = selectedModel,
                                    activeProjectName = activeProject?.name,
                                    isBackendHealthy = healthState?.healthy,
                                    isSending = isSendingChat,
                                    errorMessage = chatError,
                                    onSelectAction = viewModel::setChatAction,
                                    onToggleLanguage = {
                                        viewModel.setLanguage(
                                            if (language == AppLanguage.ENGLISH) AppLanguage.BENGALI else AppLanguage.ENGLISH
                                        )
                                    },
                                    onSendPrompt = { viewModel.sendChatPrompt(it) },
                                    onNewChat = viewModel::startNewConversation,
                                    onSaveCodeToProject = viewModel::saveChatCodeToProject,
                                    onDebugCode = { code -> viewModel.loadCodeSnippetIntoDebugger(code) },
                                    onRetryLast = { viewModel.sendChatPrompt(it) },
                                )

                                StudioSection.CODE_EDITOR -> CodeEditorScreen(
                                    activeProject = activeProject,
                                    filesState = activeProjectFilesState,
                                    openTabs = openTabs,
                                    activeTabFileId = activeTabFileId,
                                    isSaving = isSavingFile,
                                    onOpenFile = viewModel::openFileInEditor,
                                    onSelectTab = viewModel::selectTab,
                                    onCloseTab = viewModel::closeTab,
                                    onContentChanged = viewModel::updateActiveTabContent,
                                    onUndo = viewModel::undoActiveTab,
                                    onRedo = viewModel::redoActiveTab,
                                    onSave = viewModel::saveActiveTab,
                                    onCreateFile = viewModel::createNewFile,
                                    onRenameFile = viewModel::renameFile,
                                    onDeleteFile = viewModel::deleteFile,
                                    onRunPreview = {
                                        viewModel.triggerPreviewRefresh()
                                        viewModel.navigateTo(StudioSection.LIVE_PREVIEW)
                                    },
                                    onDebugCurrent = { file, code ->
                                        viewModel.loadCodeSnippetIntoDebugger(
                                            code = code,
                                            fileId = file?.id,
                                            filePath = file?.path,
                                        )
                                    },
                                    onGoToProjects = { viewModel.navigateTo(StudioSection.PROJECTS) },
                                )

                                StudioSection.PROJECTS -> ProjectsScreen(
                                    projectsState = projectsState,
                                    activeProjectId = activeProjectId,
                                    language = language,
                                    isBuilding = isBuilding,
                                    builderError = builderError,
                                    builderProposal = builderProposal,
                                    onSelectProject = viewModel::selectProject,
                                    onCreateProject = viewModel::createBlankProject,
                                    onRenameProject = viewModel::renameProject,
                                    onDeleteProject = viewModel::deleteProject,
                                    onImportZip = viewModel::importProjectZip,
                                    onExportZip = viewModel::exportProjectZip,
                                    onRunBuilder = viewModel::runProjectBuilder,
                                    onToggleProposalFile = viewModel::toggleProposalFileSelection,
                                    onApplyProposal = viewModel::applyBuilderProposal,
                                    onDismissProposal = viewModel::dismissBuilderProposal,
                                )

                                StudioSection.AI_DEBUGGER -> AiDebuggerScreen(
                                    filesState = activeProjectFilesState,
                                    language = language,
                                    codeInput = debugCodeInput,
                                    errorInput = debugErrorInput,
                                    targetFilePath = debugTargetFilePath,
                                    isDebugging = isDebugging,
                                    errorMessage = debugError,
                                    result = debugResult,
                                    onCodeChanged = viewModel::updateDebugCode,
                                    onErrorChanged = viewModel::updateDebugError,
                                    onPickProjectFile = viewModel::loadFileIntoDebugger,
                                    onAnalyze = viewModel::runAiDebugger,
                                    onApplyFix = viewModel::applyDebugFixToProject,
                                )

                                StudioSection.LIVE_PREVIEW -> LivePreviewScreen(
                                    activeProject = activeProject,
                                    filesState = activeProjectFilesState,
                                    openTabs = openTabs,
                                    consoleLogs = consoleLogs,
                                    refreshKey = previewRefreshKey,
                                    onRefresh = viewModel::triggerPreviewRefresh,
                                    onConsoleLog = viewModel::addConsoleLog,
                                    onClearConsole = viewModel::clearConsoleLogs,
                                    onSendErrorToDebugger = { code, errMsg ->
                                        viewModel.loadCodeSnippetIntoDebugger(code, errMsg)
                                    },
                                    onGoToProjects = { viewModel.navigateTo(StudioSection.PROJECTS) },
                                )

                                StudioSection.TEMPLATES -> TemplatesScreen(
                                    language = language,
                                    onCloneTemplate = viewModel::cloneTemplate,
                                )

                                StudioSection.CHAT_HISTORY -> ChatHistoryScreen(
                                    conversationsState = conversationsState,
                                    activeConversationId = activeConversationId,
                                    language = language,
                                    onOpenConversation = viewModel::openConversation,
                                    onDeleteConversation = viewModel::deleteConversation,
                                    onNewChat = viewModel::startNewConversation,
                                )

                                StudioSection.SETTINGS -> SettingsScreen(
                                    backendUrl = viewModel.backendUrl,
                                    healthState = healthState,
                                    healthError = healthError,
                                    isCheckingHealth = isCheckingHealth,
                                    availableModels = availableModels,
                                    selectedModel = selectedModel,
                                    accountName = viewModel.accountName,
                                    accountEmail = viewModel.accountEmail,
                                    language = language,
                                    themeMode = themeMode,
                                    totalInputTokens = totalInputTokens,
                                    totalOutputTokens = totalOutputTokens,
                                    diagnostics = diagnostics,
                                    onRefreshBackend = viewModel::refreshBackendStatus,
                                    onSelectModel = viewModel::setSelectedModel,
                                    onSelectLanguage = viewModel::setLanguage,
                                    onSelectTheme = viewModel::setThemeMode,
                                    onSignOut = performSignOut,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
