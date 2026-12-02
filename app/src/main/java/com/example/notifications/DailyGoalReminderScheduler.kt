package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.example.MainActivity
import com.example.R
import com.example.data.local.DailyStreakState
import com.example.data.local.ThemePreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val TAG = "DailyGoalReminder"

object DailyGoalReminderScheduler {

    const val CHANNEL_ID = "ivrit_daily_goal_reminders"
    const val CHANNEL_NAME = "Daily Hebrew Practice Reminders"
    const val CHANNEL_DESCRIPTION =
        "WorkManager daily reminders that prompt you to finish your Hebrew lessons and protect your streak."

    const val UNIQUE_DAILY_REMINDER_WORK = "ivrit_daily_hebrew_reminder_work"
    const val UNIQUE_TEST_REMINDER_WORK = "ivrit_test_hebrew_reminder_work"
    const val TAG_DAILY_REMINDER_WORK = "daily_hebrew_reminder"

    private const val NOTIFICATION_ID = 4202
    private const val TEST_NOTIFICATION_ID = 4203

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = CHANNEL_DESCRIPTION
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    /**
     * Computes the next trigger timestamp (in epoch millis) for the selected hour and minute.
     * If the chosen time has already passed today (or is within the current minute), schedules for tomorrow.
     */
    fun computeNextTriggerTimeMillis(
        hour: Int,
        minute: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val target = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, safeHour)
            set(Calendar.MINUTE, safeMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (target.timeInMillis <= nowMillis) {
            target.add(Calendar.DAY_OF_YEAR, 1)
        }
        return target.timeInMillis
    }

    fun computeInitialDelayMillis(
        hour: Int,
        minute: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val triggerAt = computeNextTriggerTimeMillis(hour, minute, nowMillis)
        return (triggerAt - nowMillis).coerceAtLeast(0L)
    }

    fun formatTime12Hour(hour: Int, minute: Int): String {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
        }
        return SimpleDateFormat("h:mm a", Locale.US).format(cal.time)
    }

    fun formatNextScheduleSummary(
        hour: Int,
        minute: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val nextMillis = computeNextTriggerTimeMillis(hour, minute, nowMillis)
        val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val nextCal = Calendar.getInstance().apply { timeInMillis = nextMillis }
        val isToday = nowCal.get(Calendar.YEAR) == nextCal.get(Calendar.YEAR) &&
            nowCal.get(Calendar.DAY_OF_YEAR) == nextCal.get(Calendar.DAY_OF_YEAR)
        val dayWord = if (isToday) "Today" else "Tomorrow"
        return "$dayWord at ${formatTime12Hour(hour, minute)}"
    }

    /**
     * Enqueues or updates the recurring 24-hour WorkManager task starting at the user's chosen time of day.
     */
    fun scheduleDailyReminder(
        context: Context,
        hour: Int,
        minute: Int,
        dailyGoalMinutes: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        createNotificationChannel(context)
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val safeGoal = dailyGoalMinutes.coerceIn(5, 120)
        val triggerAtMillis = computeNextTriggerTimeMillis(safeHour, safeMinute, nowMillis)
        val initialDelayMillis = (triggerAtMillis - nowMillis).coerceAtLeast(0L)

        val workRequest = PeriodicWorkRequestBuilder<DailyHebrewReminderWorker>(
            24L,
            TimeUnit.HOURS
        )
            .setInitialDelay(initialDelayMillis, TimeUnit.MILLISECONDS)
            .setInputData(
                workDataOf(
                    DailyHebrewReminderWorker.KEY_GOAL_MINUTES to safeGoal,
                    DailyHebrewReminderWorker.KEY_REMINDER_HOUR to safeHour,
                    DailyHebrewReminderWorker.KEY_REMINDER_MINUTE to safeMinute,
                    DailyHebrewReminderWorker.KEY_IS_TEST_PREVIEW to false
                )
            )
            .addTag(TAG_DAILY_REMINDER_WORK)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            UNIQUE_DAILY_REMINDER_WORK,
            ExistingPeriodicWorkPolicy.UPDATE,
            workRequest
        )
        return triggerAtMillis
    }

    /**
     * Enqueues an immediate one-time WorkManager reminder job so users can test the notification flow end-to-end.
     */
    fun enqueueImmediateReminderWork(
        context: Context,
        dailyGoalMinutes: Int
    ) {
        createNotificationChannel(context)
        val testRequest = OneTimeWorkRequestBuilder<DailyHebrewReminderWorker>()
            .setInputData(
                workDataOf(
                    DailyHebrewReminderWorker.KEY_GOAL_MINUTES to dailyGoalMinutes.coerceIn(5, 120),
                    DailyHebrewReminderWorker.KEY_IS_TEST_PREVIEW to true
                )
            )
            .addTag(TAG_DAILY_REMINDER_WORK)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            UNIQUE_TEST_REMINDER_WORK,
            ExistingWorkPolicy.REPLACE,
            testRequest
        )
    }

    fun cancelDailyReminder(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(UNIQUE_DAILY_REMINDER_WORK)
    }

    fun observeDailyReminderWorkInfo(context: Context): Flow<WorkInfo?> {
        return WorkManager.getInstance(context)
            .getWorkInfosForUniqueWorkFlow(UNIQUE_DAILY_REMINDER_WORK)
            .map { infos -> infos.firstOrNull() }
    }

    fun showReminderNotification(
        context: Context,
        dailyGoalMinutes: Int,
        currentStreak: Int,
        isTestPreview: Boolean = false,
        customTitle: String? = null,
        customBody: String? = null
    ): Boolean {
        createNotificationChannel(context)
        if (!hasNotificationPermission(context)) {
            Log.w(TAG, "POST_NOTIFICATIONS permission not granted; skipping reminder notification.")
            return false
        }

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val fallbackCopy = DailyHebrewReminderWorker.buildReminderCopy(
            dailyGoalMinutes = dailyGoalMinutes,
            streakState = DailyStreakState(currentStreak = currentStreak),
            isTestPreview = isTestPreview
        )
        val title = customTitle ?: fallbackCopy.title
        val body = customBody ?: fallbackCopy.body

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(contentPendingIntent)
            .setAutoCancel(true)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(
                if (isTestPreview) TEST_NOTIFICATION_ID else NOTIFICATION_ID,
                notification
            )
            true
        } catch (e: SecurityException) {
            Log.e(TAG, "Unable to post Hebrew reminder notification", e)
            false
        }
    }
}

class DailyGoalReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = ThemePreferencesRepository(context).preferencesFlow.first()
                if (prefs.reminderEnabled) {
                    DailyGoalReminderScheduler.scheduleDailyReminder(
                        context = context,
                        hour = prefs.reminderHour,
                        minute = prefs.reminderMinute,
                        dailyGoalMinutes = prefs.dailyGoalMinutes
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error syncing WorkManager daily reminder after boot", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
