package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.ChatActionType
import com.example.data.model.ChatMessage
import com.example.data.model.UiState
import com.example.data.parser.AiCodeParser
import com.example.data.parser.MessageSegment
import com.example.ui.components.AnimatedThinkingIndicator
import com.example.ui.components.CodeBlockCard
import com.example.ui.components.MyraaLogoMark
import com.example.ui.components.StatusPill
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonViolet
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SapphireBlue
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

@Composable
fun AiChatScreen(
    messagesState: UiState<List<ChatMessage>>,
    language: AppLanguage,
    selectedAction: ChatActionType,
    selectedModel: String,
    activeProjectName: String?,
    isBackendHealthy: Boolean?,
    isSending: Boolean,
    errorMessage: String?,
    onSelectAction: (ChatActionType) -> Unit,
    onToggleLanguage: () -> Unit,
    onSendPrompt: (String) -> Unit,
    onNewChat: () -> Unit,
    onSaveCodeToProject: (String, String, String) -> Unit,
    onDebugCode: (String) -> Unit,
    onRetryLast: (String) -> Unit,
) {
    var inputText by rememberSaveable { mutableStateOf("") }
    var lastSentPrompt by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()

    LaunchedEffect(messages.size, isSending) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    val isBn = language == AppLanguage.BENGALI

    Column(modifier = Modifier.fillMaxSize()) {
        // Compact Context Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StatusPill(
                label = when {
                    isBackendHealthy == true -> selectedModel.ifBlank { "Claude Ready" }.take(22)
                    isBackendHealthy == false -> "Backend Offline"
                    else -> "Connecting..."
                },
                dotColor = when (isBackendHealthy) {
                    true -> StatusSuccess
                    false -> StatusError
                    null -> StatusWarning
                },
                modifier = Modifier.weight(1f, fill = false),
            )
            if (activeProjectName != null) {
                StatusPill(
                    label = activeProjectName.take(16),
                    dotColor = ElectricCyan,
                )
            }
            Spacer(Modifier.weight(1f))
            Surface(
                onClick = onToggleLanguage,
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.testTag("chat_language_toggle"),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(Icons.Default.Translate, contentDescription = "Switch language", tint = ElectricCyan, modifier = Modifier.size(16.dp))
                    Text(
                        text = if (isBn) "বাংলা" else "EN",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            IconButton(
                onClick = onNewChat,
                modifier = Modifier.testTag("new_chat_button"),
            ) {
                Icon(Icons.Default.AddComment, contentDescription = "New conversation", tint = ElectricCyan)
            }
        }

        // Messages Area
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when {
                messagesState is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        AnimatedThinkingIndicator(if (isBn) "লোড হচ্ছে..." else "Loading chat...")
                    }
                }
                messages.isEmpty() -> {
                    ChatWelcomeState(
                        isBn = isBn,
                        onPickPrompt = { suggestion ->
                            inputText = suggestion
                        },
                    )
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(messages, key = { it.id.ifBlank { it.hashCode().toString() } }) { msg ->
                            ChatMessageBubble(
                                message = msg,
                                onSaveCodeToProject = onSaveCodeToProject,
                                onDebugCode = onDebugCode,
                            )
                        }
                        if (isSending) {
                            item("thinking_indicator") {
                                AnimatedThinkingIndicator(
                                    label = if (isBn) "Claude চিন্তা করছে..." else "Claude is generating..."
                                )
                            }
                        }
                    }
                }
            }
        }

        // Error banner
        AnimatedVisibility(visible = errorMessage != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp),
                color = StatusError.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, StatusError.copy(alpha = 0.45f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = StatusError, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = StatusError,
                        modifier = Modifier.weight(1f),
                    )
                    if (lastSentPrompt.isNotBlank()) {
                        TextButton(onClick = { onRetryLast(lastSentPrompt) }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Retry", tint = StatusError, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Retry", color = StatusError)
                        }
                    }
                }
            }
        }

        // Quick Action Chips
        val chatActions = listOf(
            ChatActionType.CHAT,
            ChatActionType.EXPLAIN,
            ChatActionType.GENERATE,
            ChatActionType.FIX,
            ChatActionType.REFACTOR,
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            chatActions.forEach { action ->
                val selected = action == selectedAction
                FilterChip(
                    selected = selected,
                    onClick = { onSelectAction(action) },
                    label = {
                        Text(
                            text = if (isBn) action.labelBn else action.labelEn,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NeonViolet.copy(alpha = 0.28f),
                        selectedLabelColor = ElectricCyan,
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        selectedBorderColor = ElectricCyan.copy(alpha = 0.6f),
                    ),
                    modifier = Modifier.testTag("chat_action_${action.key}"),
                )
            }
        }

        // Input Composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        text = if (isBn) "Claude কে কোড লিখতে বা ব্যাখ্যা করতে বলুন..." else "Ask Claude to code, explain, fix, or refactor...",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                maxLines = 5,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricCyan,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_prompt_input"),
            )
            Surface(
                onClick = {
                    val trimmed = inputText.trim()
                    if (trimmed.isNotEmpty() && !isSending) {
                        lastSentPrompt = trimmed
                        inputText = ""
                        onSendPrompt(trimmed)
                    }
                },
                enabled = !isSending && inputText.isNotBlank(),
                shape = RoundedCornerShape(16.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        if (!isSending && inputText.isNotBlank()) {
                            Brush.linearGradient(listOf(NeonViolet, SapphireBlue, ElectricCyan))
                        } else {
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.surfaceContainerHigh,
                                    MaterialTheme.colorScheme.surfaceContainerHigh,
                                )
                            )
                        }
                    )
                    .testTag("chat_send_button"),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send message",
                        tint = if (!isSending && inputText.isNotBlank()) ObsidianVoid else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatWelcomeState(
    isBn: Boolean,
    onPickPrompt: (String) -> Unit,
) {
    val suggestions = if (isBn) {
        listOf(
            "একটি আধুনিক ডার্ক পোর্টফোলিও ওয়েবসাইট তৈরি করো",
            "JavaScript async/await সহজ বাংলায় ব্যাখ্যা করো",
            "একটি রেসপন্সিভ ক্যালকুলেটর HTML/CSS/JS এ লিখে দাও",
        )
    } else {
        listOf(
            "Build a responsive dark pricing page in HTML/CSS/JS",
            "Explain Kotlin StateFlow vs SharedFlow with examples",
            "Create a Pomodoro timer app with sound & stats",
        )
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        MyraaLogoMark(size = 64.dp)
        Spacer(Modifier.height(14.dp))
        Text(
            text = if (isBn) "MYRAA কোড স্টুডিওতে স্বাগতম" else "Ready to build with Claude",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (isBn) "বাংলা বা ইংরেজিতে প্রশ্ন করুন — সিনট্যাক্স হাইলাইটেড কোড পান।" else "Multi-turn coding assistant via your Render backend. Ask in English or বাংলা.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(22.dp))
        Column(
            modifier = Modifier.widthIn(max = 460.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            suggestions.forEachIndexed { idx, prompt ->
                val icon = when (idx) {
                    0 -> Icons.Default.AutoAwesome
                    1 -> Icons.Default.Code
                    else -> Icons.Default.Build
                }
                Surface(
                    onClick = { onPickPrompt(prompt) },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(icon, contentDescription = null, tint = ElectricCyan, modifier = Modifier.size(18.dp))
                        Text(prompt, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: ChatMessage,
    onSaveCodeToProject: (String, String, String) -> Unit,
    onDebugCode: (String) -> Unit,
) {
    val isUser = message.role == "user"
    val segments = remember(message.content) {
        if (isUser) listOf(MessageSegment.Text(message.content))
        else AiCodeParser.parseMessageSegments(message.content)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(bottom = 4.dp, start = 2.dp, end = 2.dp),
        ) {
            Text(
                text = if (isUser) "You" else "MYRAA • Claude",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = if (isUser) NeonViolet else ElectricCyan,
            )
            if (message.actionType.isNotBlank() && message.actionType != "chat") {
                Text(
                    text = message.actionType.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Surface(
            modifier = Modifier.widthIn(max = if (isUser) 320.dp else 580.dp),
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (isUser) 16.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 16.dp,
            ),
            color = if (isUser) NeonViolet.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(
                1.dp,
                if (isUser) NeonViolet.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.8f),
            ),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                segments.forEach { seg ->
                    when (seg) {
                        is MessageSegment.Text -> Text(
                            text = seg.content,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        is MessageSegment.Code -> CodeBlockCard(
                            code = seg.code,
                            language = seg.language,
                            filename = seg.filename,
                            onApplyToProject = onSaveCodeToProject,
                            onSendToDebugger = onDebugCode,
                        )
                    }
                }
            }
        }

        if (!isUser && (message.inputTokens > 0L || message.outputTokens > 0L || message.model.isNotBlank())) {
            val usageParts = buildList {
                if (message.model.isNotBlank()) add(message.model)
                if (message.inputTokens > 0L || message.outputTokens > 0L) {
                    add("${message.inputTokens} in / ${message.outputTokens} out tok")
                }
            }
            Text(
                text = usageParts.joinToString(" • "),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                modifier = Modifier.padding(top = 4.dp, start = 4.dp),
            )
        }
    }
}
