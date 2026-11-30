package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.remote.WordProgressDoc
import kotlinx.coroutines.flow.Flow

@Database(
    entities = [
        HebrewUnitEntity::class,
        HebrewLessonEntity::class,
        HebrewWordEntity::class,
        AchievementBadgeEntity::class
    ],
    version = 3,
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
    val allWords: Flow<List<HebrewWordEntity>> = dao.observeAllWords()
    val wordsByMastery: Flow<List<HebrewWordEntity>> = dao.observeWordsByMastery()
    val achievements: Flow<List<AchievementBadgeEntity>> = dao.observeAchievements()

    fun searchVocabularyWords(query: String): Flow<List<HebrewWordEntity>> {
        val trimmed = query.trim()
        return if (trimmed.isEmpty()) {
            dao.observeWordsByMastery()
        } else {
            dao.searchWords(trimmed)
        }
    }

    suspend fun ensureSeeded() {
        dao.upsertUnits(CurriculumSeed.units)
        dao.upsertLessons(CurriculumSeed.lessons)
        if (dao.countWords() == 0) {
            dao.upsertWords(CurriculumSeed.words)
        } else {
            dao.insertWordsIgnore(CurriculumSeed.words)
        }
        dao.insertAchievementsIgnore(CurriculumSeed.achievements)
    }

    suspend fun getWordsForLesson(lessonId: String): List<HebrewWordEntity> =
        dao.getWordsForLesson(lessonId)

    suspend fun setOfflineCached(cached: Boolean) {
        dao.updateAllLessonsOfflineStatus(cached)
    }

    suspend fun updateWordMasteryLevel(wordId: String, masteryLevel: Int) {
        val current = dao.getWordById(wordId) ?: return
        val clamped = masteryLevel.coerceIn(0, 5)
        dao.updateWordMastery(
            wordId = wordId,
            masteryLevel = clamped,
            reviewCount = current.reviewCount + 1
        )
    }

    suspend fun recordLocalWordReview(wordId: String, isCorrect: Boolean) {
        val current = dao.getWordById(wordId) ?: return
        val nextMastery = if (isCorrect) {
            (current.masteryLevel + 1).coerceAtMost(5)
        } else {
            (current.masteryLevel - 1).coerceAtLeast(0)
        }
        dao.updateWordMastery(
            wordId = wordId,
            masteryLevel = nextMastery,
            reviewCount = current.reviewCount + 1
        )
    }

    suspend fun addCustomVocabularyWord(
        hebrewWithNiqqud: String,
        transliteration: String,
        englishTranslation: String,
        exampleHebrew: String,
        exampleEnglish: String,
        partOfSpeech: String = "Vocabulary",
        masteryLevel: Int = 1
    ): HebrewWordEntity {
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
            reviewCount = 1
        )
        dao.upsertWord(customWord)
        return customWord
    }

    suspend fun syncMasteryFromCloud(progressList: List<WordProgressDoc>) {
        progressList.forEach { doc ->
            val local = dao.getWordById(doc.wordId) ?: return@forEach
            val mergedMastery = maxOf(local.masteryLevel, doc.masteryLevel.toInt()).coerceIn(0, 5)
            val mergedReviews = maxOf(local.reviewCount, doc.reviewCount.toInt())
            if (mergedMastery != local.masteryLevel || mergedReviews != local.reviewCount) {
                dao.updateWordMastery(
                    wordId = doc.wordId,
                    masteryLevel = mergedMastery,
                    reviewCount = mergedReviews
                )
            }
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


