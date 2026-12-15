package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.FitnessDateUtils
import com.example.data.model.UnitFormatter
import com.example.ui.components.WeeklyBarChartCanvas
import com.example.ui.components.WeightSparklineCanvas
import com.example.ui.components.formatMetricValue
import com.example.ui.viewmodel.FitnessDashboardData
import com.example.ui.viewmodel.TrendMetric

@Composable
fun ProgressScreen(
    data: FitnessDashboardData,
    onOpenLogWeight: () -> Unit,
    onDeleteWeightLog: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val profile = data.profile
    var selectedMetric by remember { mutableStateOf(TrendMetric.MINUTES) }
    var selectedDayIndex by remember(data.last7DaysTrend.size) {
        mutableIntStateOf((data.last7DaysTrend.lastIndex).coerceAtLeast(0))
    }

    val goalForMetric = when (selectedMetric) {
        TrendMetric.MINUTES -> profile.dailyActiveMinutesGoal.toFloat()
        TrendMetric.CALORIES -> profile.dailyCalorieGoal.toFloat()
        TrendMetric.STEPS -> profile.dailyStepGoal.toFloat()
        TrendMetric.HYDRATION -> profile.dailyWaterGoalMl / 1000f
    }

    val selectedPoint = data.last7DaysTrend.getOrNull(selectedDayIndex)

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 840.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.progress_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Weekly Summary Strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SummaryStatCard(
                        label = "7d Workouts",
                        value = "${data.weeklyWorkoutCount}/${profile.weeklyWorkoutGoal}",
                        modifier = Modifier.weight(1f)
                    )
                    SummaryStatCard(
                        label = "7d Minutes",
                        value = "${data.weeklyActiveMinutes}m",
                        modifier = Modifier.weight(1f)
                    )
                    SummaryStatCard(
                        label = "7d Burned",
                        value = "%,d".format(data.weeklyCaloriesBurned),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 7-Day Trend Bar Chart Card
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.large,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.progress_weekly_trends),
                                style = MaterialTheme.typography.titleLarge
                            )
                            if (selectedPoint != null) {
                                Text(
                                    text = "${selectedPoint.dayLabel}: ${formatMetricValue(selectedPoint, selectedMetric)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TrendMetric.entries.forEach { metric ->
                                FilterChip(
                                    selected = selectedMetric == metric,
                                    onClick = { selectedMetric = metric },
                                    label = { Text(metric.label) }
                                )
                            }
                        }

                        WeeklyBarChartCanvas(
                            points = data.last7DaysTrend,
                            metric = selectedMetric,
                            goalValue = goalForMetric,
                            selectedIndex = selectedDayIndex,
                            onSelectIndex = { selectedDayIndex = it }
                        )

                        Row(modifier = Modifier.fillMaxWidth()) {
                            data.last7DaysTrend.forEachIndexed { idx, point ->
                                Text(
                                    text = point.dayLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (idx == selectedDayIndex) FontWeight.Bold else FontWeight.Normal,
                                    color = if (idx == selectedDayIndex) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Body Weight Tracking Card
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.large,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MonitorWeight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.progress_body_weight),
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    val latest = data.weightLogs.firstOrNull()
                                    Text(
                                        text = if (latest != null) {
                                            "Current: ${UnitFormatter.formatWeight(latest.weightKg, profile.useMetric)} • Target: ${
                                                UnitFormatter.formatWeight(profile.targetWeightKg, profile.useMetric)
                                            }"
                                        } else {
                                            "Target: ${UnitFormatter.formatWeight(profile.targetWeightKg, profile.useMetric)}"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            FilledTonalButton(
                                onClick = onOpenLogWeight,
                                modifier = Modifier.testTag("log_weight_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(stringResource(R.string.progress_log_weight))
                            }
                        }

                        if (data.weightLogs.isNotEmpty()) {
                            WeightSparklineCanvas(
                                logs = data.weightLogs.take(14),
                                targetWeightKg = profile.targetWeightKg
                            )
                        } else {
                            Text(
                                text = "Log your body weight to visualize your trend against your goal line.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 12.dp)
                            )
                        }
                    }
                }
            }

            if (data.weightLogs.isNotEmpty()) {
                item {
                    Text(
                        text = "Weight History",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                items(data.weightLogs.take(10), key = { it.id }) { entry ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = UnitFormatter.formatWeight(entry.weightKg, profile.useMetric),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = buildString {
                                        append(FitnessDateUtils.displayDateForDateKey(entry.dateKey))
                                        if (!entry.note.isNullOrBlank()) {
                                            append(" • ")
                                            append(entry.note)
                                        }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onDeleteWeightLog(entry.id) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete weight log",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryStatCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        tonalElevation = 1.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
