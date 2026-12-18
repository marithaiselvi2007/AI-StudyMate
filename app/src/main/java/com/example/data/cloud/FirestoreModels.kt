package com.example.data.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    val studentCategory: String = "",
    val preferredLanguage: String = "English",
    val classOrGrade: String? = null,
    val courseOrDegree: String? = null,
    val department: String? = null,
    val academicYear: String? = null,
    val semester: String? = null,
    val subjects: List<String> = emptyList(),
    val learningGoals: String? = null,
    val preferredStudyDurationMin: Long = 30L,
    val dailyStudyTargetMin: Long = 60L,
    val preferredDifficulty: String = "Medium",
    val onboardingCompleted: Boolean = false,
    val totalStudyMinutes: Long = 0L,
    val currentStreakDays: Long = 0L,
    val lastStudyEpochDay: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> {
        val map = mutableMapOf<String, Any?>(
            "userId" to userId.take(128),
            "fullName" to fullName.trim().ifEmpty { "Student" }.take(120),
            "email" to email.take(200),
            "photoUrl" to photoUrl?.takeIf { it.isNotBlank() }?.take(500),
            "studentCategory" to studentCategory.take(60),
            "preferredLanguage" to preferredLanguage.ifBlank { "English" }.take(60),
            "classOrGrade" to classOrGrade?.takeIf { it.isNotBlank() }?.take(80),
            "courseOrDegree" to courseOrDegree?.takeIf { it.isNotBlank() }?.take(120),
            "department" to department?.takeIf { it.isNotBlank() }?.take(120),
            "academicYear" to academicYear?.takeIf { it.isNotBlank() }?.take(40),
            "semester" to semester?.takeIf { it.isNotBlank() }?.take(40),
            "subjects" to subjects.map { it.trim() }.filter { it.isNotEmpty() }.take(20),
            "learningGoals" to learningGoals?.takeIf { it.isNotBlank() }?.take(500),
            "preferredStudyDurationMin" to preferredStudyDurationMin.coerceIn(5L, 360L),
            "dailyStudyTargetMin" to dailyStudyTargetMin.coerceIn(5L, 720L),
            "preferredDifficulty" to preferredDifficulty.ifBlank { "Medium" }.take(40),
            "onboardingCompleted" to onboardingCompleted,
            "totalStudyMinutes" to totalStudyMinutes.coerceIn(0L, 1_000_000L),
            "currentStreakDays" to currentStreakDays.coerceIn(0L, 10_000L),
            "lastStudyEpochDay" to lastStudyEpochDay.coerceAtLeast(0L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        @Suppress("UNCHECKED_CAST")
        return map.filterValues { it != null } as Map<String, Any>
    }

    fun toProfileUpdateMap(): Map<String, Any> {
        val map = mutableMapOf<String, Any?>(
            "fullName" to fullName.trim().ifEmpty { "Student" }.take(120),
            "email" to email.take(200),
            "photoUrl" to photoUrl?.takeIf { it.isNotBlank() }?.take(500),
            "studentCategory" to studentCategory.take(60),
            "preferredLanguage" to preferredLanguage.ifBlank { "English" }.take(60),
            "classOrGrade" to classOrGrade?.takeIf { it.isNotBlank() }?.take(80),
            "courseOrDegree" to courseOrDegree?.takeIf { it.isNotBlank() }?.take(120),
            "department" to department?.takeIf { it.isNotBlank() }?.take(120),
            "academicYear" to academicYear?.takeIf { it.isNotBlank() }?.take(40),
            "semester" to semester?.takeIf { it.isNotBlank() }?.take(40),
            "subjects" to subjects.map { it.trim() }.filter { it.isNotEmpty() }.take(20),
            "learningGoals" to learningGoals?.takeIf { it.isNotBlank() }?.take(500),
            "preferredStudyDurationMin" to preferredStudyDurationMin.coerceIn(5L, 360L),
            "dailyStudyTargetMin" to dailyStudyTargetMin.coerceIn(5L, 720L),
            "preferredDifficulty" to preferredDifficulty.ifBlank { "Medium" }.take(40),
            "onboardingCompleted" to onboardingCompleted,
            "updatedAt" to FieldValue.serverTimestamp(),
        )
        @Suppress("UNCHECKED_CAST")
        return map.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class StudyDocumentCloud(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "",
    val fileSizeBytes: Long = 0L,
    val pageCount: Long = 0L,
    val chunkCount: Long = 0L,
    val status: String = "READY",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class QuizAttemptCloud(
    @DocumentId val id: String = "",
    val userId: String = "",
    val documentId: String = "",
    val documentTitle: String = "",
    val topic: String = "",
    val difficulty: String = "Medium",
    val totalQuestions: Long = 1L,
    val correctCount: Long = 0L,
    val scorePercent: Long = 0L,
    val weakTopics: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StudyTaskCloud(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val subject: String = "",
    val topic: String = "",
    val targetDateEpochDay: Long = 0L,
    val durationMinutes: Long = 30L,
    val completed: Boolean = false,
    val completedAtEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AchievementCloud(
    @DocumentId val id: String = "",
    val userId: String = "",
    val badgeKey: String = "",
    val title: String = "",
    val unlockedAtEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
)
