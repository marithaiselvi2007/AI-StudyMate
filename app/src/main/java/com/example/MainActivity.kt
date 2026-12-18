package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.core.AppPreferences
import com.example.core.PreferencesStore
import com.example.core.configureAppCheck
import com.example.data.StudyRepository
import com.example.ui.StudyMateAppShell
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.WelcomeAuthScreen
import com.example.ui.screens.signOutUser
import com.example.ui.theme.AIStudyMateTheme
import com.example.viewmodel.DocumentsLearningViewModel
import com.example.viewmodel.PracticeAnalyticsViewModel
import com.example.viewmodel.ProfileSettingsViewModel
import com.example.viewmodel.ProfileUiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // App Check MUST initialize before setContent(), ViewModels, or Firebase operations.
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        val preferencesStore = PreferencesStore(applicationContext)

        setContent {
            val prefs by preferencesStore.preferencesFlow.collectAsStateWithLifecycle(initialValue = AppPreferences())

            AIStudyMateTheme(
                themeMode = prefs.themeMode,
                accentPalette = prefs.accentPalette,
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    val authUser by remember { Firebase.auth.authStateFlow() }
                        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

                    val activeUser = authUser
                    if (activeUser == null) {
                        WelcomeAuthScreen(
                            onAuthSuccess = {
                                // Handled reactively by authStateFlow
                            }
                        )
                    } else {
                        key(activeUser.uid) {
                            AuthenticatedStudyRoot(
                                userId = activeUser.uid,
                                preferences = prefs,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedStudyRoot(
    userId: String,
    preferences: AppPreferences,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val repository = remember(userId) { StudyRepository.create(context.applicationContext) }

    val profileSettingsVm: ProfileSettingsViewModel = viewModel(
        key = "profile_$userId",
        factory = viewModelFactory {
            initializer { ProfileSettingsViewModel(repository, userId) }
        }
    )
    val documentsLearningVm: DocumentsLearningViewModel = viewModel(
        key = "docs_$userId",
        factory = viewModelFactory {
            initializer { DocumentsLearningViewModel(repository, userId) }
        }
    )
    val practiceAnalyticsVm: PracticeAnalyticsViewModel = viewModel(
        key = "practice_$userId",
        factory = viewModelFactory {
            initializer { PracticeAnalyticsViewModel(repository, userId) }
        }
    )

    val profileState by profileSettingsVm.profileState.collectAsStateWithLifecycle()
    val isSavingProfile by profileSettingsVm.isSaving.collectAsStateWithLifecycle()

    when (val state = profileState) {
        is ProfileUiState.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding(),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Loading your study workspace...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        is ProfileUiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "Could Not Load Study Profile",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                    Button(
                        onClick = {
                            val fbUser = Firebase.auth.currentUser
                            if (fbUser != null) {
                                profileSettingsVm.saveProfile(
                                    com.example.data.cloud.UserProfile(
                                        userId = userId,
                                        fullName = fbUser.displayName.orEmpty().ifBlank { "Student" },
                                        email = fbUser.email.orEmpty(),
                                        photoUrl = fbUser.photoUrl?.toString(),
                                        onboardingCompleted = false,
                                    )
                                )
                            }
                        }
                    ) {
                        Text("Create & Continue")
                    }
                    OutlinedButton(onClick = { signOutUser(credentialManager, scope) }) {
                        Text("Sign Out")
                    }
                }
            }
        }

        is ProfileUiState.Ready -> {
            val profile = state.profile
            if (!profile.onboardingCompleted) {
                OnboardingScreen(
                    initialProfile = profile,
                    localAvatarPath = preferences.localAvatarPath,
                    isSaving = isSavingProfile,
                    onPickAvatar = { uri -> profileSettingsVm.updateAvatarFromUri(uri) },
                    onCompleteOnboarding = { updated -> profileSettingsVm.saveProfile(updated) },
                )
            } else {
                StudyMateAppShell(
                    profile = profile,
                    preferences = preferences,
                    profileSettingsVm = profileSettingsVm,
                    documentsLearningVm = documentsLearningVm,
                    practiceAnalyticsVm = practiceAnalyticsVm,
                )
            }
        }
    }
}
