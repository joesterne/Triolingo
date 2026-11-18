package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private val Context.streakDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "ivrit_streak_prefs"
)

data class StreakDayStatus(
    val dayKey: String,
    val dayLabel: String,
    val isCompleted: Boolean,
    val isToday: Boolean
)

data class DailyStreakState(
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val lastStudyDayKey: String = "",
    val todayXpEarned: Int = 0,
    val todayMinutesPracticed: Int = 0,
    val studiedToday: Boolean = false,
    val streakAtRisk: Boolean = false,
    val recentWeekDays: List<StreakDayStatus> = emptyList()
)

class StreakDataStoreRepository(
    private val dataStore: DataStore<Preferences>,
    private val todayKeyProvider: () -> String = ::currentDayKey,
    private val yesterdayKeyProvider: () -> String = ::previousDayKey
) {
    constructor(context: Context) : this(context.applicationContext.streakDataStore)

    private object Keys {
        val CURRENT_STREAK = intPreferencesKey("current_streak")
        val LONGEST_STREAK = intPreferencesKey("longest_streak")
        val LAST_STUDY_DAY_KEY = stringPreferencesKey("last_study_day_key")
        val TODAY_XP_EARNED = intPreferencesKey("today_xp_earned")
        val TODAY_MINUTES_PRACTICED = intPreferencesKey("today_minutes_practiced")
        val STUDIED_DAYS_HISTORY = stringSetPreferencesKey("studied_days_history")
    }

    val streakStateFlow: Flow<DailyStreakState> = dataStore.data.map { prefs ->
        buildStateFromPrefs(prefs)
    }

    private fun buildStateFromPrefs(prefs: Preferences): DailyStreakState {
        val todayKey = todayKeyProvider()
        val yesterdayKey = yesterdayKeyProvider()
        val storedStreak = prefs[Keys.CURRENT_STREAK] ?: 0
        val storedLongest = prefs[Keys.LONGEST_STREAK] ?: 0
        val lastDayKey = prefs[Keys.LAST_STUDY_DAY_KEY] ?: ""
        val rawTodayXp = prefs[Keys.TODAY_XP_EARNED] ?: 0
        val rawTodayMinutes = prefs[Keys.TODAY_MINUTES_PRACTICED] ?: ((rawTodayXp + 4) / 5)
        val historySet = prefs[Keys.STUDIED_DAYS_HISTORY] ?: emptySet()

        val isStudiedToday = lastDayKey == todayKey || todayKey in historySet
        val activeStreak = when {
            lastDayKey == todayKey -> storedStreak
            lastDayKey == yesterdayKey -> storedStreak
            else -> 0
        }
        val effectiveTodayXp = if (lastDayKey == todayKey) rawTodayXp else 0
        val effectiveTodayMinutes = if (lastDayKey == todayKey) rawTodayMinutes else 0
        val atRisk = !isStudiedToday && activeStreak > 0 && lastDayKey == yesterdayKey

        val effectiveHistory = if (lastDayKey.isNotBlank()) {
            historySet + lastDayKey
        } else {
            historySet
        }

        return DailyStreakState(
            currentStreak = activeStreak,
            longestStreak = maxOf(storedLongest, activeStreak),
            lastStudyDayKey = lastDayKey,
            todayXpEarned = effectiveTodayXp,
            todayMinutesPracticed = effectiveTodayMinutes,
            studiedToday = isStudiedToday,
            streakAtRisk = atRisk,
            recentWeekDays = buildRecentWeekDays(todayKey, effectiveHistory)
        )
    }

    suspend fun validateStreakForToday() {
        val todayKey = todayKeyProvider()
        val yesterdayKey = yesterdayKeyProvider()
        dataStore.edit { prefs ->
            val lastDayKey = prefs[Keys.LAST_STUDY_DAY_KEY] ?: ""
            if (lastDayKey.isNotEmpty() && lastDayKey != todayKey && lastDayKey != yesterdayKey) {
                prefs[Keys.CURRENT_STREAK] = 0
                prefs[Keys.TODAY_XP_EARNED] = 0
                prefs[Keys.TODAY_MINUTES_PRACTICED] = 0
            } else if (lastDayKey != todayKey) {
                prefs[Keys.TODAY_XP_EARNED] = 0
                prefs[Keys.TODAY_MINUTES_PRACTICED] = 0
            }
        }
    }

    suspend fun recordDailyStudyActivity(
        xpEarned: Int = 10,
        minutesPracticed: Int = ((xpEarned + 4) / 5).coerceAtLeast(1)
    ): DailyStreakState {
        val safeXp = xpEarned.coerceAtLeast(0)
        val safeMinutes = minutesPracticed.coerceAtLeast(0)
        val todayKey = todayKeyProvider()
        val yesterdayKey = yesterdayKeyProvider()
        var updatedState = DailyStreakState()

        dataStore.edit { prefs ->
            val prevStreak = prefs[Keys.CURRENT_STREAK] ?: 0
            val prevLongest = prefs[Keys.LONGEST_STREAK] ?: 0
            val prevDayKey = prefs[Keys.LAST_STUDY_DAY_KEY] ?: ""
            val prevTodayXp = prefs[Keys.TODAY_XP_EARNED] ?: 0
            val prevTodayMinutes = prefs[Keys.TODAY_MINUTES_PRACTICED] ?: 0
            val prevHistory = prefs[Keys.STUDIED_DAYS_HISTORY] ?: emptySet()

            val newStreak = when (prevDayKey) {
                todayKey -> maxOf(1, prevStreak)
                yesterdayKey -> prevStreak + 1
                else -> 1
            }
            val newLongest = maxOf(prevLongest, newStreak)
            val newTodayXp = if (prevDayKey == todayKey) prevTodayXp + safeXp else safeXp
            val newTodayMinutes = if (prevDayKey == todayKey) prevTodayMinutes + safeMinutes else safeMinutes
            val updatedHistory = (prevHistory + todayKey)
                .sorted()
                .takeLast(30)
                .toSet()

            prefs[Keys.CURRENT_STREAK] = newStreak
            prefs[Keys.LONGEST_STREAK] = newLongest
            prefs[Keys.LAST_STUDY_DAY_KEY] = todayKey
            prefs[Keys.TODAY_XP_EARNED] = newTodayXp
            prefs[Keys.TODAY_MINUTES_PRACTICED] = newTodayMinutes
            prefs[Keys.STUDIED_DAYS_HISTORY] = updatedHistory

            updatedState = buildStateFromPrefs(prefs)
        }

        return updatedState
    }

    suspend fun syncWithCloudProfile(
        cloudCurrentStreak: Int,
        cloudLongestStreak: Int,
        cloudLastStudyDayKey: String,
        cloudTodayXp: Int,
        cloudActivityDayKeys: Set<String> = emptySet()
    ) {
        val todayKey = todayKeyProvider()
        val yesterdayKey = yesterdayKeyProvider()

        dataStore.edit { prefs ->
            val localStreak = prefs[Keys.CURRENT_STREAK] ?: 0
            val localLongest = prefs[Keys.LONGEST_STREAK] ?: 0
            val localLastDay = prefs[Keys.LAST_STUDY_DAY_KEY] ?: ""
            val localTodayXp = prefs[Keys.TODAY_XP_EARNED] ?: 0
            val localHistory = prefs[Keys.STUDIED_DAYS_HISTORY] ?: emptySet()

            val mergedLastDay = maxOf(localLastDay, cloudLastStudyDayKey)
            val validCloudStreak = if (cloudLastStudyDayKey == todayKey || cloudLastStudyDayKey == yesterdayKey) {
                cloudCurrentStreak
            } else {
                0
            }
            val validLocalStreak = if (localLastDay == todayKey || localLastDay == yesterdayKey) {
                localStreak
            } else {
                0
            }
            val mergedStreak = maxOf(validLocalStreak, validCloudStreak)
            val mergedLongest = maxOf(
                localLongest,
                maxOf(cloudLongestStreak, mergedStreak)
            )
            val mergedTodayXp = when {
                localLastDay == todayKey && cloudLastStudyDayKey == todayKey -> maxOf(localTodayXp, cloudTodayXp)
                localLastDay == todayKey -> localTodayXp
                cloudLastStudyDayKey == todayKey -> cloudTodayXp
                else -> 0
            }
            val mergedHistory = (localHistory + cloudActivityDayKeys + listOfNotNull(
                mergedLastDay.takeIf { it.isNotBlank() }
            )).sorted().takeLast(30).toSet()

            prefs[Keys.CURRENT_STREAK] = mergedStreak
            prefs[Keys.LONGEST_STREAK] = mergedLongest
            if (mergedLastDay.isNotBlank()) {
                prefs[Keys.LAST_STUDY_DAY_KEY] = mergedLastDay
            }
            prefs[Keys.TODAY_XP_EARNED] = mergedTodayXp
            prefs[Keys.STUDIED_DAYS_HISTORY] = mergedHistory
        }
    }

    companion object {
        fun currentDayKey(): String {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            return fmt.format(Calendar.getInstance().time)
        }

        fun previousDayKey(): String {
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -1)
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            return fmt.format(cal.time)
        }

        fun buildRecentWeekDays(
            todayKey: String,
            completedDayKeys: Set<String>
        ): List<StreakDayStatus> {
            val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val labelFmt = SimpleDateFormat("EEE", Locale.US)
            val baseCal = Calendar.getInstance()
            try {
                keyFmt.parse(todayKey)?.let { parsed -> baseCal.time = parsed }
            } catch (_: Exception) {
            }

            return (6 downTo 0).map { daysAgo ->
                val cal = (baseCal.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, -daysAgo)
                }
                val key = keyFmt.format(cal.time)
                val label = labelFmt.format(cal.time)
                StreakDayStatus(
                    dayKey = key,
                    dayLabel = label,
                    isCompleted = key in completedDayKeys,
                    isToday = key == todayKey
                )
            }
        }
    }
}
