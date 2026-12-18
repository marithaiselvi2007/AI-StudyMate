package com.example.data

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.core.PreferencesStore
import com.example.data.ai.GeminiStudyService
import com.example.data.ai.GroundedChatResponse
import com.example.data.ai.GroundedSummaryResponse
import com.example.data.ai.QuizQuestionItem
import com.example.data.ai.SourceCitation
import com.example.data.cloud.AchievementCloud
import com.example.data.cloud.FirestoreRepository
import com.example.data.cloud.UserProfile
import com.example.data.local.ChatConversationEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.DocumentChunkEntity
import com.example.data.local.FlashcardEntity
import com.example.data.local.LocalDocumentEntity
import com.example.data.local.QuizAttemptEntity
import com.example.data.local.StudyDao
import com.example.data.local.StudyDatabase
import com.example.data.local.StudySessionEntity
import com.example.data.local.StudyTaskEntity
import com.example.data.local.SummaryNoteEntity
import com.example.data.pdf.PdfExtractionOutcome
import com.example.data.pdf.PdfProcessor
import com.example.data.rag.LocalRetriever
import com.example.data.remote.BackendActivityRequest
import com.example.data.remote.BackendChatRequest
import com.example.data.remote.BackendFlashcardGenerateRequest
import com.example.data.remote.BackendQuizGenerateRequest
import com.example.data.remote.BackendQuizQuestionDto
import com.example.data.remote.BackendQuizSubmitRequest
import com.example.data.remote.BackendSummaryRequest
import com.example.data.remote.StudyMateBackendClient
import com.google.firebase.Firebase
import com.google.firebase.storage.storage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class AchievementDef(
    val key: String,
    val title: String,
    val description: String,
    val targetLabel: String,
)

object AchievementCatalog {
    val all = listOf(
        AchievementDef("first_pdf", "First Material", "Upload and process your first study PDF", "1 PDF"),
        AchievementDef("first_summary", "Concept Explorer", "Generate your first grounded AI summary", "1 Summary"),
        AchievementDef("first_quiz", "Quiz Starter", "Complete your first practice quiz", "1 Quiz"),
        AchievementDef("sharp_scholar", "Sharp Scholar", "Score 80% or higher on a quiz", "80%+ Score"),
        AchievementDef("flashcard_master", "Memory Builder", "Mark 10 flashcards as Understood", "10 Cards"),
        AchievementDef("goal_crusher", "Goal Crusher", "Complete a study planner task", "1 Task"),
        AchievementDef("dedicated_hour", "Focused Hour", "Log 60+ minutes of study time", "60 Mins"),
        AchievementDef("streak_3", "3-Day Streak", "Study for 3 consecutive days", "3 Days"),
    )
}

class StudyRepository(
    private val context: Context,
    private val dao: StudyDao,
    val firestore: FirestoreRepository,
    val preferencesStore: PreferencesStore,
    val pdfProcessor: PdfProcessor,
    val gemini: GeminiStudyService,
    val backendClient: StudyMateBackendClient = StudyMateBackendClient(),
) {
    companion object {
        fun create(context: Context): StudyRepository {
            val appCtx = context.applicationContext
            val db = StudyDatabase.getInstance(appCtx)
            val gemini = GeminiStudyService()
            return StudyRepository(
                context = appCtx,
                dao = db.studyDao(),
                firestore = FirestoreRepository(appCtx),
                preferencesStore = PreferencesStore(appCtx),
                pdfProcessor = PdfProcessor(appCtx, gemini),
                gemini = gemini,
                backendClient = StudyMateBackendClient(),
            )
        }
    }

    private suspend fun backendUrl(): String = preferencesStore.preferencesFlow.first().backendBaseUrl

    fun todayEpochDay(): Long = System.currentTimeMillis() / 86_400_000L

    // Streams
    fun observeUserProfile(userId: String): Flow<UserProfile?> = firestore.observeUserProfile(userId)
    fun observeAchievements(userId: String): Flow<List<AchievementCloud>> = firestore.observeAchievements(userId)
    fun observeDocuments(userId: String): Flow<List<LocalDocumentEntity>> = dao.observeDocuments(userId)
    fun observeConversations(userId: String): Flow<List<ChatConversationEntity>> = dao.observeConversations(userId)
    fun observeChatMessages(userId: String): Flow<List<ChatMessageEntity>> = dao.observeChatMessages(userId)
    fun observeChatMessagesForConversation(userId: String, conversationId: String): Flow<List<ChatMessageEntity>> =
        dao.observeChatMessagesForConversation(userId, conversationId)
    fun observeSummaries(userId: String): Flow<List<SummaryNoteEntity>> = dao.observeSummaries(userId)
    fun observeQuizAttempts(userId: String): Flow<List<QuizAttemptEntity>> = dao.observeQuizAttempts(userId)
    fun observeFlashcards(userId: String): Flow<List<FlashcardEntity>> = dao.observeFlashcards(userId)
    fun observeStudyTasks(userId: String): Flow<List<StudyTaskEntity>> = dao.observeStudyTasks(userId)
    fun observeStudySessions(userId: String): Flow<List<StudySessionEntity>> = dao.observeStudySessions(userId)

    suspend fun getChunks(userId: String, documentId: String?): List<DocumentChunkEntity> =
        if (documentId.isNullOrBlank()) dao.getAllChunksForUser(userId)
        else dao.getChunksForDocument(userId, documentId)

    suspend fun saveCustomAvatarLocally(uri: Uri, userId: String): String = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "avatars").apply { mkdirs() }
        val file = File(dir, "avatar_$userId.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(file).use { output -> input.copyTo(output) }
        }
        preferencesStore.setLocalAvatarPath(file.absolutePath)
        file.absolutePath
    }

    suspend fun uploadProfileImage(uri: Uri, userId: String): Result<String> {
        return try {
            val localPath = saveCustomAvatarLocally(uri, userId)
            val bytes = withContext(Dispatchers.IO) { File(localPath).readBytes() }
            if (bytes.isEmpty()) {
                return Result.failure(IllegalStateException("Selected image could not be read."))
            }
            val ref = Firebase.storage.reference.child("users/$userId/profile_avatar.jpg")
            ref.putBytes(bytes).await()
            val downloadUrl = ref.downloadUrl.await().toString()
            firestore.updatePhotoUrl(downloadUrl)
            Result.success(downloadUrl)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("StudyRepository", "Firebase Storage avatar upload failed", e)
            Result.failure(
                IllegalStateException(
                    "Saved preview locally, but cloud upload failed: ${e.localizedMessage ?: "Check Firebase Storage rules/network."}"
                )
            )
        }
    }

    suspend fun removeProfileImage(userId: String): Result<Unit> {
        return try {
            preferencesStore.setLocalAvatarPath("")
            withContext(Dispatchers.IO) {
                File(File(context.filesDir, "avatars"), "avatar_$userId.jpg").delete()
            }
            runCatching {
                Firebase.storage.reference.child("users/$userId/profile_avatar.jpg").delete().await()
            }
            firestore.updatePhotoUrl("")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // PDF Upload & Processing
    suspend fun processAndSavePdf(
        userId: String,
        uri: Uri,
        subject: String,
        onProgress: (Float, String) -> Unit,
    ): Result<LocalDocumentEntity> {
        val docId = "doc_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val displayName = pdfProcessor.resolveDisplayName(uri)
        val cleanSubject = subject.trim().ifBlank { "General" }

        val placeholder = LocalDocumentEntity(
            id = docId,
            userId = userId,
            title = displayName,
            subject = cleanSubject,
            filePath = "",
            fileSizeBytes = 0L,
            pageCount = 0,
            chunkCount = 0,
            status = "PROCESSING",
        )
        dao.upsertDocument(placeholder)

        return when (val outcome = pdfProcessor.processPdfUri(uri, userId, docId, displayName, onProgress)) {
            is PdfExtractionOutcome.Success -> {
                val ready = placeholder.copy(
                    filePath = outcome.filePath,
                    fileSizeBytes = outcome.fileSizeBytes,
                    pageCount = outcome.pageCount,
                    chunkCount = outcome.chunks.size,
                    status = "READY",
                    errorMessage = if (outcome.usedOcr) "Processed using AI OCR" else "",
                )
                dao.upsertDocument(ready)
                dao.insertChunks(outcome.chunks)
                runCatching {
                    val file = File(outcome.filePath)
                    if (file.exists()) {
                        backendClient.uploadPdfIfReachable(
                            baseUrl = backendUrl(),
                            userId = userId,
                            subject = cleanSubject,
                            docId = docId,
                            pdfFile = file,
                            displayName = displayName,
                        )
                    }
                }
                firestore.upsertDocumentMetadata(
                    docId = docId,
                    title = displayName,
                    subject = cleanSubject,
                    fileSizeBytes = outcome.fileSizeBytes,
                    pageCount = outcome.pageCount,
                    chunkCount = outcome.chunks.size,
                    status = "READY",
                )
                preferencesStore.setLastOpenedDocId(docId)
                logStudyActivity(userId, cleanSubject, displayName, 5, "PDF_READ")
                evaluateAndUnlockAchievements(userId)
                Result.success(ready)
            }

            is PdfExtractionOutcome.PasswordProtected -> {
                dao.deleteDocument(userId, docId)
                Result.failure(IllegalStateException(outcome.message))
            }

            is PdfExtractionOutcome.EmptyOrUnreadable -> {
                dao.deleteDocument(userId, docId)
                Result.failure(IllegalStateException(outcome.message))
            }

            is PdfExtractionOutcome.Failed -> {
                dao.deleteDocument(userId, docId)
                Result.failure(IllegalStateException(outcome.message))
            }
        }
    }

    suspend fun deleteDocument(userId: String, doc: LocalDocumentEntity): Result<Unit> {
        if (doc.filePath.isNotBlank()) {
            runCatching { File(doc.filePath).delete() }
        }
        runCatching {
            backendClient.createApi(backendUrl()).deleteDocument(doc.id, userId)
        }
        dao.deleteChunksForDocument(userId, doc.id)
        dao.deleteFlashcardsForDocument(userId, doc.id)
        dao.deleteDocument(userId, doc.id)
        return firestore.deleteDocumentMetadata(doc.id)
    }

    // Per-Conversation Subject-Aware & Source-Backed RAG Chat
    suspend fun createConversation(userId: String, subject: String): ChatConversationEntity {
        val cleanSubject = subject.trim()
        val conv = ChatConversationEntity(
            id = "conv_${UUID.randomUUID().toString().replace("-", "").take(16)}",
            userId = userId,
            subject = cleanSubject,
            title = if (cleanSubject.isBlank()) "New Study Chat" else cleanSubject,
        )
        dao.upsertConversation(conv)
        return conv
    }

    suspend fun updateConversationSubject(userId: String, conversationId: String, newSubject: String) {
        val cleanSubject = newSubject.trim()
        if (cleanSubject.isBlank()) return
        val existing = dao.getConversationById(userId, conversationId)
        val now = System.currentTimeMillis()
        val updated = existing?.copy(
            subject = cleanSubject,
            title = cleanSubject,
            updatedAtMs = now,
        ) ?: ChatConversationEntity(
            id = conversationId,
            userId = userId,
            subject = cleanSubject,
            title = cleanSubject,
            createdAtMs = now,
            updatedAtMs = now,
        )
        dao.upsertConversation(updated)
    }

    suspend fun deleteConversation(userId: String, conversationId: String) {
        dao.deleteMessagesForConversation(userId, conversationId)
        dao.deleteConversation(userId, conversationId)
    }

    suspend fun askGroundedQuestion(
        userId: String,
        question: String,
        conversationId: String,
        activeSubject: String,
        documentFilterId: String?,
        preferredLanguage: String,
    ): Result<GroundedChatResponse> {
        return try {
            val cleanSubject = activeSubject.trim()
            val now = System.currentTimeMillis()
            val existingConv = dao.getConversationById(userId, conversationId)
            val convTitle = cleanSubject.ifBlank { existingConv?.title ?: "Study Chat" }
            dao.upsertConversation(
                existingConv?.copy(
                    subject = cleanSubject.ifBlank { existingConv.subject },
                    title = convTitle,
                    updatedAtMs = now,
                ) ?: ChatConversationEntity(
                    id = conversationId,
                    userId = userId,
                    subject = cleanSubject,
                    title = convTitle,
                    createdAtMs = now,
                    updatedAtMs = now,
                )
            )

            val allDocs = dao.observeDocuments(userId).first().filter { it.status == "READY" }
            val candidateChunks = when {
                !documentFilterId.isNullOrBlank() -> dao.getChunksForDocument(userId, documentFilterId)
                cleanSubject.isNotBlank() -> {
                    val subjectMatchedDocIds = allDocs.filter { doc ->
                        doc.subject.equals(cleanSubject, ignoreCase = true) ||
                            doc.title.contains(cleanSubject, ignoreCase = true)
                    }.map { it.id }.toSet()
                    val allChunks = dao.getAllChunksForUser(userId)
                    if (subjectMatchedDocIds.isNotEmpty()) {
                        allChunks.filter { it.documentId in subjectMatchedDocIds }
                    } else {
                        allChunks
                    }
                }
                else -> dao.getAllChunksForUser(userId)
            }

            val retrieved = if (candidateChunks.isNotEmpty()) {
                LocalRetriever.retrieveRelevantChunks(question, candidateChunks, topK = 8)
            } else {
                emptyList()
            }
            val strictPdfOnly = !documentFilterId.isNullOrBlank() ||
                (cleanSubject.isBlank() && candidateChunks.isNotEmpty())

            val recent = dao.getChatMessagesForConversation(userId, conversationId)
                .takeLast(6)
                .map { it.role to it.message }

            dao.insertChatMessage(
                ChatMessageEntity(
                    userId = userId,
                    conversationId = conversationId,
                    subject = cleanSubject,
                    documentFilterId = documentFilterId.orEmpty(),
                    role = "user",
                    message = question,
                )
            )

            val remoteChat = runCatching {
                val res = backendClient.createApi(backendUrl()).askChat(
                    BackendChatRequest(
                        userId = userId,
                        conversationId = conversationId,
                        subject = cleanSubject,
                        question = question,
                        documentId = documentFilterId,
                        preferredLanguage = preferredLanguage,
                    )
                )
                GroundedChatResponse(
                    answer = res.answer,
                    supported = res.supported,
                    citations = res.citations.map {
                        SourceCitation(it.documentName, it.pageNumber, it.supportingQuote)
                    },
                    suggestedSwitchSubject = res.suggestedSwitchSubject.takeIf { it.isNotBlank() },
                )
            }.getOrNull()

            val response = remoteChat ?: gemini.answerQuestionGrounded(
                question = question,
                retrievedChunks = retrieved,
                recentHistory = recent,
                preferredLanguage = preferredLanguage,
                activeSubject = cleanSubject,
                strictPdfOnly = strictPdfOnly,
            )

            val citationsJson = JSONArray().apply {
                response.citations.forEach { c ->
                    put(JSONObject().apply {
                        put("documentName", c.documentName)
                        put("pageNumber", c.pageNumber)
                        put("supportingQuote", c.supportingQuote)
                    })
                }
            }.toString()

            dao.insertChatMessage(
                ChatMessageEntity(
                    userId = userId,
                    conversationId = conversationId,
                    subject = cleanSubject,
                    documentFilterId = documentFilterId.orEmpty(),
                    role = "model",
                    message = response.answer,
                    supported = response.supported,
                    citationsJson = citationsJson,
                    suggestedSwitchSubject = response.suggestedSwitchSubject.orEmpty(),
                )
            )

            logStudyActivity(userId, cleanSubject.ifBlank { "AI Chat" }, question.take(40), 3, "AI_CHAT")
            evaluateAndUnlockAchievements(userId)
            Result.success(response)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("StudyRepository", "RAG chat failed", e)
            Result.failure(e)
        }
    }

    suspend fun clearChatHistory(userId: String) {
        dao.clearChatHistory(userId)
        dao.clearAllConversations(userId)
    }

    // Summaries & Explanations
    suspend fun generateAndSaveSummary(
        userId: String,
        document: LocalDocumentEntity,
        topic: String,
        mode: String,
        difficulty: String,
        length: String,
        preferredLanguage: String,
    ): Result<GroundedSummaryResponse> {
        return try {
            val docChunks = dao.getChunksForDocument(userId, document.id)
            val relevant = if (topic.isBlank()) {
                LocalRetriever.sampleBroadly(docChunks, 10)
            } else {
                LocalRetriever.retrieveRelevantChunks(topic, docChunks, topK = 10)
            }
            val remoteSummary = runCatching {
                val res = backendClient.createApi(backendUrl()).generateSummary(
                    BackendSummaryRequest(
                        userId = userId,
                        documentId = document.id,
                        topic = topic,
                        mode = mode,
                        difficulty = difficulty,
                        length = length,
                        preferredLanguage = preferredLanguage,
                    )
                )
                GroundedSummaryResponse(
                    title = res.title,
                    content = res.content,
                    citations = res.citations.map {
                        SourceCitation(it.documentName, it.pageNumber, it.supportingQuote)
                    },
                )
            }.getOrNull()

            val result = remoteSummary ?: gemini.generateSummaryOrExplanation(
                documentTitle = document.title,
                topic = topic,
                mode = mode,
                difficulty = difficulty,
                length = length,
                retrievedChunks = relevant,
                preferredLanguage = preferredLanguage,
            )

            val citationsJson = JSONArray().apply {
                result.citations.forEach { c ->
                    put(JSONObject().apply {
                        put("documentName", c.documentName)
                        put("pageNumber", c.pageNumber)
                        put("supportingQuote", c.supportingQuote)
                    })
                }
            }.toString()

            dao.insertSummary(
                SummaryNoteEntity(
                    userId = userId,
                    documentId = document.id,
                    documentTitle = document.title,
                    topic = topic.ifBlank { "Full Document" },
                    mode = mode,
                    difficulty = difficulty,
                    length = length,
                    content = "${result.title}\n\n${result.content}",
                    citationsJson = citationsJson,
                )
            )
            logStudyActivity(userId, document.subject, topic.ifBlank { document.title }, 5, "SUMMARY")
            evaluateAndUnlockAchievements(userId)
            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteSummary(userId: String, id: Long) = dao.deleteSummary(userId, id)

    // Quizzes
    suspend fun generateQuiz(
        userId: String,
        document: LocalDocumentEntity,
        topic: String,
        difficulty: String,
        questionType: String,
        count: Int,
    ): Result<List<QuizQuestionItem>> {
        return try {
            val docChunks = dao.getChunksForDocument(userId, document.id)
            val relevant = if (topic.isBlank()) {
                LocalRetriever.sampleBroadly(docChunks, 10)
            } else {
                LocalRetriever.retrieveRelevantChunks(topic, docChunks, topK = 10)
            }
            if (relevant.isEmpty()) {
                return Result.failure(IllegalStateException("No extracted text found for this document."))
            }
            val remoteQuestions = runCatching {
                backendClient.createApi(backendUrl()).generateQuiz(
                    BackendQuizGenerateRequest(
                        userId = userId,
                        documentId = document.id,
                        topic = topic,
                        difficulty = difficulty,
                        questionType = questionType,
                        count = count,
                    )
                ).questions.map { q ->
                    QuizQuestionItem(
                        question = q.question,
                        questionType = q.questionType,
                        options = q.options,
                        correctAnswer = q.correctAnswer,
                        explanation = q.explanation,
                        topicTag = q.topicTag.ifBlank { topic.ifBlank { "General" } },
                        sourceDocument = q.sourceDocument.ifBlank { document.title },
                        sourcePage = q.sourcePage.coerceAtLeast(1),
                    )
                }.filter { it.question.isNotBlank() && it.correctAnswer.isNotBlank() }
            }.getOrNull()?.takeIf { it.isNotEmpty() }

            val questions = remoteQuestions ?: gemini.generateQuizQuestions(
                documentTitle = document.title,
                topic = topic,
                difficulty = difficulty,
                questionType = questionType,
                count = count,
                retrievedChunks = relevant,
            )
            if (questions.isEmpty()) {
                return Result.failure(IllegalStateException("Could not generate questions from this excerpt."))
            }
            Result.success(questions)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveCompletedQuiz(
        userId: String,
        document: LocalDocumentEntity,
        topic: String,
        difficulty: String,
        questionType: String,
        gradedQuestions: List<QuizQuestionItem>,
        durationSeconds: Int,
    ): Result<QuizAttemptEntity> {
        val attemptId = "quiz_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val correctCount = gradedQuestions.count { it.isCorrect }
        val total = gradedQuestions.size.coerceAtLeast(1)
        val scorePercent = ((correctCount * 100.0) / total).toInt().coerceIn(0, 100)
        val weakTopics = gradedQuestions
            .filter { !it.isCorrect }
            .map { it.topicTag.ifBlank { topic.ifBlank { document.subject } } }
            .distinct()

        val questionsJson = JSONArray().apply {
            gradedQuestions.forEach { q ->
                put(JSONObject().apply {
                    put("question", q.question)
                    put("questionType", q.questionType)
                    put("options", JSONArray(q.options))
                    put("correctAnswer", q.correctAnswer)
                    put("userAnswer", q.userAnswer)
                    put("isCorrect", q.isCorrect)
                    put("explanation", q.explanation)
                    put("topicTag", q.topicTag)
                    put("sourceDocument", q.sourceDocument)
                    put("sourcePage", q.sourcePage)
                })
            }
        }.toString()

        val entity = QuizAttemptEntity(
            id = attemptId,
            userId = userId,
            documentId = document.id,
            documentTitle = document.title,
            topic = topic.ifBlank { document.subject },
            difficulty = difficulty,
            questionType = questionType,
            totalQuestions = total,
            correctCount = correctCount,
            scorePercent = scorePercent,
            questionsJson = questionsJson,
            weakTopicsCsv = weakTopics.joinToString("|"),
            durationSeconds = durationSeconds,
        )
        dao.insertQuizAttempt(entity)
        firestore.saveQuizAttempt(
            attemptId = attemptId,
            documentId = document.id,
            documentTitle = document.title,
            topic = entity.topic,
            difficulty = difficulty,
            totalQuestions = total,
            correctCount = correctCount,
            scorePercent = scorePercent,
            weakTopics = weakTopics,
        )
        val studyMins = (durationSeconds / 60).coerceAtLeast(3)
        runCatching {
            backendClient.createApi(backendUrl()).submitQuiz(
                BackendQuizSubmitRequest(
                    userId = userId,
                    documentId = document.id,
                    documentTitle = document.title,
                    topic = entity.topic,
                    difficulty = difficulty,
                    questionType = questionType,
                    questions = gradedQuestions.map { q ->
                        BackendQuizQuestionDto(
                            question = q.question,
                            questionType = q.questionType,
                            options = q.options,
                            correctAnswer = q.correctAnswer,
                            explanation = q.explanation,
                            topicTag = q.topicTag,
                            sourceDocument = q.sourceDocument,
                            sourcePage = q.sourcePage,
                            userAnswer = q.userAnswer,
                        )
                    },
                    durationSeconds = durationSeconds,
                )
            )
        }
        logStudyActivity(userId, document.subject, entity.topic, studyMins, "QUIZ")
        evaluateAndUnlockAchievements(userId)
        return Result.success(entity)
    }

    // Flashcards
    suspend fun generateAndSaveFlashcards(
        userId: String,
        document: LocalDocumentEntity,
        topic: String,
        count: Int,
    ): Result<Int> {
        return try {
            val docChunks = dao.getChunksForDocument(userId, document.id)
            val relevant = if (topic.isBlank()) {
                LocalRetriever.sampleBroadly(docChunks, 10)
            } else {
                LocalRetriever.retrieveRelevantChunks(topic, docChunks, topK = 10)
            }
            val remoteCards = runCatching {
                backendClient.createApi(backendUrl()).generateFlashcards(
                    BackendFlashcardGenerateRequest(
                        userId = userId,
                        documentId = document.id,
                        topic = topic,
                        count = count,
                    )
                ).flashcards.map { c ->
                    com.example.data.ai.GeneratedFlashcard(
                        question = c.question,
                        answer = c.answer,
                        topic = c.topic.ifBlank { topic.ifBlank { "Key Concept" } },
                        sourcePage = c.sourcePage.coerceAtLeast(1),
                    )
                }
            }.getOrNull()?.takeIf { it.isNotEmpty() }

            val generated = remoteCards ?: gemini.generateFlashcards(document.title, topic, count, relevant)
            val entities = generated.map { g ->
                FlashcardEntity(
                    userId = userId,
                    documentId = document.id,
                    documentTitle = document.title,
                    topic = g.topic,
                    question = g.question,
                    answer = g.answer,
                    sourcePage = g.sourcePage,
                )
            }
            dao.insertFlashcards(entities)
            logStudyActivity(userId, document.subject, topic.ifBlank { document.title }, 4, "FLASHCARDS")
            evaluateAndUnlockAchievements(userId)
            Result.success(entities.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateFlashcardStatus(userId: String, cardId: Long, status: String) {
        dao.updateFlashcardStatus(userId, cardId, status)
        evaluateAndUnlockAchievements(userId)
    }

    suspend fun updateFlashcardFavorite(userId: String, cardId: Long, favorite: Boolean) {
        dao.updateFlashcardFavorite(userId, cardId, favorite)
    }

    // Study Planner
    suspend fun createOrUpdateTask(
        userId: String,
        existingId: String?,
        title: String,
        subject: String,
        topic: String,
        targetDateEpochDay: Long,
        durationMinutes: Int,
        completed: Boolean,
    ): Result<Unit> {
        val taskId = existingId ?: "task_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val completedAt = if (completed) System.currentTimeMillis() else 0L
        val entity = StudyTaskEntity(
            id = taskId,
            userId = userId,
            title = title.trim(),
            subject = subject.trim().ifBlank { "General" },
            topic = topic.trim(),
            targetDateEpochDay = targetDateEpochDay,
            durationMinutes = durationMinutes.coerceIn(5, 600),
            completed = completed,
            completedAtMs = completedAt,
        )
        dao.upsertStudyTask(entity)
        val res = firestore.upsertStudyTask(
            taskId = taskId,
            title = entity.title,
            subject = entity.subject,
            topic = entity.topic,
            targetDateEpochDay = targetDateEpochDay,
            durationMinutes = entity.durationMinutes,
            completed = completed,
            completedAtEpochMs = completedAt,
        )
        if (completed) {
            logStudyActivity(userId, entity.subject, entity.topic.ifBlank { entity.title }, entity.durationMinutes, "PLANNER_TASK")
        }
        evaluateAndUnlockAchievements(userId)
        return res
    }

    suspend fun deleteTask(userId: String, taskId: String): Result<Unit> {
        dao.deleteStudyTask(userId, taskId)
        return firestore.deleteStudyTask(taskId)
    }

    suspend fun logStudyActivity(
        userId: String,
        subject: String,
        topic: String,
        durationMinutes: Int,
        activityType: String,
    ) {
        val today = todayEpochDay()
        dao.insertStudySession(
            StudySessionEntity(
                userId = userId,
                subject = subject,
                topic = topic,
                durationMinutes = durationMinutes.coerceAtLeast(1),
                activityType = activityType,
                epochDay = today,
            )
        )

        val sessions = dao.observeStudySessions(userId).first()
        val totalMinutes = sessions.sumOf { it.durationMinutes }.toLong()
        val distinctDays = sessions.map { it.epochDay }.distinct().sortedDescending()
        var streak = 0L
        var expected = today
        for (day in distinctDays) {
            if (day == expected || (streak == 0L && day == today - 1)) {
                streak++
                expected = day - 1
            } else if (day < expected) {
                break
            }
        }
        runCatching {
            backendClient.createApi(backendUrl()).logActivity(
                BackendActivityRequest(
                    userId = userId,
                    subject = subject,
                    topic = topic,
                    durationMinutes = durationMinutes.coerceAtLeast(1),
                    activityType = activityType,
                )
            )
        }
        firestore.updateStudyStats(totalMinutes, streak, today)
    }

    suspend fun evaluateAndUnlockAchievements(userId: String) {
        try {
            val docs = dao.observeDocuments(userId).first()
            val summaries = dao.observeSummaries(userId).first()
            val quizzes = dao.observeQuizAttempts(userId).first()
            val flashcards = dao.observeFlashcards(userId).first()
            val tasks = dao.observeStudyTasks(userId).first()
            val sessions = dao.observeStudySessions(userId).first()

            val totalMinutes = sessions.sumOf { it.durationMinutes }
            val distinctDays = sessions.map { it.epochDay }.distinct().sortedDescending()
            val today = todayEpochDay()
            var streak = 0
            var expected = today
            for (day in distinctDays) {
                if (day == expected || (streak == 0 && day == today - 1)) {
                    streak++
                    expected = day - 1
                } else if (day < expected) break
            }

            if (docs.any { it.status == "READY" }) {
                firestore.unlockAchievement("first_pdf", "First Material")
            }
            if (summaries.isNotEmpty()) {
                firestore.unlockAchievement("first_summary", "Concept Explorer")
            }
            if (quizzes.isNotEmpty()) {
                firestore.unlockAchievement("first_quiz", "Quiz Starter")
            }
            if (quizzes.any { it.scorePercent >= 80 }) {
                firestore.unlockAchievement("sharp_scholar", "Sharp Scholar")
            }
            if (flashcards.count { it.masteryStatus == "UNDERSTOOD" } >= 10) {
                firestore.unlockAchievement("flashcard_master", "Memory Builder")
            }
            if (tasks.any { it.completed }) {
                firestore.unlockAchievement("goal_crusher", "Goal Crusher")
            }
            if (totalMinutes >= 60) {
                firestore.unlockAchievement("dedicated_hour", "Focused Hour")
            }
            if (streak >= 3) {
                firestore.unlockAchievement("streak_3", "3-Day Streak")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("StudyRepository", "Achievement check skipped", e)
        }
    }

    suspend fun clearAllLearningData(userId: String) {
        dao.clearChatHistory(userId)
        dao.clearSummaries(userId)
        dao.clearQuizAttempts(userId)
        dao.clearFlashcards(userId)
    }
}
