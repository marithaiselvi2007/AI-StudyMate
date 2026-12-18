package com.example.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppPreferences
import com.example.data.StudyRepository
import com.example.data.cloud.UserProfile
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.ThemeMode
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ProfileUiState {
    data object Loading : ProfileUiState
    data class Ready(val profile: UserProfile) : ProfileUiState
    data class Error(val message: String) : ProfileUiState
}

class ProfileSettingsViewModel(
    private val repository: StudyRepository,
    private val currentUserId: String,
) : ViewModel() {

    val preferences: StateFlow<AppPreferences> = repository.preferencesStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppPreferences())

    val profileState: StateFlow<ProfileUiState> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, ProfileUiState> { profile ->
            if (profile != null) {
                ProfileUiState.Ready(profile)
            } else {
                val fbUser = Firebase.auth.currentUser
                ProfileUiState.Ready(
                    UserProfile(
                        userId = currentUserId,
                        fullName = fbUser?.displayName.orEmpty().ifBlank { "Student" },
                        email = fbUser?.email.orEmpty(),
                        photoUrl = fbUser?.photoUrl?.toString(),
                        onboardingCompleted = false,
                    )
                )
            }
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w("ProfileVM", "Error observing user profile", rootError)
            emit(ProfileUiState.Error(rootError.message ?: "Failed to load student profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ProfileUiState.Loading)

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _isUploadingAvatar = MutableStateFlow(false)
    val isUploadingAvatar: StateFlow<Boolean> = _isUploadingAvatar.asStateFlow()

    private val _avatarError = MutableStateFlow<String?>(null)
    val avatarError: StateFlow<String?> = _avatarError.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    init {
        viewModelScope.launch {
            val fbUser = Firebase.auth.currentUser
            if (fbUser != null && fbUser.uid == currentUserId) {
                repository.firestore.ensureUserProfileExists(
                    userId = currentUserId,
                    displayName = fbUser.displayName.orEmpty().ifBlank { "Student" },
                    email = fbUser.email.orEmpty(),
                    photoUrl = fbUser.photoUrl?.toString(),
                )
            }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    fun clearAvatarError() {
        _avatarError.value = null
    }

    fun saveProfile(profile: UserProfile, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val res = repository.firestore.saveUserProfile(profile)
            _isSaving.value = false
            res.fold(
                onSuccess = {
                    repository.preferencesStore.setPreferredLanguage(profile.preferredLanguage)
                    _statusMessage.value = "Profile saved successfully"
                    onComplete()
                },
                onFailure = { e ->
                    _statusMessage.value = e.localizedMessage ?: "Failed to save profile"
                }
            )
        }
    }

    fun updateAvatarFromUri(uri: Uri, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _avatarError.value = null
            _isUploadingAvatar.value = true
            val res = repository.uploadProfileImage(uri, currentUserId)
            _isUploadingAvatar.value = false
            res.fold(
                onSuccess = {
                    _statusMessage.value = "Profile image uploaded to Firebase Storage"
                    onDone()
                },
                onFailure = { e ->
                    _avatarError.value = e.localizedMessage ?: "Profile image upload failed."
                    onDone()
                }
            )
        }
    }

    fun removeProfileAvatar() {
        viewModelScope.launch {
            _avatarError.value = null
            _isUploadingAvatar.value = true
            val res = repository.removeProfileImage(currentUserId)
            _isUploadingAvatar.value = false
            res.fold(
                onSuccess = { _statusMessage.value = "Profile image removed" },
                onFailure = { e -> _avatarError.value = e.localizedMessage ?: "Could not remove profile image." }
            )
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.preferencesStore.setThemeMode(mode) }
    }

    fun setAccentPalette(palette: AccentPalette) {
        viewModelScope.launch { repository.preferencesStore.setAccentPalette(palette) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setNotificationsEnabled(enabled) }
    }

    fun setStudyRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.preferencesStore.setStudyRemindersEnabled(enabled) }
    }

    fun setReminderTimeLabel(label: String) {
        viewModelScope.launch { repository.preferencesStore.setReminderTimeLabel(label) }
    }

    fun setPreferredLanguage(language: String) {
        viewModelScope.launch {
            repository.preferencesStore.setPreferredLanguage(language)
            val current = (profileState.value as? ProfileUiState.Ready)?.profile
            if (current != null) {
                repository.firestore.saveUserProfile(current.copy(preferredLanguage = language))
            }
        }
    }

    fun setBackendBaseUrl(url: String) {
        viewModelScope.launch {
            repository.preferencesStore.setBackendBaseUrl(url)
            _statusMessage.value = "Backend URL updated"
        }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            repository.clearChatHistory(currentUserId)
            _statusMessage.value = "Chat history cleared"
        }
    }

    fun clearLearningCache() {
        viewModelScope.launch {
            repository.clearAllLearningData(currentUserId)
            _statusMessage.value = "Local summaries, quizzes, flashcards & chat cleared"
        }
    }
}
