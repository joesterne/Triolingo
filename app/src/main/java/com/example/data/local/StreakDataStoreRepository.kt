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
import kotlinx.coroutines.flow.map
import java.io.IOException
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
    val isToday: Boolean,
    val minutesPracticed: Int = 0
)

data class DailyMinutesLogEntry(
    val dayKey: String,
    val dayLabel: String,
    val shortDateLabel: String,
    val minutes: Int,
    val isToday: Boolean
)

data class DailyStreakState(
    val currentStreak: Int = 0,
    val longestStreak: Int = 0,
    val totalStudyDays: Int = 0,
    val lastStudyDayKey: String = "",
    val todayXpEarned: Int = 0,
    val todayMinutesPracticed: Int = 0,
    val studiedToday: Boolean = false,
    val streakAtRisk: Boolean = false,
    val recentWeekDays: List<StreakDayStatus> = emptyList(),
    val dailyMinutesByDay: Map<String, Int> = emptyMap(),
    val perfectPronunciationCount: Int = 0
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
        val TOTAL_STUDY_DAYS = intPreferencesKey("total_study_days")
        val LAST_STUDY_DAY_KEY = stringPreferencesKey("last_study_day_key")
        val TODAY_XP_EARNED = intPreferencesKey("today_xp_earned")
        val TODAY_MINUTES_PRACTICED = intPreferencesKey("today_minutes_practiced")
        val STUDIED_DAYS_HISTORY = stringSetPreferencesKey("studied_days_history")
        val DAILY_MINUTES_LOG = stringSetPreferencesKey("daily_minutes_log")
        val PERFECT_PRONUNCIATION_COUNT = intPreferencesKey("perfect_pronunciation_count")
    }

    val streakStateFlow: Flow<DailyStreakState> = dataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs -> buildStateFromPrefs(prefs) }

    val currentStreakFlow: Flow<Int> = streakStateFlow
        .map { it.currentStreak }
        .distinctUntilChanged()

    val weeklyMinutesLogFlow: Flow<List<DailyMinutesLogEntry>> = streakStateFlow
        .map { state ->
            buildWeeklyMinutesLog(
                todayKey = todayKeyProvider(),
                minutesByDay = state.dailyMinutesByDay
            )
        }
        .distinctUntilChanged()

    private fun buildStateFromPrefs(prefs: Preferences): DailyStreakState {
        val todayKey = todayKeyProvider()
        val yesterdayKey = yesterdayKeyProvider()
        val storedStreak = prefs[Keys.CURRENT_STREAK] ?: 0
        val storedLongest = prefs[Keys.LONGEST_STREAK] ?: 0
        val storedTotalDays = prefs[Keys.TOTAL_STUDY_DAYS] ?: 0
        val lastDayKey = prefs[Keys.LAST_STUDY_DAY_KEY] ?: ""
        val rawTodayXp = prefs[Keys.TODAY_XP_EARNED] ?: 0
        val rawTodayMinutes = prefs[Keys.TODAY_MINUTES_PRACTICED] ?: ((rawTodayXp + 4) / 5)
        val historySet = prefs[Keys.STUDIED_DAYS_HISTORY] ?: emptySet()
        val parsedMinutesMap = parseDailyMinutesLog(prefs[Keys.DAILY_MINUTES_LOG] ?: emptySet()).toMutableMap()

        val isStudiedToday = lastDayKey == todayKey || todayKey in historySet || (parsedMinutesMap[todayKey] ?: 0) > 0
        val activeStreak = when {
            lastDayKey == todayKey -> storedStreak
            lastDayKey == yesterdayKey -> storedStreak
            else -> 0
        }
        val effectiveTodayXp = if (lastDayKey == todayKey) rawTodayXp else 0
        val loggedTodayMinutes = parsedMinutesMap[todayKey] ?: 0
        val effectiveTodayMinutes = if (lastDayKey == todayKey) {
            maxOf(rawTodayMinutes, loggedTodayMinutes)
        } else {
            loggedTodayMinutes
        }
        if (effectiveTodayMinutes > 0) {
            parsedMinutesMap[todayKey] = effectiveTodayMinutes
        }
        val atRisk = !isStudiedToday && activeStreak > 0 && lastDayKey == yesterdayKey

        val effectiveHistory = buildSet {
            addAll(historySet)
            if (lastDayKey.isNotBlank()) add(lastDayKey)
            parsedMinutesMap.filterValues { it > 0 }.keys.forEach { add(it) }
        }
        val effectiveTotalDays = maxOf(storedTotalDays, effectiveHistory.size)

        return DailyStreakState(
            currentStreak = activeStreak,
            longestStreak = maxOf(storedLongest, activeStreak),
            totalStudyDays = effectiveTotalDays,
            lastStudyDayKey = lastDayKey,
            todayXpEarned = effectiveTodayXp,
            todayMinutesPracticed = effectiveTodayMinutes,
            studiedToday = isStudiedToday,
            streakAtRisk = atRisk,
            recentWeekDays = buildRecentWeekDays(todayKey, effectiveHistory, parsedMinutesMap),
            dailyMinutesByDay = parsedMinutesMap.toMap(),
            perfectPronunciationCount = prefs[Keys.PERFECT_PRONUNCIATION_COUNT] ?: 0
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
            val prevTotalDays = prefs[Keys.TOTAL_STUDY_DAYS] ?: 0
            val prevDayKey = prefs[Keys.LAST_STUDY_DAY_KEY] ?: ""
            val prevTodayXp = prefs[Keys.TODAY_XP_EARNED] ?: 0
            val prevTodayMinutes = prefs[Keys.TODAY_MINUTES_PRACTICED] ?: 0
            val prevHistory = prefs[Keys.STUDIED_DAYS_HISTORY] ?: emptySet()
            val minutesMap = parseDailyMinutesLog(prefs[Keys.DAILY_MINUTES_LOG] ?: emptySet()).toMutableMap()

            val isFirstSessionToday = prevDayKey != todayKey && todayKey !in prevHistory
            val newStreak = when (prevDayKey) {
                todayKey -> maxOf(1, prevStreak)
                yesterdayKey -> prevStreak + 1
                else -> 1
            }
            val newLongest = maxOf(prevLongest, newStreak)
            val newTodayXp = if (prevDayKey == todayKey) prevTodayXp + safeXp else safeXp
            val baseTodayMinutes = maxOf(
                if (prevDayKey == todayKey) prevTodayMinutes else 0,
                minutesMap[todayKey] ?: 0
            )
            val newTodayMinutes = baseTodayMinutes + safeMinutes
            if (newTodayMinutes > 0) {
                minutesMap[todayKey] = newTodayMinutes
            }

            val updatedHistory = (prevHistory + todayKey)
                .sorted()
                .takeLast(30)
                .toSet()
            val newTotalDays = maxOf(
                if (isFirstSessionToday) prevTotalDays + 1 else prevTotalDays,
                updatedHistory.size
            )

            prefs[Keys.CURRENT_STREAK] = newStreak
            prefs[Keys.LONGEST_STREAK] = newLongest
            prefs[Keys.TOTAL_STUDY_DAYS] = newTotalDays
            prefs[Keys.LAST_STUDY_DAY_KEY] = todayKey
            prefs[Keys.TODAY_XP_EARNED] = newTodayXp
            prefs[Keys.TODAY_MINUTES_PRACTICED] = newTodayMinutes
            prefs[Keys.STUDIED_DAYS_HISTORY] = updatedHistory
            prefs[Keys.DAILY_MINUTES_LOG] = encodeDailyMinutesLog(minutesMap)

            updatedState = buildStateFromPrefs(prefs)
        }

        return updatedState
    }

    suspend fun logPracticeMinutesForDay(
        minutes: Int,
        dayKey: String = todayKeyProvider()
    ): DailyStreakState {
        val safeMinutes = minutes.coerceIn(1, 240)
        val todayKey = todayKeyProvider()
        if (dayKey == todayKey) {
            return recordDailyStudyActivity(
                xpEarned = safeMinutes * 2,
                minutesPracticed = safeMinutes
            )
        }

        var updatedState = DailyStreakState()
        dataStore.edit { prefs ->
            val minutesMap = parseDailyMinutesLog(prefs[Keys.DAILY_MINUTES_LOG] ?: emptySet()).toMutableMap()
            minutesMap[dayKey] = (minutesMap[dayKey] ?: 0) + safeMinutes
            val prevHistory = prefs[Keys.STUDIED_DAYS_HISTORY] ?: emptySet()
            val updatedHistory = (prevHistory + dayKey).sorted().takeLast(30).toSet()
            prefs[Keys.STUDIED_DAYS_HISTORY] = updatedHistory
            prefs[Keys.DAILY_MINUTES_LOG] = encodeDailyMinutesLog(minutesMap)
            prefs[Keys.TOTAL_STUDY_DAYS] = maxOf(prefs[Keys.TOTAL_STUDY_DAYS] ?: 0, updatedHistory.size)
            updatedState = buildStateFromPrefs(prefs)
        }
        return updatedState
    }

    suspend fun recordPerfectPronunciation(): Int {
        var newCount = 0
        dataStore.edit { prefs ->
            newCount = (prefs[Keys.PERFECT_PRONUNCIATION_COUNT] ?: 0) + 1
            prefs[Keys.PERFECT_PRONUNCIATION_COUNT] = newCount
        }
        return newCount
    }

    suspend fun syncWithCloudProfile(
        cloudCurrentStreak: Int,
        cloudLongestStreak: Int,
        cloudLastStudyDayKey: String,
        cloudTodayXp: Int,
        cloudActivityDayKeys: Set<String> = emptySet(),
        cloudMinutesByDay: Map<String, Int> = emptyMap()
    ) {
        val todayKey = todayKeyProvider()
        val yesterdayKey = yesterdayKeyProvider()

        dataStore.edit { prefs ->
            val localStreak = prefs[Keys.CURRENT_STREAK] ?: 0
            val localLongest = prefs[Keys.LONGEST_STREAK] ?: 0
            val localTotalDays = prefs[Keys.TOTAL_STUDY_DAYS] ?: 0
            val localLastDay = prefs[Keys.LAST_STUDY_DAY_KEY] ?: ""
            val localTodayXp = prefs[Keys.TODAY_XP_EARNED] ?: 0
            val localHistory = prefs[Keys.STUDIED_DAYS_HISTORY] ?: emptySet()
            val mergedMinutesMap = parseDailyMinutesLog(prefs[Keys.DAILY_MINUTES_LOG] ?: emptySet()).toMutableMap()

            cloudMinutesByDay.forEach { (day, cloudMinutes) ->
                if (day.isNotBlank() && cloudMinutes > 0) {
                    val existing = mergedMinutesMap[day] ?: 0
                    if (cloudMinutes > existing) {
                        mergedMinutesMap[day] = cloudMinutes
                    }
                }
            }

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
            val mergedHistory = (localHistory + cloudActivityDayKeys + mergedMinutesMap.keys + listOfNotNull(
                mergedLastDay.takeIf { it.isNotBlank() }
            )).sorted().takeLast(30).toSet()
            val mergedTotalDays = maxOf(localTotalDays, mergedHistory.size)

            prefs[Keys.CURRENT_STREAK] = mergedStreak
            prefs[Keys.LONGEST_STREAK] = mergedLongest
            prefs[Keys.TOTAL_STUDY_DAYS] = mergedTotalDays
            if (mergedLastDay.isNotBlank()) {
                prefs[Keys.LAST_STUDY_DAY_KEY] = mergedLastDay
            }
            prefs[Keys.TODAY_XP_EARNED] = mergedTodayXp
            prefs[Keys.STUDIED_DAYS_HISTORY] = mergedHistory
            prefs[Keys.DAILY_MINUTES_LOG] = encodeDailyMinutesLog(mergedMinutesMap)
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

        fun parseDailyMinutesLog(rawEntries: Set<String>): Map<String, Int> {
            val map = LinkedHashMap<String, Int>()
            rawEntries.forEach { entry ->
                val idx = entry.lastIndexOf(':')
                if (idx > 0 && idx < entry.length - 1) {
                    val dayKey = entry.substring(0, idx)
                    val minutes = entry.substring(idx + 1).toIntOrNull() ?: 0
                    if (dayKey.isNotBlank() && minutes > 0) {
                        map[dayKey] = maxOf(map[dayKey] ?: 0, minutes)
                    }
                }
            }
            return map
        }

        fun encodeDailyMinutesLog(minutesByDay: Map<String, Int>, maxDays: Int = 30): Set<String> {
            return minutesByDay.entries
                .filter { it.key.isNotBlank() && it.value > 0 }
                .sortedBy { it.key }
                .takeLast(maxDays)
                .map { "${it.key}:${it.value}" }
                .toSet()
        }

        fun buildRecentWeekDays(
            todayKey: String,
            completedDayKeys: Set<String>,
            minutesByDay: Map<String, Int> = emptyMap()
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
                val mins = minutesByDay[key] ?: 0
                StreakDayStatus(
                    dayKey = key,
                    dayLabel = label,
                    isCompleted = key in completedDayKeys || mins > 0,
                    isToday = key == todayKey,
                    minutesPracticed = mins
                )
            }
        }

        fun buildWeeklyMinutesLog(
            todayKey: String,
            minutesByDay: Map<String, Int>
        ): List<DailyMinutesLogEntry> {
            val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val dayFmt = SimpleDateFormat("EEE", Locale.US)
            val shortDateFmt = SimpleDateFormat("MMM d", Locale.US)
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
                DailyMinutesLogEntry(
                    dayKey = key,
                    dayLabel = dayFmt.format(cal.time),
                    shortDateLabel = shortDateFmt.format(cal.time),
                    minutes = (minutesByDay[key] ?: 0).coerceAtLeast(0),
                    isToday = key == todayKey
                )
            }
        }
    }
}
