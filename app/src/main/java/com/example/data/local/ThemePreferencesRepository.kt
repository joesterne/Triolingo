package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "ivrit_prefs")

enum class DailyGoalPreset(
    val minutes: Int,
    val title: String,
    val subtitle: String
) {
    CASUAL(5, "Casual", "5 min / day • Quick daily word refresh"),
    REGULAR(10, "Regular", "10 min / day • Steady conversational habit"),
    SERIOUS(15, "Serious", "15 min / day • Balanced vocabulary & accent"),
    INTENSE(20, "Intense", "20 min / day • Accelerated Hebrew mastery"),
    IMMERSION(30, "Immersion", "30 min / day • Deep reading & speech fluency")
}

data class StudyPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = true,
    val showNiqqud: Boolean = true,
    val dailyGoalMinutes: Int = 15,
    val dailyGoalXp: Int = 75,
    val offlinePackEnabled: Boolean = true,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 19,
    val reminderMinute: Int = 0
)

class ThemePreferencesRepository(
    private val store: DataStore<Preferences>
) {
    constructor(context: Context) : this(context.applicationContext.dataStore)

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color")
        val SHOW_NIQQUD = booleanPreferencesKey("show_niqqud")
        val DAILY_GOAL_MINUTES = intPreferencesKey("daily_goal_minutes")
        val DAILY_GOAL_XP = intPreferencesKey("daily_goal_xp")
        val OFFLINE_PACK_ENABLED = booleanPreferencesKey("offline_pack_enabled")
        val REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
    }

    val preferencesFlow: Flow<StudyPreferences> = store.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val mode = prefs[Keys.THEME_MODE]?.let { raw ->
                ThemeMode.entries.firstOrNull { it.name == raw }
            } ?: ThemeMode.SYSTEM
            val minutes = (prefs[Keys.DAILY_GOAL_MINUTES] ?: 15).coerceIn(5, 120)
            val xp = prefs[Keys.DAILY_GOAL_XP] ?: (minutes * 5).coerceIn(10, 500)
            val remHour = (prefs[Keys.REMINDER_HOUR] ?: 19).coerceIn(0, 23)
            val remMinute = (prefs[Keys.REMINDER_MINUTE] ?: 0).coerceIn(0, 59)
            StudyPreferences(
                themeMode = mode,
                dynamicColor = prefs[Keys.DYNAMIC_COLOR] ?: true,
                showNiqqud = prefs[Keys.SHOW_NIQQUD] ?: true,
                dailyGoalMinutes = minutes,
                dailyGoalXp = xp,
                offlinePackEnabled = prefs[Keys.OFFLINE_PACK_ENABLED] ?: true,
                reminderEnabled = prefs[Keys.REMINDER_ENABLED] ?: false,
                reminderHour = remHour,
                reminderMinute = remMinute
            )
        }

    suspend fun setThemeMode(mode: ThemeMode) {
        store.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColor(enabled: Boolean) {
        store.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setShowNiqqud(show: Boolean) {
        store.edit { it[Keys.SHOW_NIQQUD] = show }
    }

    suspend fun setDailyGoalMinutes(minutes: Int) {
        val safeMinutes = minutes.coerceIn(5, 120)
        val derivedXp = (safeMinutes * 5).coerceIn(10, 500)
        store.edit {
            it[Keys.DAILY_GOAL_MINUTES] = safeMinutes
            it[Keys.DAILY_GOAL_XP] = derivedXp
        }
    }

    suspend fun setDailyGoalXp(xp: Int) {
        val safeXp = xp.coerceIn(10, 500)
        val derivedMinutes = (safeXp / 5).coerceIn(5, 120)
        store.edit {
            it[Keys.DAILY_GOAL_XP] = safeXp
            it[Keys.DAILY_GOAL_MINUTES] = derivedMinutes
        }
    }

    suspend fun setOfflinePackEnabled(enabled: Boolean) {
        store.edit { it[Keys.OFFLINE_PACK_ENABLED] = enabled }
    }

    suspend fun setReminderSettings(enabled: Boolean, hour: Int, minute: Int) {
        store.edit {
            it[Keys.REMINDER_ENABLED] = enabled
            it[Keys.REMINDER_HOUR] = hour.coerceIn(0, 23)
            it[Keys.REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }
}

