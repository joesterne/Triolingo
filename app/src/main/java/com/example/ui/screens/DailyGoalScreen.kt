package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.DailyGoalPreset
import com.example.data.local.DailyStreakState
import com.example.data.local.StudyPreferences
import com.example.notifications.DailyGoalReminderScheduler
import kotlin.math.roundToInt

private data class ReminderTimePreset(
    val label: String,
    val hour: Int,
    val minute: Int
)

private val QUICK_REMINDER_TIMES = listOf(
    ReminderTimePreset("8:00 AM", 8, 0),
    ReminderTimePreset("12:30 PM", 12, 30),
    ReminderTimePreset("6:00 PM", 18, 0),
    ReminderTimePreset("8:30 PM", 20, 30)
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyGoalScreen(
    preferences: StudyPreferences,
    streakState: DailyStreakState,
    todayXp: Int,
    completedLessonsCount: Int,
    totalLessonsCount: Int,
    onSelectGoalMinutes: (Int) -> Unit,
    onUpdateReminderSchedule: (enabled: Boolean, hour: Int, minute: Int) -> Unit,
    onSendTestReminder: () -> Unit,
    onBack: () -> Unit,
    isWorkManagerScheduled: Boolean = preferences.reminderEnabled,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val safeGoalMinutes = preferences.dailyGoalMinutes.coerceIn(5, 120)
    val safeGoalXp = preferences.dailyGoalXp.coerceAtLeast(safeGoalMinutes * 5)
    val effectiveMinutes = maxOf(streakState.todayMinutesPracticed, (todayXp + 4) / 5)
    val progressRatio = maxOf(
        effectiveMinutes.toFloat() / safeGoalMinutes.toFloat(),
        todayXp.toFloat() / safeGoalXp.toFloat()
    ).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progressRatio,
        animationSpec = tween(durationMillis = 550),
        label = "goal_screen_ring_anim"
    )
    val percentComplete = (progressRatio * 100f).roundToInt().coerceIn(0, 100)
    val isGoalReached = effectiveMinutes >= safeGoalMinutes || todayXp >= safeGoalXp
    val remainingMinutes = (safeGoalMinutes - effectiveMinutes).coerceAtLeast(0)

    var customSliderValue by remember(safeGoalMinutes) {
        mutableFloatStateOf(safeGoalMinutes.coerceIn(5, 60).toFloat())
    }
    val sliderMinutes = ((customSliderValue / 5f).roundToInt() * 5).coerceIn(5, 60)

    var showTimePickerDialog by remember { mutableStateOf(false) }
    var notificationPermissionMessage by remember { mutableStateOf<String?>(null) }
    var pendingEnableReminder by remember { mutableStateOf(false) }
    var pendingSendTest by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            notificationPermissionMessage = null
            if (pendingEnableReminder) {
                pendingEnableReminder = false
                onUpdateReminderSchedule(true, preferences.reminderHour, preferences.reminderMinute)
            }
            if (pendingSendTest) {
                pendingSendTest = false
                onSendTestReminder()
            }
        } else {
            pendingEnableReminder = false
            pendingSendTest = false
            notificationPermissionMessage =
                "Notification permission was denied. Allow notifications in Android Settings to receive daily Hebrew reminders."
        }
    }

    fun requestNotificationPermissionOrRun(isTest: Boolean, action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !DailyGoalReminderScheduler.hasNotificationPermission(context)
        ) {
            pendingEnableReminder = !isTest
            pendingSendTest = isTest
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            notificationPermissionMessage = null
            action()
        }
    }

    if (showTimePickerDialog) {
        val timePickerState = rememberTimePickerState(
            initialHour = preferences.reminderHour,
            initialMinute = preferences.reminderMinute,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePickerDialog = false },
            title = {
                Text(
                    text = "Choose Daily Reminder Time",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showTimePickerDialog = false
                        val chosenHour = timePickerState.hour
                        val chosenMinute = timePickerState.minute
                        requestNotificationPermissionOrRun(isTest = false) {
                            onUpdateReminderSchedule(true, chosenHour, chosenMinute)
                        }
                    },
                    modifier = Modifier.testTag("confirm_reminder_time_button")
                ) {
                    Text("Set Reminder Time")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePickerDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("daily_goal_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Daily Goal & Reminders",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Saved automatically in DataStore",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("daily_goal_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Learn screen"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 680.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Live Progress Ring Toward Daily Hebrew Objective
                item {
                    DailyObjectiveProgressHeroCard(
                        effectiveMinutes = effectiveMinutes,
                        goalMinutes = safeGoalMinutes,
                        todayXp = todayXp,
                        goalXp = safeGoalXp,
                        completedLessonsCount = completedLessonsCount,
                        totalLessonsCount = totalLessonsCount,
                        animatedProgress = animatedProgress,
                        percentComplete = percentComplete,
                        isGoalReached = isGoalReached,
                        remainingMinutes = remainingMinutes
                    )
                }

                // 2. Daily Hebrew Learning Goal Picker (DataStore-persisted)
                item {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("daily_goal_picker_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Timer,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = "Choose Your Daily Hebrew Goal",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Tap any pace below to update your objective immediately",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            DailyGoalPreset.entries.forEach { preset ->
                                val isSelected = safeGoalMinutes == preset.minutes
                                Surface(
                                    onClick = { onSelectGoalMinutes(preset.minutes) },
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
                                        }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("goal_screen_preset_${preset.minutes}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${preset.title} • ${preset.minutes} min/day",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                            Text(
                                                text = "${preset.subtitle} (${preset.minutes * 5} XP)",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isSelected) {
                                                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                        if (isSelected) {
                                            Icon(
                                                imageVector = Icons.Default.CheckCircle,
                                                contentDescription = "${preset.minutes} minutes selected",
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(2.dp))

                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Custom Duration",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "$sliderMinutes min / day (${sliderMinutes * 5} XP)",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.testTag("goal_screen_custom_minutes_label")
                                    )
                                }
                                Slider(
                                    value = customSliderValue,
                                    onValueChange = { customSliderValue = it },
                                    onValueChangeFinished = {
                                        onSelectGoalMinutes(sliderMinutes)
                                    },
                                    valueRange = 5f..60f,
                                    steps = 10,
                                    modifier = Modifier.testTag("goal_screen_custom_slider")
                                )
                            }
                        }
                    }
                }

                // 3. Daily Practice Reminder Notification Scheduler
                item {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("daily_reminder_scheduler_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (preferences.reminderEnabled) {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant
                                        },
                                        modifier = Modifier.size(44.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = if (preferences.reminderEnabled) {
                                                    Icons.Default.NotificationsActive
                                                } else {
                                                    Icons.Default.NotificationsOff
                                                },
                                                contentDescription = "Daily Hebrew reminder notifications",
                                                tint = if (preferences.reminderEnabled) {
                                                    MaterialTheme.colorScheme.onSecondaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = "Daily Practice Reminder",
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (preferences.reminderEnabled) {
                                                "WorkManager daily nudge for your $safeGoalMinutes-min Hebrew streak"
                                            } else {
                                                "Schedule a WorkManager reminder to protect your streak"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Switch(
                                    checked = preferences.reminderEnabled,
                                    onCheckedChange = { wantEnabled ->
                                        if (wantEnabled) {
                                            requestNotificationPermissionOrRun(isTest = false) {
                                                onUpdateReminderSchedule(
                                                    true,
                                                    preferences.reminderHour,
                                                    preferences.reminderMinute
                                                )
                                            }
                                        } else {
                                            onUpdateReminderSchedule(
                                                false,
                                                preferences.reminderHour,
                                                preferences.reminderMinute
                                            )
                                        }
                                    },
                                    modifier = Modifier.testTag("daily_reminder_toggle")
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (preferences.reminderEnabled && isWorkManagerScheduled) {
                                    MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("workmanager_reminder_status")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = if (preferences.reminderEnabled && isWorkManagerScheduled) {
                                            Icons.Default.CheckCircle
                                        } else {
                                            Icons.Default.Schedule
                                        },
                                        contentDescription = null,
                                        tint = if (preferences.reminderEnabled && isWorkManagerScheduled) {
                                            MaterialTheme.colorScheme.secondary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = when {
                                            preferences.reminderEnabled && isWorkManagerScheduled ->
                                                "WorkManager active • Repeats every 24h at your chosen time"
                                            preferences.reminderEnabled ->
                                                "WorkManager syncing daily streak reminder..."
                                            else ->
                                                "WorkManager reminder paused • Toggle on to protect your streak"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (preferences.reminderEnabled && isWorkManagerScheduled) {
                                            MaterialTheme.colorScheme.onSecondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                }
                            }

                            // Selected Reminder Time Display & Time Picker Trigger
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AccessTime,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Column {
                                            Text(
                                                text = DailyGoalReminderScheduler.formatTime12Hour(
                                                    preferences.reminderHour,
                                                    preferences.reminderMinute
                                                ),
                                                style = MaterialTheme.typography.headlineSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.testTag("selected_reminder_time_text")
                                            )
                                            Text(
                                                text = if (preferences.reminderEnabled) {
                                                    "Next reminder: ${
                                                        DailyGoalReminderScheduler.formatNextScheduleSummary(
                                                            preferences.reminderHour,
                                                            preferences.reminderMinute
                                                        )
                                                    }"
                                                } else {
                                                    "Reminders currently paused"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }

                                    Button(
                                        onClick = { showTimePickerDialog = true },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("pick_reminder_time_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Schedule,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Change Time")
                                    }
                                }
                            }

                            // Quick Reminder Time Chips
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                QUICK_REMINDER_TIMES.forEach { preset ->
                                    val isCurrent = preferences.reminderHour == preset.hour &&
                                        preferences.reminderMinute == preset.minute
                                    FilterChip(
                                        selected = isCurrent && preferences.reminderEnabled,
                                        onClick = {
                                            requestNotificationPermissionOrRun(isTest = false) {
                                                onUpdateReminderSchedule(true, preset.hour, preset.minute)
                                            }
                                        },
                                        label = { Text(preset.label) },
                                        modifier = Modifier.testTag("reminder_preset_${preset.hour}_${preset.minute}")
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = {
                                    requestNotificationPermissionOrRun(isTest = true) {
                                        onSendTestReminder()
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("send_test_reminder_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.NotificationsActive,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Send Test Reminder Notification")
                            }

                            if (notificationPermissionMessage != null) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = notificationPermissionMessage ?: "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun DailyObjectiveProgressHeroCard(
    effectiveMinutes: Int,
    goalMinutes: Int,
    todayXp: Int,
    goalXp: Int,
    completedLessonsCount: Int,
    totalLessonsCount: Int,
    animatedProgress: Float,
    percentComplete: Int,
    isGoalReached: Boolean,
    remainingMinutes: Int
) {
    val activeColor = if (isGoalReached) {
        MaterialTheme.colorScheme.secondary
    } else {
        MaterialTheme.colorScheme.primary
    }
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Card(
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.5.dp,
            color = if (isGoalReached) {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("daily_objective_progress_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(116.dp)
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 12.dp.toPx()
                        drawArc(
                            color = trackColor,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = activeColor,
                            startAngle = -90f,
                            sweepAngle = 360f * animatedProgress,
                            useCenter = false,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = if (isGoalReached) Icons.Default.EmojiEvents else Icons.Default.Flag,
                            contentDescription = "Daily goal progress",
                            tint = activeColor,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "$percentComplete%",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("goal_screen_percent_text")
                        )
                        Text(
                            text = "$effectiveMinutes / ${goalMinutes}m",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (isGoalReached) {
                            "Daily Hebrew Objective Met!"
                        } else {
                            "Today's Hebrew Progress"
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (isGoalReached) {
                            "You practiced $effectiveMinutes min ($todayXp XP) today and hit your $goalMinutes-min goal!"
                        } else {
                            "$remainingMinutes more minutes to complete your $goalMinutes-minute daily objective."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(50))
                        .testTag("goal_screen_linear_progress"),
                    color = activeColor,
                    trackColor = trackColor
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "$todayXp / $goalXp XP earned today",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = activeColor
                    )
                    Text(
                        text = "$completedLessonsCount / $totalLessonsCount lessons done",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
