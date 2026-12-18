package com.example.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.StudyRepository
import com.example.data.local.ChatConversationEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.DocumentChunkEntity
import com.example.data.local.LocalDocumentEntity
import com.example.data.local.SummaryNoteEntity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PdfUploadProgress(
    val isProcessing: Boolean = false,
    val progress: Float = 0f,
    val stageMessage: String = "",
    val error: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class DocumentsLearningViewModel(
    private val repository: StudyRepository,
    private val currentUserId: String,
) : ViewModel() {

    val documents: StateFlow<List<LocalDocumentEntity>> = repository.observeDocuments(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val conversations: StateFlow<List<ChatConversationEntity>> = repository.observeConversations(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _activeConversationId = MutableStateFlow("default")
    val activeConversationId: StateFlow<String> = _activeConversationId.asStateFlow()

    val chatMessages: StateFlow<List<ChatMessageEntity>> = _activeConversationId
        .flatMapLatest { convId ->
            repository.observeChatMessagesForConversation(currentUserId, convId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val summaries: StateFlow<List<SummaryNoteEntity>> = repository.observeSummaries(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _uploadState = MutableStateFlow(PdfUploadProgress())
    val uploadState: StateFlow<PdfUploadProgress> = _uploadState.asStateFlow()

    private val _inspectedChunks = MutableStateFlow<List<DocumentChunkEntity>>(emptyList())
    val inspectedChunks: StateFlow<List<DocumentChunkEntity>> = _inspectedChunks.asStateFlow()

    private val _isChatLoading = MutableStateFlow(false)
    val isChatLoading: StateFlow<Boolean> = _isChatLoading.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _isSummaryLoading = MutableStateFlow(false)
    val isSummaryLoading: StateFlow<Boolean> = _isSummaryLoading.asStateFlow()

    private val _summaryError = MutableStateFlow<String?>(null)
    val summaryError: StateFlow<String?> = _summaryError.asStateFlow()

    init {
        viewModelScope.launch {
            conversations.collect { list ->
                if (list.isNotEmpty() && list.none { it.id == _activeConversationId.value }) {
                    _activeConversationId.value = list.first().id
                }
            }
        }
    }

    fun clearUploadError() {
        _uploadState.value = _uploadState.value.copy(error = null)
    }

    fun uploadPdf(uri: Uri, subject: String) {
        viewModelScope.launch {
            _uploadState.value = PdfUploadProgress(isProcessing = true, progress = 0.05f, stageMessage = "Starting upload...")
            val res = repository.processAndSavePdf(
                userId = currentUserId,
                uri = uri,
                subject = subject,
                onProgress = { pct, label ->
                    _uploadState.value = PdfUploadProgress(isProcessing = true, progress = pct, stageMessage = label)
                }
            )
            res.fold(
                onSuccess = {
                    _uploadState.value = PdfUploadProgress(isProcessing = false, progress = 1f, stageMessage = "Uploaded & indexed!")
                },
                onFailure = { e ->
                    _uploadState.value = PdfUploadProgress(
                        isProcessing = false,
                        progress = 0f,
                        stageMessage = "",
                        error = e.localizedMessage ?: "Failed to process PDF."
                    )
                }
            )
        }
    }

    fun loadChunksForDocument(documentId: String) {
        viewModelScope.launch {
            _inspectedChunks.value = repository.getChunks(currentUserId, documentId)
        }
    }

    fun deleteDocument(doc: LocalDocumentEntity) {
        viewModelScope.launch {
            repository.deleteDocument(currentUserId, doc)
        }
    }

    fun selectConversation(conversationId: String) {
        _activeConversationId.value = conversationId
        _chatError.value = null
    }

    fun startNewConversation(subject: String = "") {
        viewModelScope.launch {
            val created = repository.createConversation(currentUserId, subject)
            _activeConversationId.value = created.id
            _chatError.value = null
        }
    }

    fun setSubjectForActiveConversation(subject: String) {
        val clean = subject.trim()
        if (clean.isBlank()) return
        viewModelScope.launch {
            repository.updateConversationSubject(currentUserId, _activeConversationId.value, clean)
            _chatError.value = null
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            repository.deleteConversation(currentUserId, conversationId)
            val remaining = conversations.value.filter { it.id != conversationId }
            _activeConversationId.value = remaining.firstOrNull()?.id ?: "default"
        }
    }

    fun sendChatMessage(
        question: String,
        activeSubject: String,
        documentFilterId: String?,
        preferredLanguage: String,
    ) {
        if (question.isBlank() || _isChatLoading.value) return
        viewModelScope.launch {
            _chatError.value = null
            _isChatLoading.value = true
            try {
                val convId = _activeConversationId.value
                val res = repository.askGroundedQuestion(
                    userId = currentUserId,
                    question = question.trim(),
                    conversationId = convId,
                    activeSubject = activeSubject,
                    documentFilterId = documentFilterId,
                    preferredLanguage = preferredLanguage,
                )
                res.onFailure { e ->
                    _chatError.value = e.localizedMessage ?: "AI Study Chat encountered an error."
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isChatLoading.value = false
            }
        }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            repository.clearChatHistory(currentUserId)
            _activeConversationId.value = "default"
            _chatError.value = null
        }
    }

    fun generateSummary(
        document: LocalDocumentEntity,
        topic: String,
        mode: String,
        difficulty: String,
        length: String,
        preferredLanguage: String,
    ) {
        if (_isSummaryLoading.value) return
        viewModelScope.launch {
            _summaryError.value = null
            _isSummaryLoading.value = true
            try {
                val res = repository.generateAndSaveSummary(
                    userId = currentUserId,
                    document = document,
                    topic = topic,
                    mode = mode,
                    difficulty = difficulty,
                    length = length,
                    preferredLanguage = preferredLanguage,
                )
                res.onFailure { e ->
                    _summaryError.value = e.localizedMessage ?: "Failed to generate summary."
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isSummaryLoading.value = false
            }
        }
    }

    fun deleteSummary(id: Long) {
        viewModelScope.launch { repository.deleteSummary(currentUserId, id) }
    }
}
