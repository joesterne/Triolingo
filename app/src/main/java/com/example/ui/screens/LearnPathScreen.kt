package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CachedLessonProgressEntity
import com.example.data.local.DailyStreakState
import com.example.data.local.HebrewLessonEntity
import com.example.data.local.HebrewUnitEntity
import com.example.data.local.LessonStatus
import com.example.data.remote.LessonProgressDoc
import com.example.data.remote.UserStudyProfile
import com.example.ui.components.DailyGoalSummaryCard
import com.example.ui.components.DailyStreakCard
import com.example.ui.theme.FrankRuhlLibreFontFamily

@Composable
fun LearnPathScreen(
    units: List<HebrewUnitEntity>,
    lessons: List<HebrewLessonEntity>,
    lessonProgressMap: Map<String, LessonProgressDoc>,
    cachedLessonProgressMap: Map<String, CachedLessonProgressEntity> = emptyMap(),
    offlineCachedLessonCount: Int = lessons.count { it.cachedOffline },
    pendingSyncCount: Int = 0,
    profile: UserStudyProfile?,
    streakState: DailyStreakState,
    dailyGoalMinutes: Int = 15,
    dailyGoalXp: Int,
    offlineCached: Boolean,
    onStartLesson: (HebrewLessonEntity) -> Unit,
    onOpenDailyPronunciation: () -> Unit,
    onQuickStreakCheckIn: () -> Unit = {},
    onDailyGoalMinutesChange: (Int) -> Unit = {},
    onDailyGoalChange: (Int) -> Unit = {},
    reminderSummaryText: String? = null,
    onOpenGoalScreen: () -> Unit = {},
    onOpenWeeklyProgress: () -> Unit = {},
    recentlyPracticedCount: Int = 0,
    onStartDailyChallenge: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val todayXp = maxOf((profile?.todayXp ?: 0L).toInt(), streakState.todayXpEarned)
    val todayMinutes = maxOf(streakState.todayMinutesPracticed, (todayXp + 4) / 5)
    val goalRatio = maxOf(
        todayMinutes.toFloat() / dailyGoalMinutes.coerceAtLeast(5).toFloat(),
        todayXp.toFloat() / dailyGoalXp.coerceAtLeast(10).toFloat()
    ).coerceIn(0f, 1f)
    val completedLessonsCount = lessons.count { lesson ->
        (lessonProgressMap[lesson.lessonId]?.completed == true) ||
            (cachedLessonProgressMap[lesson.lessonId]?.completed == true)
    }.coerceAtLeast(lessonProgressMap.values.count { it.completed })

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
            item {
                HeroDailyQuestCard(
                    displayName = profile?.displayName ?: "Hebrew Learner",
                    todayXp = todayXp,
                    dailyGoalXp = dailyGoalXp,
                    goalRatio = goalRatio,
                    offlineCached = offlineCached,
                    offlineCachedLessonCount = offlineCachedLessonCount,
                    totalLessonsCount = lessons.size.coerceAtLeast(10),
                    pendingSyncCount = pendingSyncCount,
                    onOpenDailyPronunciation = onOpenDailyPronunciation,
                    onOpenWeeklyProgress = onOpenWeeklyProgress
                )
            }

            item {
                DailyChallengeEntryCard(
                    recentlyPracticedCount = recentlyPracticedCount,
                    onStartDailyChallenge = onStartDailyChallenge
                )
            }

            item {
                DailyGoalSummaryCard(
                    todayXp = todayXp,
                    dailyGoalXp = dailyGoalXp,
                    todayMinutes = todayMinutes,
                    dailyGoalMinutes = dailyGoalMinutes,
                    completedLessonsCount = completedLessonsCount,
                    totalLessonsCount = lessons.size.coerceAtLeast(10),
                    onDailyGoalMinutesChange = onDailyGoalMinutesChange,
                    onDailyGoalChange = onDailyGoalChange,
                    reminderSummaryText = reminderSummaryText,
                    onOpenGoalScreen = onOpenGoalScreen
                )
            }

            item {
                DailyStreakCard(
                    streakState = streakState,
                    onQuickCheckInClick = onQuickStreakCheckIn
                )
            }

            units.forEachIndexed { unitIdx, unit ->
                val unitLessons = lessons.filter { it.unitId == unit.unitId }
                item(key = "unit_${unit.unitId}") {
                    UnitBannerHeader(unit = unit, unitIndex = unitIdx)
                }

                items(unitLessons.size, key = { idx -> unitLessons[idx].lessonId }) { idx ->
                    val lesson = unitLessons[idx]
                    val progress = lessonProgressMap[lesson.lessonId]
                    val cachedProgress = cachedLessonProgressMap[lesson.lessonId]
                    val staggerOffset = when (idx % 3) {
                        0 -> (-24).dp
                        1 -> 24.dp
                        else -> 0.dp
                    }
                    LessonPathNodeCard(
                        lesson = lesson,
                        progress = progress,
                        cachedProgress = cachedProgress,
                        horizontalOffset = staggerOffset,
                        onClick = { onStartLesson(lesson) }
                    )
                }
            }

            item {
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun HeroDailyQuestCard(
    displayName: String,
    todayXp: Int,
    dailyGoalXp: Int,
    goalRatio: Float,
    offlineCached: Boolean,
    offlineCachedLessonCount: Int,
    totalLessonsCount: Int,
    pendingSyncCount: Int,
    onOpenDailyPronunciation: () -> Unit,
    onOpenWeeklyProgress: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_jerusalem),
                    contentDescription = "Hebrew learning journey banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.25f)
                                )
                            )
                        )
                )
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "שָׁלוֹם, ${displayName.substringBefore(" ")}!",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Daily Goal: $todayXp / $dailyGoalXp XP",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { goalRatio },
                            modifier = Modifier
                                .fillMaxWidth(0.92f)
                                .height(10.dp)
                                .clip(RoundedCornerShape(50)),
                            color = MaterialTheme.colorScheme.secondary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Image(
                        painter = painterResource(id = R.drawable.img_mascot_guide),
                        contentDescription = "IvritQuest hoopoe tutor",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(74.dp)
                            .clip(CircleShape)
                            .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Default.OfflinePin,
                        contentDescription = "Offline lessons ready",
                        tint = if (pendingSyncCount > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = when {
                            pendingSyncCount > 0 -> "$pendingSyncCount update(s) queued offline"
                            offlineCached -> "$offlineCachedLessonCount/$totalLessonsCount Cached Offline"
                            else -> "Local Curriculum Ready"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onOpenWeeklyProgress,
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.testTag("learn_weekly_chart_cta")
                    ) {
                        Text(
                            text = "Weekly Chart",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }

                    Surface(
                        onClick = onOpenDailyPronunciation,
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.testTag("daily_pronunciation_cta")
                    ) {
                        Text(
                            text = "Daily Speak",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyChallengeEntryCard(
    recentlyPracticedCount: Int,
    onStartDailyChallenge: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
        ),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_challenge_entry_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(50.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Quiz,
                            contentDescription = "Daily 5-Word Challenge",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Daily 5-Word Challenge",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Bolt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "Up to +58 XP",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (recentlyPracticedCount > 0) {
                            "5 quick multiple-choice questions built from your $recentlyPracticedCount recently practiced Hebrew words with instant feedback."
                        } else {
                            "Test yourself with 5 quick multiple-choice Hebrew vocabulary questions and immediate answer feedback."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = onStartDailyChallenge,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("start_daily_challenge_button")
            ) {
                Text(
                    text = "Start 5-Question Challenge",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun UnitBannerHeader(unit: HebrewUnitEntity, unitIndex: Int) {
    val containerColor = when (unitIndex % 3) {
        0 -> MaterialTheme.colorScheme.primary
        1 -> MaterialTheme.colorScheme.secondary
        else -> MaterialTheme.colorScheme.tertiary
    }
    val onContainer = when (unitIndex % 3) {
        0 -> MaterialTheme.colorScheme.onPrimary
        1 -> MaterialTheme.colorScheme.onSecondary
        else -> MaterialTheme.colorScheme.onTertiary
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = containerColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = unit.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = onContainer,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = unit.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = onContainer.copy(alpha = 0.88f)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = onContainer.copy(alpha = 0.16f)
            ) {
                Text(
                    text = unit.badgeLabel,
                    fontFamily = FrankRuhlLibreFontFamily,
                    style = MaterialTheme.typography.headlineSmall,
                    color = onContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun LessonPathNodeCard(
    lesson: HebrewLessonEntity,
    progress: LessonProgressDoc?,
    cachedProgress: CachedLessonProgressEntity?,
    horizontalOffset: androidx.compose.ui.unit.Dp,
    onClick: () -> Unit
) {
    val isDone = (progress?.completed == true) ||
        (cachedProgress?.completed == true) ||
        (cachedProgress?.status == LessonStatus.COMPLETED)
    val isInProgress = !isDone && cachedProgress?.status == LessonStatus.IN_PROGRESS
    val bestScore = maxOf(progress?.bestScorePercent ?: 0L, (cachedProgress?.bestScorePercent ?: 0).toLong())
    val pendingSync = cachedProgress?.pendingCloudSync == true

    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .offset(x = horizontalOffset)
                .widthIn(max = 380.dp)
                .fillMaxWidth(0.86f)
                .clip(RoundedCornerShape(22.dp))
                .clickable(onClick = onClick)
                .testTag("lesson_card_${lesson.lessonId}"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(
                width = if (isDone || isInProgress) 2.dp else 1.5.dp,
                color = when {
                    isDone -> MaterialTheme.colorScheme.secondary
                    isInProgress -> MaterialTheme.colorScheme.primary
                    else -> MaterialTheme.colorScheme.outline
                }
            ),
            shadowElevation = 3.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isDone) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(54.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isDone) Icons.Default.CheckCircle else Icons.Default.PlayArrow,
                            contentDescription = if (isDone) "Completed lesson" else "Start lesson",
                            tint = if (isDone) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = lesson.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = lesson.subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = "+${lesson.xpReward} XP",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                        }
                        when {
                            isDone -> Text(
                                text = if (pendingSync) "Completed ($bestScore%) • Queued" else "Completed • Best $bestScore%",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (pendingSync) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.Bold
                            )
                            isInProgress -> Text(
                                text = "In Progress (${(cachedProgress?.currentExerciseIndex ?: 0) + 1}/${(cachedProgress?.totalExercises ?: 0).coerceAtLeast(1)})",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            else -> Text(
                                text = if (lesson.cachedOffline) "~${lesson.estimatedMinutes} min • Offline" else "~${lesson.estimatedMinutes} min",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
