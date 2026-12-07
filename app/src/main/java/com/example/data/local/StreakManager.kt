package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

private val Context.appActivityStreakDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "app_activity_streak_manager"
)

data class ActivityStreakSnapshot(
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val totalActiveDays: Int = 0,
    val lastActiveDate: String = "",
    val isActiveToday: Boolean = false,
    val activeDates: Set<String> = emptySet()
)

/**
 * Manages consecutive days of app activity using Jetpack DataStore and computes
 * both the active current streak and the all-time longest streak.
 */
class StreakManager(
    private val dataStore: DataStore<Preferences>,
    private val todayDateProvider: () -> String = ::defaultTodayIsoDate
) {
    constructor(context: Context) : this(
        dataStore = context.applicationContext.appActivityStreakDataStore,
        todayDateProvider = ::defaultTodayIsoDate
    )

    private object Keys {
        val ACTIVE_DATES = stringSetPreferencesKey("active_dates_iso")
        val CURRENT_STREAK = intPreferencesKey("current_streak")
        val LONGEST_STREAK = intPreferencesKey("longest_streak")
        val LAST_ACTIVE_DATE = stringPreferencesKey("last_active_date")
        val TOTAL_ACTIVE_DAYS = intPreferencesKey("total_active_days")
    }

    val streakSnapshotFlow: Flow<ActivityStreakSnapshot> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs -> mapPrefsToSnapshot(prefs, todayDateProvider()) }
        .distinctUntilChanged()

    val currentStreakFlow: Flow<Int> = streakSnapshotFlow
        .map { it.currentStreak }
        .distinctUntilChanged()

    val longestStreakFlow: Flow<Int> = streakSnapshotFlow
        .map { it.longestStreak }
        .distinctUntilChanged()

    /**
     * Records app activity for [activityDate] (defaults to today's local date in yyyy-MM-dd),
     * persists the updated active-day history in DataStore, and recalculates current and longest streaks.
     */
    suspend fun recordAppActivity(
        activityDate: String = todayDateProvider()
    ): ActivityStreakSnapshot {
        val today = normalizeDateOrFallback(todayDateProvider(), activityDate)
        val normalizedActivityDate = normalizeDateOrFallback(activityDate, today)
        var resultSnapshot = ActivityStreakSnapshot()

        dataStore.edit { prefs ->
            val existingDates = prefs[Keys.ACTIVE_DATES] ?: emptySet()
            val storedLongest = prefs[Keys.LONGEST_STREAK] ?: 0
            val storedLastDate = prefs[Keys.LAST_ACTIVE_DATE] ?: ""

            val updatedDates = (existingDates + normalizedActivityDate)
                .filter { toEpochDay(it) != null }
                .sorted()
                .takeLast(MAX_STORED_DAYS)
                .toSet()

            val currentStreak = calculateCurrentStreak(
                activeDates = updatedDates,
                referenceDate = today
            )
            val computedLongest = calculateLongestStreak(updatedDates)
            val longestStreak = maxOf(storedLongest, computedLongest, currentStreak)
            val lastActiveDate = maxOf(storedLastDate, normalizedActivityDate)

            prefs[Keys.ACTIVE_DATES] = updatedDates
            prefs[Keys.CURRENT_STREAK] = currentStreak
            prefs[Keys.LONGEST_STREAK] = longestStreak
            prefs[Keys.LAST_ACTIVE_DATE] = lastActiveDate
            prefs[Keys.TOTAL_ACTIVE_DAYS] = updatedDates.size

            resultSnapshot = ActivityStreakSnapshot(
                currentStreak = currentStreak,
                longestStreak = longestStreak,
                totalActiveDays = updatedDates.size,
                lastActiveDate = lastActiveDate,
                isActiveToday = today in updatedDates,
                activeDates = updatedDates
            )
        }

        return resultSnapshot
    }

    /**
     * Re-evaluates stored dates against today's date (for example when a new day starts
     * or the user missed a day) and updates DataStore's persisted current streak if needed.
     */
    suspend fun refreshStreaks(): ActivityStreakSnapshot {
        val today = todayDateProvider()
        var snapshot = ActivityStreakSnapshot()

        dataStore.edit { prefs ->
            val dates = prefs[Keys.ACTIVE_DATES] ?: emptySet()
            val currentStreak = calculateCurrentStreak(dates, today)
            val longestStreak = maxOf(prefs[Keys.LONGEST_STREAK] ?: 0, calculateLongestStreak(dates))

            prefs[Keys.CURRENT_STREAK] = currentStreak
            prefs[Keys.LONGEST_STREAK] = longestStreak
            prefs[Keys.TOTAL_ACTIVE_DAYS] = dates.size

            snapshot = mapPrefsToSnapshot(prefs, today)
        }

        return snapshot
    }

    suspend fun getCurrentStreak(): Int = streakSnapshotFlow.first().currentStreak

    suspend fun getLongestStreak(): Int = streakSnapshotFlow.first().longestStreak

    suspend fun clearStreaks() {
        dataStore.edit { prefs -> prefs.clear() }
    }

    private fun mapPrefsToSnapshot(prefs: Preferences, today: String): ActivityStreakSnapshot {
        val dates = (prefs[Keys.ACTIVE_DATES] ?: emptySet())
            .filter { toEpochDay(it) != null }
            .toSet()
        val storedLongest = prefs[Keys.LONGEST_STREAK] ?: 0
        val lastActiveDate = prefs[Keys.LAST_ACTIVE_DATE] ?: dates.maxOrNull().orEmpty()
        val storedStreak = prefs[Keys.CURRENT_STREAK] ?: 0

        val currentStreak = if (dates.isNotEmpty()) {
            calculateCurrentStreak(activeDates = dates, referenceDate = today)
        } else {
            val todayEpoch = toEpochDay(today)
            val lastEpoch = toEpochDay(lastActiveDate)
            if (todayEpoch != null && lastEpoch != null && (todayEpoch - lastEpoch) in 0L..1L) {
                storedStreak
            } else {
                0
            }
        }
        val longestStreak = maxOf(storedLongest, calculateLongestStreak(dates), currentStreak)

        return ActivityStreakSnapshot(
            currentStreak = currentStreak,
            longestStreak = longestStreak,
            totalActiveDays = maxOf(prefs[Keys.TOTAL_ACTIVE_DAYS] ?: 0, dates.size),
            lastActiveDate = lastActiveDate,
            isActiveToday = today in dates,
            activeDates = dates
        )
    }

    companion object {
        private const val MILLIS_PER_DAY = 86_400_000L
        private const val MAX_STORED_DAYS = 365

        fun defaultTodayIsoDate(): String {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            return fmt.format(Calendar.getInstance().time)
        }

        private fun normalizeDateOrFallback(candidate: String, fallback: String): String {
            return if (toEpochDay(candidate) != null) candidate else fallback
        }

        /**
         * Converts an ISO yyyy-MM-dd date string into a UTC epoch day index so consecutive-day
         * subtraction is immune to Daylight Saving Time transitions and works on Android API 24+.
         */
        fun toEpochDay(isoDate: String): Long? {
            if (isoDate.isBlank()) return null
            return try {
                val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
                    isLenient = false
                    timeZone = TimeZone.getTimeZone("UTC")
                }
                val parsed = fmt.parse(isoDate.trim()) ?: return null
                parsed.time / MILLIS_PER_DAY
            } catch (_: Exception) {
                null
            }
        }

        /**
         * Calculates the active streak as of [referenceDate].
         * A streak remains alive if the user was active today OR yesterday; otherwise it resets to 0.
         */
        fun calculateCurrentStreak(
            activeDates: Set<String>,
            referenceDate: String
        ): Int {
            val todayEpoch = toEpochDay(referenceDate) ?: return 0
            val epochDays = activeDates.mapNotNull(::toEpochDay).toHashSet()
            if (epochDays.isEmpty()) return 0

            var cursor = when {
                todayEpoch in epochDays -> todayEpoch
                (todayEpoch - 1L) in epochDays -> todayEpoch - 1L
                else -> return 0
            }

            var streak = 0
            while (cursor in epochDays) {
                streak++
                cursor--
            }
            return streak
        }

        /**
         * Calculates the longest run of consecutive active days present in [activeDates].
         */
        fun calculateLongestStreak(activeDates: Set<String>): Int {
            val sortedEpochs = activeDates.mapNotNull(::toEpochDay).distinct().sorted()
            if (sortedEpochs.isEmpty()) return 0

            var longest = 1
            var currentRun = 1
            for (i in 1 until sortedEpochs.size) {
                if (sortedEpochs[i] == sortedEpochs[i - 1] + 1L) {
                    currentRun++
                    if (currentRun > longest) {
                        longest = currentRun
                    }
                } else {
                    currentRun = 1
                }
            }
            return longest
        }
    }
}
