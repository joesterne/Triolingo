package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.AuthScreen
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.ai.GeminiTutorService
import com.example.data.ai.HebrewAudioPlayer
import com.example.data.local.IvritDatabase
import com.example.data.local.LocalCurriculumRepository
import com.example.data.local.StreakDataStoreRepository
import com.example.data.local.StreakManager
import com.example.data.local.StudyPreferences
import com.example.data.local.ThemePreferencesRepository
import com.example.data.remote.FirestoreSyncRepository
import com.example.notifications.DailyGoalReminderScheduler
import com.example.ui.AiStudioViewModel
import com.example.ui.IvritViewModel
import com.example.ui.components.BadgeUnlockedCelebrationDialog
import com.example.ui.components.GamifiedTopBar
import com.example.ui.screens.DailyChallengeScreen
import com.example.ui.screens.DailyGoalScreen
import com.example.ui.screens.LearnPathScreen
import com.example.ui.screens.LessonSessionOverlay
import com.example.ui.screens.PracticeSpeakScreen
import com.example.ui.screens.ProgressDashboardScreen
import com.example.ui.screens.TutorChatScreen
import com.example.ui.screens.UserProfileScreen
import com.example.ui.screens.VocabularyScreen
import com.example.ui.screens.WeeklyProgressScreen
import com.example.ui.state.UiState
import com.example.ui.theme.IvritQuestTheme
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.isAppInDarkTheme
import androidx.lifecycle.lifecycleScope
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    LEARN("Learn", Icons.Filled.School, Icons.Outlined.School),
    VOCABULARY("Vocab", Icons.Filled.MenuBook, Icons.Outlined.MenuBook),
    PRACTICE("Speak", Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq),
    TUTOR("Tutor", Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    DASHBOARD("Progress", Icons.Filled.BarChart, Icons.Outlined.BarChart)
}

class MainActivity : ComponentActivity() {
    private val streakManager by lazy { StreakManager(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Mandatory App Check wiring with launch intent BEFORE setContent or ViewModels
        configureAppCheck(this, intent)
        DailyGoalReminderScheduler.createNotificationChannel(this)
        enableEdgeToEdge()

        setContent {
            val prefsRepo = remember(applicationContext) {
                ThemePreferencesRepository(applicationContext)
            }
            val preferences by prefsRepo.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = StudyPreferences()
            )
            val isDarkTheme = isAppInDarkTheme(preferences.themeMode)

            IvritQuestTheme(
                themeMode = preferences.themeMode,
                darkTheme = isDarkTheme,
                dynamicColor = preferences.dynamicColor
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavigation(prefsRepo = prefsRepo, preferences = preferences)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            streakManager.recordAppActivity()
        }
    }
}

@Composable
private fun AppNavigation(
    prefsRepo: ThemePreferencesRepository,
    preferences: StudyPreferences
) {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedIvritApp(
                currentUserId = uid,
                userDisplayName = user.displayName.orEmpty(),
                userEmail = user.email,
                prefsRepo = prefsRepo,
                preferences = preferences
            )
        }
    }
}

@Composable
private fun AuthenticatedIvritApp(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String?,
    prefsRepo: ThemePreferencesRepository,
    preferences: StudyPreferences
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val ivritViewModel: IvritViewModel = viewModel(
        key = "ivrit_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val dbId = app.getString(R.string.firestore_database_id)
                val firestore = FirebaseFirestore.getInstance(dbId)
                val roomDb = IvritDatabase.getInstance(app)
                IvritViewModel(
                    appContext = app,
                    currentUserId = currentUserId,
                    displayName = userDisplayName,
                    localRepo = LocalCurriculumRepository(roomDb.ivritDao()),
                    syncRepo = FirestoreSyncRepository(firestore),
                    prefsRepo = prefsRepo,
                    geminiService = GeminiTutorService(),
                    audioPlayer = HebrewAudioPlayer(app),
                    streakRepo = StreakDataStoreRepository(app),
                    streakManager = StreakManager(app)
                )
            }
        }
    )

    val aiViewModel: AiStudioViewModel = viewModel(
        key = "ai_$currentUserId",
        factory = viewModelFactory {
            initializer { AiStudioViewModel(GeminiTutorService()) }
        }
    )

    val units by ivritViewModel.units.collectAsStateWithLifecycle()
    val lessons by ivritViewModel.lessons.collectAsStateWithLifecycle()
    val allWords by ivritViewModel.allWords.collectAsStateWithLifecycle()
    val vocabSearchQuery by ivritViewModel.vocabSearchQuery.collectAsStateWithLifecycle()
    val dictionaryResults by ivritViewModel.dictionaryResults.collectAsStateWithLifecycle()
    val dictionaryEntryCount by ivritViewModel.dictionaryEntryCount.collectAsStateWithLifecycle()
    val dictionaryPartsOfSpeech by ivritViewModel.dictionaryPartsOfSpeech.collectAsStateWithLifecycle()
    val dictionaryQuery by ivritViewModel.dictionaryQuery.collectAsStateWithLifecycle()
    val dictionaryPosFilter by ivritViewModel.dictionaryPosFilter.collectAsStateWithLifecycle()
    val dictionaryFavoritesOnly by ivritViewModel.dictionaryFavoritesOnly.collectAsStateWithLifecycle()
    val selectedDictionaryEntry by ivritViewModel.selectedDictionaryEntry.collectAsStateWithLifecycle()
    val achievements by ivritViewModel.achievements.collectAsStateWithLifecycle()
    val streakState by ivritViewModel.streakState.collectAsStateWithLifecycle()
    val activityStreak by ivritViewModel.activityStreakSnapshot.collectAsStateWithLifecycle()
    val weeklyMinutesLog by ivritViewModel.weeklyMinutesLog.collectAsStateWithLifecycle()
    val profileState by ivritViewModel.profileState.collectAsStateWithLifecycle()
    val wordProgressState by ivritViewModel.wordProgressState.collectAsStateWithLifecycle()
    val lessonProgressState by ivritViewModel.lessonProgressState.collectAsStateWithLifecycle()
    val activityState by ivritViewModel.activityState.collectAsStateWithLifecycle()
    val lessonSession by ivritViewModel.lessonSession.collectAsStateWithLifecycle()
    val dailyChallengeState by ivritViewModel.dailyChallengeState.collectAsStateWithLifecycle()
    val practiceState by ivritViewModel.practiceState.collectAsStateWithLifecycle()
    val isAudioPlaying by ivritViewModel.isAudioPlaying.collectAsStateWithLifecycle()
    val isOnline by ivritViewModel.isOnline.collectAsStateWithLifecycle()
    val reminderWorkScheduled by ivritViewModel.reminderWorkScheduled.collectAsStateWithLifecycle()
    val cachedLessonProgressMap by ivritViewModel.cachedLessonProgressMap.collectAsStateWithLifecycle()
    val localUserProgress by ivritViewModel.localUserProgress.collectAsStateWithLifecycle()
    val vocabularyLists by ivritViewModel.vocabularyListsWithWords.collectAsStateWithLifecycle()
    val selectedVocabularyListId by ivritViewModel.selectedVocabularyListId.collectAsStateWithLifecycle()
    val offlineCachedLessonCount by ivritViewModel.offlineCachedLessonCount.collectAsStateWithLifecycle()
    val pendingSyncCount by ivritViewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val syncWorkState by ivritViewModel.syncWorkState.collectAsStateWithLifecycle()
    val isSyncingNow by ivritViewModel.isSyncingNow.collectAsStateWithLifecycle()
    val statusBanner by ivritViewModel.statusBanner.collectAsStateWithLifecycle()
    val newlyUnlockedBadge by ivritViewModel.newlyUnlockedBadge.collectAsStateWithLifecycle()

    val chatState by aiViewModel.chatState.collectAsStateWithLifecycle()
    val liveVoiceState by aiViewModel.liveState.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableStateOf(MainTab.LEARN) }
    var showDailyGoalScreen by remember { mutableStateOf(false) }
    var showWeeklyProgressScreen by remember { mutableStateOf(false) }
    var showProfileScreen by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            ivritViewModel.clearBanner()
        }
    }

    val profile = (profileState as? UiState.Success)?.data
    val wordProgressList = (wordProgressState as? UiState.Success)?.data.orEmpty()
    val wordProgressMap = remember(wordProgressList) { wordProgressList.associateBy { it.wordId } }
    val lessonProgressList = (lessonProgressState as? UiState.Success)?.data.orEmpty()
    val lessonProgressMap = remember(lessonProgressList) { lessonProgressList.associateBy { it.lessonId } }
    val activityList = (activityState as? UiState.Success)?.data.orEmpty()
    val effectiveStreak = maxOf(
        streakState.currentStreak,
        activityStreak.currentStreak,
        localUserProgress?.currentStreakDays ?: 0,
        (profile?.currentStreak ?: 0L).toInt()
    )
    val recentlyPracticedCount = remember(allWords, wordProgressMap) {
        allWords.count { word ->
            val doc = wordProgressMap[word.wordId]
            word.reviewCount > 0 ||
                (doc?.reviewCount ?: 0L) > 0L ||
                !doc?.lastReviewedDayKey.isNullOrBlank()
        }
    }
    val wordsLearnedCount = remember(allWords, wordProgressMap) {
        val localLearnedIds = allWords
            .filter { it.masteryLevel >= 1 || it.reviewCount >= 1 }
            .map { it.wordId }
            .toSet()
        val cloudLearnedIds = wordProgressMap.values
            .filter { it.masteryLevel >= 1L || it.reviewCount >= 1L }
            .map { it.wordId }
            .toSet()
        (localLearnedIds + cloudLearnedIds).size
    }
    val perfectPronunciationsCount = remember(streakState, wordProgressList) {
        maxOf(
            streakState.perfectPronunciationCount,
            wordProgressList.count { it.pronunciationBestScore >= 95L }
        )
    }
    val unlockedBadgesCount = remember(achievements) { achievements.count { it.unlocked } }

    val isDarkActive = isAppInDarkTheme(preferences.themeMode)

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 700.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    GamifiedTopBar(
                        streak = effectiveStreak,
                        xpTotal = maxOf(
                            (profile?.xpTotal ?: 0L).toInt(),
                            localUserProgress?.totalXp ?: 0,
                            streakState.todayXpEarned
                        ),
                        isOnline = isOnline,
                        showNiqqud = preferences.showNiqqud,
                        isDarkTheme = isDarkActive,
                        onToggleNiqqud = ivritViewModel::toggleNiqqud,
                        onToggleTheme = { ivritViewModel.toggleDarkMode(isDarkActive) },
                        streakState = streakState,
                        onStreakCheckInClick = ivritViewModel::recordQuickStreakCheckIn,
                        unlockedBadgesCount = unlockedBadgesCount,
                        onOpenProfile = { showProfileScreen = true }
                    )
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            windowInsets = WindowInsets.navigationBars,
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            MainTab.entries.forEach { tab ->
                                val selected = selectedTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { selectedTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            MainTab.entries.forEach { tab ->
                                val selected = selectedTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { selectedTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("rail_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        // Surface Firestore error cleanly without crashing
                        val fsError = listOfNotNull(
                            (profileState as? UiState.Error)?.message,
                            (wordProgressState as? UiState.Error)?.message
                        ).firstOrNull()
                        if (fsError != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "Cloud sync notice: $fsError",
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }

                        val reminderSummary = if (preferences.reminderEnabled) {
                            "Daily reminder scheduled for ${
                                DailyGoalReminderScheduler.formatTime12Hour(
                                    preferences.reminderHour,
                                    preferences.reminderMinute
                                )
                            }"
                        } else {
                            null
                        }

                        when (selectedTab) {
                            MainTab.LEARN -> LearnPathScreen(
                                units = units,
                                lessons = lessons,
                                lessonProgressMap = lessonProgressMap,
                                cachedLessonProgressMap = cachedLessonProgressMap,
                                offlineCachedLessonCount = offlineCachedLessonCount,
                                pendingSyncCount = pendingSyncCount,
                                profile = profile,
                                streakState = streakState,
                                dailyGoalMinutes = preferences.dailyGoalMinutes,
                                dailyGoalXp = preferences.dailyGoalXp,
                                offlineCached = preferences.offlinePackEnabled,
                                onStartLesson = ivritViewModel::startLesson,
                                onOpenDailyPronunciation = { selectedTab = MainTab.PRACTICE },
                                onQuickStreakCheckIn = ivritViewModel::recordQuickStreakCheckIn,
                                onDailyGoalMinutesChange = ivritViewModel::setDailyGoalMinutes,
                                onDailyGoalChange = ivritViewModel::setDailyGoalXp,
                                reminderSummaryText = reminderSummary,
                                onOpenGoalScreen = { showDailyGoalScreen = true },
                                onOpenWeeklyProgress = { showWeeklyProgressScreen = true },
                                recentlyPracticedCount = recentlyPracticedCount,
                                onStartDailyChallenge = ivritViewModel::startDailyChallenge
                            )

                            MainTab.VOCABULARY -> VocabularyScreen(
                                allWords = allWords,
                                wordProgressMap = wordProgressMap,
                                showNiqqud = preferences.showNiqqud,
                                isAudioPlaying = isAudioPlaying,
                                onSpeakHebrew = ivritViewModel::speakHebrew,
                                onUpdateMasteryLevel = ivritViewModel::updateVocabularyMastery,
                                onAddCustomWord = ivritViewModel::addCustomVocabularyWord,
                                onPracticeWordPronunciation = { word ->
                                    ivritViewModel.selectPracticeWord(word)
                                    selectedTab = MainTab.PRACTICE
                                },
                                searchQuery = vocabSearchQuery,
                                onSearchQueryChange = ivritViewModel::setVocabSearchQuery,
                                dictionaryEntries = dictionaryResults,
                                dictionaryTotalCount = dictionaryEntryCount,
                                dictionaryPartsOfSpeech = dictionaryPartsOfSpeech,
                                dictionaryQuery = dictionaryQuery,
                                dictionaryPosFilter = dictionaryPosFilter,
                                dictionaryFavoritesOnly = dictionaryFavoritesOnly,
                                selectedDictionaryEntryId = selectedDictionaryEntry?.entryId,
                                onDictionaryQueryChange = ivritViewModel::setDictionaryQuery,
                                onDictionaryPosFilterSelect = ivritViewModel::setDictionaryPosFilter,
                                onDictionaryToggleFavorites = ivritViewModel::toggleDictionaryFavoritesOnly,
                                onDictionarySelectEntry = ivritViewModel::selectDictionaryEntry,
                                onDictionaryToggleBookmark = ivritViewModel::toggleDictionaryBookmark,
                                vocabularyLists = vocabularyLists,
                                selectedVocabularyListId = selectedVocabularyListId,
                                onSelectVocabularyList = ivritViewModel::selectVocabularyList,
                                onCreateVocabularyList = { title, hebTitle, desc ->
                                    ivritViewModel.createVocabularyList(title, hebTitle, desc)
                                },
                                onAddWordToVocabularyList = ivritViewModel::addWordToVocabularyList
                            )

                            MainTab.PRACTICE -> PracticeSpeakScreen(
                                allWords = allWords,
                                wordProgressMap = wordProgressMap,
                                practiceState = practiceState,
                                liveVoiceState = liveVoiceState,
                                showNiqqud = preferences.showNiqqud,
                                isAudioPlaying = isAudioPlaying,
                                onSelectWord = ivritViewModel::selectPracticeWord,
                                onSpeakHebrew = ivritViewModel::speakHebrew,
                                onStartPracticeRecording = ivritViewModel::startPracticeRecording,
                                onStopPracticeRecording = ivritViewModel::stopAndEvaluatePractice,
                                onStartLiveCall = aiViewModel::startLiveConversation,
                                onEndLiveCall = { aiViewModel.endLiveConversation() },
                                onNextWord = ivritViewModel::selectNextPracticeWord,
                                onPreviousWord = ivritViewModel::selectPreviousPracticeWord,
                                onReplayUserRecording = ivritViewModel::playLastUserRecording,
                                onPronunciationActivityResult = ivritViewModel::recordExternalPronunciationResult
                            )

                            MainTab.TUTOR -> TutorChatScreen(
                                chatState = chatState,
                                onSwitchPersona = aiViewModel::switchPersona,
                                onSendMessage = aiViewModel::sendChatMessage,
                                onSpeakHebrew = ivritViewModel::speakHebrew
                            )

                            MainTab.DASHBOARD -> ProgressDashboardScreen(
                                userEmail = userEmail,
                                profile = profile,
                                allWords = allWords,
                                achievements = achievements,
                                wordProgressList = wordProgressList,
                                activityList = activityList,
                                preferences = preferences,
                                isOnline = isOnline,
                                offlineCachedLessonCount = offlineCachedLessonCount,
                                pendingSyncCount = pendingSyncCount,
                                syncWorkState = syncWorkState,
                                isSyncingNow = isSyncingNow,
                                onPracticeWord = { word ->
                                    ivritViewModel.selectPracticeWord(word)
                                    selectedTab = MainTab.PRACTICE
                                },
                                onThemeChange = ivritViewModel::setThemeMode,
                                onToggleDynamicColor = ivritViewModel::toggleDynamicColor,
                                onDailyGoalMinutesChange = ivritViewModel::setDailyGoalMinutes,
                                onDailyGoalChange = ivritViewModel::setDailyGoalXp,
                                onOpenGoalScreen = { showDailyGoalScreen = true },
                                onOpenWeeklyProgress = { showWeeklyProgressScreen = true },
                                onOpenProfile = { showProfileScreen = true },
                                onToggleOfflinePack = ivritViewModel::toggleOfflinePack,
                                onSyncPendingNow = ivritViewModel::syncPendingProgressNow,
                                onRefreshOfflineCache = ivritViewModel::refreshOfflineLessonCache,
                                onSignOut = {
                                    aiViewModel.endLiveConversation()
                                    signOut(credentialManager = credentialManager, scope = scope)
                                }
                            )
                        }
                    }
                }
            }
        }

        if (showProfileScreen && !showWeeklyProgressScreen && !showDailyGoalScreen && lessonSession == null && dailyChallengeState == null) {
            UserProfileScreen(
                displayName = userDisplayName.ifBlank { profile?.displayName ?: "Hebrew Learner" },
                userEmail = userEmail,
                profile = profile,
                streakState = streakState,
                achievements = achievements,
                wordsLearnedCount = wordsLearnedCount,
                perfectPronunciationsCount = perfectPronunciationsCount,
                weeklyLogs = weeklyMinutesLog,
                onOpenPronunciationStudio = {
                    showProfileScreen = false
                    selectedTab = MainTab.PRACTICE
                },
                onOpenWeeklyChart = { showWeeklyProgressScreen = true },
                onOpenGoalSettings = { showDailyGoalScreen = true },
                onSignOut = {
                    showProfileScreen = false
                    aiViewModel.endLiveConversation()
                    signOut(credentialManager = credentialManager, scope = scope)
                },
                onBack = { showProfileScreen = false }
            )
        }

        if (showWeeklyProgressScreen && !showDailyGoalScreen && lessonSession == null && dailyChallengeState == null) {
            WeeklyProgressScreen(
                weeklyLogs = weeklyMinutesLog,
                dailyGoalMinutes = preferences.dailyGoalMinutes,
                streakState = streakState,
                onLogStudyMinutes = ivritViewModel::logWeeklyStudyMinutes,
                onOpenGoalSettings = { showDailyGoalScreen = true },
                onBack = { showWeeklyProgressScreen = false }
            )
        }

        if (showDailyGoalScreen && lessonSession == null && dailyChallengeState == null) {
            val todayXp = maxOf((profile?.todayXp ?: 0L).toInt(), streakState.todayXpEarned)
            val completedLessonsCount = lessons.count { lesson ->
                (lessonProgressMap[lesson.lessonId]?.completed == true) ||
                    (cachedLessonProgressMap[lesson.lessonId]?.completed == true)
            }.coerceAtLeast(lessonProgressMap.values.count { it.completed })
            DailyGoalScreen(
                preferences = preferences,
                streakState = streakState,
                todayXp = todayXp,
                completedLessonsCount = completedLessonsCount,
                totalLessonsCount = lessons.size.coerceAtLeast(10),
                onSelectGoalMinutes = ivritViewModel::setDailyGoalMinutes,
                onUpdateReminderSchedule = ivritViewModel::updateDailyReminderSchedule,
                onSendTestReminder = ivritViewModel::sendTestDailyReminder,
                onBack = { showDailyGoalScreen = false },
                isWorkManagerScheduled = reminderWorkScheduled
            )
        }

        val activeChallenge = dailyChallengeState
        if (activeChallenge != null && lessonSession == null) {
            DailyChallengeScreen(
                state = activeChallenge,
                showNiqqud = preferences.showNiqqud,
                isAudioPlaying = isAudioPlaying,
                onSpeakHebrew = ivritViewModel::speakHebrew,
                onSelectAndSubmitAnswer = ivritViewModel::submitDailyChallengeAnswer,
                onNextQuestion = ivritViewModel::advanceDailyChallenge,
                onRestartChallenge = ivritViewModel::startDailyChallenge,
                onExit = ivritViewModel::closeDailyChallenge
            )
        }

        val activeLesson = lessonSession
        if (activeLesson != null) {
            LessonSessionOverlay(
                session = activeLesson,
                showNiqqud = preferences.showNiqqud,
                isAudioPlaying = isAudioPlaying,
                onSpeakHebrew = ivritViewModel::speakHebrew,
                onSelectOption = ivritViewModel::selectExerciseOption,
                onCheckAnswer = ivritViewModel::checkSelectedExercise,
                onLoadQuickHint = ivritViewModel::loadQuickHintForCurrentExercise,
                onStartSpeech = ivritViewModel::startRecordingForLessonSpeech,
                onStopSpeech = ivritViewModel::stopAndEvaluateLessonSpeech,
                onContinue = ivritViewModel::advanceLessonExercise,
                onExit = ivritViewModel::exitLesson
            )
        }

        val unlockedBadge = newlyUnlockedBadge
        if (unlockedBadge != null) {
            BadgeUnlockedCelebrationDialog(
                badge = unlockedBadge,
                onViewProfile = {
                    ivritViewModel.dismissNewlyUnlockedBadge()
                    showWeeklyProgressScreen = false
                    showDailyGoalScreen = false
                    showProfileScreen = true
                },
                onDismiss = ivritViewModel::dismissNewlyUnlockedBadge
            )
        }
    }
}
