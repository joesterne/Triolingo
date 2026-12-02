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

    // --- Offline Lesson Progress Cache ---

    @Query("SELECT * FROM cached_lesson_progress ORDER BY lessonId ASC")
    fun observeCachedLessonProgress(): Flow<List<CachedLessonProgressEntity>>

    @Query("SELECT * FROM cached_lesson_progress WHERE lessonId = :lessonId LIMIT 1")
    suspend fun getCachedLessonProgress(lessonId: String): CachedLessonProgressEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedLessonProgress(progress: CachedLessonProgressEntity)

    @Query("UPDATE cached_lesson_progress SET pendingCloudSync = :pending WHERE lessonId = :lessonId")
    suspend fun updateLessonProgressPendingSync(lessonId: String, pending: Boolean)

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
}
