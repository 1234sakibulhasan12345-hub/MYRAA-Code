package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.AppLanguage
import com.example.data.model.BuilderProposal
import com.example.data.model.CodeProject
import com.example.data.model.StudioSection
import com.example.data.model.UiState
import com.example.ui.components.AnimatedThinkingIndicator
import com.example.ui.components.EmptyStudioState
import com.example.ui.components.GradientActionButton
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioGlassCard
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import java.io.InputStream
import java.io.OutputStream

@Composable
fun ProjectsScreen(
    projectsState: UiState<List<CodeProject>>,
    activeProjectId: String?,
    language: AppLanguage,
    isBuilding: Boolean,
    builderError: String?,
    builderProposal: BuilderProposal?,
    onSelectProject: (String, StudioSection) -> Unit,
    onCreateProject: (String, String) -> Unit,
    onRenameProject: (String, String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onImportZip: (InputStream, String) -> Unit,
    onExportZip: (CodeProject, OutputStream) -> Unit,
    onRunBuilder: (String) -> Unit,
    onToggleProposalFile: (Int) -> Unit,
    onApplyProposal: (Boolean) -> Unit,
    onDismissProposal: () -> Unit,
) {
    val context = LocalContext.current
    val isBn = language == AppLanguage.BENGALI

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var builderPrompt by rememberSaveable { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    var newDesc by remember { mutableStateOf("") }
    var projectToRename by remember { mutableStateOf<CodeProject?>(null) }
    var renameText by remember { mutableStateOf("") }
    var projectToDelete by remember { mutableStateOf<CodeProject?>(null) }
    var pendingExportProject by remember { mutableStateOf<CodeProject?>(null) }

    val importZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val stream = context.contentResolver.openInputStream(uri)
            val fallbackName = uri.lastPathSegment?.substringAfterLast('/') ?: "Imported Project"
            if (stream != null) onImportZip(stream, fallbackName)
        }
    }

    val exportZipLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri ->
        val project = pendingExportProject
        if (uri != null && project != null) {
            val stream = context.contentResolver.openOutputStream(uri)
            if (stream != null) onExportZip(project, stream)
        }
        pendingExportProject = null
    }

    val projects = (projectsState as? UiState.Success)?.data.orEmpty()
    val filtered = projects.filter {
        searchQuery.isBlank() ||
            it.name.contains(searchQuery, ignoreCase = true) ||
            it.description.contains(searchQuery, ignoreCase = true)
    }

    val bannerPreview = if (LocalInspectionMode.current) painterResource(R.drawable.img_builder_banner) else null

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // AI Project Builder Hero Card
        item("ai_project_builder_card") {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, NeonViolet.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(108.dp)
                            .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                    ) {
                        AsyncImage(
                            model = R.drawable.img_builder_banner,
                            contentDescription = "AI Project Builder blueprint",
                            placeholder = bannerPreview,
                            error = bannerPreview,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(ObsidianVoid.copy(alpha = 0.25f), ObsidianVoid.copy(alpha = 0.9f))
                                    )
                                )
                        )
                        Row(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = ElectricCyan)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = if (isBn) "AI প্রজেক্ট বিল্ডার" else "AI Project Builder",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White,
                                )
                                Text(
                                    text = if (isBn) "বর্ণনা দিন — Claude ফাইল প্রস্তাব করবে" else "Describe an app — review files before applying",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ElectricCyan,
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = builderPrompt,
                            onValueChange = { builderPrompt = it },
                            placeholder = {
                                Text(
                                    if (isBn) "যেমন: একটি ডার্ক পমোডোরো টাইমার অ্যাপ বানাও"
                                    else "e.g., Build a responsive expense tracker dashboard with charts"
                                )
                            },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("builder_prompt_input"),
                        )
                        AnimatedVisibility(visible = builderError != null) {
                            Text(
                                text = builderError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusError,
                            )
                        }
                        if (isBuilding) {
                            AnimatedThinkingIndicator(
                                label = if (isBn) "Claude প্রজেক্ট স্ট্রাকচার তৈরি করছে..." else "Architecting project files..."
                            )
                        } else {
                            GradientActionButton(
                                text = if (isBn) "Claude দিয়ে অ্যাপ তৈরি করুন" else "Generate Project Proposal",
                                icon = Icons.Default.AutoAwesome,
                                onClick = { onRunBuilder(builderPrompt) },
                                enabled = builderPrompt.isNotBlank(),
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "builder_generate_button",
                            )
                        }
                    }
                }
            }
        }

        // Actions Row: New Project + Import ZIP
        item("project_actions_row") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedButton(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("create_project_button"),
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Project", maxLines = 1)
                }
                OutlinedButton(
                    onClick = {
                        importZipLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed"))
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("import_zip_button"),
                ) {
                    Icon(Icons.Default.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import ZIP", maxLines = 1)
                }
            }
        }

        // Search Bar
        if (projects.size > 2) {
            item("project_search") {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search projects...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        when (projectsState) {
            is UiState.Loading -> {
                item("loading") {
                    AnimatedThinkingIndicator("Loading projects...")
                }
            }
            is UiState.Error -> {
                item("error") {
                    StudioGlassCard(borderColor = StatusError.copy(alpha = 0.5f)) {
                        Text(projectsState.message, color = StatusError)
                    }
                }
            }
            is UiState.Success -> {
                if (filtered.isEmpty()) {
                    item("empty") {
                        EmptyStudioState(
                            icon = Icons.Default.FolderZip,
                            title = "No Projects Yet",
                            subtitle = "Use the AI Project Builder above, import a ZIP archive, or create a blank project.",
                            actionLabel = "Create Blank Project",
                            onAction = { showCreateDialog = true },
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { project ->
                        val isActive = project.id == activeProjectId
                        ProjectCard(
                            project = project,
                            isActive = isActive,
                            onOpenEditor = { onSelectProject(project.id, StudioSection.CODE_EDITOR) },
                            onOpenPreview = { onSelectProject(project.id, StudioSection.LIVE_PREVIEW) },
                            onRename = {
                                renameText = project.name
                                projectToRename = project
                            },
                            onExport = {
                                pendingExportProject = project
                                val safeName = project.name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')
                                    .ifBlank { "myraa_project" }
                                exportZipLauncher.launch("$safeName.zip")
                            },
                            onDelete = { projectToDelete = project },
                        )
                    }
                }
            }
        }
    }

    // Create Blank Project Dialog
    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New Coding Project") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newName,
                        onValueChange = { newName = it },
                        label = { Text("Project name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = newDesc,
                        onValueChange = { newDesc = it },
                        label = { Text("Description (optional)") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (newName.isNotBlank()) {
                            onCreateProject(newName, newDesc)
                            newName = ""
                            newDesc = ""
                            showCreateDialog = false
                        }
                    }
                ) { Text("Create", color = ElectricCyan) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            },
        )
    }

    // Rename Project Dialog
    projectToRename?.let { target ->
        AlertDialog(
            onDismissRequest = { projectToRename = null },
            title = { Text("Rename Project") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    label = { Text("Project name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (renameText.isNotBlank()) onRenameProject(target.id, renameText)
                    projectToRename = null
                }) { Text("Save", color = ElectricCyan) }
            },
            dismissButton = {
                TextButton(onClick = { projectToRename = null }) { Text("Cancel") }
            },
        )
    }

    // Delete Project Dialog
    projectToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { projectToDelete = null },
            title = { Text("Delete Project?") },
            text = { Text("Delete '${target.name}' and all its files permanently?") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteProject(target.id)
                    projectToDelete = null
                }) { Text("Delete", color = StatusError) }
            },
            dismissButton = {
                TextButton(onClick = { projectToDelete = null }) { Text("Cancel") }
            },
        )
    }

    // AI Project Builder Approval Dialog (NEVER overwrite without explicit approval!)
    builderProposal?.let { proposal ->
        AlertDialog(
            onDismissRequest = onDismissProposal,
            title = { Text("Approve Proposed Changes") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = proposal.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    proposal.files.forEachIndexed { idx, fileChange ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(
                                1.dp,
                                if (fileChange.isOverwrite) StatusWarning.copy(alpha = 0.6f)
                                else StatusSuccess.copy(alpha = 0.45f),
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onToggleProposalFile(idx) },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = if (fileChange.selected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                                    contentDescription = null,
                                    tint = ElectricCyan,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(fileChange.path, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                                    Text(
                                        text = if (fileChange.isOverwrite) "Overwrite existing file" else "New file (${fileChange.content.length} chars)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (fileChange.isOverwrite) StatusWarning else StatusSuccess,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (activeProjectId != null) {
                        TextButton(onClick = { onApplyProposal(false) }) {
                            Text("Apply to Active", color = StatusWarning)
                        }
                    }
                    TextButton(onClick = { onApplyProposal(true) }) {
                        Text("Create New", color = ElectricCyan)
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissProposal) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun ProjectCard(
    project: CodeProject,
    isActive: Boolean,
    onOpenEditor: () -> Unit,
    onOpenPreview: () -> Unit,
    onRename: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    StudioGlassCard(
        borderColor = if (isActive) ElectricCyan.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline,
        modifier = Modifier.fillMaxWidth().clickable { onOpenEditor() },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = project.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (isActive) {
                        StatusPill("Active", ElectricCyan)
                    }
                }
                if (project.description.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = project.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${project.fileCount} files • Entry: ${project.entryFile}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.End,
        ) {
            IconButton(onClick = onOpenEditor) {
                Icon(Icons.Default.Code, contentDescription = "Open in Editor", tint = ElectricCyan)
            }
            IconButton(onClick = onOpenPreview) {
                Icon(Icons.Default.PlayArrow, contentDescription = "Live Preview", tint = StatusSuccess)
            }
            IconButton(onClick = onExport) {
                Icon(Icons.Default.Download, contentDescription = "Export project as ZIP", tint = NeonViolet)
            }
            IconButton(onClick = onRename) {
                Icon(Icons.Default.Edit, contentDescription = "Rename project")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "Delete project", tint = StatusError)
            }
        }
    }
}
