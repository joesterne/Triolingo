package com.example.data.local

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "hebrew_units")
data class HebrewUnitEntity(
    @PrimaryKey val unitId: String,
    val orderIndex: Int,
    val title: String,
    val subtitle: String,
    val badgeLabel: String
)

@Entity(
    tableName = "hebrew_lessons",
    foreignKeys = [
        ForeignKey(
            entity = HebrewUnitEntity::class,
            parentColumns = ["unitId"],
            childColumns = ["unitId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("unitId"), Index("orderIndex")]
)
data class HebrewLessonEntity(
    @PrimaryKey val lessonId: String,
    val unitId: String,
    val orderIndex: Int,
    val title: String,
    val subtitle: String,
    val xpReward: Int,
    val estimatedMinutes: Int,
    val cachedOffline: Boolean = true,
    val grammarNote: String = "",
    val wordCount: Int = 0,
    val cachedAtEpochMs: Long = 0L,
    val lastSyncedAtEpochMs: Long? = null
)

@Entity(
    tableName = "hebrew_words",
    foreignKeys = [
        ForeignKey(
            entity = HebrewLessonEntity::class,
            parentColumns = ["lessonId"],
            childColumns = ["lessonId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("unitId"), Index("lessonId")]
)
data class HebrewWordEntity(
    @PrimaryKey val wordId: String,
    val unitId: String,
    val lessonId: String,
    val hebrewWithNiqqud: String,
    val hebrewPlain: String,
    val transliteration: String,
    val english: String,
    val pronunciationTip: String,
    val partOfSpeech: String,
    val exampleHebrewNiqqud: String,
    val exampleHebrewPlain: String,
    val exampleTransliteration: String,
    val exampleEnglish: String,
    val masteryLevel: Int = 0,
    val reviewCount: Int = 0,
    val correctCount: Int = 0,
    val pronunciationBestScore: Int = 0,
    val lastReviewedDayKey: String = ""
) {
    val translation: String
        get() = english

    val isMastered: Boolean
        get() = masteryLevel >= 4

    fun displayHebrew(showNiqqud: Boolean): String =
        if (showNiqqud) hebrewWithNiqqud else hebrewPlain

    fun displayExample(showNiqqud: Boolean): String =
        if (showNiqqud) exampleHebrewNiqqud else exampleHebrewPlain
}

object LessonStatus {
    const val NOT_STARTED = "NOT_STARTED"
    const val IN_PROGRESS = "IN_PROGRESS"
    const val COMPLETED = "COMPLETED"
}

@Entity(
    tableName = "cached_lesson_progress",
    foreignKeys = [
        ForeignKey(
            entity = HebrewLessonEntity::class,
            parentColumns = ["lessonId"],
            childColumns = ["lessonId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("pendingCloudSync"), Index("status")]
)
data class CachedLessonProgressEntity(
    @PrimaryKey val lessonId: String,
    val status: String = LessonStatus.NOT_STARTED,
    val completed: Boolean = false,
    val bestScorePercent: Int = 0,
    val xpEarned: Int = 0,
    val completionsCount: Int = 0,
    val currentExerciseIndex: Int = 0,
    val totalExercises: Int = 0,
    val lastCompletedEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = lastCompletedEpochMs,
    val pendingCloudSync: Boolean = false
)

data class CachedLessonWithWords(
    @Embedded val lesson: HebrewLessonEntity,
    @Relation(
        parentColumn = "lessonId",
        entityColumn = "lessonId"
    )
    val words: List<HebrewWordEntity>,
    @Relation(
        parentColumn = "lessonId",
        entityColumn = "lessonId"
    )
    val progress: CachedLessonProgressEntity?
)

@Entity(
    tableName = "user_progress",
    indices = [Index("pendingCloudSync"), Index("lastStudyDayKey")]
)
data class UserProgressEntity(
    @PrimaryKey val userId: String = "local_user",
    val displayName: String = "Hebrew Learner",
    val totalXp: Int = 0,
    val currentStreakDays: Int = 0,
    val longestStreakDays: Int = 0,
    val lessonsCompletedCount: Int = 0,
    val wordsLearnedCount: Int = 0,
    val masteredWordsCount: Int = 0,
    val currentUnitId: String = "u1_greetings",
    val currentLessonId: String = "u1_l1",
    val dailyXpEarned: Int = 0,
    val dailyGoalXp: Int = 50,
    val dailyMinutesPracticed: Int = 0,
    val dailyGoalMinutes: Int = 15,
    val lastStudyDayKey: String = "",
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val pendingCloudSync: Boolean = false
)

@Entity(
    tableName = "vocabulary_lists",
    indices = [Index("isPinned"), Index("category")]
)
data class VocabularyListEntity(
    @PrimaryKey val listId: String,
    val title: String,
    val hebrewTitle: String = "",
    val description: String = "",
    val category: String = "Custom",
    val isSystemDefault: Boolean = false,
    val isPinned: Boolean = false,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "vocabulary_list_words",
    primaryKeys = ["listId", "wordId"],
    foreignKeys = [
        ForeignKey(
            entity = VocabularyListEntity::class,
            parentColumns = ["listId"],
            childColumns = ["listId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = HebrewWordEntity::class,
            parentColumns = ["wordId"],
            childColumns = ["wordId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("listId"), Index("wordId")]
)
data class VocabularyListWordCrossRef(
    val listId: String,
    val wordId: String,
    val addedAtEpochMs: Long = System.currentTimeMillis(),
    val sortOrder: Int = 0
)

data class VocabularyListWithWords(
    @Embedded val list: VocabularyListEntity,
    @Relation(
        parentColumn = "listId",
        entityColumn = "wordId",
        associateBy = androidx.room.Junction(VocabularyListWordCrossRef::class)
    )
    val words: List<HebrewWordEntity>
)

object SyncOperationType {
    const val WORD_REVIEW = "WORD_REVIEW"
    const val LESSON_COMPLETION = "LESSON_COMPLETION"
    const val PREFERENCES_UPDATE = "PREFERENCES_UPDATE"
}

object SyncQueueStatus {
    const val PENDING = "PENDING"
    const val IN_PROGRESS = "IN_PROGRESS"
    const val FAILED = "FAILED"
}

@Entity(
    tableName = "pending_progress_sync",
    indices = [Index("userId"), Index("status"), Index("createdAtEpochMs")]
)
data class PendingProgressSyncEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val userId: String,
    val syncType: String,
    val targetId: String,
    val hebrewText: String = "",
    val isCorrect: Boolean = false,
    val pronunciationScore: Int? = null,
    val scorePercent: Int = 0,
    val xpEarned: Int = 0,
    val themePreference: String = "SYSTEM",
    val dailyGoalXp: Int = 50,
    val status: String = SyncQueueStatus.PENDING,
    val retryCount: Int = 0,
    val lastError: String? = null,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

object AchievementCategory {
    const val STREAK = "STREAK"
    const val VOCAB_MASTERY = "VOCAB_MASTERY"
    const val WORDS_LEARNED = "WORDS_LEARNED"
    const val PRONUNCIATION = "PRONUNCIATION"
    const val MASTERY_STARS = "MASTERY_STARS"
}

@Entity(tableName = "achievement_badges")
data class AchievementBadgeEntity(
    @PrimaryKey val badgeId: String,
    val orderIndex: Int,
    val title: String,
    val hebrewTitle: String,
    val description: String,
    val category: String,
    val targetValue: Int,
    val currentValue: Int = 0,
    val unlocked: Boolean = false,
    val unlockedAtEpochMs: Long? = null,
    val xpBonus: Int = 25
) {
    val progressRatio: Float
        get() = (currentValue.toFloat() / targetValue.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

    val progressPercent: Int
        get() = ((currentValue * 100) / targetValue.coerceAtLeast(1)).coerceIn(0, 100)
}

@Entity(
    tableName = "dictionary_entries",
    indices = [
        Index("hebrewPlain"),
        Index("englishTranslation"),
        Index("partOfSpeech"),
        Index("wordId")
    ]
)
data class DictionaryEntryEntity(
    @PrimaryKey val entryId: String,
    val wordId: String? = null,
    val hebrewWithNiqqud: String,
    val hebrewPlain: String,
    val transliteration: String,
    val englishTranslation: String,
    val definition: String,
    val partOfSpeech: String,
    val hebrewRoot: String = "",
    val exampleHebrewNiqqud: String,
    val exampleHebrewPlain: String,
    val exampleTransliteration: String,
    val exampleEnglish: String,
    val usageNotes: String = "",
    val isFavorite: Boolean = false
) {
    fun displayHebrew(showNiqqud: Boolean): String =
        if (showNiqqud) hebrewWithNiqqud else hebrewPlain

    fun displayExample(showNiqqud: Boolean): String =
        if (showNiqqud) exampleHebrewNiqqud else exampleHebrewPlain
}
