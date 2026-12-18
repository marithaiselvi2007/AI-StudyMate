package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.StudyRepository
import com.example.data.ai.QuizQuestionItem
import com.example.data.cloud.AchievementCloud
import com.example.data.local.FlashcardEntity
import com.example.data.local.LocalDocumentEntity
import com.example.data.local.QuizAttemptEntity
import com.example.data.local.StudySessionEntity
import com.example.data.local.StudyTaskEntity
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface QuizSessionState {
    data object Setup : QuizSessionState
    data object Generating : QuizSessionState
    data class InProgress(
        val document: LocalDocumentEntity,
        val topic: String,
        val difficulty: String,
        val questionType: String,
        val questions: List<QuizQuestionItem>,
        val currentIndex: Int,
        val startedAtMs: Long,
        val immediateFeedback: Boolean,
        val showFeedbackForCurrent: Boolean = false,
    ) : QuizSessionState

    data class Completed(
        val attempt: QuizAttemptEntity,
        val questions: List<QuizQuestionItem>,
    ) : QuizSessionState

    data class Error(val message: String) : QuizSessionState
}

class PracticeAnalyticsViewModel(
    private val repository: StudyRepository,
    private val currentUserId: String,
) : ViewModel() {

    val quizAttempts: StateFlow<List<QuizAttemptEntity>> = repository.observeQuizAttempts(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val flashcards: StateFlow<List<FlashcardEntity>> = repository.observeFlashcards(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val studyTasks: StateFlow<List<StudyTaskEntity>> = repository.observeStudyTasks(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val studySessions: StateFlow<List<StudySessionEntity>> = repository.observeStudySessions(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val achievements: StateFlow<List<AchievementCloud>> = repository.observeAchievements(currentUserId)
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(emptyList())
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _quizState = MutableStateFlow<QuizSessionState>(QuizSessionState.Setup)
    val quizState: StateFlow<QuizSessionState> = _quizState.asStateFlow()

    private val _isGeneratingFlashcards = MutableStateFlow(false)
    val isGeneratingFlashcards: StateFlow<Boolean> = _isGeneratingFlashcards.asStateFlow()

    private val _flashcardMessage = MutableStateFlow<String?>(null)
    val flashcardMessage: StateFlow<String?> = _flashcardMessage.asStateFlow()

    private val _aiRecommendations = MutableStateFlow<String?>(null)
    val aiRecommendations: StateFlow<String?> = _aiRecommendations.asStateFlow()

    private val _isLoadingRecommendations = MutableStateFlow(false)
    val isLoadingRecommendations: StateFlow<Boolean> = _isLoadingRecommendations.asStateFlow()

    fun startQuiz(
        document: LocalDocumentEntity,
        topic: String,
        difficulty: String,
        questionType: String,
        count: Int,
        immediateFeedback: Boolean,
    ) {
        viewModelScope.launch {
            _quizState.value = QuizSessionState.Generating
            val res = repository.generateQuiz(currentUserId, document, topic, difficulty, questionType, count)
            res.fold(
                onSuccess = { items ->
                    _quizState.value = QuizSessionState.InProgress(
                        document = document,
                        topic = topic,
                        difficulty = difficulty,
                        questionType = questionType,
                        questions = items,
                        currentIndex = 0,
                        startedAtMs = System.currentTimeMillis(),
                        immediateFeedback = immediateFeedback,
                    )
                },
                onFailure = { e ->
                    _quizState.value = QuizSessionState.Error(e.localizedMessage ?: "Failed to generate quiz.")
                }
            )
        }
    }

    fun submitAnswerForCurrent(answer: String) {
        val state = _quizState.value as? QuizSessionState.InProgress ?: return
        val currentQ = state.questions[state.currentIndex]
        val isCorrect = evaluateAnswer(currentQ, answer)
        val updatedList = state.questions.toMutableList().apply {
            this[state.currentIndex] = currentQ.copy(userAnswer = answer.trim(), isCorrect = isCorrect)
        }

        if (state.immediateFeedback) {
            _quizState.value = state.copy(questions = updatedList, showFeedbackForCurrent = true)
        } else {
            advanceOrFinish(state.copy(questions = updatedList))
        }
    }

    fun nextQuizQuestion() {
        val state = _quizState.value as? QuizSessionState.InProgress ?: return
        advanceOrFinish(state)
    }

    private fun advanceOrFinish(state: QuizSessionState.InProgress) {
        if (state.currentIndex + 1 < state.questions.size) {
            _quizState.value = state.copy(
                currentIndex = state.currentIndex + 1,
                showFeedbackForCurrent = false,
            )
        } else {
            finishQuiz(state)
        }
    }

    private fun finishQuiz(state: QuizSessionState.InProgress) {
        viewModelScope.launch {
            val durationSec = ((System.currentTimeMillis() - state.startedAtMs) / 1000L).toInt().coerceAtLeast(10)
            val res = repository.saveCompletedQuiz(
                userId = currentUserId,
                document = state.document,
                topic = state.topic,
                difficulty = state.difficulty,
                questionType = state.questionType,
                gradedQuestions = state.questions,
                durationSeconds = durationSec,
            )
            res.onSuccess { attempt ->
                _quizState.value = QuizSessionState.Completed(attempt, state.questions)
            }
        }
    }

    fun resetQuiz() {
        _quizState.value = QuizSessionState.Setup
    }

    private fun evaluateAnswer(q: QuizQuestionItem, userAnswer: String): Boolean {
        val normUser = userAnswer.trim().lowercase()
        val normCorrect = q.correctAnswer.trim().lowercase()
        if (normUser.isBlank()) return false
        if (q.questionType == "MCQ") {
            return normUser == normCorrect
        }
        // Short answer: match core keywords or substring
        if (normUser == normCorrect || normUser.contains(normCorrect) || normCorrect.contains(normUser)) {
            return true
        }
        val expectedTokens = normCorrect.split(Regex("\\W+")).filter { it.length >= 3 }.toSet()
        if (expectedTokens.isEmpty()) return false
        val userTokens = normUser.split(Regex("\\W+")).toSet()
        val overlap = expectedTokens.count { it in userTokens }
        return overlap.toDouble() / expectedTokens.size.toDouble() >= 0.5
    }

    // Flashcards
    fun generateFlashcards(document: LocalDocumentEntity, topic: String, count: Int) {
        if (_isGeneratingFlashcards.value) return
        viewModelScope.launch {
            _flashcardMessage.value = null
            _isGeneratingFlashcards.value = true
            val res = repository.generateAndSaveFlashcards(currentUserId, document, topic, count)
            _isGeneratingFlashcards.value = false
            res.fold(
                onSuccess = { created -> _flashcardMessage.value = "Generated $created flashcards from ${document.title}" },
                onFailure = { e -> _flashcardMessage.value = e.localizedMessage ?: "Failed to generate flashcards" }
            )
        }
    }

    fun clearFlashcardMessage() {
        _flashcardMessage.value = null
    }

    fun setFlashcardStatus(cardId: Long, status: String) {
        viewModelScope.launch { repository.updateFlashcardStatus(currentUserId, cardId, status) }
    }

    fun toggleFlashcardFavorite(cardId: Long, currentFav: Boolean) {
        viewModelScope.launch { repository.updateFlashcardFavorite(currentUserId, cardId, !currentFav) }
    }

    // Study Planner
    fun saveStudyTask(
        existingId: String?,
        title: String,
        subject: String,
        topic: String,
        targetDateEpochDay: Long,
        durationMinutes: Int,
        completed: Boolean,
    ) {
        viewModelScope.launch {
            repository.createOrUpdateTask(
                userId = currentUserId,
                existingId = existingId,
                title = title,
                subject = subject,
                topic = topic,
                targetDateEpochDay = targetDateEpochDay,
                durationMinutes = durationMinutes,
                completed = completed,
            )
        }
    }

    fun toggleTaskCompleted(task: StudyTaskEntity) {
        viewModelScope.launch {
            repository.createOrUpdateTask(
                userId = currentUserId,
                existingId = task.id,
                title = task.title,
                subject = task.subject,
                topic = task.topic,
                targetDateEpochDay = task.targetDateEpochDay,
                durationMinutes = task.durationMinutes,
                completed = !task.completed,
            )
        }
    }

    fun deleteStudyTask(taskId: String) {
        viewModelScope.launch { repository.deleteTask(currentUserId, taskId) }
    }

    fun logCustomStudySession(subject: String, topic: String, minutes: Int) {
        viewModelScope.launch {
            repository.logStudyActivity(currentUserId, subject, topic, minutes, "PLANNER_TASK")
            repository.evaluateAndUnlockAchievements(currentUserId)
        }
    }

    // AI Recommendations
    fun refreshAiRecommendations(documents: List<LocalDocumentEntity>) {
        if (_isLoadingRecommendations.value) return
        viewModelScope.launch {
            _isLoadingRecommendations.value = true
            try {
                val attempts = quizAttempts.value
                val sessions = studySessions.value
                val avgScore = if (attempts.isEmpty()) 0 else attempts.map { it.scorePercent }.average().toInt()
                val weak = attempts.flatMap { it.weakTopicsCsv.split("|") }
                    .map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(6)
                val strong = attempts.filter { it.scorePercent >= 75 }
                    .map { it.topic }.filter { it.isNotBlank() }.distinct().take(6)
                val totalMin = sessions.sumOf { it.durationMinutes }
                val rec = repository.gemini.generateLearningRecommendations(
                    weakTopics = weak,
                    strongTopics = strong,
                    averageScore = avgScore,
                    documentTitles = documents.map { it.title },
                    studyMinutesTotal = totalMin,
                )
                _aiRecommendations.value = rec
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _aiRecommendations.value = "Unable to load AI coaching right now: ${e.localizedMessage ?: "Try again later"}"
            } finally {
                _isLoadingRecommendations.value = false
            }
        }
    }
}
