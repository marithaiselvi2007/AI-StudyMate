package com.example.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QueryStats
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.AppPreferences
import com.example.data.cloud.AchievementCloud
import com.example.data.cloud.UserProfile
import com.example.data.local.LocalDocumentEntity
import com.example.data.local.StudyTaskEntity
import com.example.data.local.SummaryNoteEntity
import com.example.ui.components.StudyMateAvatar
import com.example.ui.screens.AchievementsScreen
import com.example.ui.screens.AiChatScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DocumentsScreen
import com.example.ui.screens.FlashcardsScreen
import com.example.ui.screens.HelpSupportScreen
import com.example.ui.screens.LearningProgressScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.QuizCentreScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudyPlannerScreen
import com.example.ui.screens.SummariesScreen
import com.example.ui.screens.signOutUser
import com.example.viewmodel.DocumentsLearningViewModel
import com.example.viewmodel.PracticeAnalyticsViewModel
import com.example.viewmodel.ProfileSettingsViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

object StudyMateRoutes {
    const val DASHBOARD = "dashboard"
    const val DOCUMENTS = "documents"
    const val AI_CHAT = "ai_chat"
    const val SUMMARIES = "summaries"
    const val QUIZ_CENTRE = "quiz_centre"
    const val FLASHCARDS = "flashcards"
    const val LEARNING_PROGRESS = "learning_progress"
    const val STUDY_PLANNER = "study_planner"
    const val ACHIEVEMENTS = "achievements"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
    const val HELP_SUPPORT = "help_support"
}

@Serializable
data class StudyNavItem(
    val route: String,
    val label: String,
    val iconName: String,
)

private data class DrawerNavEntry(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val testTag: String,
)

private val PRIMARY_NAV_ITEMS = listOf(
    DrawerNavEntry(StudyMateRoutes.DASHBOARD, "Dashboard", Icons.Default.Dashboard, "nav_dashboard"),
    DrawerNavEntry(StudyMateRoutes.DOCUMENTS, "My Documents", Icons.Default.Description, "nav_documents"),
    DrawerNavEntry(StudyMateRoutes.AI_CHAT, "AI Study Chat", Icons.AutoMirrored.Filled.Chat, "nav_ai_chat"),
    DrawerNavEntry(StudyMateRoutes.SUMMARIES, "Smart Summaries", Icons.Default.MenuBook, "nav_summaries"),
    DrawerNavEntry(StudyMateRoutes.QUIZ_CENTRE, "Quiz Centre", Icons.Default.Quiz, "nav_quiz_centre"),
    DrawerNavEntry(StudyMateRoutes.FLASHCARDS, "Flashcards", Icons.Default.Style, "nav_flashcards"),
    DrawerNavEntry(StudyMateRoutes.LEARNING_PROGRESS, "Learning Progress", Icons.Default.QueryStats, "nav_learning_progress"),
    DrawerNavEntry(StudyMateRoutes.STUDY_PLANNER, "Study Planner", Icons.Default.CalendarToday, "nav_study_planner"),
    DrawerNavEntry(StudyMateRoutes.ACHIEVEMENTS, "Achievements", Icons.Default.EmojiEvents, "nav_achievements"),
)

private val SECONDARY_NAV_ITEMS = listOf(
    DrawerNavEntry(StudyMateRoutes.PROFILE, "My Profile", Icons.Default.Person, "nav_profile"),
    DrawerNavEntry(StudyMateRoutes.SETTINGS, "Settings", Icons.Default.Settings, "nav_settings"),
    DrawerNavEntry(StudyMateRoutes.HELP_SUPPORT, "Help & Support", Icons.AutoMirrored.Filled.HelpOutline, "nav_help_support"),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyMateAppShell(
    profile: UserProfile,
    preferences: AppPreferences,
    profileSettingsVm: ProfileSettingsViewModel,
    documentsLearningVm: DocumentsLearningViewModel,
    practiceAnalyticsVm: PracticeAnalyticsViewModel,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: StudyMateRoutes.DASHBOARD

    val documents by documentsLearningVm.documents.collectAsStateWithLifecycle()
    val uploadState by documentsLearningVm.uploadState.collectAsStateWithLifecycle()
    val inspectedChunks by documentsLearningVm.inspectedChunks.collectAsStateWithLifecycle()
    val conversations by documentsLearningVm.conversations.collectAsStateWithLifecycle()
    val activeConversationId by documentsLearningVm.activeConversationId.collectAsStateWithLifecycle()
    val chatMessages by documentsLearningVm.chatMessages.collectAsStateWithLifecycle()
    val isChatLoading by documentsLearningVm.isChatLoading.collectAsStateWithLifecycle()
    val chatError by documentsLearningVm.chatError.collectAsStateWithLifecycle()
    val summaries by documentsLearningVm.summaries.collectAsStateWithLifecycle()
    val isSummaryLoading by documentsLearningVm.isSummaryLoading.collectAsStateWithLifecycle()
    val summaryError by documentsLearningVm.summaryError.collectAsStateWithLifecycle()

    val quizAttempts by practiceAnalyticsVm.quizAttempts.collectAsStateWithLifecycle()
    val quizState by practiceAnalyticsVm.quizState.collectAsStateWithLifecycle()
    val flashcards by practiceAnalyticsVm.flashcards.collectAsStateWithLifecycle()
    val isGeneratingFlashcards by practiceAnalyticsVm.isGeneratingFlashcards.collectAsStateWithLifecycle()
    val flashcardMessage by practiceAnalyticsVm.flashcardMessage.collectAsStateWithLifecycle()
    val studyTasks by practiceAnalyticsVm.studyTasks.collectAsStateWithLifecycle()
    val studySessions by practiceAnalyticsVm.studySessions.collectAsStateWithLifecycle()
    val achievements by practiceAnalyticsVm.achievements.collectAsStateWithLifecycle()
    val aiRecommendations by practiceAnalyticsVm.aiRecommendations.collectAsStateWithLifecycle()
    val isLoadingRecommendations by practiceAnalyticsVm.isLoadingRecommendations.collectAsStateWithLifecycle()
    val isSavingProfile by profileSettingsVm.isSaving.collectAsStateWithLifecycle()
    val isUploadingAvatar by profileSettingsVm.isUploadingAvatar.collectAsStateWithLifecycle()
    val avatarError by profileSettingsVm.avatarError.collectAsStateWithLifecycle()
    val statusMessage by profileSettingsVm.statusMessage.collectAsStateWithLifecycle()

    var selectedChatDocId by remember { mutableStateOf<String?>(null) }
    var showSearchDialog by remember { mutableStateOf(false) }
    var showNotificationsDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var isEditingOnboarding by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            profileSettingsVm.clearStatusMessage()
        }
    }

    if (isEditingOnboarding) {
        OnboardingScreen(
            initialProfile = profile,
            localAvatarPath = preferences.localAvatarPath,
            isSaving = isSavingProfile,
            onPickAvatar = { uri -> profileSettingsVm.updateAvatarFromUri(uri) },
            onCompleteOnboarding = { updated ->
                profileSettingsVm.saveProfile(updated) {
                    isEditingOnboarding = false
                }
            },
        )
        return
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val screenTitle = remember(currentRoute) {
        (PRIMARY_NAV_ITEMS + SECONDARY_NAV_ITEMS).firstOrNull { it.route == currentRoute }?.label ?: "AI StudyMate"
    }

    val todayEpoch = remember { System.currentTimeMillis() / 86_400_000L }
    val pendingTodayCount = remember(studyTasks, todayEpoch) {
        studyTasks.count { !it.completed && it.targetDateEpochDay <= todayEpoch }
    }
    val notificationCount = pendingTodayCount + (if (achievements.isNotEmpty()) 1 else 0)

    val drawerState = rememberDrawerState(DrawerValue.Closed)

    @Composable
    fun DrawerContent(onItemSelected: () -> Unit) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 16.dp),
        ) {
            // Drawer Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StudyMateAvatar(
                    name = profile.fullName,
                    photoUrl = profile.photoUrl,
                    localPath = preferences.localAvatarPath,
                    size = 48.dp,
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "AI StudyMate",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = profile.fullName.ifBlank { "Student" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = profile.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

            PRIMARY_NAV_ITEMS.forEach { item ->
                NavigationDrawerItem(
                    label = { Text(item.label) },
                    selected = currentRoute == item.route,
                    onClick = {
                        navigateTo(item.route)
                        onItemSelected()
                    },
                    icon = { Icon(item.icon, contentDescription = null) },
                    modifier = Modifier
                        .padding(NavigationDrawerItemDefaults.ItemPadding)
                        .testTag(item.testTag),
                )
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 10.dp))

            SECONDARY_NAV_ITEMS.forEach { item ->
                NavigationDrawerItem(
                    label = { Text(item.label) },
                    selected = currentRoute == item.route,
                    onClick = {
                        navigateTo(item.route)
                        onItemSelected()
                    },
                    icon = { Icon(item.icon, contentDescription = null) },
                    modifier = Modifier
                        .padding(NavigationDrawerItemDefaults.ItemPadding)
                        .testTag(item.testTag),
                )
            }

            NavigationDrawerItem(
                label = {
                    Text(
                        text = "Logout",
                        color = MaterialTheme.colorScheme.error,
                    )
                },
                selected = false,
                onClick = {
                    onItemSelected()
                    showLogoutDialog = true
                },
                icon = {
                    Icon(
                        Icons.AutoMirrored.Filled.Logout,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                },
                modifier = Modifier
                    .padding(NavigationDrawerItemDefaults.ItemPadding)
                    .testTag("nav_logout"),
            )
        }
    }

    @Composable
    fun AppScaffold(showMenuButton: Boolean) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = screenTitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    navigationIcon = {
                        if (showMenuButton) {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("menu_drawer_button"),
                            ) {
                                Icon(Icons.Default.Menu, contentDescription = "Open navigation menu")
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showSearchDialog = true },
                            modifier = Modifier.testTag("top_search_button"),
                        ) {
                            Icon(Icons.Default.Search, contentDescription = "Search study materials")
                        }
                        IconButton(
                            onClick = { showNotificationsDialog = true },
                            modifier = Modifier.testTag("top_notifications_button"),
                        ) {
                            BadgedBox(
                                badge = {
                                    if (notificationCount > 0) {
                                        Badge { Text("$notificationCount") }
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Notifications, contentDescription = "Study notifications")
                            }
                        }
                        IconButton(
                            onClick = { navigateTo(StudyMateRoutes.PROFILE) },
                            modifier = Modifier.testTag("top_profile_avatar_button"),
                        ) {
                            StudyMateAvatar(
                                name = profile.fullName,
                                photoUrl = profile.photoUrl,
                                localPath = preferences.localAvatarPath,
                                size = 32.dp,
                            )
                        }
                    }
                )
            }
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = StudyMateRoutes.DASHBOARD,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                composable(StudyMateRoutes.DASHBOARD) {
                    DashboardScreen(
                        profile = profile,
                        localAvatarPath = preferences.localAvatarPath,
                        documents = documents,
                        quizAttempts = quizAttempts,
                        flashcards = flashcards,
                        studyTasks = studyTasks,
                        studySessions = studySessions,
                        achievements = achievements,
                        lastOpenedDocId = preferences.lastOpenedDocId,
                        onNavigate = { route -> navigateTo(route) },
                        onOpenProfile = { navigateTo(StudyMateRoutes.PROFILE) },
                    )
                }

                composable(StudyMateRoutes.DOCUMENTS) {
                    DocumentsScreen(
                        documents = documents,
                        uploadState = uploadState,
                        inspectedChunks = inspectedChunks,
                        defaultSubjects = profile.subjects,
                        onUploadPdf = { uri, subj -> documentsLearningVm.uploadPdf(uri, subj) },
                        onClearUploadError = { documentsLearningVm.clearUploadError() },
                        onInspectChunks = { docId -> documentsLearningVm.loadChunksForDocument(docId) },
                        onDeleteDocument = { doc -> documentsLearningVm.deleteDocument(doc) },
                        onAskAiAboutDoc = { doc ->
                            selectedChatDocId = doc.id
                            navigateTo(StudyMateRoutes.AI_CHAT)
                        },
                    )
                }

                composable(StudyMateRoutes.AI_CHAT) {
                    AiChatScreen(
                        documents = documents,
                        conversations = conversations,
                        activeConversationId = activeConversationId,
                        messages = chatMessages,
                        selectedDocId = selectedChatDocId,
                        onSelectDocId = { selectedChatDocId = it },
                        onSelectConversation = { convId -> documentsLearningVm.selectConversation(convId) },
                        onStartNewConversation = { subj -> documentsLearningVm.startNewConversation(subj) },
                        onChangeSubject = { subj -> documentsLearningVm.setSubjectForActiveConversation(subj) },
                        isLoading = isChatLoading,
                        errorMessage = chatError,
                        preferredLanguage = preferences.preferredLanguage,
                        onSendMessage = { q, subj, filterId, lang ->
                            documentsLearningVm.sendChatMessage(q, subj, filterId, lang)
                        },
                        onClearHistory = { documentsLearningVm.clearChatHistory() },
                        onNavigateToDocuments = { navigateTo(StudyMateRoutes.DOCUMENTS) },
                    )
                }

                composable(StudyMateRoutes.SUMMARIES) {
                    SummariesScreen(
                        documents = documents,
                        summaries = summaries,
                        isLoading = isSummaryLoading,
                        errorMessage = summaryError,
                        preferredLanguage = preferences.preferredLanguage,
                        onGenerateSummary = { doc, topic, mode, diff, len, lang ->
                            documentsLearningVm.generateSummary(doc, topic, mode, diff, len, lang)
                        },
                        onDeleteSummary = { id -> documentsLearningVm.deleteSummary(id) },
                        onNavigateToDocuments = { navigateTo(StudyMateRoutes.DOCUMENTS) },
                    )
                }

                composable(StudyMateRoutes.QUIZ_CENTRE) {
                    QuizCentreScreen(
                        documents = documents,
                        quizState = quizState,
                        quizHistory = quizAttempts,
                        onStartQuiz = { doc, topic, diff, type, count, immediate ->
                            practiceAnalyticsVm.startQuiz(doc, topic, diff, type, count, immediate)
                        },
                        onSubmitAnswer = { answer -> practiceAnalyticsVm.submitAnswerForCurrent(answer) },
                        onNextQuestion = { practiceAnalyticsVm.nextQuizQuestion() },
                        onResetQuiz = { practiceAnalyticsVm.resetQuiz() },
                        onNavigateToDocuments = { navigateTo(StudyMateRoutes.DOCUMENTS) },
                    )
                }

                composable(StudyMateRoutes.FLASHCARDS) {
                    FlashcardsScreen(
                        documents = documents,
                        flashcards = flashcards,
                        isGenerating = isGeneratingFlashcards,
                        statusMessage = flashcardMessage,
                        onGenerateFlashcards = { doc, topic, count ->
                            practiceAnalyticsVm.generateFlashcards(doc, topic, count)
                        },
                        onSetStatus = { id, status -> practiceAnalyticsVm.setFlashcardStatus(id, status) },
                        onToggleFavorite = { id, curr -> practiceAnalyticsVm.toggleFlashcardFavorite(id, curr) },
                        onNavigateToDocuments = { navigateTo(StudyMateRoutes.DOCUMENTS) },
                    )
                }

                composable(StudyMateRoutes.LEARNING_PROGRESS) {
                    LearningProgressScreen(
                        documents = documents,
                        quizAttempts = quizAttempts,
                        flashcards = flashcards,
                        studySessions = studySessions,
                        dailyTargetMin = profile.dailyStudyTargetMin.toInt().coerceAtLeast(15),
                        aiRecommendations = aiRecommendations,
                        isLoadingRecommendations = isLoadingRecommendations,
                        onRefreshRecommendations = { practiceAnalyticsVm.refreshAiRecommendations(documents) },
                        onNavigateToQuiz = { navigateTo(StudyMateRoutes.QUIZ_CENTRE) },
                    )
                }

                composable(StudyMateRoutes.STUDY_PLANNER) {
                    StudyPlannerScreen(
                        tasks = studyTasks,
                        defaultSubjects = profile.subjects,
                        onSaveTask = { id, title, subj, topic, day, mins, done ->
                            practiceAnalyticsVm.saveStudyTask(id, title, subj, topic, day, mins, done)
                        },
                        onToggleTaskCompleted = { task -> practiceAnalyticsVm.toggleTaskCompleted(task) },
                        onDeleteTask = { id -> practiceAnalyticsVm.deleteStudyTask(id) },
                        onLogQuickSession = { subj, topic, mins ->
                            practiceAnalyticsVm.logCustomStudySession(subj, topic, mins)
                        },
                    )
                }

                composable(StudyMateRoutes.ACHIEVEMENTS) {
                    AchievementsScreen(
                        unlocked = achievements,
                        documents = documents,
                        summaries = summaries,
                        quizAttempts = quizAttempts,
                        flashcards = flashcards,
                        studyTasks = studyTasks,
                        studySessions = studySessions,
                    )
                }

                composable(StudyMateRoutes.PROFILE) {
                    ProfileScreen(
                        profile = profile,
                        localAvatarPath = preferences.localAvatarPath,
                        isSaving = isSavingProfile,
                        onPickAvatar = { uri -> profileSettingsVm.updateAvatarFromUri(uri) },
                        onSaveProfile = { updated -> profileSettingsVm.saveProfile(updated) },
                        isUploadingAvatar = isUploadingAvatar,
                        avatarError = avatarError,
                        onRemoveAvatar = { profileSettingsVm.removeProfileAvatar() },
                        onDismissAvatarError = { profileSettingsVm.clearAvatarError() },
                    )
                }

                composable(StudyMateRoutes.SETTINGS) {
                    SettingsScreen(
                        preferences = preferences,
                        profile = profile,
                        onSetThemeMode = { profileSettingsVm.setThemeMode(it) },
                        onSetAccentPalette = { profileSettingsVm.setAccentPalette(it) },
                        onSetNotifications = { profileSettingsVm.setNotificationsEnabled(it) },
                        onSetReminders = { profileSettingsVm.setStudyRemindersEnabled(it) },
                        onSetReminderTime = { profileSettingsVm.setReminderTimeLabel(it) },
                        onSetLanguage = { profileSettingsVm.setPreferredLanguage(it) },
                        onNavigateToProfile = { navigateTo(StudyMateRoutes.PROFILE) },
                        onNavigateToDocuments = { navigateTo(StudyMateRoutes.DOCUMENTS) },
                        onClearChatHistory = { profileSettingsVm.clearChatHistory() },
                        onClearLearningCache = { profileSettingsVm.clearLearningCache() },
                        onLogout = { showLogoutDialog = true },
                        onSetBackendUrl = { url -> profileSettingsVm.setBackendBaseUrl(url) },
                    )
                }

                composable(StudyMateRoutes.HELP_SUPPORT) {
                    HelpSupportScreen()
                }
            }
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 840.dp
        if (isWideScreen) {
            PermanentNavigationDrawer(
                drawerContent = {
                    PermanentDrawerSheet(modifier = Modifier.width(290.dp)) {
                        DrawerContent(onItemSelected = {})
                    }
                }
            ) {
                AppScaffold(showMenuButton = false)
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(modifier = Modifier.width(300.dp)) {
                        DrawerContent(onItemSelected = { scope.launch { drawerState.close() } })
                    }
                },
            ) {
                AppScaffold(showMenuButton = true)
            }
        }
    }

    if (showSearchDialog) {
        StudySearchDialog(
            documents = documents,
            summaries = summaries,
            tasks = studyTasks,
            onDismiss = { showSearchDialog = false },
            onSelectDocument = { doc ->
                showSearchDialog = false
                selectedChatDocId = doc.id
                navigateTo(StudyMateRoutes.AI_CHAT)
            },
            onSelectSummary = {
                showSearchDialog = false
                navigateTo(StudyMateRoutes.SUMMARIES)
            },
            onSelectTask = {
                showSearchDialog = false
                navigateTo(StudyMateRoutes.STUDY_PLANNER)
            },
        )
    }

    if (showNotificationsDialog) {
        StudyNotificationsDialog(
            preferences = preferences,
            tasks = studyTasks,
            achievements = achievements,
            todayEpoch = todayEpoch,
            onDismiss = { showNotificationsDialog = false },
            onOpenPlanner = {
                showNotificationsDialog = false
                navigateTo(StudyMateRoutes.STUDY_PLANNER)
            },
            onOpenAchievements = {
                showNotificationsDialog = false
                navigateTo(StudyMateRoutes.ACHIEVEMENTS)
            },
        )
    }

    if (showLogoutDialog) {
        AlertDialog(
            onDismissRequest = { showLogoutDialog = false },
            title = { Text("Sign Out of AI StudyMate?") },
            text = {
                Text("Your profile, quiz progress, study tasks, and achievements remain safely synced to your Google account.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showLogoutDialog = false
                        signOutUser(credentialManager, scope)
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) {
                    Text("Sign Out")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLogoutDialog = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
private fun StudySearchDialog(
    documents: List<LocalDocumentEntity>,
    summaries: List<SummaryNoteEntity>,
    tasks: List<StudyTaskEntity>,
    onDismiss: () -> Unit,
    onSelectDocument: (LocalDocumentEntity) -> Unit,
    onSelectSummary: (SummaryNoteEntity) -> Unit,
    onSelectTask: (StudyTaskEntity) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()

    val matchedDocs = remember(documents, q) {
        documents.filter { it.status == "READY" && (q.isEmpty() || it.title.lowercase().contains(q) || it.subject.lowercase().contains(q)) }.take(5)
    }
    val matchedSummaries = remember(summaries, q) {
        summaries.filter { q.isEmpty() || it.topic.lowercase().contains(q) || it.documentTitle.lowercase().contains(q) }.take(4)
    }
    val matchedTasks = remember(tasks, q) {
        tasks.filter { q.isEmpty() || it.title.lowercase().contains(q) || it.subject.lowercase().contains(q) }.take(4)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Search StudyMate") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search PDFs, summaries, or tasks...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                LazyColumn(
                    modifier = Modifier.height(260.dp),
                    contentPadding = PaddingValues(vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (matchedDocs.isEmpty() && matchedSummaries.isEmpty() && matchedTasks.isEmpty()) {
                        item {
                            Text(
                                text = "No matching study records found.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 16.dp),
                            )
                        }
                    }
                    items(matchedDocs, key = { "doc_${it.id}" }) { doc ->
                        SearchResultRow(
                            icon = Icons.Default.Description,
                            title = doc.title,
                            subtitle = "PDF • ${doc.subject} (${doc.pageCount} pages)",
                            onClick = { onSelectDocument(doc) },
                        )
                    }
                    items(matchedSummaries, key = { "sum_${it.id}" }) { sum ->
                        SearchResultRow(
                            icon = Icons.Default.MenuBook,
                            title = sum.topic,
                            subtitle = "Summary • ${sum.documentTitle}",
                            onClick = { onSelectSummary(sum) },
                        )
                    }
                    items(matchedTasks, key = { "task_${it.id}" }) { task ->
                        SearchResultRow(
                            icon = Icons.Default.CalendarToday,
                            title = task.title,
                            subtitle = "Task • ${task.subject} (${task.durationMinutes} min)",
                            onClick = { onSelectTask(task) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        },
    )
}

@Composable
private fun SearchResultRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun StudyNotificationsDialog(
    preferences: AppPreferences,
    tasks: List<StudyTaskEntity>,
    achievements: List<AchievementCloud>,
    todayEpoch: Long,
    onDismiss: () -> Unit,
    onOpenPlanner: () -> Unit,
    onOpenAchievements: () -> Unit,
) {
    val dueTasks = remember(tasks, todayEpoch) {
        tasks.filter { !it.completed && it.targetDateEpochDay <= todayEpoch }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Study Notifications") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = if (preferences.studyRemindersEnabled) "Daily Study Reminder Active" else "Daily Study Reminders Off",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Text(
                            text = if (preferences.studyRemindersEnabled) "Scheduled at ${preferences.reminderTimeLabel}" else "Enable reminders anytime in Settings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenPlanner),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Due Study Tasks (${dueTasks.size})", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = if (dueTasks.isEmpty()) "All scheduled tasks for today are complete."
                            else dueTasks.take(3).joinToString(", ") { it.title },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenAchievements),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Unlocked Milestones (${achievements.size})", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = if (achievements.isEmpty()) "Upload your first PDF or complete a quiz to unlock badges."
                            else "Latest: ${achievements.first().title}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        },
    )
}
