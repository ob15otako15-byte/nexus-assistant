package com.nexus.assistant.assistant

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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AddComment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nexus.assistant.core.AppContainer
import com.nexus.assistant.core.AppLanguage
import com.nexus.assistant.core.ClipboardUtils
import com.nexus.assistant.core.FormatUtils
import com.nexus.assistant.core.LocalAppStrings
import com.nexus.assistant.core.Routes
import com.nexus.assistant.core.ShareUtils
import com.nexus.assistant.data.AiProviderType
import com.nexus.assistant.data.ChatMessageEntity
import com.nexus.assistant.data.UserSettings
import com.nexus.assistant.ui.theme.EmptyStateView
import com.nexus.assistant.ui.theme.GlassCard
import com.nexus.assistant.ui.theme.LocalNexusAccents
import com.nexus.assistant.ui.theme.StatusPill
import kotlinx.coroutines.launch

@Composable
fun AssistantScreen(
    container: AppContainer,
    settings: UserSettings,
    onNavigate: (String) -> Unit
) {
    val s = LocalAppStrings.current
    val isAr = s.language == AppLanguage.ARABIC
    val accents = LocalNexusAccents.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var currentThreadId by remember { mutableLongStateOf(0L) }
    var inputText by remember { mutableStateOf("") }
    var pendingAction by remember { mutableStateOf<AssistantAction?>(null) }
    var isThinking by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        val thread = container.repository.getOrCreateDefaultThread(s.assistantNewChat)
        currentThreadId = thread.id
        val handoff = container.consumeAssistantHandoff()
        if (!handoff.isNullOrBlank()) {
            inputText = handoff
        }
    }

    val messages by remember(currentThreadId) {
        container.repository.observeMessages(currentThreadId)
    }.collectAsStateWithLifecycle(emptyList())

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    val providerConfigured = settings.aiProviderType != AiProviderType.NONE && settings.hasAiApiKey

    fun sendMessage(rawText: String, action: AssistantAction?) {
        val content = rawText.trim()
        if (content.isEmpty() || currentThreadId == 0L || isThinking) return
        val fullPrompt = if (action != null && providerConfigured) {
            val prefix = if (isAr) action.promptAr else action.promptEn
            "$prefix\n\n$content"
        } else content
        inputText = ""
        pendingAction = null
        isThinking = true
        scope.launch {
            container.repository.insertMessage(
                ChatMessageEntity(
                    threadId = currentThreadId,
                    role = "USER",
                    content = fullPrompt,
                    engineLabel = "User"
                )
            )
            val result = container.aiServiceManager.respond(fullPrompt, messages, action, isAr)
            when (result) {
                is AiResult.Success -> container.repository.insertMessage(
                    ChatMessageEntity(
                        threadId = currentThreadId,
                        role = "ASSISTANT",
                        content = result.text,
                        engineLabel = result.engineLabel
                    )
                )
                is AiResult.Failure -> container.repository.insertMessage(
                    ChatMessageEntity(
                        threadId = currentThreadId,
                        role = "ASSISTANT",
                        content = result.message,
                        engineLabel = result.engineLabel,
                        isError = true
                    )
                )
            }
            isThinking = false
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Header bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(s.navAssistant, style = MaterialTheme.typography.headlineMedium)
                StatusPill(
                    text = if (providerConfigured) "${settings.aiModel} • ${s.onlineBadge}" else s.localUtilityBadge,
                    dotColor = if (providerConfigured) accents.emerald else accents.amber,
                    containerColor = if (providerConfigured) accents.emeraldContainer else accents.amberContainer
                )
            }
            Row {
                IconButton(onClick = {
                    scope.launch {
                        currentThreadId = container.repository.createThread(s.assistantNewChat)
                    }
                }) { Icon(Icons.Rounded.AddComment, contentDescription = s.assistantNewChat) }
                IconButton(onClick = {
                    if (currentThreadId != 0L) {
                        scope.launch { container.repository.clearThread(currentThreadId) }
                    }
                }) { Icon(Icons.Rounded.DeleteSweep, contentDescription = s.assistantClearChat) }
                IconButton(onClick = { onNavigate(Routes.AI_CONFIG) }) {
                    Icon(Icons.Rounded.Settings, contentDescription = s.assistantConfigureProvider)
                }
            }
        }

        // Transparent unconfigured banner
        if (!providerConfigured) {
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        s.assistantNoProviderBanner,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = { onNavigate(Routes.AI_CONFIG) }) {
                        Text(s.assistantConfigureProvider)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        // Messages List
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Rounded.AutoAwesome,
                        title = s.assistantEmptyTitle,
                        subtitle = s.assistantEmptyDesc
                    )
                }
            } else {
                items(messages, key = { it.id }) { msg ->
                    val isUser = msg.role == "USER"
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
                    ) {
                        Box(
                            modifier = Modifier
                                .widthIn(max = 310.dp)
                                .clip(
                                    RoundedCornerShape(
                                        topStart = 18.dp,
                                        topEnd = 18.dp,
                                        bottomStart = if (isUser) 18.dp else 4.dp,
                                        bottomEnd = if (isUser) 4.dp else 18.dp
                                    )
                                )
                                .background(
                                    when {
                                        msg.isError -> accents.roseContainer
                                        isUser -> accents.cyan.copy(alpha = 0.22f)
                                        else -> MaterialTheme.colorScheme.surfaceContainerHigh
                                    }
                                )
                                .padding(12.dp)
                        ) {
                            Column {
                                if (!isUser) {
                                    Text(
                                        msg.engineLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (msg.isError) accents.rose else accents.cyan
                                    )
                                    Spacer(Modifier.height(3.dp))
                                }
                                Text(
                                    msg.content,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                FormatUtils.formatTimestamp(msg.createdAt, s.language),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            IconButton(onClick = { ClipboardUtils.copyText(context, msg.content, toastMsg = s.copied) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = s.copy, modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = { ShareUtils.shareText(context, msg.content) }) {
                                Icon(Icons.Rounded.Share, contentDescription = s.share, modifier = Modifier.size(16.dp))
                            }
                            if (!isUser) {
                                IconButton(onClick = {
                                    val lastUser = messages.lastOrNull { it.role == "USER" && it.createdAt <= msg.createdAt }
                                    if (lastUser != null) sendMessage(lastUser.content, null)
                                }) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = s.assistantRegenerate, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }
            }
            if (isThinking) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isAr) "جارٍ المعالجة..." else "Processing...", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // 8 Required Assistant Action Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                AssistantAction.SUMMARIZE to s.actionSummarize,
                AssistantAction.EXPLAIN to s.actionExplain,
                AssistantAction.REWRITE to s.actionRewrite,
                AssistantAction.TRANSLATE_SIMPLIFY to s.actionTranslateSimplify,
                AssistantAction.KEY_POINTS to s.actionKeyPoints,
                AssistantAction.TECH_TERMS to s.actionTechTerms,
                AssistantAction.STUDY_NOTES to s.actionStudyNotes,
                AssistantAction.QA to s.actionQA
            ).forEach { (action, label) ->
                AssistChip(
                    onClick = {
                        pendingAction = action
                        if (inputText.isNotBlank()) sendMessage(inputText, action)
                    },
                    label = { Text(label) }
                )
            }
        }

        // Composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        pendingAction?.let { if (isAr) it.promptAr else it.promptEn } ?: s.assistantPlaceholder,
                        maxLines = 1
                    )
                },
                maxLines = 4,
                shape = RoundedCornerShape(22.dp),
                modifier = Modifier.weight(1f).testTag("assistant_input_field")
            )
            IconButton(
                enabled = inputText.isNotBlank() && !isThinking,
                onClick = { sendMessage(inputText, pendingAction) },
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(accents.cyan)
                    .testTag("assistant_send_btn")
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Send",
                    tint = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }
}
