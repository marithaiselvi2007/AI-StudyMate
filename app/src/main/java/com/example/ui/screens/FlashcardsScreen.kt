package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Style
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.local.FlashcardEntity
import com.example.data.local.LocalDocumentEntity
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FlashcardsScreen(
    documents: List<LocalDocumentEntity>,
    flashcards: List<FlashcardEntity>,
    isGenerating: Boolean,
    statusMessage: String?,
    onGenerateFlashcards: (LocalDocumentEntity, String, Int) -> Unit,
    onSetStatus: (Long, String) -> Unit,
    onToggleFavorite: (Long, Boolean) -> Unit,
    onNavigateToDocuments: () -> Unit,
) {
    val readyDocs = remember(documents) { documents.filter { it.status == "READY" } }
    var selectedDoc by remember(readyDocs) { mutableStateOf(readyDocs.firstOrNull()) }
    var docExpanded by remember { mutableStateOf(false) }
    var topicInput by remember { mutableStateOf("") }
    var deckFilter by remember { mutableStateOf("ALL") } // ALL, REVISION, FAVORITES
    var selectedTopic by remember { mutableStateOf("All") }
    var currentIndex by remember { mutableIntStateOf(0) }
    var isFlipped by remember { mutableStateOf(false) }

    val topics = remember(flashcards) {
        listOf("All") + flashcards.map { it.topic }.filter { it.isNotBlank() }.distinct()
    }

    val filteredCards = remember(flashcards, deckFilter, selectedTopic) {
        flashcards.filter { card ->
            val matchesMode = when (deckFilter) {
                "REVISION" -> card.masteryStatus == "NEEDS_REVISION" || card.masteryStatus == "NEW"
                "FAVORITES" -> card.favorite
                else -> true
            }
            val matchesTopic = selectedTopic == "All" || card.topic.equals(selectedTopic, ignoreCase = true)
            matchesMode && matchesTopic
        }
    }

    val safeIndex = currentIndex.coerceIn(0, (filteredCards.size - 1).coerceAtLeast(0))

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Generator Card
        if (readyDocs.isNotEmpty()) {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("AI Flashcard Studio", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        ExposedDropdownMenuBox(expanded = docExpanded, onExpandedChange = { docExpanded = it }) {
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
                            ExposedDropdownMenu(expanded = docExpanded, onDismissRequest = { docExpanded = false }) {
                                readyDocs.forEach { doc ->
                                    DropdownMenuItem(
                                        text = { Text(doc.title) },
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
                            label = { Text("Topic Focus (optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Button(
                            onClick = {
                                selectedDoc?.let { doc ->
                                    onGenerateFlashcards(doc, topicInput, 8)
                                }
                            },
                            enabled = selectedDoc != null && !isGenerating,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            if (isGenerating) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Creating Flashcards...")
                            } else {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Generate 8 Flashcards")
                            }
                        }

                        if (statusMessage != null) {
                            Text(statusMessage, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }

        if (flashcards.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = if (readyDocs.isEmpty()) Icons.Default.UploadFile else Icons.Default.Style,
                    title = if (readyDocs.isEmpty()) "Upload Study PDFs First" else "No Flashcards Generated Yet",
                    subtitle = if (readyDocs.isEmpty()) "Upload your notes or textbook PDFs to create interactive revision flashcards." else "Tap 'Generate 8 Flashcards' above to turn your PDF into active-recall cards.",
                    actionLabel = if (readyDocs.isEmpty()) "Upload PDF" else null,
                    onAction = if (readyDocs.isEmpty()) onNavigateToDocuments else null,
                )
            }
        } else {
            // Mode + Topic Filter Row
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = deckFilter == "ALL", onClick = { deckFilter = "ALL"; currentIndex = 0; isFlipped = false }, label = { Text("All (${flashcards.size})") })
                    FilterChip(selected = deckFilter == "REVISION", onClick = { deckFilter = "REVISION"; currentIndex = 0; isFlipped = false }, label = { Text("Revision Mode") })
                    FilterChip(selected = deckFilter == "FAVORITES", onClick = { deckFilter = "FAVORITES"; currentIndex = 0; isFlipped = false }, label = { Text("Favorites") })
                }
                if (topics.size > 1) {
                    Spacer(Modifier.height(6.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(topics) { t ->
                            FilterChip(
                                selected = selectedTopic == t,
                                onClick = { selectedTopic = t; currentIndex = 0; isFlipped = false },
                                label = { Text(t) },
                            )
                        }
                    }
                }
            }

            if (filteredCards.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.CheckCircle,
                        title = "All Caught Up!",
                        subtitle = "No flashcards match the current filter. Switch to 'All' or generate more cards.",
                    )
                }
            } else {
                val activeCard = filteredCards[safeIndex]
                item {
                    FlipFlashcardView(
                        card = activeCard,
                        index = safeIndex,
                        total = filteredCards.size,
                        isFlipped = isFlipped,
                        onFlip = { isFlipped = !isFlipped },
                        onToggleFavorite = { onToggleFavorite(activeCard.id, activeCard.favorite) },
                        onMarkUnderstood = {
                            onSetStatus(activeCard.id, "UNDERSTOOD")
                            if (safeIndex + 1 < filteredCards.size) {
                                currentIndex = safeIndex + 1
                                isFlipped = false
                            }
                        },
                        onMarkNeedsRevision = {
                            onSetStatus(activeCard.id, "NEEDS_REVISION")
                            if (safeIndex + 1 < filteredCards.size) {
                                currentIndex = safeIndex + 1
                                isFlipped = false
                            }
                        },
                        onPrev = {
                            if (safeIndex > 0) {
                                currentIndex = safeIndex - 1
                                isFlipped = false
                            }
                        },
                        onNext = {
                            if (safeIndex + 1 < filteredCards.size) {
                                currentIndex = safeIndex + 1
                                isFlipped = false
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun FlipFlashcardView(
    card: FlashcardEntity,
    index: Int,
    total: Int,
    isFlipped: Boolean,
    onFlip: () -> Unit,
    onToggleFavorite: () -> Unit,
    onMarkUnderstood: () -> Unit,
    onMarkNeedsRevision: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    val rotation by animateFloatAsState(
        targetValue = if (isFlipped) 180f else 0f,
        animationSpec = tween(durationMillis = 420),
        label = "flashcard_flip",
    )
    val density = LocalDensity.current.density

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            shape = MaterialTheme.shapes.extraLarge,
            colors = CardDefaults.cardColors(
                containerColor = if (rotation <= 90f) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                else MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(260.dp)
                .graphicsLayer {
                    rotationY = rotation
                    cameraDistance = 12f * density
                }
                .clickable(onClick = onFlip),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp)
                    .graphicsLayer {
                        if (rotation > 90f) rotationY = 180f
                    },
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surface) {
                        Text(
                            text = "${card.topic} • p.${card.sourcePage}",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                    IconButton(onClick = onToggleFavorite) {
                        Icon(
                            imageVector = if (card.favorite) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = "Toggle favorite flashcard",
                            tint = if (card.favorite) WarningAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = if (rotation <= 90f) "QUESTION" else "ANSWER",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = if (rotation <= 90f) card.question else card.answer,
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                    )
                }

                Row(
                    modifier = Modifier.align(Alignment.BottomCenter),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Flip, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Tap card to flip • ${index + 1} / $total",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onMarkNeedsRevision, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.Refresh, contentDescription = null, tint = WarningAmber)
                Spacer(Modifier.width(6.dp))
                Text("Needs Revision")
            }
            Button(onClick = onMarkUnderstood, modifier = Modifier.weight(1f)) {
                Icon(Icons.Default.CheckCircle, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Understood")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onPrev, enabled = index > 0) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Previous flashcard")
            }
            Text(
                text = "Status: ${card.masteryStatus.replace('_', ' ')}",
                style = MaterialTheme.typography.labelLarge,
                color = if (card.masteryStatus == "UNDERSTOOD") SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            IconButton(onClick = onNext, enabled = index + 1 < total) {
                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next flashcard")
            }
        }
    }
}
