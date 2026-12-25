package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.ApiDiagnostic
import com.example.data.model.AppLanguage
import com.example.data.model.BackendHealth
import com.example.data.model.ClaudeModelInfo
import com.example.data.model.StudioThemeMode
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioGlassCard
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

@Composable
fun SettingsScreen(
    backendUrl: String,
    healthState: BackendHealth?,
    healthError: String?,
    isCheckingHealth: Boolean,
    availableModels: List<ClaudeModelInfo>,
    selectedModel: String,
    accountName: String,
    accountEmail: String,
    language: AppLanguage,
    themeMode: StudioThemeMode,
    totalInputTokens: Long,
    totalOutputTokens: Long,
    diagnostics: List<ApiDiagnostic>,
    onRefreshBackend: () -> Unit,
    onSelectModel: (String) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectTheme: (StudioThemeMode) -> Unit,
    onSignOut: () -> Unit,
) {
    val isBn = language == AppLanguage.BENGALI

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Backend Status Card
        item("backend_status") {
            StudioGlassCard(
                borderColor = when (healthState?.healthy) {
                    true -> StatusSuccess.copy(alpha = 0.55f)
                    false -> StatusError.copy(alpha = 0.55f)
                    null -> MaterialTheme.colorScheme.outline
                }
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CloudDone, contentDescription = null, tint = ElectricCyan)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isBn) "ব্যাকএন্ড সংযোগ" else "Render Backend Status",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    if (isCheckingHealth) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = ElectricCyan)
                    } else {
                        IconButton(
                            onClick = onRefreshBackend,
                            modifier = Modifier.testTag("settings_refresh_backend"),
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Ping backend", tint = ElectricCyan)
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = backendUrl,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(
                        label = when (healthState?.healthy) {
                            true -> "Online (${healthState.latencyMs}ms)"
                            false -> "Offline"
                            null -> "Checking..."
                        },
                        dotColor = when (healthState?.healthy) {
                            true -> StatusSuccess
                            false -> StatusError
                            null -> StatusWarning
                        },
                    )
                    if (!healthState?.configuredModel.isNullOrBlank()) {
                        StatusPill(healthState?.configuredModel.orEmpty(), NeonViolet)
                    }
                }
                if (healthError != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(healthError, style = MaterialTheme.typography.bodySmall, color = StatusError)
                }
            }
        }

        // Dynamic Claude Model Info
        item("claude_models") {
            StudioGlassCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Memory, contentDescription = null, tint = NeonViolet)
                    Text(
                        text = if (isBn) "Claude মডেল" else "Configured Claude Model",
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                Spacer(Modifier.height(8.dp))
                if (availableModels.isEmpty()) {
                    Text(
                        text = if (selectedModel.isNotBlank()) "Active model: $selectedModel"
                        else "Tap refresh above to fetch configured models from GET /api/models.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    availableModels.forEach { m ->
                        val isSelected = m.id == selectedModel
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectModel(m.id) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = isSelected, onClick = { onSelectModel(m.id) })
                            Column(modifier = Modifier.weight(1f)) {
                                Text(m.label, style = MaterialTheme.typography.bodyMedium)
                                Text(m.id, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (m.isDefault) StatusPill("Default", ElectricCyan)
                        }
                    }
                }
            }
        }

        // Language & Theme
        item("language_theme") {
            StudioGlassCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Translate, contentDescription = null, tint = ElectricCyan)
                    Text(if (isBn) "ভাষা নির্বাচন" else "Language", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    AppLanguage.entries.forEach { lang ->
                        FilterChip(
                            selected = lang == language,
                            onClick = { onSelectLanguage(lang) },
                            label = { Text(lang.nativeName) },
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Palette, contentDescription = null, tint = NeonViolet)
                    Text(if (isBn) "থিম" else "Studio Accent Theme", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StudioThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = mode == themeMode,
                            onClick = { onSelectTheme(mode) },
                            label = { Text(mode.displayName, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }
        }

        // Usage & Diagnostics
        item("usage_diagnostics") {
            StudioGlassCard {
                Text(if (isBn) "API ব্যবহার ও লগ" else "Session Usage & Diagnostics", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Input Tokens", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(totalInputTokens.toString(), style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Output Tokens", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(totalOutputTokens.toString(), style = MaterialTheme.typography.titleLarge, color = NeonViolet)
                        }
                    }
                }
                if (diagnostics.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    diagnostics.take(5).forEach { diag ->
                        val ok = diag.status.startsWith("200")
                        Text(
                            text = "${diag.endpoint} → ${diag.status}${if (diag.latencyMs > 0) " (${diag.latencyMs}ms)" else ""}${if (diag.detail.isNotBlank()) " • ${diag.detail}" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (ok) StatusSuccess else StatusError,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(vertical = 2.dp),
                        )
                    }
                }
            }
        }

        // Security & Privacy
        item("security") {
            StudioGlassCard(borderColor = StatusSuccess.copy(alpha = 0.35f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Shield, contentDescription = null, tint = StatusSuccess)
                    Text("Security Verified", style = MaterialTheme.typography.titleMedium)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Anthropic API keys remain exclusively on your Render backend and are never requested, stored, or displayed in this app. Every AI request sends a short-lived Firebase ID token via Authorization Bearer header, and Live Preview runs inside a restricted sandbox without local file access.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Account & Sign Out
        item("account") {
            StudioGlassCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.Person, contentDescription = null, tint = ElectricCyan)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(accountName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            accountEmail.ifBlank { "Google Account" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusError),
                    border = BorderStroke(1.dp, StatusError.copy(alpha = 0.55f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isBn) "সাইন আউট" else "Sign Out")
                }
            }
        }
    }
}
