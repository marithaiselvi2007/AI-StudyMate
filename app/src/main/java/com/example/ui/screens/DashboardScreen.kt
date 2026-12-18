package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Style
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AchievementCatalog
import com.example.data.cloud.AchievementCloud
import com.example.data.cloud.UserProfile
import com.example.data.local.FlashcardEntity
import com.example.data.local.LocalDocumentEntity
import com.example.data.local.QuizAttemptEntity
import com.example.data.local.StudySessionEntity
import com.example.data.local.StudyTaskEntity
import com.example.ui.components.DayBarPoint
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.StudyMateAvatar
import com.example.ui.components.WeeklyStudyBarChart
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    profile: UserProfile,
    localAvatarPath: String,
    documents: List<LocalDocumentEntity>,
    quizAttempts: List<QuizAttemptEntity>,
    flashcards: List<FlashcardEntity>,
    studyTasks: List<StudyTaskEntity>,
    studySessions: List<StudySessionEntity>,
    achievements: List<AchievementCloud>,
    lastOpenedDocId: String,
    onNavigate: (String) -> Unit,
    onOpenProfile: () -> Unit,
) {
    val todayEpochDay = remember { System.currentTimeMillis() / 86_400_000L }

    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    val readyDocs = remember(documents) { documents.filter { it.status == "READY" } }
    val avgQuizScore = remember(quizAttempts) {
        if (quizAttempts.isEmpty()) 0 else quizAttempts.map { it.scorePercent }.average().toInt()
    }
    val totalStudyMinutes = remember(studySessions) { studySessions.sumOf { it.durationMinutes } }
    val todaySessions = remember(studySessions, todayEpochDay) {
        studySessions.filter { it.epochDay == todayEpochDay }
    }
    val todayStudyMinutes = remember(todaySessions) {
        todaySessions.sumOf { it.durationMinutes }
    }
    val todayByType = remember(todaySessions) {
        todaySessions.groupBy { it.activityType }.mapValues { (_, list) ->
            list.size to list.sumOf { it.durationMinutes }
        }
    }
    val streakDays = remember(studySessions, todayEpochDay) {
        val days = studySessions.map { it.epochDay }.distinct().sortedDescending()
        var s = 0
        var expected = todayEpochDay
        for (d in days) {
            if (d == expected || (s == 0 && d == todayEpochDay - 1)) {
                s++
                expected = d - 1
            } else if (d < expected) break
        }
        s
    }

    val flashcardsMastered = remember(flashcards) { flashcards.count { it.masteryStatus == "UNDERSTOOD" } }
    val learningProgressPct = remember(readyDocs, quizAttempts, flashcards, flashcardsMastered) {
        if (readyDocs.isEmpty() && quizAttempts.isEmpty() && flashcards.isEmpty()) 0
        else {
            val docPart = (readyDocs.size.coerceAtMost(5) / 5.0) * 30.0
            val quizPart = (avgQuizScore / 100.0) * 40.0
            val cardPart = if (flashcards.isEmpty()) 0.0 else (flashcardsMastered.toDouble() / flashcards.size) * 30.0
            (docPart + quizPart + cardPart).toInt().coerceIn(0, 100)
        }
    }

    val weeklyPoints = remember(studySessions, todayEpochDay) {
        val dayFormat = SimpleDateFormat("EEE", Locale.getDefault())
        (6 downTo 0).map { offset ->
            val dayEpoch = todayEpochDay - offset
            val mins = studySessions.filter { it.epochDay == dayEpoch }.sumOf { it.durationMinutes }
            val label = dayFormat.format(Date(dayEpoch * 86_400_000L))
            DayBarPoint(label = label, minutes = mins)
        }
    }

    val weakTopics = remember(quizAttempts) {
        quizAttempts
            .flatMap { it.weakTopicsCsv.split("|") }
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(5)
            .map { it.key }
    }

    val recommendedTopics = remember(weakTopics, readyDocs, profile.subjects) {
        (weakTopics + readyDocs.map { it.subject } + profile.subjects)
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.equals("General", ignoreCase = true) }
            .distinct()
            .take(5)
    }

    val pendingTasks = remember(studyTasks) { studyTasks.filter { !it.completed }.take(4) }
    val continueDoc = remember(readyDocs, lastOpenedDocId) {
        readyDocs.firstOrNull { it.id == lastOpenedDocId } ?: readyDocs.firstOrNull()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dashboard_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Hero Greeting Banner
        item {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                                    MaterialTheme.colorScheme.secondary.copy(alpha = 0.10f),
                                )
                            )
                        )
                        .padding(20.dp)
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            StudyMateAvatar(
                                name = profile.fullName,
                                photoUrl = profile.photoUrl,
                                localPath = localAvatarPath,
                                size = 54.dp,
                                modifier = Modifier.clickable(onClick = onOpenProfile),
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "$greeting,",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = profile.fullName.ifBlank { "Student" },
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (profile.studentCategory.isNotBlank()) {
                                    Text(
                                        text = profile.studentCategory,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        Icons.Default.LocalFireDepartment,
                                        contentDescription = "Streak",
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "${streakDays}d",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        // Daily Goal Progress
                        val targetMin = profile.dailyStudyTargetMin.toInt().coerceAtLeast(15)
                        val goalFraction = (todayStudyMinutes.toFloat() / targetMin.toFloat()).coerceIn(0f, 1f)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Today's Study Goal",
                                style = MaterialTheme.typography.labelLarge,
                            )
                            Text(
                                text = "$todayStudyMinutes / $targetMin min",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { goalFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(CircleShape),
                        )
                    }
                }
            }
        }

        // Quick Actions Row (all learning modules)
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    QuickActionPill(Icons.Default.UploadFile, "Upload PDF") { onNavigate("documents") }
                }
                item {
                    QuickActionPill(Icons.AutoMirrored.Filled.Chat, "AI Chat") { onNavigate("ai_chat") }
                }
                item {
                    QuickActionPill(Icons.Default.MenuBook, "Summaries") { onNavigate("summaries") }
                }
                item {
                    QuickActionPill(Icons.Default.Quiz, "Take Quiz") { onNavigate("quiz_centre") }
                }
                item {
                    QuickActionPill(Icons.Default.Style, "Flashcards") { onNavigate("flashcards") }
                }
                item {
                    QuickActionPill(Icons.Default.QueryStats, "Progress") { onNavigate("learning_progress") }
                }
                item {
                    QuickActionPill(Icons.Default.CalendarToday, "Planner") { onNavigate("study_planner") }
                }
                item {
                    QuickActionPill(Icons.Default.EmojiEvents, "Badges") { onNavigate("achievements") }
                }
            }
        }

        // 6 Real Statistics Grid (2 columns x 3 rows)
        item {
            Text("Your Study Snapshot", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(
                        title = "Documents",
                        value = "${readyDocs.size}",
                        icon = Icons.Default.Description,
                        modifier = Modifier.weight(1f),
                    )
                    StatCard(
                        title = "Quizzes Done",
                        value = "${quizAttempts.size}",
                        icon = Icons.Default.Quiz,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(
                        title = "Avg Quiz Score",
                        value = if (quizAttempts.isEmpty()) "—" else "$avgQuizScore%",
                        icon = Icons.Default.TrendingUp,
                        modifier = Modifier.weight(1f),
                    )
                    StatCard(
                        title = "Study Time",
                        value = "${totalStudyMinutes}m",
                        icon = Icons.Default.Timer,
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatCard(
                        title = "Daily Streak",
                        value = "$streakDays days",
                        icon = Icons.Default.LocalFireDepartment,
                        modifier = Modifier.weight(1f),
                    )
                    StatCard(
                        title = "Mastery Progress",
                        value = "$learningProgressPct%",
                        icon = Icons.Default.AutoAwesome,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        // Continue Learning or Empty State
        item {
            if (continueDoc != null) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Continue Learning", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = continueDoc.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${continueDoc.subject} • ${continueDoc.pageCount} pages indexed",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onNavigate("ai_chat") },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Ask AI")
                            }
                            OutlinedButton(
                                onClick = { onNavigate("quiz_centre") },
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Practise Quiz")
                            }
                        }
                    }
                }
            } else {
                EmptyStateCard(
                    icon = Icons.Default.UploadFile,
                    title = "Start by Uploading Study PDFs",
                    subtitle = "Upload lecture notes, textbooks, or slides to unlock page-cited AI answers, smart summaries, quizzes, and flashcards.",
                    actionLabel = "Upload First PDF",
                    onAction = { onNavigate("documents") },
                )
            }
        }

        // Daily Activity Summary + Weekly Progress Chart
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Daily & Weekly Activity", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { onNavigate("learning_progress") }) {
                            Text("Full Analytics")
                        }
                    }

                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Today's Activity Summary: ${todaySessions.size} ${if (todaySessions.size == 1) "session" else "sessions"} • $todayStudyMinutes min logged",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            if (todayByType.isEmpty()) {
                                Text(
                                    text = "No activities completed yet today. Upload a PDF, chat with AI, or complete a quiz to log progress.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            } else {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    todayByType.forEach { (type, pair) ->
                                        val label = type.replace('_', ' ').lowercase()
                                            .replaceFirstChar { it.uppercase() }
                                        AssistChip(
                                            onClick = { onNavigate("learning_progress") },
                                            label = { Text("$label: ${pair.first} (${pair.second}m)") },
                                        )
                                    }
                                }
                            }
                        }
                    }

                    WeeklyStudyBarChart(
                        points = weeklyPoints,
                        dailyTargetMinutes = profile.dailyStudyTargetMin.toInt().coerceAtLeast(15),
                    )
                }
            }
        }

        // Weak Topics & Recommended Topics
        if (weakTopics.isNotEmpty() || recommendedTopics.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (weakTopics.isNotEmpty()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Weak Topics Needing Revision", style = MaterialTheme.typography.titleSmall)
                            }
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                weakTopics.forEach { topic ->
                                    AssistChip(
                                        onClick = { onNavigate("summaries") },
                                        label = { Text(topic) },
                                    )
                                }
                            }
                        }

                        if (recommendedTopics.isNotEmpty()) {
                            Text("Recommended Focus Topics", style = MaterialTheme.typography.titleSmall)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                recommendedTopics.forEach { topic ->
                                    AssistChip(
                                        onClick = { onNavigate("flashcards") },
                                        label = { Text(topic) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recently Uploaded Documents
        if (readyDocs.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Recent Documents", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = { onNavigate("documents") }) { Text("View All") }
                        }
                        readyDocs.take(3).forEach { doc ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onNavigate("documents") }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Default.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(doc.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text("${doc.subject} • ${doc.pageCount} pages", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Upcoming Study Tasks
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Upcoming Study Tasks", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { onNavigate("study_planner") }) { Text("Planner") }
                    }
                    if (pendingTasks.isEmpty()) {
                        Text(
                            text = "No pending tasks yet. Schedule your next study session in the Planner.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        pendingTasks.forEach { task ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(task.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text("${task.subject} • ${task.durationMinutes} min", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent Activities & Achievements Preview
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Achievements & Recent Activity", style = MaterialTheme.typography.titleMedium)
                        TextButton(onClick = { onNavigate("achievements") }) { Text("All Badges") }
                    }
                    Text(
                        text = "${achievements.size} of ${AchievementCatalog.all.size} badges unlocked",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(8.dp))
                    if (studySessions.isEmpty()) {
                        Text(
                            text = "Complete your first PDF upload, quiz, or flashcard session to record study activity.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        studySessions.take(3).forEach { session ->
                            Row(
                                modifier = Modifier.padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                    tint = MaterialTheme.colorScheme.secondary,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${session.activityType.replace('_', ' ')}: ${session.topic} (${session.durationMinutes}m)",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionPill(icon: ImageVector, label: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(7.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun StatCard(
    title: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(38.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(title, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
