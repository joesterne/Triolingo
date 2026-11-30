package com.example.notifications

import android.Manifest
import android.app.AlarmManager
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
import com.example.MainActivity
import com.example.R
import com.example.data.local.StreakDataStoreRepository
import com.example.data.local.ThemePreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private const val TAG = "DailyGoalReminder"

object DailyGoalReminderScheduler {

    const val CHANNEL_ID = "ivrit_daily_goal_reminders"
    const val CHANNEL_NAME = "Daily Hebrew Practice Reminders"
    const val CHANNEL_DESCRIPTION = "Reminds you each day at your chosen goal time to practice Hebrew lessons and keep your streak alive."

    const val ACTION_DAILY_REMINDER = "com.example.notifications.ACTION_DAILY_HEBREW_REMINDER"
    const val EXTRA_GOAL_MINUTES = "extra_goal_minutes"
    const val EXTRA_REMINDER_HOUR = "extra_reminder_hour"
    const val EXTRA_REMINDER_MINUTE = "extra_reminder_minute"

    private const val ALARM_REQUEST_CODE = 4201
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

    fun scheduleDailyReminder(
        context: Context,
        hour: Int,
        minute: Int,
        dailyGoalMinutes: Int
    ): Long {
        createNotificationChannel(context)
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val triggerAtMillis = computeNextTriggerTimeMillis(safeHour, safeMinute)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
        val pendingIntent = buildAlarmPendingIntent(
            context = context,
            hour = safeHour,
            minute = safeMinute,
            dailyGoalMinutes = dailyGoalMinutes.coerceIn(5, 120)
        )

        if (alarmManager != null) {
            try {
                // Uses setAndAllowWhileIdle without requiring restricted SCHEDULE_EXACT_ALARM permission
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } catch (e: SecurityException) {
                Log.w(TAG, "Falling back to standard RTC_WAKEUP alarm", e)
                alarmManager.set(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
            }
        }
        return triggerAtMillis
    }

    fun cancelDailyReminder(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, DailyGoalReminderReceiver::class.java).apply {
            action = ACTION_DAILY_REMINDER
        }
        val existing = PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )
        if (existing != null) {
            alarmManager.cancel(existing)
            existing.cancel()
        }
    }

    fun showReminderNotification(
        context: Context,
        dailyGoalMinutes: Int,
        currentStreak: Int,
        isTestPreview: Boolean = false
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

        val title = if (isTestPreview) {
            "Shalom! Daily Hebrew Reminder Active"
        } else {
            "Shalom! Time for your $dailyGoalMinutes-min Hebrew goal"
        }
        val body = if (currentStreak > 0) {
            "Protect your $currentStreak-day Hebrew streak with a quick vocabulary or pronunciation session."
        } else {
            "Spend $dailyGoalMinutes minutes practicing Hebrew words and accent drills today!"
        }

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

    private fun buildAlarmPendingIntent(
        context: Context,
        hour: Int,
        minute: Int,
        dailyGoalMinutes: Int
    ): PendingIntent {
        val intent = Intent(context, DailyGoalReminderReceiver::class.java).apply {
            action = ACTION_DAILY_REMINDER
            putExtra(EXTRA_GOAL_MINUTES, dailyGoalMinutes)
            putExtra(EXTRA_REMINDER_HOUR, hour)
            putExtra(EXTRA_REMINDER_MINUTE, minute)
        }
        return PendingIntent.getBroadcast(
            context,
            ALARM_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class DailyGoalReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefsRepo = ThemePreferencesRepository(context)
                val streakRepo = StreakDataStoreRepository(context)
                val prefs = prefsRepo.preferencesFlow.first()
                val streakState = streakRepo.streakStateFlow.first()

                when (intent.action) {
                    Intent.ACTION_BOOT_COMPLETED -> {
                        if (prefs.reminderEnabled) {
                            DailyGoalReminderScheduler.scheduleDailyReminder(
                                context = context,
                                hour = prefs.reminderHour,
                                minute = prefs.reminderMinute,
                                dailyGoalMinutes = prefs.dailyGoalMinutes
                            )
                        }
                    }

                    DailyGoalReminderScheduler.ACTION_DAILY_REMINDER -> {
                        if (prefs.reminderEnabled) {
                            val goalMinutes = intent.getIntExtra(
                                DailyGoalReminderScheduler.EXTRA_GOAL_MINUTES,
                                prefs.dailyGoalMinutes
                            )
                            DailyGoalReminderScheduler.showReminderNotification(
                                context = context,
                                dailyGoalMinutes = goalMinutes,
                                currentStreak = streakState.currentStreak,
                                isTestPreview = false
                            )
                            // Re-schedule next day's reminder at the user's chosen time
                            DailyGoalReminderScheduler.scheduleDailyReminder(
                                context = context,
                                hour = prefs.reminderHour,
                                minute = prefs.reminderMinute,
                                dailyGoalMinutes = prefs.dailyGoalMinutes
                            )
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error handling daily Hebrew reminder broadcast", e)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
