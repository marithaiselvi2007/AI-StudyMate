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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.dp
import com.example.data.ai.SourceCitation
import com.example.data.local.LocalDocumentEntity
import com.example.data.local.SummaryNoteEntity
import com.example.ui.components.CitationBadgeRow
import com.example.ui.components.EmptyStateCard
import org.json.JSONArray

private val SUMMARY_MODES = listOf(
    "Topic Summary",
    "Simple Explanation",
    "Detailed Explanation",
    "Revision Points",
    "Key Definitions",
    "Examples & Applications",
    "Quick Revision Notes",
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SummariesScreen(
    documents: List<LocalDocumentEntity>,
    summaries: List<SummaryNoteEntity>,
    isLoading: Boolean,
    errorMessage: String?,
    preferredLanguage: String,
    onGenerateSummary: (LocalDocumentEntity, String, String, String, String, String) -> Unit,
    onDeleteSummary: (Long) -> Unit,
    onNavigateToDocuments: () -> Unit,
) {
    val readyDocs = remember(documents) { documents.filter { it.status == "READY" } }
    var selectedDoc by remember(readyDocs) { mutableStateOf(readyDocs.firstOrNull()) }
    var docExpanded by remember { mutableStateOf(false) }
    var topicInput by remember { mutableStateOf("") }
    var selectedMode by remember { mutableStateOf(SUMMARY_MODES.first()) }
    var difficulty by remember { mutableStateOf("Simple") }
    var length by remember { mutableStateOf("Medium") }
    val clipboard = LocalClipboardManager.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (readyDocs.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.UploadFile,
                    title = "Upload a Document First",
                    subtitle = "Smart Explanations & Summaries generate page-cited revision notes directly from your uploaded PDFs.",
                    actionLabel = "Upload PDF",
                    onAction = onNavigateToDocuments,
                )
            }
        } else {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Smart Explanations & Summaries", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

                        ExposedDropdownMenuBox(
                            expanded = docExpanded,
                            onExpandedChange = { docExpanded = it },
                        ) {
                            OutlinedTextField(
                                value = selectedDoc?.title ?: "Select Document",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Source PDF") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = docExpanded) },
                                modifier = Modifier
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                    .fillMaxWidth(),
                            )
                            ExposedDropdownMenu(
                                expanded = docExpanded,
                                onDismissRequest = { docExpanded = false },
                            ) {
                                readyDocs.forEach { doc ->
                                    DropdownMenuItem(
                                        text = { Text("${doc.title} (${doc.pageCount}p)") },
                                        onClick = {
                                            selectedDoc = doc
                                            docExpanded = false
                                        },
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = topicInput,
                            onValueChange = { topicInput = it },
                            label = { Text("Topic or Concept (optional — leave blank for whole PDF)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Text("Learning Mode", style = MaterialTheme.typography.titleSmall)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            SUMMARY_MODES.forEach { mode ->
                                FilterChip(
                                    selected = selectedMode == mode,
                                    onClick = { selectedMode = mode },
                                    label = { Text(mode) },
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Difficulty", style = MaterialTheme.typography.titleSmall)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("Simple", "Intermediate", "Detailed").forEach { d ->
                                        FilterChip(
                                            selected = difficulty == d,
                                            onClick = { difficulty = d },
                                            label = { Text(d) },
                                        )
                                    }
                                }
                            }
                        }

                        Text("Summary Length", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Brief", "Medium", "Comprehensive").forEach { len ->
                                FilterChip(
                                    selected = length == len,
                                    onClick = { length = len },
                                    label = { Text(len) },
                                )
                            }
                        }

                        if (errorMessage != null) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = errorMessage,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp),
                                )
                            }
                        }

                        Button(
                            onClick = {
                                selectedDoc?.let { doc ->
                                    onGenerateSummary(doc, topicInput, selectedMode, difficulty, length, preferredLanguage)
                                }
                            },
                            enabled = selectedDoc != null && !isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("generate_summary_button"),
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Generating Grounded Guide...")
                            } else {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Generate $selectedMode")
                            }
                        }
                    }
                }
            }
        }

        if (summaries.isNotEmpty()) {
            item {
                Text("Saved Study Notes & Summaries (${summaries.size})", style = MaterialTheme.typography.titleMedium)
            }
            items(summaries, key = { it.id }) { note ->
                val citations = remember(note.citationsJson) {
                    runCatching {
                        val arr = JSONArray(note.citationsJson)
                        (0 until arr.length()).mapNotNull { i ->
                            val o = arr.optJSONObject(i) ?: return@mapNotNull null
                            SourceCitation(o.optString("documentName"), o.optInt("pageNumber"), o.optString("supportingQuote"))
                        }
                    }.getOrDefault(emptyList())
                }
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${note.mode} • ${note.topic}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text("${note.documentTitle} • ${note.difficulty} • ${note.length}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { clipboard.setText(AnnotatedString(note.content)) }) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy summary")
                            }
                            IconButton(onClick = { onDeleteSummary(note.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete summary", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(note.content, style = MaterialTheme.typography.bodyMedium)
                        if (citations.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            CitationBadgeRow(citations = citations)
                        }
                    }
                }
            }
        }
    }
}
