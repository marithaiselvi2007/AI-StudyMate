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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.FlashcardEntity
import com.example.data.local.LocalDocumentEntity
import com.example.data.local.QuizAttemptEntity
import com.example.data.local.StudySessionEntity
import com.example.ui.components.DayBarPoint
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.QuizScoreTrendChart
import com.example.ui.components.WeeklyStudyBarChart
import com.example.ui.theme.ErrorCrimson
import com.example.ui.theme.SuccessGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LearningProgressScreen(
    documents: List<LocalDocumentEntity>,
    quizAttempts: List<QuizAttemptEntity>,
    flashcards: List<FlashcardEntity>,
    studySessions: List<StudySessionEntity>,
    dailyTargetMin: Int,
    aiRecommendations: String?,
    isLoadingRecommendations: Boolean,
    onRefreshRecommendations: () -> Unit,
    onNavigateToQuiz: () -> Unit,
) {
    val todayEpochDay = remember { System.currentTimeMillis() / 86_400_000L }
    val totalCorrect = remember(quizAttempts) { quizAttempts.sumOf { it.correctCount } }
    val totalQuestions = remember(quizAttempts) { quizAttempts.sumOf { it.totalQuestions } }
    val avgScore = remember(quizAttempts) {
        if (quizAttempts.isEmpty()) 0 else quizAttempts.map { it.scorePercent }.average().toInt()
    }
    val totalMinutes = remember(studySessions) { studySessions.sumOf { it.durationMinutes } }
    val todaySessions = remember(studySessions, todayEpochDay) {
        studySessions.filter { it.epochDay == todayEpochDay }
    }
    val todayMinutes = remember(todaySessions) { todaySessions.sumOf { it.durationMinutes } }
    val understoodCards = remember(flashcards) { flashcards.count { it.masteryStatus == "UNDERSTOOD" } }
    val revisionPct = remember(flashcards, understoodCards) {
        if (flashcards.isEmpty()) 0 else ((understoodCards * 100.0) / flashcards.size).toInt()
    }

    val topicStats = remember(quizAttempts) {
        quizAttempts.groupBy { it.topic.ifBlank { "General" } }.mapValues { (_, list) ->
            list.map { it.scorePercent }.average().toInt()
        }
    }
    val strongTopics = remember(topicStats) {
        topicStats.filterValues { it >= 75 }.keys.toList()
    }
    val weakTopics = remember(quizAttempts, topicStats) {
        val mistakeTags = quizAttempts.flatMap { it.weakTopicsCsv.split("|") }
            .map { it.trim() }.filter { it.isNotEmpty() }
        val lowScoreTopics = topicStats.filterValues { it < 70 }.keys
        (mistakeTags + lowScoreTopics).distinct()
    }

    val weeklyPoints = remember(studySessions, todayEpochDay) {
        val fmt = SimpleDateFormat("EEE", Locale.getDefault())
        (6 downTo 0).map { offset ->
            val day = todayEpochDay - offset
            DayBarPoint(
                label = fmt.format(Date(day * 86_400_000L)),
                minutes = studySessions.filter { it.epochDay == day }.sumOf { it.durationMinutes }
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text("Learning Progress & Analytics", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

        // Top KPI Row
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricBox("Quizzes", "${quizAttempts.size}", Modifier.weight(1f))
                MetricBox("Avg Score", if (quizAttempts.isEmpty()) "—" else "$avgScore%", Modifier.weight(1f))
                MetricBox("Study Time", "${totalMinutes}m", Modifier.weight(1f))
            }
        }

        // Accuracy & Flashcard Revision Breakdown
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Answer Accuracy & Revision", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Correct Answers: $totalCorrect", color = SuccessGreen, fontWeight = FontWeight.SemiBold)
                        Text("Incorrect: ${(totalQuestions - totalCorrect).coerceAtLeast(0)}", color = ErrorCrimson, fontWeight = FontWeight.SemiBold)
                    }
                    val accRatio = if (totalQuestions == 0) 0f else totalCorrect.toFloat() / totalQuestions.toFloat()
                    LinearProgressIndicator(progress = { accRatio }, modifier = Modifier.fillMaxWidth())

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Flashcard Revision Completion", style = MaterialTheme.typography.bodyMedium)
                        Text("$revisionPct% ($understoodCards/${flashcards.size})", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    LinearProgressIndicator(progress = { revisionPct / 100f }, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        // Quiz Score Trend Chart
        item {
            if (quizAttempts.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Default.QueryStats,
                    title = "No Quiz Analytics Yet",
                    subtitle = "Complete practice quizzes to track your score progression and identify weak topics automatically.",
                    actionLabel = "Go to Quiz Centre",
                    onAction = onNavigateToQuiz,
                )
            } else {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Quiz Score Trend", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        QuizScoreTrendChart(scores = quizAttempts.reversed().map { it.scorePercent })
                    }
                }
            }
        }

        // Daily & Weekly Activity Summary
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Daily & 7-Day Activity", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Today: ${todayMinutes}m / ${dailyTargetMin}m",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (todayMinutes.toFloat() / dailyTargetMin.coerceAtLeast(15).toFloat()).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        text = "${todaySessions.size} learning ${if (todaySessions.size == 1) "activity" else "activities"} completed today",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    WeeklyStudyBarChart(points = weeklyPoints, dailyTargetMinutes = dailyTargetMin.coerceAtLeast(15))

                    if (studySessions.isNotEmpty()) {
                        Text("Recent Logged Activities", style = MaterialTheme.typography.titleSmall)
                        val timeFmt = remember { SimpleDateFormat("MMM dd, hh:mm a", Locale.getDefault()) }
                        studySessions.take(6).forEach { session ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Schedule,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.secondary,
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${session.activityType.replace('_', ' ')} • ${session.topic}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                    )
                                    Text(
                                        text = "${session.subject} • ${timeFmt.format(Date(session.createdAtMs))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Text(
                                    text = "+${session.durationMinutes}m",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
        }

        // Strong & Weak Topics
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Topic Mastery Breakdown", style = MaterialTheme.typography.titleMedium)
                    if (strongTopics.isEmpty() && weakTopics.isEmpty()) {
                        Text(
                            "Take quizzes across your subjects to reveal strong areas and topics needing revision.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        if (strongTopics.isNotEmpty()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Strong Topics (75%+)", style = MaterialTheme.typography.titleSmall)
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                strongTopics.forEach { t ->
                                    AssistChip(onClick = {}, label = { Text("$t (${topicStats[t]}%)") })
                                }
                            }
                        }
                        if (weakTopics.isNotEmpty()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.WarningAmber, contentDescription = null, tint = ErrorCrimson, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Weak Topics (From Quiz Mistakes)", style = MaterialTheme.typography.titleSmall)
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                weakTopics.forEach { t ->
                                    AssistChip(onClick = {}, label = { Text(t) })
                                }
                            }
                        }
                    }
                }
            }
        }

        // Personalized AI Study Coach Recommendations
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text("AI Learning Recommendations", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                    }

                    if (aiRecommendations != null) {
                        Text(aiRecommendations, style = MaterialTheme.typography.bodyMedium)
                    } else {
                        Text(
                            "Generate personalized next-step recommendations based on your actual quiz mistakes, study minutes, and uploaded documents.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Button(
                        onClick = onRefreshRecommendations,
                        enabled = !isLoadingRecommendations,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        if (isLoadingRecommendations) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Analyzing Progress...")
                        } else {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (aiRecommendations == null) "Get Personalized Recommendations" else "Refresh Recommendations")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
