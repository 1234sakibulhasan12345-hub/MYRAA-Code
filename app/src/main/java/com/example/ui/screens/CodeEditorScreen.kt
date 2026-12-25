package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CodeProject
import com.example.data.model.OpenEditorTab
import com.example.data.model.ProjectFile
import com.example.data.model.UiState
import com.example.data.parser.SyntaxHighlighter
import com.example.ui.components.EmptyStudioState
import com.example.ui.theme.CodeFontFamily
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.SyntaxLineNumber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodeEditorScreen(
    activeProject: CodeProject?,
    filesState: UiState<List<ProjectFile>>,
    openTabs: List<OpenEditorTab>,
    activeTabFileId: String?,
    isSaving: Boolean,
    onOpenFile: (ProjectFile) -> Unit,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onContentChanged: (String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    onSave: () -> Unit,
    onCreateFile: (String) -> Unit,
    onRenameFile: (ProjectFile, String) -> Unit,
    onDeleteFile: (ProjectFile) -> Unit,
    onRunPreview: () -> Unit,
    onDebugCurrent: (ProjectFile?, String) -> Unit,
    onGoToProjects: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val files = (filesState as? UiState.Success)?.data.orEmpty()
    val activeTab = openTabs.firstOrNull { it.fileId == activeTabFileId }
    val activeFile = files.firstOrNull { it.id == activeTab?.fileId }

    var showExplorerSheet by remember { mutableStateOf(false) }
    var showSearchBar by remember { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var replaceQuery by rememberSaveable { mutableStateOf("") }
    var showCreateFileDialog by remember { mutableStateOf(false) }
    var newFilePath by remember { mutableStateOf("") }
    var fileToRename by remember { mutableStateOf<ProjectFile?>(null) }
    var renameText by remember { mutableStateOf("") }
    var fileToDelete by remember { mutableStateOf<ProjectFile?>(null) }

    if (activeProject == null) {
        EmptyStudioState(
            icon = Icons.Default.FolderOpen,
            title = "No Project Selected",
            subtitle = "Create a project, import a ZIP, or clone a template to start editing code.",
            actionLabel = "Open Projects",
            onAction = onGoToProjects,
            modifier = Modifier.fillMaxSize(),
        )
        return
    }

    Column(modifier = Modifier.fillMaxSize().background(ObsidianVoid)) {
        // Editor Action Toolbar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = { showExplorerSheet = true },
                    modifier = Modifier.testTag("editor_explorer_button"),
                ) {
                    Icon(Icons.Default.FolderOpen, contentDescription = "Open file explorer", tint = ElectricCyan)
                }
                IconButton(onClick = { showCreateFileDialog = true }) {
                    Icon(Icons.Default.Add, contentDescription = "New file", tint = MaterialTheme.colorScheme.onSurface)
                }
                IconButton(
                    onClick = onUndo,
                    enabled = activeTab?.undoStack?.isNotEmpty() == true,
                ) {
                    Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = "Undo")
                }
                IconButton(
                    onClick = onRedo,
                    enabled = activeTab?.redoStack?.isNotEmpty() == true,
                ) {
                    Icon(Icons.AutoMirrored.Filled.Redo, contentDescription = "Redo")
                }
                IconButton(onClick = { showSearchBar = !showSearchBar }) {
                    Icon(
                        Icons.Default.FindReplace,
                        contentDescription = "Search and replace",
                        tint = if (showSearchBar) ElectricCyan else MaterialTheme.colorScheme.onSurface,
                    )
                }
                IconButton(
                    onClick = {
                        activeTab?.let { clipboard.setText(AnnotatedString(it.draftContent)) }
                    },
                    enabled = activeTab != null,
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Copy file code")
                }
                IconButton(
                    onClick = {
                        activeTab?.let { tab ->
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, tab.fileName)
                                putExtra(Intent.EXTRA_TEXT, tab.draftContent)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share ${tab.fileName}"))
                        }
                    },
                    enabled = activeTab != null,
                ) {
                    Icon(Icons.Default.Share, contentDescription = "Download or share file")
                }
                IconButton(
                    onClick = { onDebugCurrent(activeFile, activeTab?.draftContent.orEmpty()) },
                    enabled = activeTab != null,
                ) {
                    Icon(Icons.Default.BugReport, contentDescription = "Debug file with AI", tint = StatusWarning)
                }
                IconButton(
                    onClick = onSave,
                    enabled = activeTab != null && !isSaving,
                    modifier = Modifier.testTag("editor_save_button"),
                ) {
                    Icon(
                        Icons.Default.Save,
                        contentDescription = "Save file",
                        tint = if (activeTab?.isDirty == true) StatusWarning else StatusSuccess,
                    )
                }
                IconButton(
                    onClick = onRunPreview,
                    modifier = Modifier.testTag("editor_preview_button"),
                ) {
                    Icon(Icons.Default.PlayArrow, contentDescription = "Run Live Preview", tint = ElectricCyan)
                }
            }
        }

        // Open File Tabs
        if (openTabs.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                openTabs.forEach { tab ->
                    val isActive = tab.fileId == activeTabFileId
                    Surface(
                        onClick = { onSelectTab(tab.fileId) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isActive) ObsidianVoid else MaterialTheme.colorScheme.surfaceContainerHigh,
                        border = BorderStroke(
                            1.dp,
                            if (isActive) ElectricCyan.copy(alpha = 0.7f) else Color.Transparent,
                        ),
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 2.dp, top = 2.dp, bottom = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (tab.isDirty) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(StatusWarning)
                                )
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(
                                text = tab.fileName,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                ),
                                color = if (isActive) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                            IconButton(onClick = { onCloseTab(tab.fileId) }) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Close ${tab.fileName}",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Search & Replace Bar
        AnimatedVisibility(visible = showSearchBar && activeTab != null) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text("Find...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = replaceQuery,
                            onValueChange = { replaceQuery = it },
                            placeholder = { Text("Replace...") },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.End, modifier = Modifier.fillMaxWidth()) {
                        val matches = if (searchQuery.isNotEmpty() && activeTab != null) {
                            activeTab.draftContent.split(searchQuery).size - 1
                        } else 0
                        Text(
                            text = "$matches match(es)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.CenterVertically).weight(1f),
                        )
                        TextButton(
                            onClick = {
                                if (searchQuery.isNotEmpty() && activeTab != null) {
                                    onContentChanged(activeTab.draftContent.replace(searchQuery, replaceQuery))
                                }
                            },
                            enabled = searchQuery.isNotEmpty(),
                        ) {
                            Text("Replace All", color = ElectricCyan)
                        }
                    }
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        // Editor Canvas
        if (activeTab == null) {
            EmptyStudioState(
                icon = Icons.Default.Description,
                title = activeProject.name,
                subtitle = if (files.isEmpty()) "Create a file to start coding." else "Tap a file below or open the File Explorer.",
                actionLabel = if (files.isEmpty()) "New File" else "Browse Files (${files.size})",
                onAction = {
                    if (files.isEmpty()) showCreateFileDialog = true else showExplorerSheet = true
                },
                modifier = Modifier.weight(1f),
            )
        } else {
            val syntaxTransformation = remember(activeTab.language) {
                SyntaxVisualTransformation(activeTab.language)
            }
            var tfv by remember(activeTab.fileId) {
                mutableStateOf(TextFieldValue(activeTab.draftContent))
            }
            if (tfv.text != activeTab.draftContent) {
                tfv = TextFieldValue(
                    text = activeTab.draftContent,
                    selection = TextRange(
                        tfv.selection.start.coerceIn(0, activeTab.draftContent.length),
                        tfv.selection.end.coerceIn(0, activeTab.draftContent.length),
                    )
                )
            }

            val verticalScroll = rememberScrollState()
            val horizontalScroll = rememberScrollState()
            val lineCount = maxOf(1, tfv.text.count { it == '\n' } + 1)

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(verticalScroll)
                        .padding(vertical = 10.dp),
                ) {
                    // Line Numbers Gutter
                    Column(
                        modifier = Modifier
                            .width(42.dp)
                            .padding(end = 6.dp),
                        horizontalAlignment = Alignment.End,
                    ) {
                        for (line in 1..lineCount) {
                            Text(
                                text = line.toString(),
                                fontFamily = CodeFontFamily,
                                fontSize = 12.sp,
                                lineHeight = 20.sp,
                                color = SyntaxLineNumber,
                            )
                        }
                    }

                    // Highlighted Input Area
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .horizontalScroll(horizontalScroll)
                            .padding(end = 18.dp),
                    ) {
                        BasicTextField(
                            value = tfv,
                            onValueChange = { updated ->
                                tfv = updated
                                onContentChanged(updated.text)
                            },
                            visualTransformation = syntaxTransformation,
                            cursorBrush = SolidColor(ElectricCyan),
                            textStyle = TextStyle(
                                fontFamily = CodeFontFamily,
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                color = MaterialTheme.colorScheme.onBackground,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("code_editor_input"),
                        )
                    }
                }
            }

            // Mobile Symbol Accessory Bar
            val symbols = listOf("  ", "<", ">", "/", "{", "}", "(", ")", "[", "]", ";", "=", "\"", "'", ":")
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    symbols.forEach { sym ->
                        Surface(
                            onClick = {
                                val cursor = tfv.selection.start.coerceIn(0, tfv.text.length)
                                val nextText = tfv.text.substring(0, cursor) + sym + tfv.text.substring(tfv.selection.end.coerceIn(cursor, tfv.text.length))
                                val nextCursor = cursor + sym.length
                                tfv = TextFieldValue(nextText, TextRange(nextCursor))
                                onContentChanged(nextText)
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = if (sym == "  ") "TAB" else sym,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ElectricCyan,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // File Explorer Bottom Sheet
    if (showExplorerSheet) {
        ModalBottomSheet(
            onDismissRequest = { showExplorerSheet = false },
            containerColor = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(activeProject.name, style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${files.size} file(s)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = {
                        showExplorerSheet = false
                        showCreateFileDialog = true
                    }) {
                        Icon(Icons.Default.Add, contentDescription = "Create file", tint = ElectricCyan)
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(files, key = { it.id }) { file ->
                        val isOpen = file.id == activeTabFileId
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isOpen) NeonViolet.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (isOpen) ElectricCyan.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onOpenFile(file)
                                    showExplorerSheet = false
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Default.Description, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(file.path, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(file.language.uppercase(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(onClick = {
                                    renameText = file.path
                                    fileToRename = file
                                }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Rename file", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { fileToDelete = file }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete file", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateFileDialog) {
        AlertDialog(
            onDismissRequest = { showCreateFileDialog = false },
            title = { Text("Create File") },
            text = {
                OutlinedTextField(
                    value = newFilePath,
                    onValueChange = { newFilePath = it },
                    label = { Text("Relative path (e.g., js/utils.js)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newFilePath.isNotBlank()) {
                            onCreateFile(newFilePath)
                            newFilePath = ""
                            showCreateFileDialog = false
                        }
                    }
                ) { Text("Create", color = ElectricCyan) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFileDialog = false }) { Text("Cancel") }
            },
        )
    }

    fileToRename?.let { target ->
        AlertDialog(
            onDismissRequest = { fileToRename = null },
            title = { Text("Rename File") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("New path") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (renameText.isNotBlank()) onRenameFile(target, renameText)
                    fileToRename = null
                }) { Text("Rename", color = ElectricCyan) }
            },
            dismissButton = {
                TextButton(onClick = { fileToRename = null }) { Text("Cancel") }
            },
        )
    }

    fileToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { fileToDelete = null },
            title = { Text("Delete File?") },
            text = { Text("Remove '${target.path}' from this project? This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteFile(target)
                    fileToDelete = null
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { fileToDelete = null }) { Text("Cancel") }
            },
        )
    }
}

private class SyntaxVisualTransformation(private val language: String) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val highlighted = SyntaxHighlighter.highlight(text.text, language)
        return TransformedText(highlighted, OffsetMapping.Identity)
    }
}
