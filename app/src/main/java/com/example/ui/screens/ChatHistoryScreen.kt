package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.Conversation
import com.example.data.model.UiState
import com.example.ui.components.AnimatedThinkingIndicator
import com.example.ui.components.EmptyStudioState
import com.example.ui.components.GradientActionButton
import com.example.ui.components.StatusPill
import com.example.ui.components.StudioGlassCard
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.StatusError

@Composable
fun ChatHistoryScreen(
    conversationsState: UiState<List<Conversation>>,
    activeConversationId: String?,
    language: AppLanguage,
    onOpenConversation: (String) -> Unit,
    onDeleteConversation: (String) -> Unit,
    onNewChat: () -> Unit,
) {
    val isBn = language == AppLanguage.BENGALI
    var query by rememberSaveable { mutableStateOf("") }
    var toDelete by remember { mutableStateOf<Conversation?>(null) }

    val conversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val filtered = conversations.filter {
        query.isBlank() ||
            it.title.contains(query, ignoreCase = true) ||
            it.lastMessagePreview.contains(query, ignoreCase = true)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item("top_controls") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                GradientActionButton(
                    text = if (isBn) "নতুন চ্যাট শুরু করুন" else "Start New Conversation",
                    icon = Icons.Default.AddComment,
                    onClick = onNewChat,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (conversations.isNotEmpty()) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text(if (isBn) "চ্যাট খুঁজুন..." else "Search conversations...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        when (conversationsState) {
            is UiState.Loading -> {
                item("loading") { AnimatedThinkingIndicator("Loading chat history...") }
            }
            is UiState.Error -> {
                item("error") {
                    StudioGlassCard(borderColor = StatusError.copy(alpha = 0.5f)) {
                        Text(conversationsState.message, color = StatusError)
                    }
                }
            }
            is UiState.Success -> {
                if (filtered.isEmpty()) {
                    item("empty") {
                        EmptyStudioState(
                            icon = Icons.Default.History,
                            title = if (isBn) "কোনো চ্যাট ইতিহাস নেই" else "No Conversations Yet",
                            subtitle = if (isBn) "Claude এর সাথে কথা শুরু করলে এখানে সংরক্ষিত হবে।"
                            else "Your multi-turn Claude coding conversations will be synced here automatically.",
                        )
                    }
                } else {
                    items(filtered, key = { it.id }) { conv ->
                        val isActive = conv.id == activeConversationId
                        StudioGlassCard(
                            borderColor = if (isActive) ElectricCyan.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline,
                            modifier = Modifier.fillMaxWidth().clickable { onOpenConversation(conv.id) },
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = conv.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (conv.lastMessagePreview.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = conv.lastMessagePreview,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        StatusPill("${conv.messageCount} msgs", ElectricCyan)
                                        if (conv.model.isNotBlank()) {
                                            StatusPill(conv.model.take(20), NeonViolet)
                                        }
                                        StatusPill(if (conv.language == "bn") "বাংলা" else "EN", ElectricCyan)
                                    }
                                }
                                Spacer(Modifier.width(4.dp))
                                IconButton(onClick = { toDelete = conv }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Delete conversation", tint = StatusError)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    toDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Delete Conversation?") },
            text = { Text("Delete '${target.title}' permanently?") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteConversation(target.id)
                    toDelete = null
                }) { Text("Delete", color = StatusError) }
            },
            dismissButton = {
                TextButton(onClick = { toDelete = null }) { Text("Cancel") }
            },
        )
    }
}
