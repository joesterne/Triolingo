package com.example.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.WorkInfo
import com.example.data.ai.AudioRecorderHelper
import com.example.data.ai.GeminiTutorService
import com.example.data.ai.HebrewAudioPlayer
import com.example.data.ai.PronunciationEvaluation
import com.example.data.local.AchievementBadgeEntity
import com.example.data.local.CachedLessonProgressEntity
import com.example.data.local.CachedLessonWithWords
import com.example.data.local.ActivityStreakSnapshot
import com.example.data.local.DailyMinutesLogEntry
import com.example.data.local.DailyStreakState
import com.example.data.local.DictionaryEntryEntity
import com.example.data.local.HebrewLessonEntity
import com.example.data.local.HebrewUnitEntity
import com.example.data.local.HebrewWordEntity
import com.example.data.local.LessonStatus
import com.example.data.local.LocalCurriculumRepository
import com.example.data.local.StreakDataStoreRepository
import com.example.data.local.StreakManager
import com.example.data.local.StudyPreferences
import com.example.data.local.ThemePreferencesRepository
import com.example.data.local.UserProgressEntity
import com.example.data.local.VocabularyListWithWords
import com.example.data.remote.FirestoreSyncRepository
import com.example.data.remote.LessonProgressDoc
import com.example.data.remote.StudyActivityDoc
import com.example.data.remote.UserStudyProfile
import com.example.data.remote.WordProgressDoc
import com.example.notifications.DailyGoalReminderScheduler
import com.example.sync.FirestoreGatewayAdapter
import com.example.sync.OfflineProgressSyncEngine
import com.example.sync.ProgressSyncScheduler
import com.example.ui.state.DailyChallengeAnswerRecord
import com.example.ui.state.DailyChallengeGenerator
import com.example.ui.state.DailyChallengeState
import com.example.ui.state.ExerciseType
import com.example.ui.state.LessonExercise
import com.example.ui.state.LessonSessionState
import com.example.ui.state.PracticePronunciationState
import com.example.ui.state.PronunciationAttempt
import com.example.ui.state.UiState
import com.example.ui.theme.ThemeMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout

private const val TAG = "IvritViewModel"

class IvritViewModel(
    private val appContext: Context,
    private val currentUserId: String,
    private val displayName: String,
    private val localRepo: LocalCurriculumRepository,
    private val syncRepo: FirestoreSyncRepository,
    private val prefsRepo: ThemePreferencesRepository,
    private val geminiService: GeminiTutorService,
    private val audioPlayer: HebrewAudioPlayer,
    private val streakRepo: StreakDataStoreRepository = StreakDataStoreRepository(appContext),
    private val streakManager: StreakManager = StreakManager(appContext)
) : ViewModel() {

    private val recorder = AudioRecorderHelper()

    val units: StateFlow<List<HebrewUnitEntity>> = localRepo.units
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val lessons: StateFlow<List<HebrewLessonEntity>> = localRepo.lessons
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val cachedLessonsWithWords: StateFlow<List<CachedLessonWithWords>> =
        localRepo.cachedLessonsWithWords
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val offlineCachedLessonCount: StateFlow<Int> = localRepo.offlineCachedLessonCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val cachedLessonProgressMap: StateFlow<Map<String, CachedLessonProgressEntity>> =
        localRepo.cachedLessonProgress
            .map { list -> list.associateBy { it.lessonId } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())

    val completedLessonsCount: StateFlow<Int> = localRepo.completedLessonsCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val inProgressLessonsCount: StateFlow<Int> = localRepo.inProgressLessonsCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val localUserProgress: StateFlow<UserProgressEntity?> =
        localRepo.observeUserProgress(currentUserId.ifBlank { "local_user" })
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val vocabularyListsWithWords: StateFlow<List<VocabularyListWithWords>> =
        localRepo.vocabularyListsWithWords
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _selectedVocabularyListId = MutableStateFlow<String?>(null)
    val selectedVocabularyListId: StateFlow<String?> = _selectedVocabularyListId.asStateFlow()

    val pendingSyncCount: StateFlow<Int> = localRepo.observePendingSyncCount(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val syncWorkState: StateFlow<WorkInfo.State?> =
        ProgressSyncScheduler.observeSyncWorkInfo(appContext)
            .map { it?.state }
            .catch { emit(null) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val _isSyncingNow = MutableStateFlow(false)
    val isSyncingNow: StateFlow<Boolean> = _isSyncingNow.asStateFlow()

    val allWords: StateFlow<List<HebrewWordEntity>> = localRepo.allWords
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _vocabSearchQuery = MutableStateFlow("")
    val vocabSearchQuery: StateFlow<String> = _vocabSearchQuery.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val filteredVocabularyWords: StateFlow<List<HebrewWordEntity>> = _vocabSearchQuery
        .flatMapLatest { query -> localRepo.searchVocabularyWords(query) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // --- Searchable Offline Hebrew Dictionary (Room-backed) ---

    private val _dictionaryQuery = MutableStateFlow("")
    val dictionaryQuery: StateFlow<String> = _dictionaryQuery.asStateFlow()

    private val _dictionaryPosFilter = MutableStateFlow("")
    val dictionaryPosFilter: StateFlow<String> = _dictionaryPosFilter.asStateFlow()

    private val _dictionaryFavoritesOnly = MutableStateFlow(false)
    val dictionaryFavoritesOnly: StateFlow<Boolean> = _dictionaryFavoritesOnly.asStateFlow()

    private val _selectedDictionaryEntry = MutableStateFlow<DictionaryEntryEntity?>(null)
    val selectedDictionaryEntry: StateFlow<DictionaryEntryEntity?> = _selectedDictionaryEntry.asStateFlow()

    val dictionaryEntryCount: StateFlow<Int> = localRepo.dictionaryEntryCount
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)

    val dictionaryPartsOfSpeech: StateFlow<List<String>> = localRepo.dictionaryPartsOfSpeech
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val dictionaryResults: StateFlow<List<DictionaryEntryEntity>> = combine(
        _dictionaryQuery,
        _dictionaryPosFilter,
        _dictionaryFavoritesOnly
    ) { query, pos, favOnly -> Triple(query, pos, favOnly) }
        .flatMapLatest { (query, pos, favOnly) ->
            localRepo.searchOfflineDictionary(
                query = query,
                partOfSpeechFilter = pos,
                favoritesOnly = favOnly
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val achievements: StateFlow<List<AchievementBadgeEntity>> = localRepo.achievements
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val preferences: StateFlow<StudyPreferences> = prefsRepo.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StudyPreferences())

    val streakState: StateFlow<DailyStreakState> = streakRepo.streakStateFlow
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            DailyStreakState(
                recentWeekDays = StreakDataStoreRepository.buildRecentWeekDays(
                    todayKey = StreakDataStoreRepository.currentDayKey(),
                    completedDayKeys = emptySet()
                )
            )
        )

    val activityStreakSnapshot: StateFlow<ActivityStreakSnapshot> = streakManager.streakSnapshotFlow
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            ActivityStreakSnapshot()
        )

    val weeklyMinutesLog: StateFlow<List<DailyMinutesLogEntry>> = streakRepo.weeklyMinutesLogFlow
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            StreakDataStoreRepository.buildWeeklyMinutesLog(
                todayKey = StreakDataStoreRepository.currentDayKey(),
                minutesByDay = emptyMap()
            )
        )

    val profileState: StateFlow<UiState<UserStudyProfile?>> = syncRepo.observeProfile(currentUserId)
        .map<UserStudyProfile?, UiState<UserStudyProfile?>> { UiState.Success(it) }
        .catch { error -> emit(unwrapFirestoreError(error, "Failed to sync profile")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val wordProgressState: StateFlow<UiState<List<WordProgressDoc>>> =
        syncRepo.observeWordProgress(currentUserId)
            .map<List<WordProgressDoc>, UiState<List<WordProgressDoc>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFirestoreError(error, "Failed to sync word mastery")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val lessonProgressState: StateFlow<UiState<List<LessonProgressDoc>>> =
        syncRepo.observeLessonProgress(currentUserId)
            .map<List<LessonProgressDoc>, UiState<List<LessonProgressDoc>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFirestoreError(error, "Failed to sync lesson progress")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val activityState: StateFlow<UiState<List<StudyActivityDoc>>> =
        syncRepo.observeStudyActivity(currentUserId)
            .map<List<StudyActivityDoc>, UiState<List<StudyActivityDoc>>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFirestoreError(error, "Failed to sync study activity")) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    private val _lessonSession = MutableStateFlow<LessonSessionState?>(null)
    val lessonSession: StateFlow<LessonSessionState?> = _lessonSession.asStateFlow()

    private val _dailyChallengeState = MutableStateFlow<DailyChallengeState?>(null)
    val dailyChallengeState: StateFlow<DailyChallengeState?> = _dailyChallengeState.asStateFlow()

    private val _practiceState = MutableStateFlow(PracticePronunciationState())
    val practiceState: StateFlow<PracticePronunciationState> = _practiceState.asStateFlow()

    private val _isAudioPlaying = MutableStateFlow(false)
    val isAudioPlaying: StateFlow<Boolean> = _isAudioPlaying.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _newlyUnlockedBadge = MutableStateFlow<AchievementBadgeEntity?>(null)
    val newlyUnlockedBadge: StateFlow<AchievementBadgeEntity?> = _newlyUnlockedBadge.asStateFlow()

    val reminderWorkScheduled: StateFlow<Boolean> =
        DailyGoalReminderScheduler.observeDailyReminderWorkInfo(appContext)
            .map { info ->
                info != null && (info.state == WorkInfo.State.ENQUEUED || info.state == WorkInfo.State.RUNNING)
            }
            .catch { emit(false) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    private val _isOnline = MutableStateFlow(checkOnline())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    private val syncEngine = OfflineProgressSyncEngine(
        localRepo = localRepo,
        remoteGateway = FirestoreGatewayAdapter(syncRepo)
    )

    init {
        registerConnectivityObserver()
        viewModelScope.launch {
            localRepo.ensureSeeded()
            val resolvedUid = currentUserId.ifBlank { "local_user" }
            if (localRepo.getUserProgressSnapshot(resolvedUid) == null) {
                localRepo.upsertUserProgressSnapshot(
                    UserProgressEntity(
                        userId = resolvedUid,
                        displayName = displayName.ifBlank { "Hebrew Learner" }
                    )
                )
            }
            streakManager.recordAppActivity()
            streakRepo.validateStreakForToday()
            refreshAchievements()
            val prefs = prefsRepo.preferencesFlow.first()
            if (prefs.reminderEnabled) {
                DailyGoalReminderScheduler.scheduleDailyReminder(
                    context = appContext,
                    hour = prefs.reminderHour,
                    minute = prefs.reminderMinute,
                    dailyGoalMinutes = prefs.dailyGoalMinutes
                )
            }
            if (checkOnline()) {
                syncRepo.ensureUserProfile(
                    userId = currentUserId,
                    displayName = displayName,
                    themePreference = prefs.themeMode.name,
                    dailyGoalXp = prefs.dailyGoalXp
                )
            }
            if (localRepo.getPendingSyncsForUser(currentUserId).isNotEmpty()) {
                ProgressSyncScheduler.scheduleSyncWhenConnected(appContext, currentUserId)
                if (checkOnline()) {
                    flushPendingSyncsInternal(showBannerOnEmpty = false)
                }
            }
        }
        viewModelScope.launch {
            profileState.collect { state ->
                val prof = (state as? UiState.Success)?.data ?: return@collect
                val activityDocs = (activityState.value as? UiState.Success)?.data ?: emptyList()
                val activityDays = activityDocs.map { it.dayKey }.toSet()
                val cloudMinutesByDay = activityDocs.associate { doc ->
                    val derivedMins = ((doc.xpEarned.toInt() + 4) / 5).coerceAtLeast(
                        if (doc.xpEarned > 0L || doc.reviewsCompleted > 0L) 1 else 0
                    )
                    doc.dayKey to derivedMins
                }
                streakRepo.syncWithCloudProfile(
                    cloudCurrentStreak = prof.currentStreak.toInt(),
                    cloudLongestStreak = prof.longestStreak.toInt(),
                    cloudLastStudyDayKey = prof.lastStudyDayKey,
                    cloudTodayXp = prof.todayXp.toInt(),
                    cloudActivityDayKeys = activityDays,
                    cloudMinutesByDay = cloudMinutesByDay
                )
                val resolvedUid = currentUserId.ifBlank { "local_user" }
                val existingLocal = localRepo.getUserProgressSnapshot(resolvedUid)
                localRepo.upsertUserProgressSnapshot(
                    (existingLocal ?: UserProgressEntity(userId = resolvedUid)).copy(
                        displayName = prof.displayName.ifBlank { displayName.ifBlank { "Hebrew Learner" } },
                        totalXp = maxOf(existingLocal?.totalXp ?: 0, prof.xpTotal.toInt()),
                        currentStreakDays = maxOf(existingLocal?.currentStreakDays ?: 0, prof.currentStreak.toInt()),
                        longestStreakDays = maxOf(existingLocal?.longestStreakDays ?: 0, prof.longestStreak.toInt()),
                        dailyGoalXp = prof.dailyGoalXp.toInt().coerceAtLeast(10),
                        lastStudyDayKey = prof.lastStudyDayKey.ifBlank { existingLocal?.lastStudyDayKey.orEmpty() },
                        pendingCloudSync = false
                    )
                )
                refreshAchievements()
            }
        }
        viewModelScope.launch {
            wordProgressState.collect { state ->
                val list = (state as? UiState.Success)?.data ?: return@collect
                localRepo.syncMasteryFromCloud(list)
                refreshAchievements()
            }
        }
        viewModelScope.launch {
            lessonProgressState.collect { state ->
                val list = (state as? UiState.Success)?.data ?: return@collect
                localRepo.syncLessonProgressFromCloud(list)
            }
        }
    }

    private suspend fun refreshAchievements() {
        val cloudStreak = ((profileState.value as? UiState.Success)?.data?.longestStreak ?: 0L).toInt()
        val appStreak = activityStreakSnapshot.value
        val bestConsecutiveDays = maxOf(
            streakState.value.currentStreak,
            maxOf(
                maxOf(streakState.value.longestStreak, cloudStreak),
                maxOf(appStreak.currentStreak, appStreak.longestStreak)
            )
        )
        val cloudWordDocs = (wordProgressState.value as? UiState.Success)?.data ?: emptyList()
        val cloudMasteryMap = cloudWordDocs.associate { it.wordId to it.masteryLevel.toInt() }
        val cloudLearnedWordIds = cloudWordDocs
            .filter { it.reviewCount > 0L || it.masteryLevel > 0L }
            .map { it.wordId }
            .toSet()
        val cloudPerfectPronunciations = cloudWordDocs.count { it.pronunciationBestScore >= 95L }
        val totalPerfectPronunciations = maxOf(
            streakState.value.perfectPronunciationCount,
            cloudPerfectPronunciations
        )
        val newlyUnlocked = localRepo.evaluateAndUnlockAchievements(
            consecutiveLearningDays = bestConsecutiveDays,
            cloudMasteryByWordId = cloudMasteryMap,
            perfectPronunciationCount = totalPerfectPronunciations,
            cloudLearnedWordIds = cloudLearnedWordIds
        )
        if (newlyUnlocked.isNotEmpty()) {
            val totalBonusXp = newlyUnlocked.sumOf { it.xpBonus }
            if (totalBonusXp > 0) {
                streakRepo.recordDailyStudyActivity(xpEarned = totalBonusXp, minutesPracticed = 0)
            }
            val firstBadge = newlyUnlocked.first()
            _newlyUnlockedBadge.value = firstBadge
            _statusBanner.value = "Badge Unlocked: ${firstBadge.title} (+${firstBadge.xpBonus} XP)!"
        }
    }

    fun dismissNewlyUnlockedBadge() {
        _newlyUnlockedBadge.value = null
    }

    private fun unwrapFirestoreError(error: Throwable, fallback: String): UiState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, fallback, root)
        return UiState.Error(root.message ?: fallback)
    }

    private fun registerConnectivityObserver() {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                val wasOffline = !_isOnline.value
                _isOnline.value = true
                if (wasOffline) {
                    viewModelScope.launch {
                        if (localRepo.getPendingSyncsForUser(currentUserId).isNotEmpty()) {
                            ProgressSyncScheduler.scheduleSyncWhenConnected(appContext, currentUserId)
                            flushPendingSyncsInternal(showBannerOnEmpty = false)
                        }
                    }
                }
            }

            override fun onLost(network: Network) {
                _isOnline.value = checkOnline()
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                val hasInternet = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                val wasOffline = !_isOnline.value
                _isOnline.value = hasInternet
                if (wasOffline && hasInternet) {
                    viewModelScope.launch {
                        if (localRepo.getPendingSyncsForUser(currentUserId).isNotEmpty()) {
                            ProgressSyncScheduler.scheduleSyncWhenConnected(appContext, currentUserId)
                            flushPendingSyncsInternal(showBannerOnEmpty = false)
                        }
                    }
                }
            }
        }
        networkCallback = callback
        try {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, callback)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to register NetworkCallback: ${e.message}")
            networkCallback = null
        }
    }

    fun refreshConnectivity() {
        val online = checkOnline()
        _isOnline.value = online
        if (online) {
            viewModelScope.launch {
                if (localRepo.getPendingSyncsForUser(currentUserId).isNotEmpty()) {
                    ProgressSyncScheduler.scheduleSyncWhenConnected(appContext, currentUserId)
                    flushPendingSyncsInternal(showBannerOnEmpty = false)
                }
            }
        }
    }

    private fun checkOnline(): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun syncPendingProgressNow() {
        viewModelScope.launch {
            refreshConnectivity()
            if (!_isOnline.value) {
                ProgressSyncScheduler.scheduleSyncWhenConnected(appContext, currentUserId)
                _statusBanner.value = "Offline — WorkManager will sync queued progress to Firestore when internet returns."
                return@launch
            }
            flushPendingSyncsInternal(showBannerOnEmpty = true)
        }
    }

    private suspend fun flushPendingSyncsInternal(showBannerOnEmpty: Boolean) {
        if (_isSyncingNow.value) return
        _isSyncingNow.value = true
        try {
            val summary = syncEngine.syncPendingForUser(currentUserId)
            when {
                summary.syncedCount > 0 && summary.remainingCount == 0 -> {
                    _statusBanner.value = "Synced ${summary.syncedCount} offline progress update(s) to Firestore!"
                }
                summary.remainingCount > 0 -> {
                    ProgressSyncScheduler.scheduleSyncWhenConnected(appContext, currentUserId)
                    _statusBanner.value = "Synced ${summary.syncedCount} update(s); ${summary.remainingCount} queued for retry."
                }
                showBannerOnEmpty -> {
                    _statusBanner.value = "All Hebrew progress is up to date in Firestore."
                }
            }
        } finally {
            _isSyncingNow.value = false
        }
    }

    private suspend fun syncWordReviewWithOfflineQueue(
        wordId: String,
        hebrewText: String,
        isCorrect: Boolean,
        pronunciationScore: Int?,
        xpAwarded: Int
    ) {
        _isOnline.value = checkOnline()
        if (_isOnline.value) {
            val res = syncRepo.recordWordReview(
                userId = currentUserId,
                wordId = wordId,
                hebrewText = hebrewText,
                isCorrect = isCorrect,
                pronunciationScore = pronunciationScore,
                xpAwarded = xpAwarded
            )
            if (res.isSuccess) return
        }
        localRepo.enqueueWordReviewSync(
            userId = currentUserId,
            wordId = wordId,
            hebrewText = hebrewText,
            isCorrect = isCorrect,
            pronunciationScore = pronunciationScore,
            xpAwarded = xpAwarded
        )
        ProgressSyncScheduler.scheduleSyncWhenConnected(appContext, currentUserId)
    }

    private suspend fun syncLessonCompletionWithOfflineQueue(
        lessonId: String,
        scorePercent: Int,
        xpEarned: Int,
        totalExercises: Int = 0
    ): Boolean {
        _isOnline.value = checkOnline()
        if (_isOnline.value) {
            val res = syncRepo.recordLessonCompletion(
                userId = currentUserId,
                lessonId = lessonId,
                scorePercent = scorePercent,
                xpEarned = xpEarned
            )
            if (res.isSuccess) {
                localRepo.recordLocalLessonCompletion(
                    lessonId = lessonId,
                    scorePercent = scorePercent,
                    xpEarned = xpEarned,
                    totalExercises = totalExercises,
                    pendingCloudSync = false
                )
                return true
            }
        }
        localRepo.recordLocalLessonCompletion(
            lessonId = lessonId,
            scorePercent = scorePercent,
            xpEarned = xpEarned,
            totalExercises = totalExercises,
            pendingCloudSync = true
        )
        localRepo.enqueueLessonCompletionSync(
            userId = currentUserId,
            lessonId = lessonId,
            scorePercent = scorePercent,
            xpEarned = xpEarned
        )
        ProgressSyncScheduler.scheduleSyncWhenConnected(appContext, currentUserId)
        return false
    }

    private suspend fun syncPreferencesWithOfflineQueue(
        themePreference: String,
        dailyGoalXp: Int
    ) {
        _isOnline.value = checkOnline()
        if (_isOnline.value) {
            val res = syncRepo.updatePreferences(currentUserId, themePreference, dailyGoalXp)
            if (res.isSuccess) return
        }
        localRepo.enqueuePreferencesSync(
            userId = currentUserId,
            themePreference = themePreference,
            dailyGoalXp = dailyGoalXp
        )
        ProgressSyncScheduler.scheduleSyncWhenConnected(appContext, currentUserId)
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            prefsRepo.setThemeMode(mode)
            syncPreferencesWithOfflineQueue(mode.name, preferences.value.dailyGoalXp)
        }
    }

    fun toggleDarkMode(currentlyDark: Boolean = preferences.value.themeMode == ThemeMode.DARK) {
        val next = if (currentlyDark) ThemeMode.LIGHT else ThemeMode.DARK
        setThemeMode(next)
    }

    fun toggleDynamicColor() {
        viewModelScope.launch {
            prefsRepo.setDynamicColor(!preferences.value.dynamicColor)
        }
    }

    fun toggleNiqqud() {
        viewModelScope.launch {
            prefsRepo.setShowNiqqud(!preferences.value.showNiqqud)
        }
    }

    fun setDailyGoalMinutes(minutes: Int) {
        viewModelScope.launch {
            val safeMinutes = minutes.coerceIn(5, 120)
            val derivedXp = (safeMinutes * 5).coerceIn(10, 500)
            prefsRepo.setDailyGoalMinutes(safeMinutes)
            syncPreferencesWithOfflineQueue(preferences.value.themeMode.name, derivedXp)
            val currentPrefs = preferences.value
            if (currentPrefs.reminderEnabled) {
                DailyGoalReminderScheduler.scheduleDailyReminder(
                    context = appContext,
                    hour = currentPrefs.reminderHour,
                    minute = currentPrefs.reminderMinute,
                    dailyGoalMinutes = safeMinutes
                )
            }
            _statusBanner.value = "Daily Hebrew goal saved: $safeMinutes min/day ($derivedXp XP)."
        }
    }

    fun updateDailyReminderSchedule(enabled: Boolean, hour: Int, minute: Int) {
        viewModelScope.launch {
            val safeHour = hour.coerceIn(0, 23)
            val safeMinute = minute.coerceIn(0, 59)
            prefsRepo.setReminderSettings(enabled, safeHour, safeMinute)
            if (enabled) {
                DailyGoalReminderScheduler.scheduleDailyReminder(
                    context = appContext,
                    hour = safeHour,
                    minute = safeMinute,
                    dailyGoalMinutes = preferences.value.dailyGoalMinutes
                )
                val formatted = DailyGoalReminderScheduler.formatTime12Hour(safeHour, safeMinute)
                _statusBanner.value = "Daily Hebrew reminder scheduled for $formatted."
            } else {
                DailyGoalReminderScheduler.cancelDailyReminder(appContext)
                _statusBanner.value = "Daily Hebrew practice reminders turned off."
            }
        }
    }

    fun sendTestDailyReminder() {
        if (DailyGoalReminderScheduler.hasNotificationPermission(appContext)) {
            DailyGoalReminderScheduler.enqueueImmediateReminderWork(
                context = appContext,
                dailyGoalMinutes = preferences.value.dailyGoalMinutes
            )
            _statusBanner.value = "Queued daily Hebrew streak reminder via WorkManager!"
        } else {
            _statusBanner.value = "Enable notification permission to preview reminder alerts."
        }
    }

    fun setDailyGoalXp(xp: Int) {
        viewModelScope.launch {
            prefsRepo.setDailyGoalXp(xp)
            syncPreferencesWithOfflineQueue(preferences.value.themeMode.name, xp)
        }
    }

    fun toggleOfflinePack() {
        viewModelScope.launch {
            val next = !preferences.value.offlinePackEnabled
            prefsRepo.setOfflinePackEnabled(next)
            localRepo.setOfflineCached(next)
            _statusBanner.value = if (next) {
                "All 10 Hebrew lessons & grammar notes cached in Room for offline study."
            } else {
                "Offline cache flag cleared (local curriculum remains accessible)."
            }
        }
    }

    fun refreshOfflineLessonCache() {
        viewModelScope.launch {
            prefsRepo.setOfflinePackEnabled(true)
            val count = localRepo.cacheAllLessonsForOffline()
            _statusBanner.value = "Cached $count Hebrew lessons & ${allWords.value.size} words in Room for offline access."
        }
    }

    fun speakHebrew(hebrewText: String) {
        viewModelScope.launch {
            if (_isAudioPlaying.value) return@launch
            _isAudioPlaying.value = true
            refreshConnectivity()
            try {
                if (_isOnline.value) {
                    val pcm = geminiService.synthesizeHebrewSpeech(hebrewText)
                    audioPlayer.playPcm24k(pcm)
                } else {
                    audioPlayer.speakOfflineFallback(hebrewText)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gemini TTS fallback to local TTS: ${e.message}")
                audioPlayer.speakOfflineFallback(hebrewText)
            } finally {
                _isAudioPlaying.value = false
            }
        }
    }

    // --- Interactive Lesson Runner ---

    fun startLesson(lesson: HebrewLessonEntity) {
        viewModelScope.launch {
            localRepo.ensureSeeded()
            val lessonWords = localRepo.getWordsForLesson(lesson.lessonId)
            val pool = allWords.value.ifEmpty { lessonWords }
            if (lessonWords.isEmpty()) return@launch

            val exercises = buildList {
                lessonWords.forEachIndexed { idx, word ->
                    val distractors = pool.filter { it.wordId != word.wordId }.shuffled().take(3)
                    val options = (distractors + word).shuffled()
                    val type = when (idx % 4) {
                        0 -> ExerciseType.MEANING_PICK
                        1 -> ExerciseType.LISTEN_AND_PICK
                        2 -> ExerciseType.HEBREW_SCRIPT_PICK
                        else -> ExerciseType.SPEAK_PRONOUNCE
                    }
                    val prompt = when (type) {
                        ExerciseType.MEANING_PICK -> "What does this Hebrew word mean?"
                        ExerciseType.LISTEN_AND_PICK -> "Listen and select the matching meaning"
                        ExerciseType.HEBREW_SCRIPT_PICK -> "Which Hebrew word means \"${word.english}\"?"
                        ExerciseType.SPEAK_PRONOUNCE -> "Read & pronounce this word aloud"
                    }
                    add(
                        LessonExercise(
                            id = "${lesson.lessonId}_ex_$idx",
                            type = type,
                            targetWord = word,
                            options = options,
                            promptText = prompt
                        )
                    )
                }
            }

            _lessonSession.value = LessonSessionState(
                lesson = lesson,
                exercises = exercises
            )
            localRepo.recordLessonInProgress(
                lessonId = lesson.lessonId,
                currentExerciseIndex = 0,
                totalExercises = exercises.size
            )
            localRepo.recordUserProgressActivity(
                userId = currentUserId.ifBlank { "local_user" },
                displayName = displayName,
                currentUnitId = lesson.unitId,
                currentLessonId = lesson.lessonId
            )
            // Auto-speak first audio exercise if it is LISTEN_AND_PICK
            exercises.firstOrNull()?.let { first ->
                if (first.type == ExerciseType.LISTEN_AND_PICK) {
                    speakHebrew(first.targetWord.hebrewWithNiqqud)
                }
            }
        }
    }

    fun selectExerciseOption(wordId: String) {
        _lessonSession.update { state ->
            if (state == null || state.answerChecked) return@update state
            state.copy(selectedWordId = wordId)
        }
    }

    fun checkSelectedExercise() {
        val state = _lessonSession.value ?: return
        val ex = state.currentExercise ?: return
        val selected = state.selectedWordId ?: return
        val isCorrect = selected == ex.targetWord.wordId
        val newHearts = if (isCorrect) state.heartsRemaining else (state.heartsRemaining - 1).coerceAtLeast(1)
        val newCorrect = if (isCorrect) state.correctCount + 1 else state.correctCount

        _lessonSession.value = state.copy(
            answerChecked = true,
            lastAnswerCorrect = isCorrect,
            heartsRemaining = newHearts,
            correctCount = newCorrect
        )

        viewModelScope.launch {
            val xpAwarded = if (isCorrect) 5 else 1
            localRepo.recordLocalWordReview(ex.targetWord.wordId, isCorrect)
            streakRepo.recordDailyStudyActivity(xpEarned = xpAwarded)
            refreshAchievements()
            syncWordReviewWithOfflineQueue(
                wordId = ex.targetWord.wordId,
                hebrewText = ex.targetWord.hebrewPlain,
                isCorrect = isCorrect,
                pronunciationScore = null,
                xpAwarded = xpAwarded
            )
        }
    }

    fun recordQuickStreakCheckIn() {
        viewModelScope.launch {
            val updated = streakRepo.recordDailyStudyActivity(xpEarned = 10)
            refreshAchievements()
            val firstWord = allWords.value.firstOrNull()
            if (firstWord != null) {
                syncWordReviewWithOfflineQueue(
                    wordId = firstWord.wordId,
                    hebrewText = firstWord.hebrewPlain,
                    isCorrect = true,
                    pronunciationScore = null,
                    xpAwarded = 10
                )
            }
            if (_statusBanner.value == null) {
                _statusBanner.value = "Daily Hebrew streak saved! ${updated.currentStreak}-day streak active."
            }
        }
    }

    fun logWeeklyStudyMinutes(minutes: Int) {
        val safeMinutes = minutes.coerceIn(1, 240)
        viewModelScope.launch {
            val updated = streakRepo.logPracticeMinutesForDay(minutes = safeMinutes)
            refreshAchievements()
            _statusBanner.value = "Logged +$safeMinutes min of Hebrew practice! Today: ${updated.todayMinutesPracticed} min."
        }
    }

    fun loadQuickHintForCurrentExercise() {
        val state = _lessonSession.value ?: return
        val ex = state.currentExercise ?: return
        if (state.isLoadingHint) return

        viewModelScope.launch {
            _lessonSession.update { it?.copy(isLoadingHint = true) }
            try {
                val hint = geminiService.fetchQuickWordHint(
                    hebrew = ex.targetWord.hebrewWithNiqqud,
                    transliteration = ex.targetWord.transliteration,
                    english = ex.targetWord.english
                )
                _lessonSession.update { it?.copy(isLoadingHint = false, quickHintText = hint) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _lessonSession.update {
                    it?.copy(
                        isLoadingHint = false,
                        quickHintText = ex.targetWord.pronunciationTip
                    )
                }
            }
        }
    }

    fun startRecordingForLessonSpeech() {
        if (!recorder.startRecording()) {
            _statusBanner.value = "Could not open microphone. Please verify audio permission."
        }
    }

    fun stopAndEvaluateLessonSpeech(recognizedTranscript: String?) {
        val state = _lessonSession.value ?: return
        val ex = state.currentExercise ?: return
        val wavBytes = recorder.stopAndBuildWav()
        viewModelScope.launch {
            _lessonSession.update { it?.copy(isEvaluatingSpeech = true) }
            try {
                val eval = geminiService.evaluatePronunciation(
                    wavBytes = wavBytes,
                    targetHebrew = ex.targetWord.hebrewWithNiqqud,
                    transliteration = ex.targetWord.transliteration,
                    english = ex.targetWord.english,
                    recognizedTranscript = recognizedTranscript
                )
                val passed = eval.passed || eval.score >= 65
                _lessonSession.update {
                    it?.copy(
                        isEvaluatingSpeech = false,
                        answerChecked = true,
                        lastAnswerCorrect = passed,
                        correctCount = if (passed) it.correctCount + 1 else it.correctCount,
                        pronunciationEval = eval
                    )
                }
                val xpAwarded = if (passed) 10 else 3
                localRepo.recordLocalWordReview(ex.targetWord.wordId, passed, eval.score)
                streakRepo.recordDailyStudyActivity(xpEarned = xpAwarded)
                if (eval.score >= 95) {
                    streakRepo.recordPerfectPronunciation()
                }
                refreshAchievements()
                syncWordReviewWithOfflineQueue(
                    wordId = ex.targetWord.wordId,
                    hebrewText = ex.targetWord.hebrewPlain,
                    isCorrect = passed,
                    pronunciationScore = eval.score,
                    xpAwarded = xpAwarded
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Pronunciation check failed", e)
                _lessonSession.update {
                    it?.copy(
                        isEvaluatingSpeech = false,
                        answerChecked = true,
                        lastAnswerCorrect = false,
                        pronunciationEval = PronunciationEvaluation(
                            score = 0,
                            heardHebrew = recognizedTranscript.orEmpty(),
                            accurateSounds = "Offline or connection unavailable",
                            improvementTip = e.localizedMessage ?: "Connect online for Gemini accent scoring.",
                            passed = false
                        )
                    )
                }
            }
        }
    }

    fun advanceLessonExercise() {
        val state = _lessonSession.value ?: return
        val nextIdx = state.currentIndex + 1
        if (nextIdx >= state.exercises.size) {
            val total = state.exercises.size.coerceAtLeast(1)
            val pct = ((state.correctCount * 100) / total).coerceIn(0, 100)
            val xp = state.lesson.xpReward + (state.correctCount * 2)
            _lessonSession.value = state.copy(isCompleted = true, xpEarned = xp)
            viewModelScope.launch {
                val studyUpdated = streakRepo.recordDailyStudyActivity(
                    xpEarned = xp,
                    minutesPracticed = state.lesson.estimatedMinutes.coerceAtLeast(1)
                )
                localRepo.recordUserProgressActivity(
                    userId = currentUserId.ifBlank { "local_user" },
                    displayName = displayName,
                    xpDelta = xp,
                    minutesDelta = state.lesson.estimatedMinutes.coerceAtLeast(1),
                    currentStreakDays = studyUpdated.currentStreak,
                    longestStreakDays = studyUpdated.longestStreak,
                    currentUnitId = state.lesson.unitId,
                    currentLessonId = state.lesson.lessonId,
                    lessonsCompletedIncrement = 1,
                    pendingCloudSync = !_isOnline.value
                )
                refreshAchievements()
                val synced = syncLessonCompletionWithOfflineQueue(
                    lessonId = state.lesson.lessonId,
                    scorePercent = pct,
                    xpEarned = xp,
                    totalExercises = state.exercises.size
                )
                if (!synced) {
                    _statusBanner.value = "Saved offline in Room; WorkManager will sync to Firestore when online."
                }
            }
        } else {
            _lessonSession.value = state.copy(
                currentIndex = nextIdx,
                selectedWordId = null,
                answerChecked = false,
                lastAnswerCorrect = false,
                pronunciationEval = null,
                quickHintText = null,
                isLoadingHint = false
            )
            viewModelScope.launch {
                localRepo.recordLessonInProgress(
                    lessonId = state.lesson.lessonId,
                    currentExerciseIndex = nextIdx,
                    totalExercises = state.exercises.size
                )
            }
            val nextEx = state.exercises[nextIdx]
            if (nextEx.type == ExerciseType.LISTEN_AND_PICK) {
                speakHebrew(nextEx.targetWord.hebrewWithNiqqud)
            }
        }
    }

    fun exitLesson() {
        _lessonSession.value = null
    }

    // --- Daily 5-Word Vocabulary Challenge ---

    fun startDailyChallenge() {
        viewModelScope.launch {
            localRepo.ensureSeeded()
            val words = allWords.value.ifEmpty { localRepo.allWords.first() }
            if (words.isEmpty()) {
                _statusBanner.value = "Vocabulary is still loading. Try again in a moment."
                return@launch
            }
            val progressMap = ((wordProgressState.value as? UiState.Success)?.data ?: emptyList())
                .associateBy { it.wordId }
            val challenge = DailyChallengeGenerator.buildFiveQuestionChallenge(
                allWords = words,
                wordProgressMap = progressMap,
                questionCount = 5
            )
            _dailyChallengeState.value = challenge
        }
    }

    fun submitDailyChallengeAnswer(selectedWordId: String) {
        val state = _dailyChallengeState.value ?: return
        if (state.isCompleted || state.isAnswered) return
        val question = state.currentQuestion ?: return

        val isCorrect = selectedWordId == question.targetWord.wordId
        val nextCombo = if (isCorrect) state.currentCombo + 1 else 0
        val nextBestCombo = maxOf(state.bestCombo, nextCombo)
        val xpAwarded = when {
            isCorrect && nextCombo >= 2 -> 12
            isCorrect -> 10
            else -> 2
        }
        val record = DailyChallengeAnswerRecord(
            questionNumber = question.questionNumber,
            targetWord = question.targetWord,
            selectedWordId = selectedWordId,
            isCorrect = isCorrect
        )

        _dailyChallengeState.value = state.copy(
            selectedOptionWordId = selectedWordId,
            isAnswered = true,
            lastAnswerCorrect = isCorrect,
            correctCount = if (isCorrect) state.correctCount + 1 else state.correctCount,
            currentCombo = nextCombo,
            bestCombo = nextBestCombo,
            xpEarned = state.xpEarned + xpAwarded,
            answerHistory = state.answerHistory + record
        )

        viewModelScope.launch {
            localRepo.recordLocalWordReview(question.targetWord.wordId, isCorrect)
            streakRepo.recordDailyStudyActivity(xpEarned = xpAwarded, minutesPracticed = 1)
            refreshAchievements()
            syncWordReviewWithOfflineQueue(
                wordId = question.targetWord.wordId,
                hebrewText = question.targetWord.hebrewPlain,
                isCorrect = isCorrect,
                pronunciationScore = null,
                xpAwarded = xpAwarded
            )
        }
    }

    fun advanceDailyChallenge() {
        val state = _dailyChallengeState.value ?: return
        if (!state.isAnswered || state.isCompleted) return
        val nextIndex = state.currentIndex + 1
        if (nextIndex >= state.questions.size) {
            _dailyChallengeState.value = state.copy(isCompleted = true)
            _statusBanner.value =
                "Daily 5-Word Challenge complete! Score: ${state.correctCount}/${state.totalQuestions} (+${state.xpEarned} XP)"
        } else {
            _dailyChallengeState.value = state.copy(
                currentIndex = nextIndex,
                selectedOptionWordId = null,
                isAnswered = false,
                lastAnswerCorrect = false
            )
        }
    }

    fun closeDailyChallenge() {
        _dailyChallengeState.value = null
    }

    // --- Daily Pronunciation Practice Studio ---

    fun selectPracticeWord(word: HebrewWordEntity) {
        _practiceState.update { prev ->
            PracticePronunciationState(
                selectedWord = word,
                hasRecordedAudio = prev.hasRecordedAudio,
                attemptHistory = prev.attemptHistory
            )
        }
    }

    fun selectNextPracticeWord() {
        val words = allWords.value
        if (words.isEmpty()) return
        val currentId = _practiceState.value.selectedWord?.wordId
        val idx = words.indexOfFirst { it.wordId == currentId }
        val nextWord = if (idx in words.indices) {
            words[(idx + 1) % words.size]
        } else {
            words.first()
        }
        selectPracticeWord(nextWord)
    }

    fun selectPreviousPracticeWord() {
        val words = allWords.value
        if (words.isEmpty()) return
        val currentId = _practiceState.value.selectedWord?.wordId
        val idx = words.indexOfFirst { it.wordId == currentId }
        val prevWord = if (idx > 0) {
            words[idx - 1]
        } else {
            words.last()
        }
        selectPracticeWord(prevWord)
    }

    fun playLastUserRecording() {
        val pcmBytes = recorder.getLastRecordedPcm()
        if (pcmBytes.isEmpty() || _practiceState.value.isPlayingUserRecording) return
        viewModelScope.launch {
            _practiceState.update { it.copy(isPlayingUserRecording = true) }
            try {
                audioPlayer.playPcm16k(pcmBytes)
            } finally {
                _practiceState.update { it.copy(isPlayingUserRecording = false) }
            }
        }
    }

    fun startPracticeRecording() {
        val started = recorder.startRecording()
        if (started) {
            _practiceState.update {
                it.copy(
                    isRecording = true,
                    liveAmplitude = 0f,
                    recordingDurationMs = 0L,
                    streamingFeedback = "",
                    evaluation = null,
                    errorMessage = null,
                    recognizedTranscript = null
                )
            }
        } else {
            _practiceState.update {
                it.copy(errorMessage = "Microphone unavailable. Check audio permission.")
            }
        }
    }

    fun stopAndEvaluatePractice(recognizedTranscript: String?) {
        val word = _practiceState.value.selectedWord ?: allWords.value.firstOrNull() ?: return
        val wavBytes = recorder.stopAndBuildWav()
        val hasAudio = recorder.getLastRecordedPcm().isNotEmpty()
        _practiceState.update {
            it.copy(
                isRecording = false,
                isEvaluating = true,
                liveAmplitude = 0f,
                hasRecordedAudio = hasAudio,
                streamingFeedback = "",
                recognizedTranscript = recognizedTranscript,
                errorMessage = null
            )
        }

        // Stream real-time coaching feedback tokens from Firebase AI SDK while structured evaluation runs
        viewModelScope.launch {
            val streamBuilder = StringBuilder()
            try {
                withTimeout(60_000L) {
                    geminiService.streamPronunciationCoaching(
                        wavBytes = wavBytes,
                        targetHebrew = word.hebrewWithNiqqud,
                        transliteration = word.transliteration,
                        english = word.english,
                        recognizedTranscript = recognizedTranscript
                    ).collect { chunk ->
                        if (chunk.isNotEmpty()) {
                            streamBuilder.append(chunk)
                            _practiceState.update { state ->
                                state.copy(streamingFeedback = streamBuilder.toString().trim())
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Streaming pronunciation coaching finished with note: ${e.message}")
            }
        }

        viewModelScope.launch {
            try {
                val eval = geminiService.evaluatePronunciation(
                    wavBytes = wavBytes,
                    targetHebrew = word.hebrewWithNiqqud,
                    transliteration = word.transliteration,
                    english = word.english,
                    recognizedTranscript = recognizedTranscript
                )
                val attempt = PronunciationAttempt(
                    id = "att_${System.currentTimeMillis()}",
                    wordId = word.wordId,
                    hebrewWord = word.hebrewWithNiqqud,
                    transliteration = word.transliteration,
                    score = eval.score,
                    passed = eval.passed
                )
                _practiceState.update { state ->
                    state.copy(
                        isEvaluating = false,
                        evaluation = eval,
                        attemptHistory = (listOf(attempt) + state.attemptHistory).take(8)
                    )
                }
                val xpAwarded = if (eval.passed) 12 else 4
                localRepo.recordLocalWordReview(word.wordId, eval.passed, eval.score)
                streakRepo.recordDailyStudyActivity(xpEarned = xpAwarded, minutesPracticed = 1)
                if (eval.score >= 95) {
                    streakRepo.recordPerfectPronunciation()
                }
                refreshAchievements()
                syncWordReviewWithOfflineQueue(
                    wordId = word.wordId,
                    hebrewText = word.hebrewPlain,
                    isCorrect = eval.passed,
                    pronunciationScore = eval.score,
                    xpAwarded = xpAwarded
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Pronunciation evaluation timed out", e)
                _practiceState.update {
                    it.copy(
                        isEvaluating = false,
                        errorMessage = "Pronunciation analysis timed out after 60 seconds. Please try again."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Practice pronunciation failed", e)
                _practiceState.update {
                    it.copy(
                        isEvaluating = false,
                        errorMessage = e.localizedMessage ?: "Pronunciation verification failed."
                    )
                }
            }
        }
    }

    fun recordExternalPronunciationResult(
        wordId: String?,
        targetHebrew: String,
        accuracyScore: Int,
        passed: Boolean
    ) {
        viewModelScope.launch {
            val safeScore = accuracyScore.coerceIn(0, 100)
            val xpAwarded = if (passed) 12 else 4
            val resolvedWord = wordId?.let { id -> allWords.value.firstOrNull { it.wordId == id } }
                ?: _practiceState.value.selectedWord
            val resolvedWordId = resolvedWord?.wordId ?: wordId

            if (!resolvedWordId.isNullOrBlank()) {
                localRepo.recordLocalWordReview(resolvedWordId, passed, safeScore)
            }
            streakRepo.recordDailyStudyActivity(xpEarned = xpAwarded, minutesPracticed = 1)
            if (safeScore >= 95) {
                streakRepo.recordPerfectPronunciation()
            }
            refreshAchievements()

            if (!resolvedWordId.isNullOrBlank()) {
                syncWordReviewWithOfflineQueue(
                    wordId = resolvedWordId,
                    hebrewText = resolvedWord?.hebrewPlain ?: targetHebrew,
                    isCorrect = passed,
                    pronunciationScore = safeScore,
                    xpAwarded = xpAwarded
                )
            }

            if (_statusBanner.value == null) {
                _statusBanner.value = if (passed) {
                    "Speech Studio score: $safeScore% (+$xpAwarded XP saved)!"
                } else {
                    "Speech Studio attempt logged: $safeScore% (+$xpAwarded XP)."
                }
            }
        }
    }

    // --- Vocabulary Bank Room Operations ---

    fun setVocabSearchQuery(query: String) {
        _vocabSearchQuery.value = query
    }

    fun updateVocabularyMastery(wordId: String, masteryLevel: Int) {
        viewModelScope.launch {
            localRepo.updateWordMasteryLevel(wordId, masteryLevel)
            streakRepo.recordDailyStudyActivity(xpEarned = 5, minutesPracticed = 1)
            refreshAchievements()
            val word = allWords.value.firstOrNull { it.wordId == wordId }
            if (word != null) {
                syncWordReviewWithOfflineQueue(
                    wordId = wordId,
                    hebrewText = word.hebrewPlain,
                    isCorrect = masteryLevel >= 3,
                    pronunciationScore = null,
                    xpAwarded = 5
                )
            }
            if (_statusBanner.value == null) {
                _statusBanner.value = "Updated mastery to ${masteryLevel.coerceIn(0, 5)}/5 in local database."
            }
        }
    }

    fun addCustomVocabularyWord(
        hebrew: String,
        transliteration: String,
        translation: String,
        exampleHebrew: String,
        exampleEnglish: String,
        masteryLevel: Int
    ) {
        viewModelScope.launch {
            val created = localRepo.addCustomVocabularyWord(
                hebrewWithNiqqud = hebrew,
                transliteration = transliteration,
                englishTranslation = translation,
                exampleHebrew = exampleHebrew,
                exampleEnglish = exampleEnglish,
                masteryLevel = masteryLevel
            )
            streakRepo.recordDailyStudyActivity(xpEarned = 10, minutesPracticed = 2)
            refreshAchievements()
            syncWordReviewWithOfflineQueue(
                wordId = created.wordId,
                hebrewText = created.hebrewPlain,
                isCorrect = masteryLevel >= 1,
                pronunciationScore = null,
                xpAwarded = 10
            )
            if (_statusBanner.value == null) {
                _statusBanner.value = "Added \"${created.hebrewWithNiqqud}\" (${created.english}) to your vocabulary!"
            }
        }
    }

    // --- Offline Vocabulary Lists (Room) ---

    fun selectVocabularyList(listId: String?) {
        _selectedVocabularyListId.value = listId
    }

    fun createVocabularyList(
        title: String,
        hebrewTitle: String = "",
        description: String = "",
        category: String = "Custom"
    ) {
        viewModelScope.launch {
            val created = localRepo.createVocabularyList(
                title = title,
                hebrewTitle = hebrewTitle,
                description = description,
                category = category
            )
            _selectedVocabularyListId.value = created.listId
            _statusBanner.value = "Created vocabulary list \"${created.title}\" offline in Room."
        }
    }

    fun addWordToVocabularyList(listId: String, wordId: String) {
        viewModelScope.launch {
            localRepo.addWordToVocabularyList(listId = listId, wordId = wordId)
            _statusBanner.value = "Saved word to offline vocabulary list."
        }
    }

    fun removeWordFromVocabularyList(listId: String, wordId: String) {
        viewModelScope.launch {
            localRepo.removeWordFromVocabularyList(listId = listId, wordId = wordId)
        }
    }

    fun toggleVocabularyListPinned(listId: String, currentlyPinned: Boolean) {
        viewModelScope.launch {
            localRepo.toggleVocabularyListPinned(listId = listId, pinned = !currentlyPinned)
        }
    }

    fun deleteVocabularyList(listId: String) {
        viewModelScope.launch {
            localRepo.deleteVocabularyList(listId)
            if (_selectedVocabularyListId.value == listId) {
                _selectedVocabularyListId.value = null
            }
        }
    }

    // --- Offline Dictionary Operations ---

    fun setDictionaryQuery(query: String) {
        _dictionaryQuery.value = query
    }

    fun setDictionaryPosFilter(partOfSpeech: String) {
        _dictionaryPosFilter.value = if (_dictionaryPosFilter.value == partOfSpeech) "" else partOfSpeech
    }

    fun toggleDictionaryFavoritesOnly() {
        _dictionaryFavoritesOnly.value = !_dictionaryFavoritesOnly.value
    }

    fun selectDictionaryEntry(entry: DictionaryEntryEntity?) {
        _selectedDictionaryEntry.value = entry
    }

    fun toggleDictionaryBookmark(entry: DictionaryEntryEntity) {
        viewModelScope.launch {
            val nextFav = !entry.isFavorite
            localRepo.toggleDictionaryBookmark(entry.entryId, nextFav)
            if (_selectedDictionaryEntry.value?.entryId == entry.entryId) {
                _selectedDictionaryEntry.value = entry.copy(isFavorite = nextFav)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        networkCallback?.let { cb ->
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            runCatching { cm?.unregisterNetworkCallback(cb) }
        }
        networkCallback = null
        audioPlayer.release()
    }
}
