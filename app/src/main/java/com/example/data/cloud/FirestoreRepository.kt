package com.example.data.cloud

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        if (userId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureUserProfileExists(
        userId: String,
        displayName: String,
        email: String,
        photoUrl: String?,
    ): Result<UserProfile> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (existing != null) {
                    return Result.success(existing)
                }
            }
            val initial = UserProfile(
                userId = uid,
                fullName = displayName.ifBlank { "Student" }.take(120),
                email = email.take(200),
                photoUrl = photoUrl,
                onboardingCompleted = false,
            )
            docRef.set(initial.toCreateMap()).await()
            Result.success(initial.copy(id = uid))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveUserProfile(profile: UserProfile): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(profile.copy(userId = uid).toProfileUpdateMap()).await()
            } else {
                docRef.set(profile.copy(userId = uid).toCreateMap()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updatePhotoUrl(photoUrl: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "photoUrl" to photoUrl.take(500),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStudyStats(
        totalStudyMinutes: Long,
        currentStreakDays: Long,
        lastStudyEpochDay: Long,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "totalStudyMinutes" to totalStudyMinutes.coerceIn(0L, 1_000_000L),
                    "currentStreakDays" to currentStreakDays.coerceIn(0L, 10_000L),
                    "lastStudyEpochDay" to lastStudyEpochDay.coerceAtLeast(0L),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // Documents
    suspend fun upsertDocumentMetadata(
        docId: String,
        title: String,
        subject: String,
        fileSizeBytes: Long,
        pageCount: Int,
        chunkCount: Int,
        status: String,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val safeId = docId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val path = "users/$uid/documents/$safeId"
        return try {
            val docRef = db.collection("users").document(uid).collection("documents").document(safeId)
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "title" to title.trim().ifEmpty { "Study Document" }.take(200),
                        "subject" to subject.trim().take(100),
                        "pageCount" to pageCount.toLong().coerceIn(0L, 5000L),
                        "chunkCount" to chunkCount.toLong().coerceIn(0L, 50000L),
                        "status" to status,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to title.trim().ifEmpty { "Study Document" }.take(200),
                        "subject" to subject.trim().take(100),
                        "fileSizeBytes" to fileSizeBytes.coerceAtLeast(0L),
                        "pageCount" to pageCount.toLong().coerceIn(0L, 5000L),
                        "chunkCount" to chunkCount.toLong().coerceIn(0L, 50000L),
                        "status" to status,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDocumentMetadata(docId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val safeId = docId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val path = "users/$uid/documents/$safeId"
        return try {
            db.collection("users").document(uid).collection("documents").document(safeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // Quiz Attempts
    suspend fun saveQuizAttempt(
        attemptId: String,
        documentId: String,
        documentTitle: String,
        topic: String,
        difficulty: String,
        totalQuestions: Int,
        correctCount: Int,
        scorePercent: Int,
        weakTopics: List<String>,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val safeId = attemptId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val path = "users/$uid/quiz_attempts/$safeId"
        return try {
            val payload = mapOf(
                "userId" to uid,
                "documentId" to documentId.take(128),
                "documentTitle" to documentTitle.ifBlank { "Study Material" }.take(200),
                "topic" to topic.take(120),
                "difficulty" to difficulty.ifBlank { "Medium" }.take(40),
                "totalQuestions" to totalQuestions.toLong().coerceIn(1L, 50L),
                "correctCount" to correctCount.toLong().coerceIn(0L, 50L),
                "scorePercent" to scorePercent.toLong().coerceIn(0L, 100L),
                "weakTopics" to weakTopics.map { it.trim() }.filter { it.isNotEmpty() }.take(20),
                "createdAt" to FieldValue.serverTimestamp(),
            )
            db.collection("users").document(uid).collection("quiz_attempts").document(safeId)
                .set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // Study Tasks
    suspend fun upsertStudyTask(
        taskId: String,
        title: String,
        subject: String,
        topic: String,
        targetDateEpochDay: Long,
        durationMinutes: Int,
        completed: Boolean,
        completedAtEpochMs: Long,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val safeId = taskId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val path = "users/$uid/study_tasks/$safeId"
        return try {
            val docRef = db.collection("users").document(uid).collection("study_tasks").document(safeId)
            val snap = docRef.get().await()
            if (snap.exists()) {
                docRef.update(
                    mapOf(
                        "title" to title.trim().ifEmpty { "Study Session" }.take(160),
                        "subject" to subject.trim().take(100),
                        "topic" to topic.trim().take(120),
                        "targetDateEpochDay" to targetDateEpochDay.coerceAtLeast(0L),
                        "durationMinutes" to durationMinutes.toLong().coerceIn(5L, 600L),
                        "completed" to completed,
                        "completedAtEpochMs" to completedAtEpochMs.coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to title.trim().ifEmpty { "Study Session" }.take(160),
                        "subject" to subject.trim().take(100),
                        "topic" to topic.trim().take(120),
                        "targetDateEpochDay" to targetDateEpochDay.coerceAtLeast(0L),
                        "durationMinutes" to durationMinutes.toLong().coerceIn(5L, 600L),
                        "completed" to completed,
                        "completedAtEpochMs" to completedAtEpochMs.coerceAtLeast(0L),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStudyTask(taskId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val safeId = taskId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        val path = "users/$uid/study_tasks/$safeId"
        return try {
            db.collection("users").document(uid).collection("study_tasks").document(safeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // Achievements
    fun observeAchievements(userId: String): Flow<List<AchievementCloud>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/achievements"
        emitAll(
            db.collection("users").document(userId).collection("achievements")
                .snapshots()
                .map { snap -> snap.toObjects(AchievementCloud::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun unlockAchievement(badgeKey: String, title: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not authenticated"))
        val safeKey = badgeKey.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(60)
        val path = "users/$uid/achievements/$safeKey"
        return try {
            val docRef = db.collection("users").document(uid).collection("achievements").document(safeKey)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "badgeKey" to safeKey,
                        "title" to title.take(100),
                        "unlockedAtEpochMs" to System.currentTimeMillis(),
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
