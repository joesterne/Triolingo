package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Diamond
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.work.WorkInfo
import com.example.data.local.AchievementBadgeEntity
import com.example.data.local.DailyGoalPreset
import com.example.data.local.HebrewWordEntity
import com.example.data.local.StudyPreferences
import com.example.data.remote.StudyActivityDoc
import com.example.data.remote.UserStudyProfile
import com.example.data.remote.WordProgressDoc
import com.example.ui.components.AchievementBadgesSection
import com.example.ui.components.DailyGoalSettingDialog
import com.example.ui.theme.FrankRuhlLibreFontFamily
import com.example.ui.theme.ThemeMode
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private enum class MasteryFilter(val label: String) {
    ALL("All Words"),
    MASTERED("Mastered"),
    NEEDS_REVIEW("Needs Review")
}

@Composable
fun ProgressDashboardScreen(
    userEmail: String?,
    profile: UserStudyProfile?,
    allWords: List<HebrewWordEntity>,
    achievements: List<AchievementBadgeEntity> = emptyList(),
    wordProgressList: List<WordProgressDoc>,
    activityList: List<StudyActivityDoc>,
    preferences: StudyPreferences,
    isOnline: Boolean,
    offlineCachedLessonCount: Int = 10,
    pendingSyncCount: Int = 0,
    syncWorkState: WorkInfo.State? = null,
    isSyncingNow: Boolean = false,
    onPracticeWord: (HebrewWordEntity) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    onToggleDynamicColor: () -> Unit = {},
    onDailyGoalMinutesChange: (Int) -> Unit = {},
    onDailyGoalChange: (Int) -> Unit,
    onOpenGoalScreen: (() -> Unit)? = null,
    onOpenWeeklyProgress: (() -> Unit)? = null,
    onOpenProfile: (() -> Unit)? = null,
    onToggleOfflinePack: () -> Unit,
    onSyncPendingNow: () -> Unit = {},
    onRefreshOfflineCache: () -> Unit = {},
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showGoalMinutesDialog by remember { mutableStateOf(false) }
    if (showGoalMinutesDialog) {
        DailyGoalSettingDialog(
            currentGoalMinutes = preferences.dailyGoalMinutes,
            onDismiss = { showGoalMinutesDialog = false },
            onSaveMinutes = { minutes ->
                onDailyGoalMinutesChange(minutes)
                showGoalMinutesDialog = false
            }
        )
    }
    val wordProgressMap = remember(wordProgressList) {
        wordProgressList.associateBy { it.wordId }
    }
    val masteredCount = remember(wordProgressList) {
        wordProgressList.count { it.mastered }
    }
    val totalReviews = remember(wordProgressList, profile) {
        maxOf(
            (profile?.totalReviewsCount ?: 0L).toInt(),
            wordProgressList.sumOf { it.reviewCount.toInt() }
        )
    }

    var filter by remember { mutableStateOf(MasteryFilter.ALL) }

    val displayedWords = remember(allWords, wordProgressMap, filter) {
        val sorted = allWords.sortedByDescending { word ->
            wordProgressMap[word.wordId]?.reviewCount ?: 0L
        }
        when (filter) {
            MasteryFilter.ALL -> sorted
            MasteryFilter.MASTERED -> sorted.filter { wordProgressMap[it.wordId]?.mastered == true }
            MasteryFilter.NEEDS_REVIEW -> sorted.filter { wordProgressMap[it.wordId]?.mastered != true }
        }
    }

    val last7Days = remember(activityList) {
        val map = activityList.associateBy { it.dayKey }
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val labelFmt = SimpleDateFormat("EEE", Locale.US)
        (6 downTo 0).map { daysAgo ->
            val cal = Calendar.getInstance()
            cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
            val key = fmt.format(cal.time)
            val doc = map[key]
            Triple(
                labelFmt.format(cal.time),
                (doc?.xpEarned ?: 0L).toInt(),
                (doc?.reviewsCompleted ?: 0L).toInt()
            )
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Summary KPI Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DashboardKpiCard(
                            icon = Icons.Default.School,
                            label = "Mastered Words",
                            value = "$masteredCount / ${allWords.size}",
                            accent = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.weight(1f)
                        )
                        DashboardKpiCard(
                            icon = Icons.Default.LocalFireDepartment,
                            label = "Streak / Best",
                            value = "${profile?.currentStreak ?: 0}d / ${profile?.longestStreak ?: 0}d",
                            accent = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        DashboardKpiCard(
                            icon = Icons.Default.Repeat,
                            label = "Review Frequency",
                            value = "$totalReviews total",
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        DashboardKpiCard(
                            icon = Icons.Default.Diamond,
                            label = "Total XP",
                            value = "${profile?.xpTotal ?: 0L}",
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (onOpenProfile != null) {
                item {
                    val unlockedCount = achievements.count { it.unlocked }
                    Card(
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        ),
                        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.EmojiEvents,
                                    contentDescription = "Profile Trophy Case",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                                Column {
                                    Text(
                                        text = "Profile & Digital Badges",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "$unlockedCount / ${achievements.size} milestone badges earned",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Button(
                                onClick = onOpenProfile,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("open_profile_screen_button")
                            ) {
                                Text("Profile")
                            }
                        }
                    }
                }
            }

            if (achievements.isNotEmpty()) {
                item {
                    AchievementBadgesSection(achievements = achievements)
                }
            }

            // 2. 7-Day XP & Review Frequency Chart
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = "7-Day Study & Review Frequency",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Daily XP (blue) and word reviews (green)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))

                        val maxVal = maxOf(
                            preferences.dailyGoalXp,
                            last7Days.maxOfOrNull { maxOf(it.second, it.third * 5) } ?: 50
                        ).coerceAtLeast(20)
                        val barPrimary = MaterialTheme.colorScheme.primary
                        val barSecondary = MaterialTheme.colorScheme.secondary
                        val trackColor = MaterialTheme.colorScheme.surfaceVariant

                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                        ) {
                            val groupWidth = size.width / last7Days.size
                            val barWidth = (groupWidth * 0.28f).coerceAtMost(24.dp.toPx())
                            last7Days.forEachIndexed { idx, (_, xp, reviews) ->
                                val centerX = groupWidth * idx + groupWidth / 2f
                                val xpRatio = (xp.toFloat() / maxVal).coerceIn(0.05f, 1f)
                                val revRatio = ((reviews * 5).toFloat() / maxVal).coerceIn(0.05f, 1f)

                                // Background track
                                drawRoundRect(
                                    color = trackColor,
                                    topLeft = Offset(centerX - barWidth - 2.dp.toPx(), 0f),
                                    size = Size(barWidth, size.height),
                                    cornerRadius = CornerRadius(8f, 8f)
                                )
                                drawRoundRect(
                                    color = trackColor,
                                    topLeft = Offset(centerX + 2.dp.toPx(), 0f),
                                    size = Size(barWidth, size.height),
                                    cornerRadius = CornerRadius(8f, 8f)
                                )

                                // XP bar
                                val xpH = size.height * xpRatio
                                drawRoundRect(
                                    color = barPrimary,
                                    topLeft = Offset(centerX - barWidth - 2.dp.toPx(), size.height - xpH),
                                    size = Size(barWidth, xpH),
                                    cornerRadius = CornerRadius(8f, 8f)
                                )

                                // Review frequency bar
                                val revH = size.height * revRatio
                                drawRoundRect(
                                    color = barSecondary,
                                    topLeft = Offset(centerX + 2.dp.toPx(), size.height - revH),
                                    size = Size(barWidth, revH),
                                    cornerRadius = CornerRadius(8f, 8f)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceAround
                        ) {
                            last7Days.forEach { (dayLabel, xp, reviews) ->
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = dayLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${xp}xp/${reviews}r",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }

                        if (onOpenWeeklyProgress != null) {
                            Spacer(modifier = Modifier.height(14.dp))
                            Button(
                                onClick = onOpenWeeklyProgress,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("open_weekly_progress_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.BarChart,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = "View Weekly Minutes Chart",
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 3. Cross-Device Cloud Sync & Study Preferences
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = if (pendingSyncCount > 0 || isSyncingNow) Icons.Default.CloudSync else Icons.Default.CloudDone,
                                contentDescription = "Cloud sync status",
                                tint = if (pendingSyncCount > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Cross-Platform Sync",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                val workNote = when {
                                    isSyncingNow || syncWorkState == WorkInfo.State.RUNNING ->
                                        "Syncing $pendingSyncCount update(s) to Firestore..."
                                    pendingSyncCount > 0 && !isOnline ->
                                        "$pendingSyncCount offline update(s) queued • Auto-syncs when online"
                                    pendingSyncCount > 0 ->
                                        "$pendingSyncCount update(s) waiting for WorkManager Firestore sync"
                                    isOnline -> "Real-time Firestore sync up to date"
                                    else -> "Offline study active • Room cache ready"
                                }
                                Text(
                                    text = "${userEmail ?: "Signed in with Google"} • $workNote",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.testTag("firestore_sync_status_text")
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Appearance (System, Light & Night Study)",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ThemeMode.entries.forEach { mode ->
                                    FilterChip(
                                        selected = preferences.themeMode == mode,
                                        onClick = { onThemeChange(mode) },
                                        label = { Text(mode.label) },
                                        modifier = Modifier.testTag("theme_chip_${mode.name}")
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Dynamic Color (Material You)",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Adapt light & dark palette to your system wallpaper on Android 12+",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = preferences.dynamicColor,
                                onCheckedChange = { onToggleDynamicColor() },
                                modifier = Modifier.testTag("dynamic_color_switch")
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "Daily Hebrew Practice Goal (Minutes)",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "Current target: ${preferences.dailyGoalMinutes} min/day (${preferences.dailyGoalXp} XP)",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        if (onOpenGoalScreen != null) {
                                            onOpenGoalScreen()
                                        } else {
                                            showGoalMinutesDialog = true
                                        }
                                    },
                                    modifier = Modifier.testTag("dashboard_customize_goal_button")
                                ) {
                                    Text("Goal & Reminders")
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                DailyGoalPreset.entries.forEach { preset ->
                                    FilterChip(
                                        selected = preferences.dailyGoalMinutes == preset.minutes,
                                        onClick = { onDailyGoalMinutesChange(preset.minutes) },
                                        label = { Text("${preset.minutes} min") },
                                        modifier = Modifier.testTag("dashboard_goal_minutes_chip_${preset.minutes}")
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Offline Lesson Cache (Room)",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "$offlineCachedLessonCount lessons & ${allWords.size} flashcards cached for offline access",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = preferences.offlinePackEnabled,
                                onCheckedChange = { onToggleOfflinePack() },
                                modifier = Modifier.testTag("offline_pack_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onRefreshOfflineCache,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("refresh_offline_cache_button")
                            ) {
                                Text("Refresh Cache")
                            }
                            Button(
                                onClick = onSyncPendingNow,
                                enabled = !isSyncingNow,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("sync_now_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Sync,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.size(6.dp))
                                Text(
                                    if (pendingSyncCount > 0) "Sync ($pendingSyncCount)" else "Sync Now"
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onSignOut,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text("Sign Out")
                        }
                    }
                }
            }

            // 4. Word Mastery & Review Frequency Breakdown
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Mastered Words & Review Frequency",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MasteryFilter.entries.forEach { itemFilter ->
                            FilterChip(
                                selected = filter == itemFilter,
                                onClick = { filter = itemFilter },
                                label = { Text(itemFilter.label) }
                            )
                        }
                    }
                }
            }

            if (displayedWords.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "No words in this category yet. Complete lessons or pronunciation checks to build mastery!",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                items(displayedWords, key = { it.wordId }) { word ->
                    val wp = wordProgressMap[word.wordId]
                    val mastery = (wp?.masteryLevel ?: 0L).toInt()
                    val reviews = (wp?.reviewCount ?: 0L).toInt()
                    val bestAccent = (wp?.pronunciationBestScore ?: 0L).toInt()

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = word.displayHebrew(preferences.showNiqqud),
                                        fontFamily = FrankRuhlLibreFontFamily,
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    Text(
                                        text = "• ${word.english}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { mastery / 5f },
                                    modifier = Modifier
                                        .fillMaxWidth(0.85f)
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(50)),
                                    color = if (mastery >= 4) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Mastery $mastery/5 • Reviewed ${reviews}x • Accent $bestAccent%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            TextButton(
                                onClick = { onPracticeWord(word) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("Practice")
                            }
                        }
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun DashboardKpiCard(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
