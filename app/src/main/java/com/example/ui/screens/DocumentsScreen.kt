package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FindInPage
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DocumentChunkEntity
import com.example.data.local.LocalDocumentEntity
import com.example.ui.components.PdfPageViewerDialog
import com.example.viewmodel.PdfUploadProgress
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DocumentsScreen(
    documents: List<LocalDocumentEntity>,
    uploadState: PdfUploadProgress,
    inspectedChunks: List<DocumentChunkEntity>,
    defaultSubjects: List<String>,
    onUploadPdf: (Uri, String) -> Unit,
    onClearUploadError: () -> Unit,
    onInspectChunks: (String) -> Unit,
    onDeleteDocument: (LocalDocumentEntity) -> Unit,
    onAskAiAboutDoc: (LocalDocumentEntity) -> Unit,
) {
    var selectedSubjectFilter by remember { mutableStateOf("All") }
    var pendingUri by remember { mutableStateOf<Uri?>(null) }
    var subjectInput by remember { mutableStateOf(defaultSubjects.firstOrNull() ?: "General") }
    var viewingDoc by remember { mutableStateOf<LocalDocumentEntity?>(null) }
    var chunkDialogDoc by remember { mutableStateOf<LocalDocumentEntity?>(null) }
    var confirmDeleteDoc by remember { mutableStateOf<LocalDocumentEntity?>(null) }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pendingUri = uri
        }
    }

    val subjects = remember(documents) {
        listOf("All") + documents.map { it.subject }.filter { it.isNotBlank() }.distinct()
    }
    val filteredDocs = remember(documents, selectedSubjectFilter) {
        if (selectedSubjectFilter == "All") documents
        else documents.filter { it.subject.equals(selectedSubjectFilter, ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Upload CTA Header
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text("My Study Documents", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Upload PDF notes, slides, or chapters. Pages are extracted with original page numbers preserved for accurate AI citations.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                            enabled = !uploadState.isProcessing,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("browse_files_button"),
                        ) {
                            Icon(Icons.Default.FindInPage, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Browse Files")
                        }
                        Button(
                            onClick = { pdfPicker.launch(arrayOf("application/pdf")) },
                            enabled = !uploadState.isProcessing,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("upload_pdf_button"),
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (uploadState.isProcessing) "Processing..." else "Upload PDF")
                        }
                    }

                    if (uploadState.isProcessing) {
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { uploadState.progress },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${(uploadState.progress * 100).toInt()}% • ${uploadState.stageMessage}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    } else if (uploadState.stageMessage.isNotBlank() && uploadState.error == null) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = uploadState.stageMessage,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    if (uploadState.error != null) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = uploadState.error,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = onClearUploadError) {
                                    Text("Dismiss")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Subject Filter Chips
        if (subjects.size > 1) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(subjects) { subject ->
                        FilterChip(
                            selected = selectedSubjectFilter == subject,
                            onClick = { selectedSubjectFilter = subject },
                            label = { Text(subject) },
                        )
                    }
                }
            }
        }

        if (filteredDocs.isNotEmpty()) {
            item {
                Text(
                    text = "Recently Uploaded Documents (${filteredDocs.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }

        if (filteredDocs.isEmpty()) {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_docs_1797598136058),
                            contentDescription = "No study PDFs uploaded yet",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(MaterialTheme.shapes.medium),
                            contentScale = ContentScale.Crop,
                        )
                        Spacer(Modifier.height(14.dp))
                        Text("No Documents Yet", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Tap 'Select & Upload PDF' above to index your first study material.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            items(filteredDocs, key = { it.id }) { doc ->
                DocumentCard(
                    doc = doc,
                    onViewPdf = { viewingDoc = doc },
                    onInspectChunks = {
                        onInspectChunks(doc.id)
                        chunkDialogDoc = doc
                    },
                    onAskAi = { onAskAiAboutDoc(doc) },
                    onDelete = { confirmDeleteDoc = doc },
                )
            }
        }
    }

    // Subject assignment dialog after picking PDF
    pendingUri?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingUri = null },
            title = { Text("Assign Subject Tag") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Organize this PDF under a subject for easier filtering and study tracking.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedTextField(
                        value = subjectInput,
                        onValueChange = { subjectInput = it },
                        label = { Text("Subject (e.g., Physics, Algorithms)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val chosenUri = uri
                        pendingUri = null
                        onUploadPdf(chosenUri, subjectInput)
                    }
                ) {
                    Text("Process PDF")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingUri = null }) { Text("Cancel") }
            },
        )
    }

    viewingDoc?.let { doc ->
        PdfPageViewerDialog(
            title = doc.title,
            filePath = doc.filePath,
            totalPages = doc.pageCount,
            onDismiss = { viewingDoc = null },
        )
    }

    chunkDialogDoc?.let { doc ->
        AlertDialog(
            onDismissRequest = { chunkDialogDoc = null },
            title = { Text("Extracted Chunks (${doc.chunkCount})") },
            text = {
                LazyColumn(
                    modifier = Modifier.height(340.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(inspectedChunks) { chunk ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "Page ${chunk.pageNumber} • Chunk #${chunk.chunkIndex + 1}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = chunk.content,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 5,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { chunkDialogDoc = null }) { Text("Close") }
            },
        )
    }

    confirmDeleteDoc?.let { doc ->
        AlertDialog(
            onDismissRequest = { confirmDeleteDoc = null },
            title = { Text("Delete Document?") },
            text = { Text("Remove '${doc.title}' and its indexed chunks and flashcards from your library?") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteDocument(doc)
                        confirmDeleteDoc = null
                    }
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteDoc = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun DocumentCard(
    doc: LocalDocumentEntity,
    onViewPdf: () -> Unit,
    onInspectChunks: () -> Unit,
    onAskAi: () -> Unit,
    onDelete: () -> Unit,
) {
    val dateLabel = remember(doc.uploadedAtMs) {
        SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(doc.uploadedAtMs))
    }
    val sizeLabel = remember(doc.fileSizeBytes) {
        val kb = doc.fileSizeBytes / 1024.0
        if (kb >= 1024.0) String.format(Locale.US, "%.1f MB", kb / 1024.0)
        else String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(44.dp),
                ) {
                    Icon(
                        Icons.Default.Description,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = doc.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${doc.subject} • $sizeLabel • $dateLabel",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = "Delete document", tint = MaterialTheme.colorScheme.error)
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = "${doc.status} • ${doc.pageCount} pages • ${doc.chunkCount} chunks",
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
                if (doc.errorMessage.isNotBlank()) {
                    Text(
                        text = doc.errorMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            if (doc.status == "READY") {
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onViewPdf, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("View")
                    }
                    OutlinedButton(onClick = onInspectChunks, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.FindInPage, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Chunks")
                    }
                    Button(onClick = onAskAi, modifier = Modifier.weight(1f)) {
                        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Ask AI")
                    }
                }
            }
        }
    }
}
