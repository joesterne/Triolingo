package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserStudyProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val xpTotal: Long = 0L,
    val currentStreak: Long = 0L,
    val longestStreak: Long = 0L,
    val dailyGoalXp: Long = 50L,
    val todayXp: Long = 0L,
    val lastStudyDayKey: String = "",
    val wordsMasteredCount: Long = 0L,
    val totalReviewsCount: Long = 0L,
    val themePreference: String = "SYSTEM",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WordProgressDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val wordId: String = "",
    val hebrewText: String = "",
    val masteryLevel: Long = 0L,
    val mastered: Boolean = false,
    val reviewCount: Long = 0L,
    val correctCount: Long = 0L,
    val pronunciationBestScore: Long = 0L,
    val lastReviewedDayKey: String = "",
    val nextReviewEpochMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LessonProgressDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val lessonId: String = "",
    val completed: Boolean = false,
    val bestScorePercent: Long = 0L,
    val xpEarned: Long = 0L,
    val completionsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyActivityDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val dayKey: String = "",
    val xpEarned: Long = 0L,
    val reviewsCompleted: Long = 0L,
    val lessonsCompleted: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
