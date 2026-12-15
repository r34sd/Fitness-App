package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.FitnessDateUtils
import com.example.data.model.UnitFormatter
import com.example.data.model.WorkoutLog
import com.example.ui.components.ActivityRingsCanvas
import com.example.ui.components.computeOverallGoalPercent
import com.example.ui.components.icon
import com.example.ui.components.tintColor
import com.example.ui.theme.LocalMetricColors
import com.example.ui.viewmodel.FitnessDashboardData
import com.example.ui.viewmodel.LiveSessionState

@Composable
fun TodayDashboardScreen(
    data: FitnessDashboardData,
    liveSession: LiveSessionState,
    hasHardwareStepSensor: Boolean,
    hasActivityPermission: Boolean,
    backgroundTrackingEnabled: Boolean,
    isServiceRunning: Boolean,
    hasUpdateAvailable: Boolean,
    onOpenUpdatesPopup: () -> Unit,
    onRequestActivityPermission: () -> Unit,
    onToggleBackgroundTracking: (Boolean) -> Unit,
    onStartLiveSession: () -> Unit,
    onOpenLiveSheet: () -> Unit,
    onOpenLogWorkout: () -> Unit,
    onEditWorkout: (WorkoutLog) -> Unit,
    onAdjustWater: (Int) -> Unit,
    onAddSteps: (Int) -> Unit,
    onEditSteps: () -> Unit,
    modifier: Modifier = Modifier
) {
    val metrics = LocalMetricColors.current
    val profile = data.profile

    val stepsProgress = data.todaySteps.toFloat() / profile.dailyStepGoal.coerceAtLeast(1L)
    val caloriesProgress = data.todayCaloriesBurned.toFloat() / profile.dailyCalorieGoal.coerceAtLeast(1L)
    val minutesProgress = data.todayActiveMinutes.toFloat() / profile.dailyActiveMinutesGoal.coerceAtLeast(1L)
    val overallPct = computeOverallGoalPercent(
        steps = data.todaySteps,
        stepGoal = profile.dailyStepGoal.toInt(),
        calories = data.todayCaloriesBurned,
        calorieGoal = profile.dailyCalorieGoal.toInt(),
        minutes = data.todayActiveMinutes,
        minuteGoal = profile.dailyActiveMinutesGoal.toInt()
    )

    val waterProgress by animateFloatAsState(
        targetValue = (data.todayWaterMl.toFloat() / profile.dailyWaterGoalMl.coerceAtLeast(1L)).coerceIn(0f, 1f),
        animationSpec = spring(stiffness = Spring.StiffnessLow),
        label = "water_progress"
    )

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
            // Header with greeting, date, streak pill & avatar
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = FitnessDateUtils.todayDisplayDate().uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Hey, ${profile.displayName.substringBefore(' ')}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box {
                            IconButton(
                                onClick = onOpenUpdatesPopup,
                                modifier = Modifier.testTag("updates_popup_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NewReleases,
                                    contentDescription = "App updates and what's new",
                                    tint = if (hasUpdateAvailable) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            if (hasUpdateAvailable) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 8.dp, end = 8.dp)
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            }
                        }

                        Surface(
                            color = metrics.streakAmber.copy(alpha = 0.16f),
                            shape = MaterialTheme.shapes.extraLarge
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocalFireDepartment,
                                    contentDescription = "Streak",
                                    tint = metrics.streakAmber,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${data.currentStreakDays}d",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = metrics.streakAmber
                                )
                            }
                        }

                        if (!profile.photoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = profile.photoUrl,
                                contentDescription = "Profile avatar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = profile.displayName.take(1).uppercase(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }
            }

            if (hasUpdateAvailable) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .clickable(onClick = onOpenUpdatesPopup)
                            .testTag("today_update_available_banner")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "App Update Available",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "Tap to view what's new and install the update.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }
            }

            // Hero Daily Activity Rings Card
            item {
                val viceBorderBrush = Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.65f),
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.50f),
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
                    )
                )
                val viceGlowBrush = Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                        Color.Transparent,
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.09f)
                    )
                )
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.2.dp, viceBorderBrush),
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .background(viceGlowBrush)
                            .padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.today_daily_rings),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${data.weeklyWorkoutCount}/${profile.weeklyWorkoutGoal} wk",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            ActivityRingsCanvas(
                                stepsProgress = stepsProgress,
                                caloriesProgress = caloriesProgress,
                                minutesProgress = minutesProgress,
                                overallPercent = overallPct
                            )

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                RingMetricRow(
                                    icon = Icons.AutoMirrored.Rounded.DirectionsWalk,
                                    label = stringResource(R.string.today_steps_label),
                                    value = "%,d".format(data.todaySteps),
                                    goal = "/ %,d".format(profile.dailyStepGoal),
                                    accentColor = metrics.steps
                                )
                                RingMetricRow(
                                    icon = Icons.Rounded.LocalFireDepartment,
                                    label = stringResource(R.string.today_calories_label),
                                    value = "${data.todayCaloriesBurned}",
                                    goal = "/ ${profile.dailyCalorieGoal}",
                                    accentColor = metrics.calories
                                )
                                RingMetricRow(
                                    icon = Icons.Rounded.Timer,
                                    label = stringResource(R.string.today_minutes_label),
                                    value = "${data.todayActiveMinutes}",
                                    goal = "/ ${profile.dailyActiveMinutesGoal}m",
                                    accentColor = metrics.activeMinutes
                                )
                            }
                        }
                    }
                }
            }

            // Primary Workout CTA Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Button(
                        onClick = if (liveSession.isActive) onOpenLiveSheet else onStartLiveSession,
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1.2f)
                            .height(54.dp)
                            .testTag("start_live_workout_button")
                    ) {
                        Icon(imageVector = Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (liveSession.isActive) {
                                "Live • ${UnitFormatter.formatElapsedTimer(liveSession.elapsedSeconds)}"
                            } else {
                                stringResource(R.string.today_start_live_workout)
                            },
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    FilledTonalButton(
                        onClick = onOpenLogWorkout,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp)
                            .testTag("log_workout_button")
                    ) {
                        Icon(imageVector = Icons.Rounded.Add, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.today_log_workout),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Step Counter & Quick Adjust Card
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
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Sensors,
                                    contentDescription = null,
                                    tint = metrics.steps
                                )
                                Column {
                                    Text(
                                        text = stringResource(R.string.today_step_tracker_title),
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = when {
                                            !hasActivityPermission -> stringResource(R.string.today_sensor_manual)
                                            backgroundTrackingEnabled || isServiceRunning ->
                                                stringResource(R.string.today_sensor_live)
                                            else -> stringResource(R.string.today_sensor_paused)
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (hasActivityPermission) {
                                    Switch(
                                        checked = backgroundTrackingEnabled,
                                        onCheckedChange = onToggleBackgroundTracking,
                                        modifier = Modifier.testTag("background_tracking_switch")
                                    )
                                }
                                IconButton(
                                    onClick = onEditSteps,
                                    modifier = Modifier.testTag("edit_steps_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Edit steps"
                                    )
                                }
                            }
                        }

                        if (!hasActivityPermission) {
                            Button(
                                onClick = onRequestActivityPermission,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("enable_background_tracking_button")
                            ) {
                                Text(stringResource(R.string.today_enable_pedometer))
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onAddSteps(500) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("add_steps_500_button")
                            ) {
                                Text("+500")
                            }
                            OutlinedButton(
                                onClick = { onAddSteps(1000) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("add_steps_1000_button")
                            ) {
                                Text("+1,000")
                            }
                            OutlinedButton(
                                onClick = { onAddSteps(2500) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("add_steps_2500_button")
                            ) {
                                Text("+2,500")
                            }
                        }
                    }
                }
            }

            // Hydration Tracker Card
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
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WaterDrop,
                                    contentDescription = null,
                                    tint = metrics.hydration
                                )
                                Text(
                                    text = stringResource(R.string.today_water_label),
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Text(
                                text = "${UnitFormatter.formatWater(data.todayWaterMl, profile.useMetric)} / ${
                                    UnitFormatter.formatWater(profile.dailyWaterGoalMl.toInt(), profile.useMetric)
                                }",
                                style = MaterialTheme.typography.labelMedium,
                                color = metrics.hydration,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        LinearProgressIndicator(
                            progress = { waterProgress },
                            color = metrics.hydration,
                            trackColor = metrics.trackBackground,
                            strokeCap = StrokeCap.Round,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { onAdjustWater(-250) },
                                enabled = data.todayWaterMl > 0,
                                modifier = Modifier.testTag("remove_water_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Remove,
                                    contentDescription = "Remove 250 ml"
                                )
                            }
                            FilledTonalButton(
                                onClick = { onAdjustWater(250) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("add_water_250_button")
                            ) {
                                Text(if (profile.useMetric) "+250 ml" else "+8 oz")
                            }
                            FilledTonalButton(
                                onClick = { onAdjustWater(500) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("add_water_500_button")
                            ) {
                                Text(if (profile.useMetric) "+500 ml" else "+16 oz")
                            }
                        }
                    }
                }
            }

            // Today's Sessions Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.today_recent_workouts),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    TextButton(onClick = onOpenLogWorkout) {
                        Text("+ Add")
                    }
                }
            }

            if (data.todayWorkouts.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = stringResource(R.string.today_no_workouts),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = stringResource(R.string.today_no_workouts_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(data.todayWorkouts, key = { it.id }) { workout ->
                    WorkoutRowCard(
                        workout = workout,
                        useMetric = profile.useMetric,
                        onClick = { onEditWorkout(workout) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RingMetricRow(
    icon: ImageVector,
    label: String,
    value: String,
    goal: String,
    accentColor: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(MaterialTheme.shapes.extraSmall)
                .background(accentColor.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accentColor,
                modifier = Modifier.size(17.dp)
            )
        }
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = goal,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun WorkoutRowCard(
    workout: WorkoutLog,
    useMetric: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val category = workout.categoryEnum
    val accent = category.tintColor()

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
            .testTag("workout_card_${workout.id}")
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(MaterialTheme.shapes.small)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = category.icon(),
                    contentDescription = category.displayName,
                    tint = accent,
                    modifier = Modifier.size(24.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = workout.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val distPart = workout.distanceKm?.takeIf { it > 0.0 }?.let {
                    " • ${UnitFormatter.formatDistance(it, useMetric)}"
                }.orEmpty()
                Text(
                    text = "${FitnessDateUtils.displayDateForDateKey(workout.dateKey)} • ${workout.intensityEnum.displayName}$distPart",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${workout.durationMinutes} min",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${workout.caloriesBurned} kcal",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent
                )
            }
        }
    }
}
