package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AchievementCatalog
import com.example.data.cloud.AchievementCloud
import com.example.data.local.FlashcardEntity
import com.example.data.local.LocalDocumentEntity
import com.example.data.local.QuizAttemptEntity
import com.example.data.local.StudySessionEntity
import com.example.data.local.StudyTaskEntity
import com.example.data.local.SummaryNoteEntity
import com.example.ui.theme.WarningAmber

@Composable
fun AchievementsScreen(
    unlocked: List<AchievementCloud>,
    documents: List<LocalDocumentEntity> = emptyList(),
    summaries: List<SummaryNoteEntity> = emptyList(),
    quizAttempts: List<QuizAttemptEntity> = emptyList(),
    flashcards: List<FlashcardEntity> = emptyList(),
    studyTasks: List<StudyTaskEntity> = emptyList(),
    studySessions: List<StudySessionEntity> = emptyList(),
) {
    val unlockedKeys = remember(unlocked) { unlocked.map { it.badgeKey }.toSet() }
    val readyDocsCount = remember(documents) { documents.count { it.status == "READY" } }
    val bestQuizScore = remember(quizAttempts) { quizAttempts.maxOfOrNull { it.scorePercent } ?: 0 }
    val understoodCards = remember(flashcards) { flashcards.count { it.masteryStatus == "UNDERSTOOD" } }
    val completedTasks = remember(studyTasks) { studyTasks.count { it.completed } }
    val totalMinutes = remember(studySessions) { studySessions.sumOf { it.durationMinutes } }
    val streakDays = remember(studySessions) {
        val today = System.currentTimeMillis() / 86_400_000L
        val days = studySessions.map { it.epochDay }.distinct().sortedDescending()
        var s = 0
        var expected = today
        for (d in days) {
            if (d == expected || (s == 0 && d == today - 1)) {
                s++
                expected = d - 1
            } else if (d < expected) break
        }
        s
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)),
            ) {
                Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        painter = painterResource(id = R.drawable.img_achievement_hero_1797598136491),
                        contentDescription = "Achievements Trophy Illustration",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(MaterialTheme.shapes.large),
                        contentScale = ContentScale.Crop,
                    )
                    Spacer(Modifier.height(12.dp))
                    Text("Learning Milestones", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${unlockedKeys.size} of ${AchievementCatalog.all.size} real milestones unlocked",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${quizAttempts.size} quizzes • ${studySessions.size} activities • ${totalMinutes}m total study time",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        items(AchievementCatalog.all, key = { it.key }) { def ->
            val isUnlocked = def.key in unlockedKeys
            val (progressFraction, progressLabel) = remember(
                def.key,
                readyDocsCount,
                summaries.size,
                quizAttempts.size,
                bestQuizScore,
                understoodCards,
                completedTasks,
                totalMinutes,
                streakDays,
            ) {
                when (def.key) {
                    "first_pdf" -> (readyDocsCount.coerceAtMost(1) / 1f) to "${readyDocsCount.coerceAtMost(1)}/1 PDF"
                    "first_summary" -> (summaries.size.coerceAtMost(1) / 1f) to "${summaries.size.coerceAtMost(1)}/1 Summary"
                    "first_quiz" -> (quizAttempts.size.coerceAtMost(1) / 1f) to "${quizAttempts.size.coerceAtMost(1)}/1 Quiz"
                    "sharp_scholar" -> (bestQuizScore.coerceAtMost(80) / 80f) to "Best: ${bestQuizScore}% / 80%"
                    "flashcard_master" -> (understoodCards.coerceAtMost(10) / 10f) to "${understoodCards.coerceAtMost(10)}/10 Cards"
                    "goal_crusher" -> (completedTasks.coerceAtMost(1) / 1f) to "${completedTasks.coerceAtMost(1)}/1 Task"
                    "dedicated_hour" -> (totalMinutes.coerceAtMost(60) / 60f) to "${totalMinutes.coerceAtMost(60)}/60 min"
                    "streak_3" -> (streakDays.coerceAtMost(3) / 3f) to "${streakDays.coerceAtMost(3)}/3 days"
                    else -> (if (isUnlocked) 1f else 0f) to def.targetLabel
                }
            }

            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(
                    containerColor = if (isUnlocked) MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
                    else MaterialTheme.colorScheme.surfaceContainerLow
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = if (isUnlocked) WarningAmber.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isUnlocked) Icons.Default.EmojiEvents else Icons.Default.Lock,
                                contentDescription = if (isUnlocked) "Unlocked" else "Locked",
                                tint = if (isUnlocked) WarningAmber else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(def.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(def.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        LinearProgressIndicator(
                            progress = { if (isUnlocked) 1f else progressFraction.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Text(
                            text = if (isUnlocked) "Completed!" else "Progress: $progressLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isUnlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = if (isUnlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Text(
                            text = if (isUnlocked) "Unlocked" else def.targetLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isUnlocked) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}
