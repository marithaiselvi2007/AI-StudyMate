package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.cloud.UserProfile
import com.example.ui.components.StudyMateAvatar

val STUDENT_CATEGORIES = listOf(
    "School student",
    "Higher secondary student",
    "Diploma student",
    "Undergraduate student",
    "Postgraduate student",
    "Self-learning student",
)

val PREFERRED_LANGUAGES = listOf("English", "Hindi", "Tamil", "Spanish", "French", "German")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnboardingScreen(
    initialProfile: UserProfile,
    localAvatarPath: String,
    isSaving: Boolean,
    onPickAvatar: (Uri) -> Unit,
    onCompleteOnboarding: (UserProfile) -> Unit,
) {
    var step by remember { mutableIntStateOf(0) }
    var fullName by remember(initialProfile.fullName) { mutableStateOf(initialProfile.fullName.ifBlank { "Student" }) }
    var language by remember { mutableStateOf(initialProfile.preferredLanguage.ifBlank { "English" }) }
    var dailyTarget by remember { mutableIntStateOf(initialProfile.dailyStudyTargetMin.toInt().coerceIn(15, 240)) }
    var difficulty by remember { mutableStateOf(initialProfile.preferredDifficulty.ifBlank { "Medium" }) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onPickAvatar(uri)
    }

    fun submitOnboarding() {
        onCompleteOnboarding(
            initialProfile.copy(
                fullName = fullName.trim().ifBlank { "Student" },
                preferredLanguage = language,
                dailyStudyTargetMin = dailyTarget.toLong(),
                preferredDifficulty = difficulty,
                onboardingCompleted = true,
            )
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .systemBarsPadding(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .padding(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.School, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Welcome to AI StudyMate",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
                TextButton(
                    onClick = { submitOnboarding() },
                    enabled = !isSaving,
                    modifier = Modifier.testTag("onboarding_skip_button"),
                ) {
                    Text("Skip")
                }
            }

            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { (step + 1) / 2f },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Step ${step + 1} of 2 • " + if (step == 0) {
                    "Your Personal AI Learning Companion"
                } else {
                    "Quick Study Preferences"
                },
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )

            Spacer(Modifier.height(16.dp))

            AnimatedContent(
                targetState = step,
                modifier = Modifier.weight(1f),
                label = "onboarding_step",
            ) { currentStep ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (currentStep == 0) {
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            ),
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Hi ${fullName.substringBefore(' ')}, jump straight into studying!",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Text(
                                    text = "No class or subject setup required upfront. Choose any subject directly inside AI Study Chat whenever you start a conversation.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        OnboardingFeatureItem(
                            icon = Icons.Default.Description,
                            title = "1. My Documents (PDF + OCR)",
                            description = "Upload textbooks, notes, or scanned PDFs with original page numbers preserved.",
                        )
                        OnboardingFeatureItem(
                            icon = Icons.AutoMirrored.Filled.Chat,
                            title = "2. Subject-Scoped AI Study Chat",
                            description = "Pick the subject you want to study per conversation, backed by exact PDF citations.",
                        )
                        OnboardingFeatureItem(
                            icon = Icons.Default.MenuBook,
                            title = "3. Smart Explanations & Summaries",
                            description = "Generate topic summaries, revision points, key definitions, and simple explanations.",
                        )
                        OnboardingFeatureItem(
                            icon = Icons.Default.Quiz,
                            title = "4. Quiz Centre",
                            description = "Practise MCQs & short-answer tests with immediate feedback and mistake analysis.",
                        )
                        OnboardingFeatureItem(
                            icon = Icons.Default.Style,
                            title = "5. 3D Revision Flashcards",
                            description = "Flip AI-crafted flashcards and track mastered vs. needs-revision cards.",
                        )
                        OnboardingFeatureItem(
                            icon = Icons.Default.QueryStats,
                            title = "6. Daily Activity & Achievements",
                            description = "Monitor study minutes, streaks, weak topics, and unlock real progress badges.",
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            StudyMateAvatar(
                                name = fullName,
                                photoUrl = initialProfile.photoUrl,
                                localPath = localAvatarPath,
                                size = 72.dp,
                            )
                            OutlinedButton(
                                onClick = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Add Photo (Optional)")
                            }
                        }

                        OutlinedTextField(
                            value = fullName,
                            onValueChange = { fullName = it },
                            label = { Text("Display Name") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_name_input"),
                        )

                        Text("Preferred Study Language", style = MaterialTheme.typography.titleSmall)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PREFERRED_LANGUAGES.forEach { lang ->
                                FilterChip(
                                    selected = language == lang,
                                    onClick = { language = lang },
                                    label = { Text(lang) },
                                )
                            }
                        }

                        Text("Daily Study Target", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(30, 60, 90, 120, 180).forEach { mins ->
                                FilterChip(
                                    selected = dailyTarget == mins,
                                    onClick = { dailyTarget = mins },
                                    label = { Text("$mins mins/day") },
                                )
                            }
                        }

                        Text("Default Quiz Difficulty", style = MaterialTheme.typography.titleSmall)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Easy", "Medium", "Hard").forEach { diff ->
                                FilterChip(
                                    selected = difficulty == diff,
                                    onClick = { difficulty = diff },
                                    label = { Text(diff) },
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = { step-- },
                        modifier = Modifier.weight(1f),
                        enabled = !isSaving,
                    ) {
                        Text("Back")
                    }
                }
                Button(
                    onClick = {
                        if (step == 0) step = 1 else submitOnboarding()
                    },
                    modifier = Modifier
                        .weight(1.5f)
                        .testTag("onboarding_next_button"),
                    enabled = !isSaving && (step == 0 || fullName.isNotBlank()),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.height(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        if (step == 1) {
                            Icon(Icons.Default.Check, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(if (step == 0) "Get Started" else "Enter Dashboard")
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingFeatureItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    description: String,
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = MaterialTheme.shapes.small,
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(10.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
