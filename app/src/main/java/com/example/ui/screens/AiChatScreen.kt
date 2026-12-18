package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ai.SourceCitation
import com.example.data.ai.StudySubjects
import com.example.data.local.ChatConversationEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.LocalDocumentEntity
import com.example.ui.components.CitationBadgeRow
import org.json.JSONArray

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiChatScreen(
    documents: List<LocalDocumentEntity>,
    conversations: List<ChatConversationEntity>,
    activeConversationId: String,
    messages: List<ChatMessageEntity>,
    selectedDocId: String?,
    onSelectDocId: (String?) -> Unit,
    onSelectConversation: (String) -> Unit,
    onStartNewConversation: (String) -> Unit,
    onChangeSubject: (String) -> Unit,
    isLoading: Boolean,
    errorMessage: String?,
    preferredLanguage: String,
    onSendMessage: (String, String, String?, String) -> Unit,
    onClearHistory: () -> Unit,
    onNavigateToDocuments: () -> Unit,
) {
    val readyDocs = remember(documents) { documents.filter { it.status == "READY" } }
    val activeConversation = remember(conversations, activeConversationId) {
        conversations.firstOrNull { it.id == activeConversationId }
    }
    val activeSubject = activeConversation?.subject.orEmpty()

    var inputText by remember { mutableStateOf("") }
    var customSubjectInput by remember { mutableStateOf("") }
    var showChangeSubjectDialog by remember { mutableStateOf(false) }
    var dialogCustomSubject by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
    ) {
        // Conversation & Subject Header
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 2.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Default.School,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (activeSubject.isBlank()) "Subject: Not selected" else "Subject: $activeSubject",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { showChangeSubjectDialog = true },
                        modifier = Modifier.testTag("change_subject_button"),
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Change Subject")
                    }

                    IconButton(
                        onClick = { onStartNewConversation("") },
                        modifier = Modifier.testTag("new_conversation_button"),
                    ) {
                        Icon(Icons.Default.AddComment, contentDescription = "New Conversation")
                    }

                    if (messages.isNotEmpty() || conversations.isNotEmpty()) {
                        IconButton(onClick = onClearHistory) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = "Clear chat history")
                        }
                    }
                }

                if (conversations.size > 1) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(conversations, key = { it.id }) { conv ->
                            FilterChip(
                                selected = conv.id == activeConversationId,
                                onClick = { onSelectConversation(conv.id) },
                                label = {
                                    Text(
                                        text = conv.subject.ifBlank { conv.title },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                            )
                        }
                    }
                }

                // PDF Scope Selector
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        FilterChip(
                            selected = selectedDocId.isNullOrBlank(),
                            onClick = { onSelectDocId(null) },
                            label = { Text("All PDFs (${readyDocs.size})") },
                        )
                    }
                    items(readyDocs, key = { it.id }) { doc ->
                        FilterChip(
                            selected = selectedDocId == doc.id,
                            onClick = { onSelectDocId(doc.id) },
                            label = {
                                Text(doc.title.take(22), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                        )
                    }
                    if (readyDocs.isEmpty()) {
                        item {
                            AssistChip(
                                onClick = onNavigateToDocuments,
                                leadingIcon = {
                                    Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text("Upload PDF") },
                            )
                        }
                    }
                }
            }
        }

        // Messages Area
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (activeSubject.isBlank()) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("subject_prompt_card"),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Which subject would you like to study today?",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Text(
                                text = "Choose a subject for this conversation. AI StudyMate will keep all explanations focused on this subject and prioritize your matching PDFs.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                StudySubjects.presets.forEach { subject ->
                                    FilterChip(
                                        selected = false,
                                        onClick = { onChangeSubject(subject) },
                                        label = { Text(subject) },
                                        modifier = Modifier.testTag("subject_chip_${subject.replace(" ", "_").lowercase()}"),
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedTextField(
                                    value = customSubjectInput,
                                    onValueChange = { customSubjectInput = it },
                                    label = { Text("Other subject") },
                                    placeholder = { Text("e.g., Economics, Organic Chemistry") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("custom_subject_input"),
                                )
                                Button(
                                    onClick = {
                                        val clean = customSubjectInput.trim()
                                        if (clean.isNotEmpty()) {
                                            customSubjectInput = ""
                                            onChangeSubject(clean)
                                        }
                                    },
                                    enabled = customSubjectInput.isNotBlank(),
                                    modifier = Modifier.testTag("confirm_custom_subject_button"),
                                ) {
                                    Text("Start")
                                }
                            }
                        }
                    }
                }
            } else if (messages.isEmpty()) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text("Studying: $activeSubject", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Text(
                                text = if (readyDocs.isNotEmpty()) {
                                    "Ask any question in $activeSubject. Uploaded PDFs are prioritized with exact document & page citations."
                                } else {
                                    "Ask any question in $activeSubject, or upload a PDF in My Documents for page-cited study answers."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                AssistChip(
                                    onClick = { inputText = "Explain the core fundamentals of $activeSubject with examples." },
                                    label = { Text("Core fundamentals") },
                                )
                                AssistChip(
                                    onClick = { inputText = "List the most important definitions and key concepts in $activeSubject." },
                                    label = { Text("Key concepts") },
                                )
                            }
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                ChatBubble(
                    message = msg,
                    activeSubject = activeSubject,
                    onCopy = { clipboard.setText(AnnotatedString(msg.message)) },
                    onSwitchSubject = { newSubj -> onChangeSubject(newSubj) },
                    onNewChatInSubject = { newSubj -> onStartNewConversation(newSubj) },
                )
            }

            if (isLoading) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("Searching $activeSubject context & verifying citations...", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            if (errorMessage != null) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = errorMessage,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }
        }

        // Input Composer
        Surface(
            tonalElevation = 3.dp,
            color = MaterialTheme.colorScheme.surface,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            if (activeSubject.isBlank()) "Select a subject above to start..."
                            else "Ask a question about $activeSubject..."
                        )
                    },
                    maxLines = 4,
                    enabled = activeSubject.isNotBlank() && !isLoading,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_input"),
                    shape = RoundedCornerShape(20.dp),
                )
                Spacer(Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        val q = inputText.trim()
                        if (q.isNotEmpty() && activeSubject.isNotBlank()) {
                            inputText = ""
                            onSendMessage(q, activeSubject, selectedDocId, preferredLanguage)
                        }
                    },
                    enabled = activeSubject.isNotBlank() && !isLoading && inputText.isNotBlank(),
                    modifier = Modifier.testTag("chat_send_button"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Send question",
                        tint = if (inputText.isNotBlank() && activeSubject.isNotBlank()) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }

    if (showChangeSubjectDialog) {
        AlertDialog(
            onDismissRequest = { showChangeSubjectDialog = false },
            title = { Text("Select Study Subject") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Pick a subject to switch this conversation's focus, or start a separate conversation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StudySubjects.presets.forEach { subject ->
                            FilterChip(
                                selected = activeSubject.equals(subject, ignoreCase = true),
                                onClick = {
                                    onChangeSubject(subject)
                                    showChangeSubjectDialog = false
                                },
                                label = { Text(subject) },
                            )
                        }
                    }
                    OutlinedTextField(
                        value = dialogCustomSubject,
                        onValueChange = { dialogCustomSubject = it },
                        label = { Text("Custom Subject") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val custom = dialogCustomSubject.trim()
                        if (custom.isNotEmpty()) {
                            dialogCustomSubject = ""
                            onChangeSubject(custom)
                        }
                        showChangeSubjectDialog = false
                    },
                    enabled = dialogCustomSubject.isNotBlank(),
                ) {
                    Text("Apply Subject")
                }
            },
            dismissButton = {
                TextButton(onClick = { showChangeSubjectDialog = false }) { Text("Close") }
            },
        )
    }
}

@Composable
private fun ChatBubble(
    message: ChatMessageEntity,
    activeSubject: String,
    onCopy: () -> Unit,
    onSwitchSubject: (String) -> Unit,
    onNewChatInSubject: (String) -> Unit,
) {
    val isUser = message.role == "user"
    val citations = remember(message.citationsJson) {
        runCatching {
            val arr = JSONArray(message.citationsJson)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                SourceCitation(
                    documentName = obj.optString("documentName"),
                    pageNumber = obj.optInt("pageNumber"),
                    supportingQuote = obj.optString("supportingQuote"),
                )
            }
        }.getOrDefault(emptyList())
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp,
            ),
            color = if (isUser) MaterialTheme.colorScheme.primary
            else if (!message.supported) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f)
            else MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier.fillMaxWidth(0.92f),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                if (!isUser) {
                    val headerLabel = when {
                        message.suggestedSwitchSubject.isNotBlank() -> "Off-Subject Question • $activeSubject"
                        !message.supported -> "Not Found in Materials"
                        citations.isNotEmpty() -> "AI StudyMate • PDF Grounded"
                        else -> "AI StudyMate • ${message.subject.ifBlank { activeSubject }}"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = headerLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        IconButton(onClick = onCopy) {
                            Icon(
                                Icons.Default.ContentCopy,
                                contentDescription = "Copy response",
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }

                Text(
                    text = message.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                )

                if (!isUser && message.suggestedSwitchSubject.isNotBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onSwitchSubject(message.suggestedSwitchSubject) },
                            modifier = Modifier.testTag("switch_suggested_subject_button"),
                        ) {
                            Text("Switch to ${message.suggestedSwitchSubject}")
                        }
                        OutlinedButton(onClick = { onNewChatInSubject(message.suggestedSwitchSubject) }) {
                            Text("New Chat")
                        }
                    }
                }

                if (!isUser && citations.isNotEmpty()) {
                    Spacer(Modifier.height(10.dp))
                    CitationBadgeRow(citations = citations)
                }
            }
        }
    }
}
