package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.AppPreferences
import com.example.core.PreferencesStore
import com.example.data.cloud.AchievementCloud
import com.example.data.cloud.UserProfile
import com.example.data.local.ChatConversationEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.FlashcardEntity
import com.example.data.local.LocalDocumentEntity
import com.example.data.local.QuizAttemptEntity
import com.example.data.local.StudyDatabase
import com.example.data.local.StudySessionEntity
import com.example.data.local.SummaryNoteEntity
import com.example.ui.screens.AchievementsScreen
import com.example.ui.screens.AiChatScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DocumentsScreen
import com.example.ui.screens.LearningProgressScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.WelcomeAuthScreen
import com.example.ui.theme.AIStudyMateTheme
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.ThemeMode
import com.example.viewmodel.PdfUploadProgress
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StudyMateRobolectricCujTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var db: StudyDatabase

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, StudyDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `room database persists existing documents quizzes flashcards and isolated conversations`() = runBlocking {
        val dao = db.studyDao()
        val uid = "user_test_1"
        val today = System.currentTimeMillis() / 86_400_000L

        dao.upsertDocument(
            LocalDocumentEntity(
                id = "doc_1",
                userId = uid,
                title = "Thermodynamics_Ch1.pdf",
                subject = "Physics",
                filePath = "/tmp/thermo.pdf",
                fileSizeBytes = 1024L,
                pageCount = 12,
                chunkCount = 18,
                status = "READY",
            )
        )
        dao.insertSummary(
            SummaryNoteEntity(
                userId = uid,
                documentId = "doc_1",
                documentTitle = "Thermodynamics_Ch1.pdf",
                topic = "Entropy",
                mode = "Topic Summary",
                difficulty = "Medium",
                length = "Medium",
                content = "Entropy measures disorder.",
            )
        )
        dao.insertQuizAttempt(
            QuizAttemptEntity(
                id = "quiz_1",
                userId = uid,
                documentId = "doc_1",
                documentTitle = "Thermodynamics_Ch1.pdf",
                topic = "Entropy",
                difficulty = "Medium",
                questionType = "MCQ",
                totalQuestions = 5,
                correctCount = 4,
                scorePercent = 80,
                questionsJson = "[]",
                weakTopicsCsv = "",
                durationSeconds = 120,
            )
        )
        dao.insertFlashcards(
            listOf(
                FlashcardEntity(
                    userId = uid,
                    documentId = "doc_1",
                    documentTitle = "Thermodynamics_Ch1.pdf",
                    topic = "Entropy",
                    question = "What is the Second Law?",
                    answer = "Total entropy of an isolated system never decreases.",
                    sourcePage = 4,
                )
            )
        )
        dao.insertStudySession(
            StudySessionEntity(
                userId = uid,
                subject = "Physics",
                topic = "Entropy",
                durationMinutes = 25,
                activityType = "QUIZ",
                epochDay = today,
            )
        )

        dao.upsertConversation(
            ChatConversationEntity(
                id = "conv_py",
                userId = uid,
                subject = "Python Programming",
                title = "Python Chat",
            )
        )
        dao.upsertConversation(
            ChatConversationEntity(
                id = "conv_java",
                userId = uid,
                subject = "Java Programming",
                title = "Java Chat",
            )
        )
        dao.insertChatMessage(
            ChatMessageEntity(
                userId = uid,
                conversationId = "conv_py",
                subject = "Python Programming",
                documentFilterId = "",
                role = "user",
                message = "What is a generator?",
                citationsJson = "[]",
                supported = true,
            )
        )
        dao.insertChatMessage(
            ChatMessageEntity(
                userId = uid,
                conversationId = "conv_java",
                subject = "Java Programming",
                documentFilterId = "",
                role = "user",
                message = "What is an interface?",
                citationsJson = "[]",
                supported = true,
            )
        )

        assertEquals(1, dao.observeDocuments(uid).first().size)
        assertEquals(1, dao.observeSummaries(uid).first().size)
        assertEquals(80, dao.observeQuizAttempts(uid).first().first().scorePercent)
        assertEquals(1, dao.observeFlashcards(uid).first().size)
        assertEquals(25, dao.observeStudySessions(uid).first().sumOf { it.durationMinutes })

        val pyMsgs = dao.observeChatMessagesForConversation(uid, "conv_py").first()
        val javaMsgs = dao.observeChatMessagesForConversation(uid, "conv_java").first()
        assertEquals(1, pyMsgs.size)
        assertEquals("What is a generator?", pyMsgs.first().message)
        assertEquals(1, javaMsgs.size)
        assertEquals("What is an interface?", javaMsgs.first().message)
    }

    @Test
    fun `preferences store saves theme mode, accent palettes, and backend url persistently`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = PreferencesStore(context)
        store.setThemeMode(ThemeMode.DARK)
        store.setAccentPalette(AccentPalette.PURPLE)
        store.setPreferredLanguage("Hindi")
        store.setBackendBaseUrl("http://192.168.1.50:8000/")

        val prefs = store.preferencesFlow.first()
        assertEquals(ThemeMode.DARK, prefs.themeMode)
        assertEquals(AccentPalette.PURPLE, prefs.accentPalette)
        assertEquals("Hindi", prefs.preferredLanguage)
        assertEquals("http://192.168.1.50:8000/", prefs.backendBaseUrl)
    }

    @Test
    fun `welcome screen renders real Google sign in button`() {
        composeRule.setContent {
            AIStudyMateTheme {
                WelcomeAuthScreen(onAuthSuccess = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("AI StudyMate").assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `onboarding two step flow enters dashboard without compulsory class or subject`() {
        var savedProfile: UserProfile? = null
        val initial = UserProfile(
            userId = "u1",
            fullName = "Meera Nair",
            email = "meera@example.com",
            onboardingCompleted = false,
        )

        composeRule.setContent {
            AIStudyMateTheme {
                OnboardingScreen(
                    initialProfile = initial,
                    localAvatarPath = "",
                    isSaving = false,
                    onPickAvatar = {},
                    onCompleteOnboarding = { savedProfile = it },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Step 1 of 2 • Your Personal AI Learning Companion").assertIsDisplayed()
        composeRule.onNodeWithText("1. My Documents (PDF + OCR)").assertIsDisplayed()

        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Step 2 of 2 • Quick Study Preferences").assertIsDisplayed()

        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.waitForIdle()

        val result = savedProfile
        assertNotNull(result)
        assertTrue(result!!.onboardingCompleted)
        assertEquals("Meera Nair", result.fullName)
        assertTrue(result.subjects.isEmpty())
    }

    @Test
    fun `ai chat prompts for subject on new conversation and offers off-subject switch`() {
        var chosenSubject = ""
        val conversations = listOf(
            ChatConversationEntity(id = "c1", userId = "u1", subject = "", title = "New Conversation")
        )
        composeRule.setContent {
            AIStudyMateTheme {
                AiChatScreen(
                    documents = emptyList(),
                    conversations = conversations,
                    activeConversationId = "c1",
                    messages = emptyList(),
                    selectedDocId = null,
                    onSelectDocId = {},
                    onSelectConversation = {},
                    onStartNewConversation = {},
                    onChangeSubject = { chosenSubject = it },
                    isLoading = false,
                    errorMessage = null,
                    preferredLanguage = "English",
                    onSendMessage = { _, _, _, _ -> },
                    onClearHistory = {},
                    onNavigateToDocuments = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Which subject would you like to study today?").assertIsDisplayed()
        composeRule.onNodeWithTag("subject_chip_python_programming").performClick()
        composeRule.waitForIdle()
        assertEquals("Python Programming", chosenSubject)
    }

    @Test
    fun `ai chat renders switch button on off-subject assistant reply`() {
        var switchedTo = ""
        val conversations = listOf(
            ChatConversationEntity(id = "c1", userId = "u1", subject = "Python Programming", title = "Python Programming")
        )
        val messages = listOf(
            ChatMessageEntity(
                id = 1L,
                userId = "u1",
                conversationId = "c1",
                subject = "Python Programming",
                documentFilterId = "",
                role = "assistant",
                message = "You asked about Java Programming while Python Programming is active.",
                citationsJson = "[]",
                supported = false,
                suggestedSwitchSubject = "Java Programming",
            )
        )
        composeRule.setContent {
            AIStudyMateTheme {
                AiChatScreen(
                    documents = emptyList(),
                    conversations = conversations,
                    activeConversationId = "c1",
                    messages = messages,
                    selectedDocId = null,
                    onSelectDocId = {},
                    onSelectConversation = {},
                    onStartNewConversation = {},
                    onChangeSubject = { switchedTo = it },
                    isLoading = false,
                    errorMessage = null,
                    preferredLanguage = "English",
                    onSendMessage = { _, _, _, _ -> },
                    onClearHistory = {},
                    onNavigateToDocuments = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("switch_suggested_subject_button").performClick()
        composeRule.waitForIdle()
        assertEquals("Java Programming", switchedTo)
    }

    @Test
    fun `documents screen renders browse files and upload pdf actions`() {
        composeRule.setContent {
            AIStudyMateTheme {
                DocumentsScreen(
                    documents = emptyList(),
                    uploadState = PdfUploadProgress(),
                    inspectedChunks = emptyList(),
                    defaultSubjects = listOf("Python Programming"),
                    onUploadPdf = { _, _ -> },
                    onClearUploadError = {},
                    onInspectChunks = {},
                    onDeleteDocument = {},
                    onAskAiAboutDoc = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("browse_files_button").assertIsDisplayed()
        composeRule.onNodeWithTag("upload_pdf_button").assertIsDisplayed()
    }

    @Test
    fun `dashboard displays student welcome modules recent document and daily activity summary`() {
        val today = System.currentTimeMillis() / 86_400_000L
        val profile = UserProfile(
            userId = "u1",
            fullName = "Rohan Kulkarni",
            studentCategory = "Undergraduate student",
            dailyStudyTargetMin = 60L,
            onboardingCompleted = true,
        )
        val docs = listOf(
            LocalDocumentEntity(
                id = "d1",
                userId = "u1",
                title = "Linear_Algebra.pdf",
                subject = "Math",
                filePath = "",
                fileSizeBytes = 2048L,
                pageCount = 15,
                chunkCount = 22,
                status = "READY",
            )
        )
        val sessions = listOf(
            StudySessionEntity(
                id = 1L,
                userId = "u1",
                subject = "Math",
                topic = "Eigenvalues",
                durationMinutes = 30,
                activityType = "QUIZ",
                epochDay = today,
            )
        )

        composeRule.setContent {
            AIStudyMateTheme {
                DashboardScreen(
                    profile = profile,
                    localAvatarPath = "",
                    documents = docs,
                    quizAttempts = emptyList(),
                    flashcards = emptyList(),
                    studyTasks = emptyList(),
                    studySessions = sessions,
                    achievements = emptyList(),
                    lastOpenedDocId = "d1",
                    onNavigate = {},
                    onOpenProfile = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Rohan Kulkarni").assertIsDisplayed()
        composeRule.onNodeWithText("30 / 60 min").assertIsDisplayed()
        composeRule.onNodeWithText("Upload PDF").assertIsDisplayed()
        composeRule.onNodeWithText("AI Chat").assertIsDisplayed()

        composeRule.onNodeWithTag("dashboard_list").performScrollToNode(hasText("Linear_Algebra.pdf"))
        composeRule.onAllNodesWithText("Linear_Algebra.pdf").onFirst().assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_list").performScrollToNode(hasText("Today's Activity Summary: 1 session • 30 min logged"))
        composeRule.onNodeWithText("Today's Activity Summary: 1 session • 30 min logged").assertIsDisplayed()
    }

    @Test
    fun `profile screen allows editing student name and saving`() {
        var updatedProfile: UserProfile? = null
        val profile = UserProfile(
            userId = "u1",
            fullName = "Old Name",
            email = "student@example.com",
            onboardingCompleted = true,
        )

        composeRule.setContent {
            AIStudyMateTheme {
                ProfileScreen(
                    profile = profile,
                    localAvatarPath = "",
                    isSaving = false,
                    onPickAvatar = {},
                    onSaveProfile = { updatedProfile = it },
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("profile_change_photo_button").assertIsDisplayed()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("profile_name_input"))
        composeRule.onNodeWithTag("profile_name_input").performTextReplacement("Priya Verma")
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasTestTag("profile_save_button"))
        composeRule.onNodeWithTag("profile_save_button").performClick()
        composeRule.waitForIdle()

        assertNotNull(updatedProfile)
        assertEquals("Priya Verma", updatedProfile!!.fullName)
    }

    @Test
    fun `settings screen updates theme mode and all six accent palettes`() {
        var selectedTheme = ThemeMode.SYSTEM
        var selectedAccent = AccentPalette.BLUE

        composeRule.setContent {
            AIStudyMateTheme(themeMode = selectedTheme, accentPalette = selectedAccent) {
                SettingsScreen(
                    preferences = AppPreferences(themeMode = selectedTheme, accentPalette = selectedAccent),
                    profile = UserProfile(userId = "u1", fullName = "Student", email = "s@example.com"),
                    onSetThemeMode = { selectedTheme = it },
                    onSetAccentPalette = { selectedAccent = it },
                    onSetNotifications = {},
                    onSetReminders = {},
                    onSetReminderTime = {},
                    onSetLanguage = {},
                    onNavigateToProfile = {},
                    onNavigateToDocuments = {},
                    onClearChatHistory = {},
                    onClearLearningCache = {},
                    onLogout = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("theme_chip_DARK").performClick()
        AccentPalette.entries.forEach { palette ->
            composeRule.onNodeWithTag("accent_swatch_${palette.name}").performClick()
        }
        composeRule.waitForIdle()

        assertEquals(ThemeMode.DARK, selectedTheme)
        assertEquals(AccentPalette.PINK, selectedAccent)
    }

    @Test
    fun `achievements screen renders unlocked and progress badges from real data`() {
        val today = System.currentTimeMillis() / 86_400_000L
        val unlocked = listOf(
            AchievementCloud(
                id = "first_quiz",
                userId = "u1",
                badgeKey = "first_quiz",
                title = "Quiz Starter",
                unlockedAtEpochMs = System.currentTimeMillis(),
            )
        )
        val quizzes = listOf(
            QuizAttemptEntity(
                id = "q1",
                userId = "u1",
                documentId = "d1",
                documentTitle = "CS101.pdf",
                topic = "Algorithms",
                difficulty = "Medium",
                questionType = "MCQ",
                totalQuestions = 5,
                correctCount = 4,
                scorePercent = 80,
                questionsJson = "[]",
                weakTopicsCsv = "",
                durationSeconds = 90,
            )
        )
        val sessions = listOf(
            StudySessionEntity(
                id = 1L,
                userId = "u1",
                subject = "CS",
                topic = "Algorithms",
                durationMinutes = 20,
                activityType = "QUIZ",
                epochDay = today,
            )
        )

        composeRule.setContent {
            AIStudyMateTheme {
                AchievementsScreen(
                    unlocked = unlocked,
                    quizAttempts = quizzes,
                    studySessions = sessions,
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("1 of 8 real milestones unlocked").assertIsDisplayed()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Quiz Starter"))
        composeRule.onNodeWithText("Quiz Starter").assertIsDisplayed()
    }

    @Test
    fun `learning progress screen displays real daily study minutes and quiz accuracy`() {
        val today = System.currentTimeMillis() / 86_400_000L
        val sessions = listOf(
            StudySessionEntity(
                id = 1L,
                userId = "u1",
                subject = "Chemistry",
                topic = "Bonding",
                durationMinutes = 35,
                activityType = "SUMMARY",
                epochDay = today,
            )
        )
        composeRule.setContent {
            AIStudyMateTheme {
                LearningProgressScreen(
                    documents = emptyList(),
                    quizAttempts = emptyList(),
                    flashcards = emptyList(),
                    studySessions = sessions,
                    dailyTargetMin = 60,
                    aiRecommendations = null,
                    isLoadingRecommendations = false,
                    onRefreshRecommendations = {},
                    onNavigateToQuiz = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Today: 35m / 60m"))
        composeRule.onNodeWithText("Today: 35m / 60m").assertIsDisplayed()
        composeRule.onNodeWithText("1 learning activity completed today").assertIsDisplayed()
    }
}
