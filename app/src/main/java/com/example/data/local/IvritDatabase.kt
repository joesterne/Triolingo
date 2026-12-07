package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.remote.LessonProgressDoc
import com.example.data.remote.WordProgressDoc
import kotlinx.coroutines.flow.Flow

@Database(
    entities = [
        HebrewUnitEntity::class,
        HebrewLessonEntity::class,
        HebrewWordEntity::class,
        CachedLessonProgressEntity::class,
        UserProgressEntity::class,
        VocabularyListEntity::class,
        VocabularyListWordCrossRef::class,
        PendingProgressSyncEntity::class,
        AchievementBadgeEntity::class,
        DictionaryEntryEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class IvritDatabase : RoomDatabase() {
    abstract fun ivritDao(): IvritDao

    companion object {
        @Volatile
        private var instance: IvritDatabase? = null

        fun getInstance(context: Context): IvritDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    IvritDatabase::class.java,
                    "ivrit_quest_offline.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}

class LocalCurriculumRepository(private val dao: IvritDao) {
    val units: Flow<List<HebrewUnitEntity>> = dao.observeUnits()
    val lessons: Flow<List<HebrewLessonEntity>> = dao.observeLessons()
    val cachedLessonsWithWords: Flow<List<CachedLessonWithWords>> = dao.observeCachedLessonsWithWords()
    val offlineCachedLessonCount: Flow<Int> = dao.observeOfflineCachedLessonCount()
    val cachedLessonProgress: Flow<List<CachedLessonProgressEntity>> = dao.observeCachedLessonProgress()
    val completedLessonsCount: Flow<Int> = dao.observeCompletedLessonsCount()
    val inProgressLessonsCount: Flow<Int> = dao.observeInProgressLessonsCount()
    val vocabularyListsWithWords: Flow<List<VocabularyListWithWords>> = dao.observeVocabularyListsWithWords()
    val allWords: Flow<List<HebrewWordEntity>> = dao.observeAllWords()
    val wordsByMastery: Flow<List<HebrewWordEntity>> = dao.observeWordsByMastery()
    val achievements: Flow<List<AchievementBadgeEntity>> = dao.observeAchievements()
    val allDictionaryEntries: Flow<List<DictionaryEntryEntity>> = dao.observeAllDictionaryEntries()
    val dictionaryEntryCount: Flow<Int> = dao.observeDictionaryCount()
    val dictionaryPartsOfSpeech: Flow<List<String>> = dao.observeDictionaryPartsOfSpeech()

    fun observeUserProgress(userId: String): Flow<UserProgressEntity?> =
        dao.observeUserProgress(userId)

    fun observeVocabularyListWithWords(listId: String): Flow<VocabularyListWithWords?> =
        dao.observeVocabularyListWithWords(listId)

    fun observeLessonProgressByStatus(status: String): Flow<List<CachedLessonProgressEntity>> =
        dao.observeLessonProgressByStatus(status)

    fun searchVocabularyWords(query: String): Flow<List<HebrewWordEntity>> {
        val trimmed = query.trim()
        return if (trimmed.isEmpty()) {
            dao.observeWordsByMastery()
        } else {
            dao.searchWords(trimmed)
        }
    }

    fun searchOfflineDictionary(
        query: String,
        partOfSpeechFilter: String = "",
        favoritesOnly: Boolean = false
    ): Flow<List<DictionaryEntryEntity>> {
        return dao.searchDictionaryEntries(
            query = query.trim(),
            posFilter = partOfSpeechFilter.trim(),
            favoritesOnly = favoritesOnly
        )
    }

    suspend fun getDictionaryEntryById(entryId: String): DictionaryEntryEntity? =
        dao.getDictionaryEntryById(entryId)

    suspend fun toggleDictionaryBookmark(entryId: String, isFavorite: Boolean) {
        dao.updateDictionaryFavorite(entryId, isFavorite)
    }

    fun observePendingSyncCount(userId: String): Flow<Int> = dao.observePendingSyncCount(userId)

    fun observePendingSyncs(userId: String): Flow<List<PendingProgressSyncEntity>> =
        dao.observePendingSyncsForUser(userId)

    suspend fun ensureSeeded() {
        val nowMs = System.currentTimeMillis()
        dao.insertUnitsIgnore(CurriculumSeed.units)
        val seededLessons = CurriculumSeed.lessons.map { lesson ->
            if (lesson.cachedAtEpochMs == 0L) lesson.copy(cachedAtEpochMs = nowMs) else lesson
        }
        dao.insertLessonsIgnore(seededLessons)
        seededLessons.forEach { lesson ->
            dao.updateLessonMetadata(
                lessonId = lesson.lessonId,
                title = lesson.title,
                subtitle = lesson.subtitle,
                grammarNote = lesson.grammarNote,
                wordCount = lesson.wordCount
            )
        }
        dao.insertWordsIgnore(CurriculumSeed.words)
        dao.insertAchievementsIgnore(CurriculumSeed.achievements)
        dao.insertDictionaryEntriesIgnore(DictionarySeed.buildSeedEntries())
        dao.insertVocabularyListsIgnore(CurriculumSeed.defaultVocabularyLists)
        dao.insertVocabularyListWordCrossRefsIgnore(CurriculumSeed.defaultVocabularyListWordRefs)
    }

    suspend fun getCachedLessonWithWords(lessonId: String): CachedLessonWithWords? =
        dao.getCachedLessonWithWords(lessonId)

    suspend fun getWordsForLesson(lessonId: String): List<HebrewWordEntity> =
        dao.getWordsForLesson(lessonId)

    suspend fun setOfflineCached(cached: Boolean) {
        ensureSeeded()
        val cachedAt = if (cached) System.currentTimeMillis() else 0L
        dao.updateAllLessonsOfflineCache(cached = cached, cachedAtEpochMs = cachedAt)
    }

    suspend fun cacheAllLessonsForOffline(): Int {
        ensureSeeded()
        val nowMs = System.currentTimeMillis()
        dao.updateAllLessonsOfflineCache(cached = true, cachedAtEpochMs = nowMs)
        return CurriculumSeed.lessons.size
    }

    suspend fun updateWordMasteryLevel(wordId: String, masteryLevel: Int) {
        val current = dao.getWordById(wordId) ?: return
        val clamped = masteryLevel.coerceIn(0, 5)
        val todayKey = StreakDataStoreRepository.currentDayKey()
        dao.updateWordProgressDetails(
            wordId = wordId,
            masteryLevel = clamped,
            reviewCount = current.reviewCount + 1,
            correctCount = current.correctCount + if (clamped >= 3) 1 else 0,
            pronunciationBestScore = current.pronunciationBestScore,
            lastReviewedDayKey = todayKey
        )
    }

    suspend fun recordLocalWordReview(
        wordId: String,
        isCorrect: Boolean,
        pronunciationScore: Int? = null
    ) {
        val current = dao.getWordById(wordId) ?: return
        val nextMastery = if (isCorrect) {
            (current.masteryLevel + 1).coerceAtMost(5)
        } else {
            (current.masteryLevel - 1).coerceAtLeast(0)
        }
        val bestPron = maxOf(
            current.pronunciationBestScore,
            pronunciationScore?.coerceIn(0, 100) ?: 0
        )
        dao.updateWordProgressDetails(
            wordId = wordId,
            masteryLevel = nextMastery,
            reviewCount = current.reviewCount + 1,
            correctCount = current.correctCount + if (isCorrect) 1 else 0,
            pronunciationBestScore = bestPron,
            lastReviewedDayKey = StreakDataStoreRepository.currentDayKey()
        )
    }

    suspend fun recordLessonInProgress(
        lessonId: String,
        currentExerciseIndex: Int,
        totalExercises: Int
    ): CachedLessonProgressEntity {
        val existing = dao.getCachedLessonProgress(lessonId)
        val nowMs = System.currentTimeMillis()
        val isAlreadyCompleted = existing?.completed == true || existing?.status == LessonStatus.COMPLETED
        val nextStatus = if (isAlreadyCompleted) LessonStatus.COMPLETED else LessonStatus.IN_PROGRESS
        val updated = CachedLessonProgressEntity(
            lessonId = lessonId,
            status = nextStatus,
            completed = isAlreadyCompleted,
            bestScorePercent = existing?.bestScorePercent ?: 0,
            xpEarned = existing?.xpEarned ?: 0,
            completionsCount = existing?.completionsCount ?: 0,
            currentExerciseIndex = currentExerciseIndex.coerceAtLeast(0),
            totalExercises = totalExercises.coerceAtLeast(0),
            lastCompletedEpochMs = existing?.lastCompletedEpochMs ?: 0L,
            updatedAtEpochMs = nowMs,
            pendingCloudSync = existing?.pendingCloudSync ?: false
        )
        dao.upsertCachedLessonProgress(updated)
        return updated
    }

    suspend fun recordLocalLessonCompletion(
        lessonId: String,
        scorePercent: Int,
        xpEarned: Int,
        totalExercises: Int = 0,
        pendingCloudSync: Boolean = true
    ): CachedLessonProgressEntity {
        val existing = dao.getCachedLessonProgress(lessonId)
        val safeScore = scorePercent.coerceIn(0, 100)
        val safeXp = xpEarned.coerceAtLeast(0)
        val nowMs = System.currentTimeMillis()
        val resolvedTotal = if (totalExercises > 0) totalExercises else (existing?.totalExercises ?: 0)
        val updated = CachedLessonProgressEntity(
            lessonId = lessonId,
            status = LessonStatus.COMPLETED,
            completed = true,
            bestScorePercent = maxOf(existing?.bestScorePercent ?: 0, safeScore),
            xpEarned = (existing?.xpEarned ?: 0) + safeXp,
            completionsCount = (existing?.completionsCount ?: 0) + 1,
            currentExerciseIndex = resolvedTotal,
            totalExercises = resolvedTotal,
            lastCompletedEpochMs = nowMs,
            updatedAtEpochMs = nowMs,
            pendingCloudSync = pendingCloudSync
        )
        dao.upsertCachedLessonProgress(updated)
        return updated
    }

    // --- Offline User Progress Persistence ---

    suspend fun getUserProgressSnapshot(userId: String): UserProgressEntity? =
        dao.getUserProgress(userId)

    suspend fun upsertUserProgressSnapshot(progress: UserProgressEntity) {
        dao.upsertUserProgress(progress.copy(updatedAtEpochMs = System.currentTimeMillis()))
    }

    suspend fun recordUserProgressActivity(
        userId: String,
        displayName: String = "Hebrew Learner",
        xpDelta: Int = 0,
        minutesDelta: Int = 0,
        currentStreakDays: Int? = null,
        longestStreakDays: Int? = null,
        currentUnitId: String? = null,
        currentLessonId: String? = null,
        dailyGoalXp: Int? = null,
        dailyGoalMinutes: Int? = null,
        lessonsCompletedIncrement: Int = 0,
        pendingCloudSync: Boolean = false
    ): UserProgressEntity {
        val existing = dao.getUserProgress(userId)
        val words = dao.getAllWordsSnapshot()
        val learnedCount = words.count { it.masteryLevel >= 1 || it.reviewCount >= 1 }
        val masteredCount = words.count { it.masteryLevel >= 4 }
        val todayKey = StreakDataStoreRepository.currentDayKey()
        val isSameDay = existing?.lastStudyDayKey == todayKey
        val nextDailyXp = (if (isSameDay) (existing?.dailyXpEarned ?: 0) else 0) + xpDelta.coerceAtLeast(0)
        val nextDailyMinutes = (if (isSameDay) (existing?.dailyMinutesPracticed ?: 0) else 0) + minutesDelta.coerceAtLeast(0)
        val nextStreak = currentStreakDays ?: (existing?.currentStreakDays ?: 0)
        val nextLongest = maxOf(
            longestStreakDays ?: 0,
            existing?.longestStreakDays ?: 0,
            nextStreak
        )
        val updated = UserProgressEntity(
            userId = userId,
            displayName = displayName.ifBlank { existing?.displayName ?: "Hebrew Learner" },
            totalXp = (existing?.totalXp ?: 0) + xpDelta.coerceAtLeast(0),
            currentStreakDays = nextStreak,
            longestStreakDays = nextLongest,
            lessonsCompletedCount = (existing?.lessonsCompletedCount ?: 0) + lessonsCompletedIncrement.coerceAtLeast(0),
            wordsLearnedCount = maxOf(existing?.wordsLearnedCount ?: 0, learnedCount),
            masteredWordsCount = maxOf(existing?.masteredWordsCount ?: 0, masteredCount),
            currentUnitId = currentUnitId ?: existing?.currentUnitId ?: "u1_greetings",
            currentLessonId = currentLessonId ?: existing?.currentLessonId ?: "u1_l1",
            dailyXpEarned = nextDailyXp,
            dailyGoalXp = dailyGoalXp ?: existing?.dailyGoalXp ?: 50,
            dailyMinutesPracticed = nextDailyMinutes,
            dailyGoalMinutes = dailyGoalMinutes ?: existing?.dailyGoalMinutes ?: 15,
            lastStudyDayKey = if (xpDelta > 0 || minutesDelta > 0 || lessonsCompletedIncrement > 0) todayKey else (existing?.lastStudyDayKey ?: ""),
            updatedAtEpochMs = System.currentTimeMillis(),
            pendingCloudSync = pendingCloudSync
        )
        dao.upsertUserProgress(updated)
        return updated
    }

    // --- Offline Vocabulary List Management ---

    suspend fun createVocabularyList(
        title: String,
        hebrewTitle: String = "",
        description: String = "",
        category: String = "Custom",
        initialWordIds: List<String> = emptyList()
    ): VocabularyListEntity {
        ensureSeeded()
        val nowMs = System.currentTimeMillis()
        val listId = "list_${nowMs}_${title.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").take(20)}"
        val list = VocabularyListEntity(
            listId = listId,
            title = title.trim().ifEmpty { "Hebrew Study List" },
            hebrewTitle = hebrewTitle.trim(),
            description = description.trim(),
            category = category.trim().ifEmpty { "Custom" },
            isSystemDefault = false,
            isPinned = false,
            createdAtEpochMs = nowMs,
            updatedAtEpochMs = nowMs
        )
        dao.upsertVocabularyList(list)
        if (initialWordIds.isNotEmpty()) {
            val refs = initialWordIds.distinct().mapIndexed { idx, wId ->
                VocabularyListWordCrossRef(
                    listId = list.listId,
                    wordId = wId,
                    addedAtEpochMs = nowMs,
                    sortOrder = idx
                )
            }
            dao.insertVocabularyListWordCrossRefsIgnore(refs)
        }
        return list
    }

    suspend fun addWordToVocabularyList(listId: String, wordId: String) {
        ensureSeeded()
        val nowMs = System.currentTimeMillis()
        dao.upsertVocabularyListWordCrossRef(
            VocabularyListWordCrossRef(
                listId = listId,
                wordId = wordId,
                addedAtEpochMs = nowMs
            )
        )
        dao.updateVocabularyListTimestamp(listId = listId, updatedAtEpochMs = nowMs)
    }

    suspend fun removeWordFromVocabularyList(listId: String, wordId: String) {
        dao.removeWordFromVocabularyList(listId, wordId)
        dao.updateVocabularyListTimestamp(listId = listId, updatedAtEpochMs = System.currentTimeMillis())
    }

    suspend fun toggleVocabularyListPinned(listId: String, pinned: Boolean) {
        dao.updateVocabularyListPinned(
            listId = listId,
            pinned = pinned,
            updatedAtEpochMs = System.currentTimeMillis()
        )
    }

    suspend fun deleteVocabularyList(listId: String) {
        dao.deleteVocabularyListById(listId)
    }

    suspend fun addCustomVocabularyWord(
        hebrewWithNiqqud: String,
        transliteration: String,
        englishTranslation: String,
        exampleHebrew: String,
        exampleEnglish: String,
        partOfSpeech: String = "Vocabulary",
        masteryLevel: Int = 1,
        targetListId: String = "list_custom"
    ): HebrewWordEntity {
        ensureSeeded()
        val safeHebrew = hebrewWithNiqqud.trim()
        val safeTranslit = transliteration.trim().ifEmpty { safeHebrew }
        val safeEnglish = englishTranslation.trim()
        val safeExHebrew = exampleHebrew.trim().ifEmpty { safeHebrew }
        val safeExEnglish = exampleEnglish.trim().ifEmpty { safeEnglish }
        val customWord = HebrewWordEntity(
            wordId = "custom_${System.currentTimeMillis()}",
            unitId = "u1_greetings",
            lessonId = "u1_l1",
            hebrewWithNiqqud = safeHebrew,
            hebrewPlain = safeHebrew,
            transliteration = safeTranslit,
            english = safeEnglish,
            pronunciationTip = "$safeTranslit • Custom study card",
            partOfSpeech = partOfSpeech.trim().ifEmpty { "Vocabulary" },
            exampleHebrewNiqqud = safeExHebrew,
            exampleHebrewPlain = safeExHebrew,
            exampleTransliteration = safeTranslit,
            exampleEnglish = safeExEnglish,
            masteryLevel = masteryLevel.coerceIn(0, 5),
            reviewCount = 1,
            correctCount = if (masteryLevel >= 1) 1 else 0,
            lastReviewedDayKey = StreakDataStoreRepository.currentDayKey()
        )
        dao.upsertWord(customWord)
        if (targetListId.isNotBlank()) {
            dao.upsertVocabularyListWordCrossRef(
                VocabularyListWordCrossRef(
                    listId = targetListId,
                    wordId = customWord.wordId
                )
            )
        }
        dao.upsertDictionaryEntry(
            DictionaryEntryEntity(
                entryId = "dict_${customWord.wordId}",
                wordId = customWord.wordId,
                hebrewWithNiqqud = customWord.hebrewWithNiqqud,
                hebrewPlain = customWord.hebrewPlain,
                transliteration = customWord.transliteration,
                englishTranslation = customWord.english,
                definition = "${customWord.partOfSpeech} added to personal study lexicon meaning \"${customWord.english}\".",
                partOfSpeech = customWord.partOfSpeech,
                hebrewRoot = "Custom Entry",
                exampleHebrewNiqqud = customWord.exampleHebrewNiqqud,
                exampleHebrewPlain = customWord.exampleHebrewPlain,
                exampleTransliteration = customWord.exampleTransliteration,
                exampleEnglish = customWord.exampleEnglish,
                usageNotes = customWord.pronunciationTip
            )
        )
        return customWord
    }

    suspend fun syncMasteryFromCloud(progressList: List<WordProgressDoc>) {
        progressList.forEach { doc ->
            val local = dao.getWordById(doc.wordId) ?: return@forEach
            val mergedMastery = maxOf(local.masteryLevel, doc.masteryLevel.toInt()).coerceIn(0, 5)
            val mergedReviews = maxOf(local.reviewCount, doc.reviewCount.toInt())
            val mergedCorrect = maxOf(local.correctCount, doc.correctCount.toInt())
            val mergedPron = maxOf(local.pronunciationBestScore, doc.pronunciationBestScore.toInt())
            val mergedDay = doc.lastReviewedDayKey.ifBlank { local.lastReviewedDayKey }
            if (mergedMastery != local.masteryLevel ||
                mergedReviews != local.reviewCount ||
                mergedCorrect != local.correctCount ||
                mergedPron != local.pronunciationBestScore ||
                mergedDay != local.lastReviewedDayKey
            ) {
                dao.updateWordProgressDetails(
                    wordId = doc.wordId,
                    masteryLevel = mergedMastery,
                    reviewCount = mergedReviews,
                    correctCount = mergedCorrect,
                    pronunciationBestScore = mergedPron,
                    lastReviewedDayKey = mergedDay
                )
            }
        }
    }

    suspend fun syncLessonProgressFromCloud(cloudLessons: List<LessonProgressDoc>) {
        val nowMs = System.currentTimeMillis()
        cloudLessons.forEach { doc ->
            if (doc.lessonId.isBlank()) return@forEach
            val existing = dao.getCachedLessonProgress(doc.lessonId)
            val isCompleted = (existing?.completed == true) || doc.completed
            val mergedStatus = when {
                isCompleted -> LessonStatus.COMPLETED
                existing?.status == LessonStatus.IN_PROGRESS -> LessonStatus.IN_PROGRESS
                else -> LessonStatus.NOT_STARTED
            }
            val merged = CachedLessonProgressEntity(
                lessonId = doc.lessonId,
                status = mergedStatus,
                completed = isCompleted,
                bestScorePercent = maxOf(existing?.bestScorePercent ?: 0, doc.bestScorePercent.toInt()),
                xpEarned = maxOf(existing?.xpEarned ?: 0, doc.xpEarned.toInt()),
                completionsCount = maxOf(existing?.completionsCount ?: 0, doc.completionsCount.toInt()),
                currentExerciseIndex = existing?.currentExerciseIndex ?: 0,
                totalExercises = existing?.totalExercises ?: 0,
                lastCompletedEpochMs = existing?.lastCompletedEpochMs ?: nowMs,
                updatedAtEpochMs = nowMs,
                pendingCloudSync = existing?.pendingCloudSync == true
            )
            dao.upsertCachedLessonProgress(merged)
            dao.markLessonSyncedAt(doc.lessonId, nowMs)
        }
    }

    // --- Offline Sync Outbox Operations ---

    suspend fun enqueueWordReviewSync(
        userId: String,
        wordId: String,
        hebrewText: String,
        isCorrect: Boolean,
        pronunciationScore: Int?,
        xpAwarded: Int
    ): Long {
        if (userId.isBlank()) return -1L
        return dao.enqueuePendingSync(
            PendingProgressSyncEntity(
                userId = userId,
                syncType = SyncOperationType.WORD_REVIEW,
                targetId = wordId,
                hebrewText = hebrewText,
                isCorrect = isCorrect,
                pronunciationScore = pronunciationScore,
                xpEarned = xpAwarded.coerceAtLeast(0)
            )
        )
    }

    suspend fun enqueueLessonCompletionSync(
        userId: String,
        lessonId: String,
        scorePercent: Int,
        xpEarned: Int
    ): Long {
        if (userId.isBlank()) return -1L
        return dao.enqueuePendingSync(
            PendingProgressSyncEntity(
                userId = userId,
                syncType = SyncOperationType.LESSON_COMPLETION,
                targetId = lessonId,
                scorePercent = scorePercent.coerceIn(0, 100),
                xpEarned = xpEarned.coerceAtLeast(0)
            )
        )
    }

    suspend fun enqueuePreferencesSync(
        userId: String,
        themePreference: String,
        dailyGoalXp: Int
    ): Long {
        if (userId.isBlank()) return -1L
        dao.deletePendingSyncByTarget(
            userId = userId,
            syncType = SyncOperationType.PREFERENCES_UPDATE,
            targetId = "profile"
        )
        return dao.enqueuePendingSync(
            PendingProgressSyncEntity(
                userId = userId,
                syncType = SyncOperationType.PREFERENCES_UPDATE,
                targetId = "profile",
                themePreference = themePreference,
                dailyGoalXp = dailyGoalXp.coerceIn(10, 500)
            )
        )
    }

    suspend fun getPendingSyncsForUser(userId: String): List<PendingProgressSyncEntity> {
        if (userId.isBlank()) return emptyList()
        return dao.getPendingSyncsForUser(userId)
    }

    suspend fun markPendingSyncAttempt(
        id: Long,
        status: String,
        retryCount: Int,
        lastError: String?
    ) {
        dao.updatePendingSyncAttempt(id = id, status = status, retryCount = retryCount, lastError = lastError)
    }

    suspend fun markPendingSyncCompleted(item: PendingProgressSyncEntity) {
        dao.deletePendingSyncById(item.id)
        if (item.syncType == SyncOperationType.LESSON_COMPLETION) {
            dao.updateLessonProgressPendingSync(item.targetId, pending = false)
            dao.markLessonSyncedAt(item.targetId, System.currentTimeMillis())
        }
    }

    suspend fun evaluateAndUnlockAchievements(
        consecutiveLearningDays: Int,
        cloudMasteryByWordId: Map<String, Int> = emptyMap(),
        perfectPronunciationCount: Int = 0,
        cloudLearnedWordIds: Set<String> = emptySet(),
        extraWordsLearnedCount: Int = 0
    ): List<AchievementBadgeEntity> {
        dao.insertAchievementsIgnore(CurriculumSeed.achievements)
        val existingBadges = dao.getAllAchievements()
        if (existingBadges.isEmpty()) return emptyList()

        val seedById = CurriculumSeed.achievements.associateBy { it.badgeId }
        val words = dao.getAllWordsSnapshot()
        val effectiveMasteryLevels = words.map { word ->
            maxOf(word.masteryLevel, cloudMasteryByWordId[word.wordId] ?: 0).coerceIn(0, 5)
        }
        val masteredWordsCount = effectiveMasteryLevels.count { it >= 4 }
        val localLearnedIds = words
            .filter { it.masteryLevel >= 1 || it.reviewCount >= 1 }
            .map { it.wordId }
            .toSet()
        val totalWordsLearned = (localLearnedIds + cloudLearnedWordIds).size + extraWordsLearnedCount.coerceAtLeast(0)
        val totalMasteryStars = effectiveMasteryLevels.sum()
        val safeStreakDays = consecutiveLearningDays.coerceAtLeast(0)
        val safePerfectPronunciations = perfectPronunciationCount.coerceAtLeast(0)

        val newlyUnlocked = mutableListOf<AchievementBadgeEntity>()
        val nowMs = System.currentTimeMillis()

        val updatedBadges = existingBadges.map { badge ->
            val seedMeta = seedById[badge.badgeId]
            val metricValue = when (badge.category) {
                AchievementCategory.STREAK -> maxOf(badge.currentValue, safeStreakDays)
                AchievementCategory.VOCAB_MASTERY -> maxOf(badge.currentValue, masteredWordsCount)
                AchievementCategory.WORDS_LEARNED -> maxOf(badge.currentValue, totalWordsLearned)
                AchievementCategory.PRONUNCIATION -> maxOf(badge.currentValue, safePerfectPronunciations)
                AchievementCategory.MASTERY_STARS -> maxOf(badge.currentValue, totalMasteryStars)
                else -> badge.currentValue
            }
            val targetVal = seedMeta?.targetValue ?: badge.targetValue
            val shouldUnlock = badge.unlocked || metricValue >= targetVal
            val updated = badge.copy(
                orderIndex = seedMeta?.orderIndex ?: badge.orderIndex,
                title = seedMeta?.title ?: badge.title,
                hebrewTitle = seedMeta?.hebrewTitle ?: badge.hebrewTitle,
                description = seedMeta?.description ?: badge.description,
                targetValue = targetVal,
                xpBonus = seedMeta?.xpBonus ?: badge.xpBonus,
                currentValue = metricValue,
                unlocked = shouldUnlock,
                unlockedAtEpochMs = if (shouldUnlock) (badge.unlockedAtEpochMs ?: nowMs) else null
            )
            if (!badge.unlocked && shouldUnlock) {
                newlyUnlocked.add(updated)
            }
            updated
        }

        dao.upsertAchievements(updatedBadges)
        return newlyUnlocked
    }
}
