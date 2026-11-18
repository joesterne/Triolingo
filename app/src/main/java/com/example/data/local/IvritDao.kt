package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface IvritDao {
    @Query("SELECT * FROM hebrew_units ORDER BY orderIndex ASC")
    fun observeUnits(): Flow<List<HebrewUnitEntity>>

    @Query("SELECT * FROM hebrew_lessons ORDER BY orderIndex ASC")
    fun observeLessons(): Flow<List<HebrewLessonEntity>>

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

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUnits(units: List<HebrewUnitEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLessons(lessons: List<HebrewLessonEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWords(words: List<HebrewWordEntity>)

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

    @Query("UPDATE hebrew_lessons SET cachedOffline = :cached")
    suspend fun updateAllLessonsOfflineStatus(cached: Boolean)
}


