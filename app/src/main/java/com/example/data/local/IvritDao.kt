package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface IvritDao {
    @Query("SELECT * FROM hebrew_units ORDER BY orderIndex ASC")
    fun observeUnits(): Flow<List<HebrewUnitEntity>>

    @Query("SELECT * FROM hebrew_lessons ORDER BY orderIndex ASC")
    fun observeLessons(): Flow<List<HebrewLessonEntity>>

    @Transaction
    @Query("SELECT * FROM hebrew_lessons ORDER BY orderIndex ASC")
    fun observeCachedLessonsWithWords(): Flow<List<CachedLessonWithWords>>

    @Transaction
    @Query("SELECT * FROM hebrew_lessons WHERE lessonId = :lessonId LIMIT 1")
    suspend fun getCachedLessonWithWords(lessonId: String): CachedLessonWithWords?

    @Query("SELECT COUNT(*) FROM hebrew_lessons WHERE cachedOffline = 1")
    fun observeOfflineCachedLessonCount(): Flow<Int>

    @Query("SELECT * FROM hebrew_words ORDER BY wordId ASC")
    fun observeAllWords(): Flow<List<HebrewWordEntity>>

    @Query("SELECT * FROM hebrew_words ORDER BY wordId ASC")
    suspend fun getAllWordsSnapshot(): List<HebrewWordEntity>

    @Query("SELECT * FROM hebrew_words ORDER BY masteryLevel DESC, wordId ASC")
    fun observeWordsByMastery(): Flow<List<HebrewWordEntity>>

    @Query(
        """
        SELECT * FROM hebrew_words
        WHERE hebrewWithNiqqud LIKE '%' || :query || '%'
           OR hebrewPlain LIKE '%' || :query || '%'
           OR transliteration LIKE '%' || :query || '%'
           OR english LIKE '%' || :query || '%'
           OR exampleEnglish LIKE '%' || :query || '%'
           OR exampleHebrewPlain LIKE '%' || :query || '%'
        ORDER BY masteryLevel DESC, wordId ASC
        """
    )
    fun searchWords(query: String): Flow<List<HebrewWordEntity>>

    @Query("SELECT * FROM hebrew_words WHERE wordId = :wordId LIMIT 1")
    suspend fun getWordById(wordId: String): HebrewWordEntity?

    @Query("SELECT * FROM hebrew_words WHERE lessonId = :lessonId ORDER BY wordId ASC")
    suspend fun getWordsForLesson(lessonId: String): List<HebrewWordEntity>

    @Query("SELECT COUNT(*) FROM hebrew_words")
    suspend fun countWords(): Int

    @Query("SELECT * FROM achievement_badges ORDER BY unlocked DESC, orderIndex ASC")
    fun observeAchievements(): Flow<List<AchievementBadgeEntity>>

    @Query("SELECT * FROM achievement_badges ORDER BY orderIndex ASC")
    suspend fun getAllAchievements(): List<AchievementBadgeEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUnitsIgnore(units: List<HebrewUnitEntity>)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertLessonsIgnore(lessons: List<HebrewLessonEntity>)

    @Query(
        """
        UPDATE hebrew_lessons
        SET title = :title,
            subtitle = :subtitle,
            grammarNote = :grammarNote,
            wordCount = :wordCount
        WHERE lessonId = :lessonId
        """
    )
    suspend fun updateLessonMetadata(
        lessonId: String,
        title: String,
        subtitle: String,
        grammarNote: String,
        wordCount: Int
    )

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertWordsIgnore(words: List<HebrewWordEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWord(word: HebrewWordEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAchievementsIgnore(badges: List<AchievementBadgeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAchievements(badges: List<AchievementBadgeEntity>)

    @Query("UPDATE hebrew_words SET masteryLevel = :masteryLevel, reviewCount = :reviewCount WHERE wordId = :wordId")
    suspend fun updateWordMastery(wordId: String, masteryLevel: Int, reviewCount: Int)

    @Query(
        """
        UPDATE hebrew_words
        SET masteryLevel = :masteryLevel,
            reviewCount = :reviewCount,
            correctCount = :correctCount,
            pronunciationBestScore = :pronunciationBestScore,
            lastReviewedDayKey = :lastReviewedDayKey
        WHERE wordId = :wordId
        """
    )
    suspend fun updateWordProgressDetails(
        wordId: String,
        masteryLevel: Int,
        reviewCount: Int,
        correctCount: Int,
        pronunciationBestScore: Int,
        lastReviewedDayKey: String
    )

    @Query("UPDATE hebrew_lessons SET cachedOffline = :cached, cachedAtEpochMs = :cachedAtEpochMs")
    suspend fun updateAllLessonsOfflineCache(cached: Boolean, cachedAtEpochMs: Long)

    @Query("UPDATE hebrew_lessons SET lastSyncedAtEpochMs = :syncedAtEpochMs WHERE lessonId = :lessonId")
    suspend fun markLessonSyncedAt(lessonId: String, syncedAtEpochMs: Long)

    // --- Offline Lesson Progress & Status Cache ---

    @Query("SELECT * FROM cached_lesson_progress ORDER BY lessonId ASC")
    fun observeCachedLessonProgress(): Flow<List<CachedLessonProgressEntity>>

    @Query("SELECT * FROM cached_lesson_progress WHERE status = :status ORDER BY updatedAtEpochMs DESC, lessonId ASC")
    fun observeLessonProgressByStatus(status: String): Flow<List<CachedLessonProgressEntity>>

    @Query("SELECT COUNT(*) FROM cached_lesson_progress WHERE status = 'COMPLETED' OR completed = 1")
    fun observeCompletedLessonsCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM cached_lesson_progress WHERE status = 'IN_PROGRESS'")
    fun observeInProgressLessonsCount(): Flow<Int>

    @Query("SELECT * FROM cached_lesson_progress WHERE lessonId = :lessonId LIMIT 1")
    suspend fun getCachedLessonProgress(lessonId: String): CachedLessonProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedLessonProgress(progress: CachedLessonProgressEntity)

    @Query("UPDATE cached_lesson_progress SET pendingCloudSync = :pending WHERE lessonId = :lessonId")
    suspend fun updateLessonProgressPendingSync(lessonId: String, pending: Boolean)

    // --- Offline User Progress Snapshot ---

    @Query("SELECT * FROM user_progress WHERE userId = :userId LIMIT 1")
    fun observeUserProgress(userId: String): Flow<UserProgressEntity?>

    @Query("SELECT * FROM user_progress WHERE userId = :userId LIMIT 1")
    suspend fun getUserProgress(userId: String): UserProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUserProgress(progress: UserProgressEntity)

    @Query("UPDATE user_progress SET pendingCloudSync = :pending WHERE userId = :userId")
    suspend fun updateUserProgressPendingSync(userId: String, pending: Boolean)

    // --- Offline Vocabulary Lists & Word Collections ---

    @Transaction
    @Query("SELECT * FROM vocabulary_lists ORDER BY isPinned DESC, isSystemDefault DESC, updatedAtEpochMs DESC")
    fun observeVocabularyListsWithWords(): Flow<List<VocabularyListWithWords>>

    @Transaction
    @Query("SELECT * FROM vocabulary_lists WHERE listId = :listId LIMIT 1")
    fun observeVocabularyListWithWords(listId: String): Flow<VocabularyListWithWords?>

    @Transaction
    @Query("SELECT * FROM vocabulary_lists WHERE listId = :listId LIMIT 1")
    suspend fun getVocabularyListWithWords(listId: String): VocabularyListWithWords?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertVocabularyListsIgnore(lists: List<VocabularyListEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVocabularyList(list: VocabularyListEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertVocabularyListWordCrossRefsIgnore(refs: List<VocabularyListWordCrossRef>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVocabularyListWordCrossRef(ref: VocabularyListWordCrossRef)

    @Query("DELETE FROM vocabulary_list_words WHERE listId = :listId AND wordId = :wordId")
    suspend fun removeWordFromVocabularyList(listId: String, wordId: String)

    @Query("DELETE FROM vocabulary_lists WHERE listId = :listId")
    suspend fun deleteVocabularyListById(listId: String)

    @Query("UPDATE vocabulary_lists SET isPinned = :pinned, updatedAtEpochMs = :updatedAtEpochMs WHERE listId = :listId")
    suspend fun updateVocabularyListPinned(listId: String, pinned: Boolean, updatedAtEpochMs: Long)

    @Query("UPDATE vocabulary_lists SET updatedAtEpochMs = :updatedAtEpochMs WHERE listId = :listId")
    suspend fun updateVocabularyListTimestamp(listId: String, updatedAtEpochMs: Long)

    // --- Pending Progress Sync Outbox Queue ---

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun enqueuePendingSync(item: PendingProgressSyncEntity): Long

    @Query("SELECT * FROM pending_progress_sync WHERE userId = :userId ORDER BY createdAtEpochMs ASC, id ASC")
    suspend fun getPendingSyncsForUser(userId: String): List<PendingProgressSyncEntity>

    @Query("SELECT * FROM pending_progress_sync WHERE userId = :userId ORDER BY createdAtEpochMs DESC LIMIT 25")
    fun observePendingSyncsForUser(userId: String): Flow<List<PendingProgressSyncEntity>>

    @Query("SELECT COUNT(*) FROM pending_progress_sync WHERE userId = :userId")
    fun observePendingSyncCount(userId: String): Flow<Int>

    @Query(
        """
        UPDATE pending_progress_sync
        SET status = :status, retryCount = :retryCount, lastError = :lastError
        WHERE id = :id
        """
    )
    suspend fun updatePendingSyncAttempt(id: Long, status: String, retryCount: Int, lastError: String?)

    @Query("DELETE FROM pending_progress_sync WHERE id = :id")
    suspend fun deletePendingSyncById(id: Long)

    @Query("DELETE FROM pending_progress_sync WHERE userId = :userId AND syncType = :syncType AND targetId = :targetId")
    suspend fun deletePendingSyncByTarget(userId: String, syncType: String, targetId: String)

    // --- Searchable Offline Hebrew Dictionary ---

    @Query("SELECT * FROM dictionary_entries ORDER BY isFavorite DESC, hebrewPlain ASC")
    fun observeAllDictionaryEntries(): Flow<List<DictionaryEntryEntity>>

    @Query("SELECT COUNT(*) FROM dictionary_entries")
    fun observeDictionaryCount(): Flow<Int>

    @Query("SELECT DISTINCT partOfSpeech FROM dictionary_entries ORDER BY partOfSpeech ASC")
    fun observeDictionaryPartsOfSpeech(): Flow<List<String>>

    @Query(
        """
        SELECT * FROM dictionary_entries
        WHERE (:favoritesOnly = 0 OR isFavorite = 1)
          AND (:posFilter = '' OR partOfSpeech = :posFilter)
          AND (
                :query = ''
                OR hebrewWithNiqqud LIKE '%' || :query || '%'
                OR hebrewPlain LIKE '%' || :query || '%'
                OR transliteration LIKE '%' || :query || '%'
                OR englishTranslation LIKE '%' || :query || '%'
                OR definition LIKE '%' || :query || '%'
                OR hebrewRoot LIKE '%' || :query || '%'
                OR usageNotes LIKE '%' || :query || '%'
                OR exampleHebrewNiqqud LIKE '%' || :query || '%'
                OR exampleHebrewPlain LIKE '%' || :query || '%'
                OR exampleEnglish LIKE '%' || :query || '%'
          )
        ORDER BY
            CASE
                WHEN :query = '' THEN 0
                WHEN LOWER(hebrewPlain) = LOWER(:query)
                  OR LOWER(englishTranslation) = LOWER(:query)
                  OR LOWER(transliteration) = LOWER(:query) THEN 0
                WHEN LOWER(englishTranslation) LIKE LOWER(:query) || '%'
                  OR LOWER(transliteration) LIKE LOWER(:query) || '%'
                  OR hebrewPlain LIKE :query || '%' THEN 1
                ELSE 2
            END,
            isFavorite DESC,
            hebrewPlain ASC
        """
    )
    fun searchDictionaryEntries(
        query: String,
        posFilter: String = "",
        favoritesOnly: Boolean = false
    ): Flow<List<DictionaryEntryEntity>>

    @Query("SELECT * FROM dictionary_entries WHERE entryId = :entryId LIMIT 1")
    suspend fun getDictionaryEntryById(entryId: String): DictionaryEntryEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertDictionaryEntriesIgnore(entries: List<DictionaryEntryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDictionaryEntry(entry: DictionaryEntryEntity)

    @Query("UPDATE dictionary_entries SET isFavorite = :favorite WHERE entryId = :entryId")
    suspend fun updateDictionaryFavorite(entryId: String, favorite: Boolean)
}
