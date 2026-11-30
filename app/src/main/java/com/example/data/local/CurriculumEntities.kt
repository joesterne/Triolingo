package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "hebrew_units")
data class HebrewUnitEntity(
    @PrimaryKey val unitId: String,
    val orderIndex: Int,
    val title: String,
    val subtitle: String,
    val badgeLabel: String
)

@Entity(tableName = "hebrew_lessons")
data class HebrewLessonEntity(
    @PrimaryKey val lessonId: String,
    val unitId: String,
    val orderIndex: Int,
    val title: String,
    val subtitle: String,
    val xpReward: Int,
    val estimatedMinutes: Int,
    val cachedOffline: Boolean = true
)

@Entity(tableName = "hebrew_words")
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
    val reviewCount: Int = 0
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


