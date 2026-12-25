package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.AppLanguage
import com.example.data.model.DebugAnalysisResult
import com.example.data.model.ProjectFile
import com.example.data.model.UiState
import com.example.ui.components.AnimatedThinkingIndicator
import com.example.ui.components.CodeBlockCard
import com.example.ui.components.GradientActionButton
import com.example.ui.components.StudioGlassCard
import com.example.ui.theme.CodeFontFamily
import com.example.ui.theme.DiffAddedBg
import com.example.ui.theme.DiffAddedText
import com.example.ui.theme.DiffRemovedBg
import com.example.ui.theme.DiffRemovedText
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

@Composable
fun AiDebuggerScreen(
    filesState: UiState<List<ProjectFile>>,
    language: AppLanguage,
    codeInput: String,
    errorInput: String,
    targetFilePath: String?,
    isDebugging: Boolean,
    errorMessage: String?,
    result: DebugAnalysisResult?,
    onCodeChanged: (String) -> Unit,
    onErrorChanged: (String) -> Unit,
    onPickProjectFile: (ProjectFile) -> Unit,
    onAnalyze: () -> Unit,
    onApplyFix: () -> Unit,
) {
    val isBn = language == AppLanguage.BENGALI
    val files = (filesState as? UiState.Success)?.data.orEmpty()
    var confirmApplyDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item("header") {
            StudioGlassCard(borderColor = StatusWarning.copy(alpha = 0.45f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.BugReport, contentDescription = null, tint = StatusWarning)
                    Column {
                        Text(
                            text = if (isBn) "AI ডিবাগার" else "AI Debugger",
                            style = MaterialTheme.typography.titleLarge,
                        )
                        Text(
                            text = if (isBn) "এরর এবং কোড দিন — Claude বাংলায় কারণ ও সমাধান দেখাবে"
                            else "Paste code and error output for root-cause analysis and before/after fixes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (files.isNotEmpty()) {
            item("file_picker") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isBn) "অথবা প্রজেক্ট ফাইল লোড করুন:" else "Load from active project:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        files.forEach { file ->
                            FilterChip(
                                selected = file.path == targetFilePath,
                                onClick = { onPickProjectFile(file) },
                                label = { Text(file.fileName, style = MaterialTheme.typography.labelSmall) },
                                leadingIcon = { Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(15.dp)) },
                            )
                        }
                    }
                }
            }
        }

        item("inputs") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = errorInput,
                    onValueChange = onErrorChanged,
                    label = { Text(if (isBn) "এরর মেসেজ / স্ট্যাক ট্রেস" else "Error message / console log") },
                    placeholder = { Text("e.g., TypeError: Cannot read properties of null") },
                    minLines = 2,
                    maxLines = 5,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("debugger_error_input"),
                )
                OutlinedTextField(
                    value = codeInput,
                    onValueChange = onCodeChanged,
                    label = { Text(if (isBn) "সোর্স কোড" else "Source code") },
                    placeholder = { Text("Paste the buggy code here...") },
                    minLines = 5,
                    maxLines = 12,
                    textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = CodeFontFamily),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("debugger_code_input"),
                )

                AnimatedVisibility(visible = errorMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = StatusError.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, StatusError.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = StatusError, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(errorMessage.orEmpty(), style = MaterialTheme.typography.bodySmall, color = StatusError)
                        }
                    }
                }

                if (isDebugging) {
                    AnimatedThinkingIndicator(
                        label = if (isBn) "Claude এরর বিশ্লেষণ করছে..." else "Analyzing bug with Claude..."
                    )
                } else {
                    GradientActionButton(
                        text = if (isBn) "এরর বিশ্লেষণ ও সমাধান খুঁজুন" else "Analyze & Suggest Fix",
                        icon = Icons.Default.BugReport,
                        onClick = onAnalyze,
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "debugger_analyze_button",
                    )
                }
            }
        }

        if (result != null) {
            item("explanation") {
                StudioGlassCard(borderColor = ElectricCyan.copy(alpha = 0.5f)) {
                    Text(
                        text = if (isBn) "কারণ ও ব্যাখ্যা" else "Diagnosis & Explanation",
                        style = MaterialTheme.typography.titleMedium,
                        color = ElectricCyan,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = result.rawExplanation,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            if (result.fixedCode != null) {
                item("diff_view") {
                    StudioGlassCard(borderColor = StatusSuccess.copy(alpha = 0.5f)) {
                        Text(
                            text = if (isBn) "আগে ও পরে (Before / After)" else "Before & After Comparison",
                            style = MaterialTheme.typography.titleMedium,
                            color = StatusSuccess,
                        )
                        Spacer(Modifier.height(8.dp))
                        DiffPreviewBlock(
                            original = result.originalCode,
                            fixed = result.fixedCode,
                        )
                        Spacer(Modifier.height(12.dp))
                        CodeBlockCard(
                            code = result.fixedCode,
                            language = result.fixedLanguage,
                            filename = result.targetFilePath ?: "fixed.${result.fixedLanguage}",
                        )
                        if (result.targetFileId != null) {
                            Spacer(Modifier.height(12.dp))
                            GradientActionButton(
                                text = "Apply Fix to ${result.targetFilePath ?: "File"}",
                                icon = Icons.Default.Check,
                                onClick = { confirmApplyDialog = true },
                                modifier = Modifier.fillMaxWidth(),
                                testTag = "debugger_apply_fix_button",
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmApplyDialog && result != null) {
        AlertDialog(
            onDismissRequest = { confirmApplyDialog = false },
            title = { Text("Apply Suggested Fix?") },
            text = {
                Text("Replace '${result.targetFilePath ?: "selected file"}' with the AI-suggested fix? You can inspect the diff before confirming.")
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmApplyDialog = false
                    onApplyFix()
                }) { Text("Apply Fix", color = StatusSuccess, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { confirmApplyDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun DiffPreviewBlock(original: String, fixed: String) {
    val oldLines = original.lines()
    val newLines = fixed.lines()
    val maxLines = minOf(maxOf(oldLines.size, newLines.size), 120)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background, RoundedCornerShape(12.dp))
            .horizontalScroll(rememberScrollState())
            .padding(10.dp),
    ) {
        for (i in 0 until maxLines) {
            val oldLine = oldLines.getOrNull(i)
            val newLine = newLines.getOrNull(i)
            if (oldLine == newLine) {
                Text(
                    text = "  ${oldLine.orEmpty()}",
                    fontFamily = CodeFontFamily,
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                if (oldLine != null) {
                    Text(
                        text = "- $oldLine",
                        fontFamily = CodeFontFamily,
                        fontSize = 11.5.sp,
                        color = DiffRemovedText,
                        modifier = Modifier.background(DiffRemovedBg).padding(horizontal = 4.dp),
                    )
                }
                if (newLine != null) {
                    Text(
                        text = "+ $newLine",
                        fontFamily = CodeFontFamily,
                        fontSize = 11.5.sp,
                        color = DiffAddedText,
                        modifier = Modifier.background(DiffAddedBg).padding(horizontal = 4.dp),
                    )
                }
            }
        }
    }
}
