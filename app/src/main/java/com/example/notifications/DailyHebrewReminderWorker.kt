package com.example.notifications

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.local.DailyStreakState
import com.example.data.local.StreakDataStoreRepository
import com.example.data.local.ThemePreferencesRepository
import kotlinx.coroutines.flow.first

private const val WORKER_TAG = "DailyHebrewReminderWorker"

class DailyHebrewReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        return try {
            val prefsRepo = ThemePreferencesRepository(applicationContext)
            val streakRepo = StreakDataStoreRepository(applicationContext)

            val prefs = prefsRepo.preferencesFlow.first()
            val streakState = streakRepo.streakStateFlow.first()
            val isTestPreview = inputData.getBoolean(KEY_IS_TEST_PREVIEW, false)
            val inputGoalMinutes = inputData.getInt(KEY_GOAL_MINUTES, prefs.dailyGoalMinutes)
                .coerceIn(5, 120)

            if (!isTestPreview && !prefs.reminderEnabled) {
                Log.d(WORKER_TAG, "Daily reminder disabled in DataStore; skipping notification.")
                return Result.success()
            }

            val copy = buildReminderCopy(
                dailyGoalMinutes = inputGoalMinutes,
                streakState = streakState,
                isTestPreview = isTestPreview
            )

            DailyGoalReminderScheduler.showReminderNotification(
                context = applicationContext,
                dailyGoalMinutes = inputGoalMinutes,
                currentStreak = streakState.currentStreak,
                isTestPreview = isTestPreview,
                customTitle = copy.title,
                customBody = copy.body
            )
            Result.success()
        } catch (e: Exception) {
            Log.e(WORKER_TAG, "Failed to run daily Hebrew reminder worker", e)
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }

    data class ReminderNotificationCopy(
        val title: String,
        val body: String
    )

    companion object {
        const val KEY_GOAL_MINUTES = "key_goal_minutes"
        const val KEY_REMINDER_HOUR = "key_reminder_hour"
        const val KEY_REMINDER_MINUTE = "key_reminder_minute"
        const val KEY_IS_TEST_PREVIEW = "key_is_test_preview"

        fun buildReminderCopy(
            dailyGoalMinutes: Int,
            streakState: DailyStreakState,
            isTestPreview: Boolean = false
        ): ReminderNotificationCopy {
            val safeGoal = dailyGoalMinutes.coerceIn(5, 120)
            val streak = streakState.currentStreak
            val practicedToday = streakState.todayMinutesPracticed

            if (isTestPreview) {
                val streakDetail = if (streak > 0) {
                    "Your $streak-day Hebrew streak is protected by daily WorkManager reminders."
                } else {
                    "Daily WorkManager reminders will nudge you to hit your $safeGoal-min Hebrew goal!"
                }
                return ReminderNotificationCopy(
                    title = "Shalom! Daily Hebrew Reminder Active",
                    body = streakDetail
                )
            }

            return when {
                !streakState.studiedToday && streak > 0 -> ReminderNotificationCopy(
                    title = "Don't break your $streak-day Hebrew streak!",
                    body = "Complete a quick $safeGoal-min Hebrew lesson today to keep your streak flame burning."
                )

                !streakState.studiedToday -> ReminderNotificationCopy(
                    title = "Shalom! Time for your Hebrew lesson",
                    body = "Practice Hebrew for $safeGoal minutes today to kick off a new learning streak."
                )

                practicedToday < safeGoal -> {
                    val remaining = (safeGoal - practicedToday).coerceAtLeast(1)
                    ReminderNotificationCopy(
                        title = "Keep going! $remaining min left for today's goal",
                        body = "Your ${streak.coerceAtLeast(1)}-day streak is safe — finish the last $remaining min of your $safeGoal-min Hebrew goal."
                    )
                }

                else -> ReminderNotificationCopy(
                    title = "Streak Safe! ${streak.coerceAtLeast(1)}-Day Hebrew Streak",
                    body = "You hit your $safeGoal-min goal today! Try a quick 5-word Daily Challenge for bonus XP."
                )
            }
        }
    }
}
