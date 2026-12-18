package com.example.ui.screens

import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private data class FaqItem(val question: String, val answer: String)

private val FAQ_ITEMS = listOf(
    FaqItem(
        "How does AI StudyMate keep answers grounded in my PDFs?",
        "When you upload a PDF, AI StudyMate extracts text page-by-page while preserving exact page numbers. During AI Chat, Smart Summaries, Quiz generation, and Flashcards, our local retriever selects the most relevant passages and instructs Gemini to cite only those exact document names and page numbers. If a topic is missing from your PDFs, AI StudyMate explicitly tells you."
    ),
    FaqItem(
        "What types of PDFs are supported?",
        "Standard text PDFs up to 40 MB are extracted instantaneously. If you upload a scanned image PDF, AI StudyMate automatically detects low selectable text and runs AI OCR on up to the first 10 pages using Android's PdfRenderer + Gemini Vision. Password-protected or corrupted PDFs are safely rejected with a clear message."
    ),
    FaqItem(
        "How are Weak Topics and Achievements calculated?",
        "Weak topics are derived directly from questions you missed during Quiz Centre attempts. Achievements unlock automatically only when you actually satisfy the milestone (e.g., uploading your first PDF, scoring 80%+ on a quiz, mastering 10 flashcards, or maintaining a 3-day study streak)."
    ),
    FaqItem(
        "Is my study data synced across sessions?",
        "Yes! Your student profile, onboarding preferences, uploaded document metadata, quiz summaries, study planner tasks, and unlocked achievements are synced privately to your Google-authenticated Firebase Firestore account, while full PDF text chunks, chat logs, and flashcards stay fast and private on-device in SQLite."
    ),
)

@Composable
fun HelpSupportScreen() {
    var expandedIndex by remember { mutableIntStateOf(0) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Help & Support", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Everything you need to get the best out of AI StudyMate.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        itemsIndexed(FAQ_ITEMS) { index, faq ->
            val expanded = expandedIndex == index
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize()
                    .clickable { expandedIndex = if (expanded) -1 else index },
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = faq.question,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (expanded) "Collapse" else "Expand",
                        )
                    }
                    if (expanded) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = faq.answer,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
