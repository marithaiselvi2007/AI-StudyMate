package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AppPreferences
import com.example.data.cloud.UserProfile
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.ThemeMode

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: AppPreferences,
    profile: UserProfile,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetAccentPalette: (AccentPalette) -> Unit,
    onSetNotifications: (Boolean) -> Unit,
    onSetReminders: (Boolean) -> Unit,
    onSetReminderTime: (String) -> Unit,
    onSetLanguage: (String) -> Unit,
    onNavigateToProfile: () -> Unit,
    onNavigateToDocuments: () -> Unit,
    onClearChatHistory: () -> Unit,
    onClearLearningCache: () -> Unit,
    onLogout: () -> Unit,
    onSetBackendUrl: (String) -> Unit = {},
) {
    var confirmClearData by remember { mutableStateOf(false) }
    var backendUrlDraft by remember(preferences.backendBaseUrl) { mutableStateOf(preferences.backendBaseUrl) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

        // Appearance
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Appearance", style = MaterialTheme.typography.titleMedium)

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = preferences.themeMode == mode,
                                onClick = { onSetThemeMode(mode) },
                                label = { Text(mode.label) },
                                modifier = Modifier.testTag("theme_chip_${mode.name}"),
                            )
                        }
                    }

                    Text("Accent Color", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AccentPalette.entries.forEach { palette ->
                            val selected = preferences.accentPalette == palette
                            Row(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("accent_swatch_${palette.name}")
                                    .clip(MaterialTheme.shapes.small)
                                    .clickable { onSetAccentPalette(palette) }
                                    .border(
                                        width = if (selected) 2.dp else 1.dp,
                                        color = if (selected) palette.primaryLight else MaterialTheme.colorScheme.outline,
                                        shape = MaterialTheme.shapes.small,
                                    )
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(palette.primaryLight),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (selected) {
                                        Icon(Icons.Default.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                    }
                                }
                                Spacer(Modifier.width(8.dp))
                                Text(palette.displayName, style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        // Personalization & Reminders
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Personalization & Reminders", style = MaterialTheme.typography.titleMedium)

                    Text("Preferred Language", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PREFERRED_LANGUAGES.forEach { lang ->
                            FilterChip(
                                selected = preferences.preferredLanguage == lang,
                                onClick = { onSetLanguage(lang) },
                                label = { Text(lang) },
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("In-App Notifications", style = MaterialTheme.typography.titleSmall)
                            Text("Show study milestones and quiz alerts", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = preferences.notificationsEnabled, onCheckedChange = onSetNotifications)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Daily Study Reminders", style = MaterialTheme.typography.titleSmall)
                            Text("Scheduled reminder badge on dashboard", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = preferences.studyRemindersEnabled, onCheckedChange = onSetReminders)
                    }

                    if (preferences.studyRemindersEnabled) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("07:00 AM", "04:00 PM", "07:00 PM", "09:00 PM").forEach { t ->
                                FilterChip(
                                    selected = preferences.reminderTimeLabel == t,
                                    onClick = { onSetReminderTime(t) },
                                    label = { Text(t) },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Account
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Account", style = MaterialTheme.typography.titleMedium)
                    Text("Signed in as: ${profile.email}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(onClick = onNavigateToProfile, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Edit Profile")
                        }
                        Button(
                            onClick = onLogout,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Logout")
                        }
                    }
                }
            }
        }

        // FastAPI Backend Sync Settings
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Python FastAPI Backend", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Connects to your FastAPI + ChromaDB RAG server when reachable, and automatically falls back to on-device Room + Firebase AI Logic when offline.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = backendUrlDraft,
                        onValueChange = { backendUrlDraft = it },
                        label = { Text("Backend Base URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onSetBackendUrl(backendUrlDraft) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Save Server URL")
                        }
                        OutlinedButton(
                            onClick = {
                                backendUrlDraft = AppPreferences.DEFAULT_BACKEND_URL
                                onSetBackendUrl(AppPreferences.DEFAULT_BACKEND_URL)
                            }
                        ) {
                            Text("Reset")
                        }
                    }
                }
            }
        }

        // Privacy & Data Handling
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Privacy & Data Handling", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Your uploaded PDFs and extracted text chunks are stored privately in your device's Room SQLite database. Your profile, document summaries, study tasks, and achievements are synced privately to your Google-authenticated Firebase Firestore account. AI answers are routed securely via Firebase AI Logic with App Check attestation.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(onClick = onNavigateToDocuments, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Description, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Manage Uploaded Documents")
                    }
                    OutlinedButton(onClick = onClearChatHistory, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Clear AI Chat History")
                    }
                    TextButton(
                        onClick = { confirmClearData = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Clear Local Study Cache (Quizzes, Summaries & Cards)", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    if (confirmClearData) {
        AlertDialog(
            onDismissRequest = { confirmClearData = false },
            title = { Text("Clear Local Study Cache?") },
            text = { Text("This deletes saved local summaries, flashcards, chat history, and local quiz history. Uploaded PDFs remain intact.") },
            confirmButton = {
                Button(
                    onClick = {
                        onClearLearningCache()
                        confirmClearData = false
                    }
                ) { Text("Clear") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearData = false }) { Text("Cancel") }
            },
        )
    }
}
