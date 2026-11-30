package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.DailyMinutesLogEntry
import com.example.data.local.DailyStreakState
import com.patrykandpatrick.vico.compose.cartesian.CartesianChartHost
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberBottom
import com.patrykandpatrick.vico.compose.cartesian.axis.rememberStart
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberColumnCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.layer.rememberLineCartesianLayer
import com.patrykandpatrick.vico.compose.cartesian.rememberCartesianChart
import com.patrykandpatrick.vico.compose.common.ProvideVicoTheme
import com.patrykandpatrick.vico.compose.common.component.rememberLineComponent
import com.patrykandpatrick.vico.compose.common.component.rememberTextComponent
import com.patrykandpatrick.vico.compose.common.fill
import com.patrykandpatrick.vico.compose.m3.common.rememberM3VicoTheme
import com.patrykandpatrick.vico.core.cartesian.axis.HorizontalAxis
import com.patrykandpatrick.vico.core.cartesian.axis.VerticalAxis
import com.patrykandpatrick.vico.core.cartesian.data.CartesianChartModelProducer
import com.patrykandpatrick.vico.core.cartesian.data.CartesianLayerRangeProvider
import com.patrykandpatrick.vico.core.cartesian.data.CartesianValueFormatter
import com.patrykandpatrick.vico.core.cartesian.data.columnSeries
import com.patrykandpatrick.vico.core.cartesian.data.lineSeries
import com.patrykandpatrick.vico.core.cartesian.decoration.HorizontalLine
import com.patrykandpatrick.vico.core.cartesian.layer.ColumnCartesianLayer
import com.patrykandpatrick.vico.core.common.shape.CorneredShape
import java.util.Locale
import kotlin.math.ceil

private enum class WeeklyChartStyle(val label: String) {
    BAR("Bar Chart"),
    TREND("Trend Line")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeeklyProgressScreen(
    weeklyLogs: List<DailyMinutesLogEntry>,
    dailyGoalMinutes: Int,
    streakState: DailyStreakState,
    onLogStudyMinutes: (Int) -> Unit,
    onOpenGoalSettings: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    val safeGoal = dailyGoalMinutes.coerceAtLeast(5)
    var chartStyle by remember { mutableStateOf(WeeklyChartStyle.BAR) }
    var selectedDayIndex by remember(weeklyLogs.size) {
        mutableIntStateOf((weeklyLogs.size - 1).coerceAtLeast(0))
    }

    val totalMinutes = remember(weeklyLogs) { weeklyLogs.sumOf { it.minutes } }
    val averageMinutes = remember(weeklyLogs) {
        if (weeklyLogs.isEmpty()) 0f else totalMinutes.toFloat() / weeklyLogs.size.toFloat()
    }
    val goalDaysHit = remember(weeklyLogs, safeGoal) {
        weeklyLogs.count { it.minutes >= safeGoal }
    }
    val bestDay = remember(weeklyLogs) {
        weeklyLogs.maxByOrNull { it.minutes }?.takeIf { it.minutes > 0 }
    }
    val selectedDay = weeklyLogs.getOrNull(selectedDayIndex)

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .testTag("weekly_progress_screen"),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Weekly Hebrew Progress",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Daily study minutes from DataStore logs",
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
                            .testTag("weekly_progress_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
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
                // 1. Weekly KPI Grid
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            WeeklyKpiTile(
                                icon = Icons.Default.Schedule,
                                label = "Weekly Total",
                                value = "$totalMinutes min",
                                accent = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("weekly_total_minutes_kpi")
                            )
                            WeeklyKpiTile(
                                icon = Icons.Default.CalendarMonth,
                                label = "Daily Average",
                                value = String.format(Locale.US, "%.1f min", averageMinutes),
                                accent = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            WeeklyKpiTile(
                                icon = Icons.Default.Flag,
                                label = "Goal Days ($safeGoal m)",
                                value = "$goalDaysHit / ${weeklyLogs.size.coerceAtLeast(7)}",
                                accent = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.weight(1f)
                            )
                            WeeklyKpiTile(
                                icon = Icons.Default.EmojiEvents,
                                label = "Best Day",
                                value = bestDay?.let { "${it.dayLabel} • ${it.minutes}m" } ?: "No logs yet",
                                accent = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // 2. Interactive Vico Chart Card
                item {
                    WeeklyMinutesVicoChartCard(
                        weeklyLogs = weeklyLogs,
                        dailyGoalMinutes = safeGoal,
                        chartStyle = chartStyle,
                        selectedDayIndex = selectedDayIndex,
                        onChartStyleChange = { chartStyle = it },
                        onSelectDay = { selectedDayIndex = it },
                        onOpenGoalSettings = onOpenGoalSettings
                    )
                }

                // 3. Selected Day Inspector Banner
                if (selectedDay != null) {
                    item {
                        SelectedDayInspectorCard(
                            entry = selectedDay,
                            dailyGoalMinutes = safeGoal
                        )
                    }
                }

                // 4. Quick Log Offline Practice into DataStore
                item {
                    QuickLogStudyMinutesCard(
                        todayMinutes = streakState.todayMinutesPracticed,
                        dailyGoalMinutes = safeGoal,
                        currentStreak = streakState.currentStreak,
                        onLogStudyMinutes = onLogStudyMinutes
                    )
                }

                // 5. Day-by-Day DataStore Log Breakdown
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "7-Day Study Log",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Target: $safeGoal min/day",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (totalMinutes == 0) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("weekly_empty_state_banner")
                        ) {
                            Text(
                                text = "No practice minutes recorded in the last 7 days yet. Complete a Hebrew lesson, Daily Challenge, or log study minutes above to populate your chart!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }

                itemsIndexed(
                    items = weeklyLogs.reversed(),
                    key = { _, entry -> entry.dayKey }
                ) { reversedIndex, entry ->
                    val originalIndex = (weeklyLogs.size - 1 - reversedIndex).coerceAtLeast(0)
                    DailyLogBreakdownRow(
                        entry = entry,
                        dailyGoalMinutes = safeGoal,
                        isSelected = originalIndex == selectedDayIndex,
                        onClick = { selectedDayIndex = originalIndex }
                    )
                }

                item {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun WeeklyMinutesVicoChartCard(
    weeklyLogs: List<DailyMinutesLogEntry>,
    dailyGoalMinutes: Int,
    chartStyle: WeeklyChartStyle,
    selectedDayIndex: Int,
    onChartStyleChange: (WeeklyChartStyle) -> Unit,
    onSelectDay: (Int) -> Unit,
    onOpenGoalSettings: () -> Unit
) {
    val barModelProducer = remember { CartesianChartModelProducer() }
    val lineModelProducer = remember { CartesianChartModelProducer() }

    val minutesValues = remember(weeklyLogs) {
        if (weeklyLogs.isEmpty()) List(7) { 0 } else weeklyLogs.map { it.minutes }
    }
    val dayLabels = remember(weeklyLogs) {
        if (weeklyLogs.isEmpty()) listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        else weeklyLogs.map { it.dayLabel }
    }

    LaunchedEffect(minutesValues) {
        barModelProducer.runTransaction {
            columnSeries { series(minutesValues) }
        }
        lineModelProducer.runTransaction {
            lineSeries { series(minutesValues) }
        }
    }

    val maxMinutes = remember(minutesValues, dailyGoalMinutes) {
        val peak = maxOf(minutesValues.maxOrNull() ?: 0, dailyGoalMinutes)
        (ceil((peak + 5) / 5.0) * 5.0).coerceAtLeast(20.0)
    }

    val rangeProvider = remember(maxMinutes) {
        CartesianLayerRangeProvider.fixed(minY = 0.0, maxY = maxMinutes)
    }

    val bottomValueFormatter = remember(dayLabels) {
        CartesianValueFormatter { _, value, _ ->
            dayLabels.getOrElse(value.toInt()) { "" }
        }
    }
    val startValueFormatter = remember {
        CartesianValueFormatter { _, value, _ ->
            "${value.toInt()}m"
        }
    }

    val goalLineColor = MaterialTheme.colorScheme.tertiary
    val goalLineComponent = rememberLineComponent(
        fill = fill(goalLineColor),
        thickness = 2.dp
    )
    val goalLabelComponent = rememberTextComponent(
        color = goalLineColor
    )
    val goalDecoration = remember(dailyGoalMinutes, goalLineComponent, goalLabelComponent) {
        HorizontalLine(
            y = { dailyGoalMinutes.toDouble() },
            line = goalLineComponent,
            labelComponent = goalLabelComponent,
            label = { "Goal ${dailyGoalMinutes}m" }
        )
    }

    val primaryColumnComponent = rememberLineComponent(
        fill = fill(MaterialTheme.colorScheme.primary),
        thickness = 18.dp,
        shape = CorneredShape.rounded(topLeftPercent = 35, topRightPercent = 35)
    )

    Card(
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("weekly_vico_chart_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Minutes Studied Per Day",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Last 7 days • Goal line at $dailyGoalMinutes min",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    onClick = onOpenGoalSettings,
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.testTag("weekly_adjust_goal_chip")
                ) {
                    Text(
                        text = "Edit Goal",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }

            // Switch between Bar Chart and Trend Line
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WeeklyChartStyle.entries.forEach { style ->
                    FilterChip(
                        selected = chartStyle == style,
                        onClick = { onChartStyleChange(style) },
                        label = { Text(style.label) },
                        leadingIcon = {
                            Icon(
                                imageVector = if (style == WeeklyChartStyle.BAR) {
                                    Icons.Default.BarChart
                                } else {
                                    Icons.AutoMirrored.Filled.ShowChart
                                },
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("weekly_chart_style_${style.name.lowercase()}")
                    )
                }
            }

            ProvideVicoTheme(rememberM3VicoTheme()) {
                if (chartStyle == WeeklyChartStyle.BAR) {
                    CartesianChartHost(
                        chart = rememberCartesianChart(
                            rememberColumnCartesianLayer(
                                columnProvider = ColumnCartesianLayer.ColumnProvider.series(
                                    primaryColumnComponent
                                ),
                                rangeProvider = rangeProvider
                            ),
                            startAxis = VerticalAxis.rememberStart(
                                valueFormatter = startValueFormatter
                            ),
                            bottomAxis = HorizontalAxis.rememberBottom(
                                valueFormatter = bottomValueFormatter
                            ),
                            decorations = listOf(goalDecoration)
                        ),
                        modelProducer = barModelProducer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .testTag("weekly_vico_bar_chart")
                    )
                } else {
                    CartesianChartHost(
                        chart = rememberCartesianChart(
                            rememberLineCartesianLayer(
                                rangeProvider = rangeProvider
                            ),
                            startAxis = VerticalAxis.rememberStart(
                                valueFormatter = startValueFormatter
                            ),
                            bottomAxis = HorizontalAxis.rememberBottom(
                                valueFormatter = bottomValueFormatter
                            ),
                            decorations = listOf(goalDecoration)
                        ),
                        modelProducer = lineModelProducer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .testTag("weekly_vico_line_chart")
                    )
                }
            }

            // Interactive 7-day selector chips for tapping any bar/day
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                weeklyLogs.forEachIndexed { idx, entry ->
                    val isSelected = idx == selectedDayIndex
                    val metGoal = entry.minutes >= dailyGoalMinutes
                    Surface(
                        onClick = { onSelectDay(idx) },
                        shape = RoundedCornerShape(12.dp),
                        color = when {
                            isSelected -> MaterialTheme.colorScheme.primaryContainer
                            metGoal -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        },
                        border = if (isSelected) {
                            BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                        } else {
                            null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("weekly_day_pill_$idx")
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = entry.dayLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected || entry.isToday) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Text(
                                text = "${entry.minutes}m",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (metGoal) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SelectedDayInspectorCard(
    entry: DailyMinutesLogEntry,
    dailyGoalMinutes: Int
) {
    val pct = ((entry.minutes * 100) / dailyGoalMinutes.coerceAtLeast(1)).coerceIn(0, 999)
    val goalReached = entry.minutes >= dailyGoalMinutes

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (goalReached) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
        } else {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        },
        border = BorderStroke(
            1.dp,
            if (goalReached) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("weekly_selected_day_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = buildString {
                        append("${entry.dayLabel}, ${entry.shortDateLabel}")
                        if (entry.isToday) append(" (Today)")
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (goalReached) {
                        "Daily goal achieved ($pct% of $dailyGoalMinutes min target)"
                    } else if (entry.minutes > 0) {
                        "$pct% of your $dailyGoalMinutes min daily Hebrew goal"
                    } else {
                        "No study minutes logged on this day"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Text(
                    text = "${entry.minutes} min",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (goalReached) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickLogStudyMinutesCard(
    todayMinutes: Int,
    dailyGoalMinutes: Int,
    currentStreak: Int,
    onLogStudyMinutes: (Int) -> Unit
) {
    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Log Extra Hebrew Practice",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Practiced reading or listening offline? Add minutes directly to today's DataStore log.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.tertiaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocalFireDepartment,
                            contentDescription = "Streak",
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "${currentStreak}d",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(5, 10, 15).forEach { mins ->
                    FilledTonalButton(
                        onClick = { onLogStudyMinutes(mins) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("log_study_minutes_$mins")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("${mins}m", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Text(
                text = "Today's logged time: $todayMinutes / $dailyGoalMinutes min",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun DailyLogBreakdownRow(
    entry: DailyMinutesLogEntry,
    dailyGoalMinutes: Int,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val progress = (entry.minutes.toFloat() / dailyGoalMinutes.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val goalReached = entry.minutes >= dailyGoalMinutes

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (isSelected) 1.8.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (goalReached) MaterialTheme.colorScheme.secondaryContainer
                        else if (entry.minutes > 0) MaterialTheme.colorScheme.primaryContainer
                        else MaterialTheme.colorScheme.surfaceVariant
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (goalReached) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = "Daily goal met",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(22.dp)
                    )
                } else {
                    Text(
                        text = entry.dayLabel.take(2),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (entry.isToday) "${entry.dayLabel}, ${entry.shortDateLabel} • Today" else "${entry.dayLabel}, ${entry.shortDateLabel}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = if (entry.isToday) FontWeight.Bold else FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${entry.minutes} min",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = if (goalReached) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                    )
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(50)),
                    color = if (goalReached) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
            }
        }
    }
}

@Composable
private fun WeeklyKpiTile(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
