package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.UnitFormatter
import com.example.data.model.UserProfile
import com.example.data.updates.AppChangelogCatalog
import com.example.data.updates.AppUpdateStatus
import java.util.Locale

@Composable
fun GoalsScreen(
    profile: UserProfile,
    isSaving: Boolean,
    hasActivityPermission: Boolean,
    backgroundTrackingEnabled: Boolean,
    updateStatus: AppUpdateStatus,
    onOpenUpdatesCenter: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onRequestActivityPermission: () -> Unit,
    onToggleBackgroundTracking: (Boolean) -> Unit,
    onSaveGoals: (
        displayName: String,
        dailyStepGoal: Int,
        dailyCalorieGoal: Int,
        dailyActiveMinutesGoal: Int,
        dailyWaterGoalMl: Int,
        weeklyWorkoutGoal: Int,
        targetWeightKg: Double,
        useMetric: Boolean
    ) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var displayName by remember(profile) { mutableStateOf(profile.displayName) }
    var useMetric by remember(profile) { mutableStateOf(profile.useMetric) }
    var stepGoalText by remember(profile) { mutableStateOf(profile.dailyStepGoal.toString()) }
    var calorieGoalText by remember(profile) { mutableStateOf(profile.dailyCalorieGoal.toString()) }
    var minuteGoalText by remember(profile) { mutableStateOf(profile.dailyActiveMinutesGoal.toString()) }
    var waterGoalText by remember(profile) { mutableStateOf(profile.dailyWaterGoalMl.toString()) }
    var weeklyWorkoutsText by remember(profile) { mutableStateOf(profile.weeklyWorkoutGoal.toString()) }
    var targetWeightText by remember(profile, useMetric) {
        mutableStateOf(
            String.format(
                Locale.US,
                "%.1f",
                UnitFormatter.toDisplayWeightValue(profile.targetWeightKg, useMetric)
            )
        )
    }
    var validationError by remember { mutableStateOf<String?>(null) }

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
                    text = stringResource(R.string.goals_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Account card
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.large,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (!profile.photoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = profile.photoUrl,
                                contentDescription = "Account avatar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = profile.displayName.take(1).uppercase(),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = profile.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (!profile.email.isNullOrBlank()) {
                                Text(
                                    text = profile.email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onSignOut,
                            modifier = Modifier.testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.goals_sign_out))
                        }
                    }
                }
            }

            // 24/7 Background Tracking Card
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.large,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = 12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.today_step_tracker_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = when {
                                    !hasActivityPermission -> stringResource(R.string.today_sensor_manual)
                                    backgroundTrackingEnabled -> stringResource(R.string.today_sensor_live)
                                    else -> stringResource(R.string.today_sensor_paused)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (hasActivityPermission) {
                            Switch(
                                checked = backgroundTrackingEnabled,
                                onCheckedChange = onToggleBackgroundTracking,
                                modifier = Modifier.testTag("goals_background_switch")
                            )
                        } else {
                            Button(onClick = onRequestActivityPermission) {
                                Text("Enable")
                            }
                        }
                    }
                }
            }

            // App Updates & What's New Card
            item {
                val statusLabel = when (updateStatus) {
                    AppUpdateStatus.Idle, AppUpdateStatus.UpToDate ->
                        "Up to date • Tap What's New to view every change so far."
                    AppUpdateStatus.Checking ->
                        "Checking Google Play for newer versions…"
                    is AppUpdateStatus.UpdateAvailable ->
                        "App update needed: Build ${updateStatus.availableVersionCode} is available!"
                    is AppUpdateStatus.Downloading ->
                        "Downloading update (${updateStatus.progressPercent}%)…"
                    AppUpdateStatus.DownloadedReadyToInstall ->
                        "Update downloaded and ready to install."
                    is AppUpdateStatus.StoreUnavailable ->
                        "Play Store update check unavailable for sideloaded builds."
                    is AppUpdateStatus.Error ->
                        updateStatus.message
                }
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NewReleases,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "App Updates & What's New",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Version ${AppChangelogCatalog.currentVersionName} (Build ${AppChangelogCatalog.currentVersionCode})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenUpdatesCenter,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("view_whats_new_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NewReleases,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("What's New")
                            }

                            FilledTonalButton(
                                onClick = onCheckForUpdates,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("check_updates_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Check Updates")
                            }
                        }
                    }
                }
            }

            // Preferences & Targets card
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.large,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Text(
                            text = "Daily & Weekly Targets",
                            style = MaterialTheme.typography.titleLarge
                        )

                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { if (it.length <= 80) displayName = it },
                            label = { Text("Athlete display name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text("Metric units (km, kg, ml)", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = if (useMetric) "Using metric" else "Using imperial (mi, lb, oz)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = useMetric,
                                onCheckedChange = { nextMetric ->
                                    val curKg = targetWeightText.toDoubleOrNull()?.let {
                                        UnitFormatter.fromDisplayWeightToKg(it, useMetric)
                                    } ?: profile.targetWeightKg
                                    useMetric = nextMetric
                                    targetWeightText = String.format(
                                        Locale.US,
                                        "%.1f",
                                        UnitFormatter.toDisplayWeightValue(curKg, nextMetric)
                                    )
                                },
                                modifier = Modifier.testTag("unit_metric_switch")
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = stepGoalText,
                                onValueChange = { if (it.all(Char::isDigit) && it.length <= 6) stepGoalText = it },
                                label = { Text("Daily steps") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("goal_steps_input")
                            )
                            OutlinedTextField(
                                value = calorieGoalText,
                                onValueChange = { if (it.all(Char::isDigit) && it.length <= 5) calorieGoalText = it },
                                label = { Text("Active kcal") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = minuteGoalText,
                                onValueChange = { if (it.all(Char::isDigit) && it.length <= 3) minuteGoalText = it },
                                label = { Text("Active min/day") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = waterGoalText,
                                onValueChange = { if (it.all(Char::isDigit) && it.length <= 5) waterGoalText = it },
                                label = { Text("Water (ml/day)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedTextField(
                                value = weeklyWorkoutsText,
                                onValueChange = { if (it.all(Char::isDigit) && it.length <= 2) weeklyWorkoutsText = it },
                                label = { Text("Workouts / week") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = targetWeightText,
                                onValueChange = { targetWeightText = it },
                                label = { Text("Target (${UnitFormatter.weightUnitLabel(useMetric)})") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (validationError != null) {
                            Text(
                                text = validationError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Button(
                            onClick = {
                                val name = displayName.trim()
                                val steps = stepGoalText.toIntOrNull()
                                val cals = calorieGoalText.toIntOrNull()
                                val mins = minuteGoalText.toIntOrNull()
                                val water = waterGoalText.toIntOrNull()
                                val weekly = weeklyWorkoutsText.toIntOrNull()
                                val weightKg = targetWeightText.toDoubleOrNull()?.let {
                                    UnitFormatter.fromDisplayWeightToKg(it, useMetric)
                                }

                                when {
                                    name.isEmpty() -> validationError = "Display name cannot be empty."
                                    steps == null || steps !in 1000..100000 ->
                                        validationError = "Step goal must be 1,000–100,000."
                                    cals == null || cals !in 100..10000 ->
                                        validationError = "Calorie goal must be 100–10,000 kcal."
                                    mins == null || mins !in 10..600 ->
                                        validationError = "Active minutes goal must be 10–600 min."
                                    water == null || water !in 500..10000 ->
                                        validationError = "Hydration goal must be 500–10,000 ml."
                                    weekly == null || weekly !in 1..21 ->
                                        validationError = "Weekly workouts must be 1–21."
                                    weightKg == null || weightKg !in 20.0..300.0 ->
                                        validationError = "Target weight must be 20–300 kg."
                                    else -> {
                                        validationError = null
                                        onSaveGoals(name, steps, cals, mins, water, weekly, weightKg, useMetric)
                                    }
                                }
                            },
                            enabled = !isSaving,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("save_goals_button")
                        ) {
                            Icon(imageVector = Icons.Rounded.Check, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isSaving) "Saving…" else stringResource(R.string.goals_save),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
