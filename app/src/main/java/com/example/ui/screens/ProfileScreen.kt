package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.cloud.UserProfile
import com.example.ui.components.StudyMateAvatar

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    profile: UserProfile,
    localAvatarPath: String,
    isSaving: Boolean,
    onPickAvatar: (Uri) -> Unit,
    onSaveProfile: (UserProfile) -> Unit,
    isUploadingAvatar: Boolean = false,
    avatarError: String? = null,
    onRemoveAvatar: () -> Unit = {},
    onDismissAvatarError: () -> Unit = {},
) {
    var fullName by remember(profile.fullName) { mutableStateOf(profile.fullName) }
    var category by remember(profile.studentCategory) { mutableStateOf(profile.studentCategory.ifBlank { STUDENT_CATEGORIES[3] }) }
    var classOrGrade by remember(profile.classOrGrade) { mutableStateOf(profile.classOrGrade.orEmpty()) }
    var courseOrDegree by remember(profile.courseOrDegree) { mutableStateOf(profile.courseOrDegree.orEmpty()) }
    var department by remember(profile.department) { mutableStateOf(profile.department.orEmpty()) }
    var academicYear by remember(profile.academicYear) { mutableStateOf(profile.academicYear.orEmpty()) }
    var semester by remember(profile.semester) { mutableStateOf(profile.semester.orEmpty()) }
    var subjectsText by remember(profile.subjects) { mutableStateOf(profile.subjects.joinToString(", ")) }
    var learningGoals by remember(profile.learningGoals) { mutableStateOf(profile.learningGoals.orEmpty()) }
    var dailyTarget by remember(profile.dailyStudyTargetMin) { mutableIntStateOf(profile.dailyStudyTargetMin.toInt().coerceIn(15, 240)) }
    var pendingPreviewUri by remember { mutableStateOf<Uri?>(null) }

    val hasAvatar = localAvatarPath.isNotBlank() || !profile.photoUrl.isNullOrBlank()

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingPreviewUri = uri
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StudyMateAvatar(
                            name = fullName,
                            photoUrl = profile.photoUrl,
                            localPath = localAvatarPath,
                            size = 76.dp,
                        )
                        Spacer(Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(fullName.ifBlank { "Student" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(profile.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    enabled = !isUploadingAvatar,
                                    modifier = Modifier.testTag("profile_change_photo_button"),
                                ) {
                                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Change Profile Image")
                                }

                                if (hasAvatar) {
                                    TextButton(
                                        onClick = {
                                            pendingPreviewUri = null
                                            onRemoveAvatar()
                                        },
                                        enabled = !isUploadingAvatar,
                                        modifier = Modifier.testTag("profile_remove_photo_button"),
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("Remove Profile Image", color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }

                    // Preview before upload
                    pendingPreviewUri?.let { previewUri ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                AsyncImage(
                                    model = previewUri,
                                    contentDescription = "Selected profile image preview",
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape),
                                    contentScale = ContentScale.Crop,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Preview Ready", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(
                                        "Tap Save Profile Image to upload to Firebase Storage.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    val chosen = previewUri
                                    pendingPreviewUri = null
                                    onPickAvatar(chosen)
                                },
                                enabled = !isUploadingAvatar,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("profile_save_photo_button"),
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save Profile Image")
                            }
                            OutlinedButton(
                                onClick = { pendingPreviewUri = null },
                                enabled = !isUploadingAvatar,
                            ) {
                                Text("Cancel")
                            }
                        }
                    }

                    if (isUploadingAvatar) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(
                            text = "Syncing profile image with Firebase Storage...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    if (avatarError != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.errorContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = avatarError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = onDismissAvatarError) {
                                    Text("Dismiss")
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Account & Education Details (Optional)", style = MaterialTheme.typography.titleMedium)

                    OutlinedTextField(
                        value = fullName,
                        onValueChange = { fullName = it },
                        label = { Text("Student Name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_name_input"),
                    )

                    Text("Student Category", style = MaterialTheme.typography.titleSmall)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        STUDENT_CATEGORIES.forEach { item ->
                            FilterChip(selected = category == item, onClick = { category = item }, label = { Text(item) })
                        }
                    }

                    if (category == "School student" || category == "Higher secondary student") {
                        OutlinedTextField(
                            value = classOrGrade,
                            onValueChange = { classOrGrade = it },
                            label = { Text("Class / Grade") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else if (category != "Self-learning student") {
                        OutlinedTextField(
                            value = courseOrDegree,
                            onValueChange = { courseOrDegree = it },
                            label = { Text("Course / Degree") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = department,
                            onValueChange = { department = it },
                            label = { Text("Department") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = academicYear,
                                onValueChange = { academicYear = it },
                                label = { Text("Year") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = semester,
                                onValueChange = { semester = it },
                                label = { Text("Semester") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    OutlinedTextField(
                        value = subjectsText,
                        onValueChange = { subjectsText = it },
                        label = { Text("Subjects (comma-separated)") },
                        modifier = Modifier.fillMaxWidth(),
                    )

                    OutlinedTextField(
                        value = learningGoals,
                        onValueChange = { learningGoals = it },
                        label = { Text("Learning Goals") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Text("Daily Study Target", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(30, 60, 90, 120, 180).forEach { mins ->
                            FilterChip(selected = dailyTarget == mins, onClick = { dailyTarget = mins }, label = { Text("${mins}m") })
                        }
                    }

                    Button(
                        onClick = {
                            onSaveProfile(
                                profile.copy(
                                    fullName = fullName.trim().ifBlank { "Student" },
                                    studentCategory = category,
                                    classOrGrade = classOrGrade.trim().ifBlank { null },
                                    courseOrDegree = courseOrDegree.trim().ifBlank { null },
                                    department = department.trim().ifBlank { null },
                                    academicYear = academicYear.trim().ifBlank { null },
                                    semester = semester.trim().ifBlank { null },
                                    subjects = subjectsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(20),
                                    learningGoals = learningGoals.trim().ifBlank { null },
                                    dailyStudyTargetMin = dailyTarget.toLong(),
                                    onboardingCompleted = true,
                                )
                            )
                        },
                        enabled = !isSaving && fullName.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_save_button"),
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Saving...")
                        } else {
                            Icon(Icons.Default.Save, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Save Profile Changes")
                        }
                    }
                }
            }
        }
    }
}
