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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.data.local.StudyTaskEntity
import com.example.ui.components.EmptyStateCard
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudyPlannerScreen(
    tasks: List<StudyTaskEntity>,
    defaultSubjects: List<String>,
    onSaveTask: (String?, String, String, String, Long, Int, Boolean) -> Unit,
    onToggleTaskCompleted: (StudyTaskEntity) -> Unit,
    onDeleteTask: (String) -> Unit,
    onLogQuickSession: (String, String, Int) -> Unit,
) {
    val todayEpoch = remember { System.currentTimeMillis() / 86_400_000L }
    var filterMode by remember { mutableStateOf("ALL") } // ALL, TODAY, WEEK, PENDING, COMPLETED
    var showCreateDialog by remember { mutableStateOf(false) }
    var showLogSessionDialog by remember { mutableStateOf(false) }

    val filteredTasks = remember(tasks, filterMode, todayEpoch) {
        when (filterMode) {
            "TODAY" -> tasks.filter { it.targetDateEpochDay == todayEpoch }
            "WEEK" -> tasks.filter { it.targetDateEpochDay in todayEpoch..(todayEpoch + 7) }
            "PENDING" -> tasks.filter { !it.completed }
            "COMPLETED" -> tasks.filter { it.completed }
            else -> tasks
        }
    }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreateDialog = true },
                modifier = Modifier.testTag("add_task_fab"),
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add study task")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Study Planner", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("${tasks.count { !it.completed }} pending • ${tasks.count { it.completed }} completed", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedButton(onClick = { showLogSessionDialog = true }) {
                        Icon(Icons.Default.Timer, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Log Session")
                    }
                }
            }

            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "ALL" to "All",
                        "TODAY" to "Today",
                        "WEEK" to "This Week",
                        "PENDING" to "Pending",
                        "COMPLETED" to "Completed",
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = filterMode == key,
                            onClick = { filterMode = key },
                            label = { Text(label) },
                        )
                    }
                }
            }

            if (filteredTasks.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Default.CalendarToday,
                        title = "No Study Tasks Here",
                        subtitle = "Tap + to schedule a study session by subject, topic, target day, and duration.",
                        actionLabel = "Create Study Task",
                        onAction = { showCreateDialog = true },
                    )
                }
            } else {
                items(filteredTasks, key = { it.id }) { task ->
                    val dateLabel = remember(task.targetDateEpochDay, todayEpoch) {
                        when (task.targetDateEpochDay) {
                            todayEpoch -> "Today"
                            todayEpoch + 1 -> "Tomorrow"
                            else -> SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(task.targetDateEpochDay * 86_400_000L))
                        }
                    }
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = task.completed,
                                onCheckedChange = { onToggleTaskCompleted(task) },
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    textDecoration = if (task.completed) TextDecoration.LineThrough else null,
                                )
                                Text(
                                    text = "${task.subject}${if (task.topic.isNotBlank()) " • ${task.topic}" else ""} • $dateLabel • ${task.durationMinutes}m",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { onDeleteTask(task.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete study task", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog) {
        var title by remember { mutableStateOf("") }
        var subject by remember { mutableStateOf(defaultSubjects.firstOrNull() ?: "General") }
        var topic by remember { mutableStateOf("") }
        var dayOffset by remember { mutableLongStateOf(0L) }
        var duration by remember { mutableIntStateOf(45) }

        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("New Study Task") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Task Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = topic, onValueChange = { topic = it }, label = { Text("Topic (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text("Target Date", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(0L to "Today", 1L to "Tomorrow", 3L to "+3 Days", 7L to "Next Week").forEach { (off, lbl) ->
                            FilterChip(selected = dayOffset == off, onClick = { dayOffset = off }, label = { Text(lbl) })
                        }
                    }
                    Text("Duration", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(20, 30, 45, 60, 90).forEach { m ->
                            FilterChip(selected = duration == m, onClick = { duration = m }, label = { Text("${m}m") })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveTask(null, title.trim(), subject.trim(), topic.trim(), todayEpoch + dayOffset, duration, false)
                        showCreateDialog = false
                    },
                    enabled = title.isNotBlank(),
                ) {
                    Text("Save Task")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("Cancel") }
            },
        )
    }

    if (showLogSessionDialog) {
        var subject by remember { mutableStateOf(defaultSubjects.firstOrNull() ?: "General") }
        var topic by remember { mutableStateOf("") }
        var minutes by remember { mutableIntStateOf(30) }

        AlertDialog(
            onDismissRequest = { showLogSessionDialog = false },
            title = { Text("Log Completed Study Session") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = topic, onValueChange = { topic = it }, label = { Text("Topic Studied") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(15, 30, 45, 60, 90).forEach { m ->
                            FilterChip(selected = minutes == m, onClick = { minutes = m }, label = { Text("${m}m") })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onLogQuickSession(subject.ifBlank { "General" }, topic.ifBlank { "Focused Revision" }, minutes)
                        showLogSessionDialog = false
                    }
                ) {
                    Text("Log Time")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogSessionDialog = false }) { Text("Cancel") }
            },
        )
    }
}
