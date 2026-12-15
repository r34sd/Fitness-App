package com.example.ui.sheets

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.UnitFormatter
import com.example.data.model.WorkoutCategory
import com.example.data.model.WorkoutIntensity
import com.example.data.model.WorkoutLog
import com.example.ui.components.icon
import com.example.ui.viewmodel.LiveSessionState
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveWorkoutSheet(
    liveSession: LiveSessionState,
    useMetric: Boolean,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onUpdateMeta: (title: String?, category: WorkoutCategory?, intensity: WorkoutIntensity?) -> Unit,
    onTogglePause: () -> Unit,
    onDiscard: () -> Unit,
    onFinishAndSave: (distanceKm: Double?, notes: String?) -> Unit
) {
    BackHandler(onBack = onDismiss)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var distanceInput by remember { mutableStateOf("") }
    var notesInput by remember { mutableStateOf("") }
    var showDiscardConfirm by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (liveSession.isPaused) "Session Paused" else "Live Session",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Surface(
                    color = if (liveSession.isPaused) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    shape = MaterialTheme.shapes.extraLarge
                ) {
                    Text(
                        text = if (liveSession.isPaused) "PAUSED" else "ACTIVE",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (liveSession.isPaused) {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            // Big stopwatch display
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(vertical = 22.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = UnitFormatter.formatElapsedTimer(liveSession.elapsedSeconds),
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "~${liveSession.estimatedCalories} kcal estimated",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedTextField(
                value = liveSession.title,
                onValueChange = { if (it.length <= 80) onUpdateMeta(it, null, null) },
                label = { Text("Session title") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("live_title_input")
            )

            Text(
                text = "Activity",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WorkoutCategory.entries.forEach { category ->
                    FilterChip(
                        selected = liveSession.category == category,
                        onClick = { onUpdateMeta(null, category, null) },
                        label = { Text(category.displayName) },
                        leadingIcon = {
                            Icon(
                                imageVector = category.icon(),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }
            }

            Text(
                text = "Intensity",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WorkoutIntensity.entries.forEach { intensity ->
                    FilterChip(
                        selected = liveSession.intensity == intensity,
                        onClick = { onUpdateMeta(null, null, intensity) },
                        label = { Text(intensity.displayName) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (liveSession.category.supportsDistance) {
                OutlinedTextField(
                    value = distanceInput,
                    onValueChange = { distanceInput = it },
                    label = { Text("Distance (${UnitFormatter.distanceUnitLabel(useMetric)}, optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = notesInput,
                onValueChange = { if (it.length <= 500) notesInput = it },
                label = { Text("Notes (optional)") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onTogglePause,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("live_pause_button")
                ) {
                    Icon(
                        imageVector = if (liveSession.isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (liveSession.isPaused) "Resume" else "Pause")
                }

                Button(
                    onClick = {
                        val parsedDist = distanceInput.toDoubleOrNull()
                            ?.takeIf { it >= 0.0 }
                            ?.let { UnitFormatter.fromDisplayDistanceToKm(it, useMetric).coerceIn(0.0, 500.0) }
                        onFinishAndSave(parsedDist, notesInput.takeIf { it.isNotBlank() })
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .weight(1.3f)
                        .height(50.dp)
                        .testTag("live_finish_button")
                ) {
                    Icon(imageVector = Icons.Rounded.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isSaving) "Saving…" else "Finish & Save")
                }
            }

            TextButton(
                onClick = { showDiscardConfirm = true },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .testTag("live_discard_button")
            ) {
                Text("Discard Session")
            }
        }
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = { Text("Discard live session?") },
            text = { Text("This active workout timer will not be saved.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDiscardConfirm = false
                        onDiscard()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Discard")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) {
                    Text("Keep Training")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkoutEditorSheet(
    existingWorkout: WorkoutLog?,
    useMetric: Boolean,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        category: WorkoutCategory,
        intensity: WorkoutIntensity,
        durationMinutes: Int,
        caloriesBurned: Int,
        distanceKm: Double?,
        notes: String?
    ) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    BackHandler(onBack = onDismiss)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedCategory by remember(existingWorkout) {
        mutableStateOf(existingWorkout?.categoryEnum ?: WorkoutCategory.RUNNING)
    }
    var selectedIntensity by remember(existingWorkout) {
        mutableStateOf(existingWorkout?.intensityEnum ?: WorkoutIntensity.MODERATE)
    }
    var title by remember(existingWorkout) {
        mutableStateOf(existingWorkout?.title ?: "${selectedCategory.displayName} Workout")
    }
    var titleManuallyEdited by remember(existingWorkout) {
        mutableStateOf(existingWorkout != null)
    }
    var durationText by remember(existingWorkout) {
        mutableStateOf((existingWorkout?.durationMinutes ?: 30L).toString())
    }
    var caloriesText by remember(existingWorkout) {
        val initialCals = existingWorkout?.caloriesBurned?.toInt()
            ?: selectedCategory.estimateCalories(30, selectedIntensity)
        mutableStateOf(initialCals.toString())
    }
    var caloriesManuallyEdited by remember(existingWorkout) {
        mutableStateOf(existingWorkout != null)
    }
    var distanceText by remember(existingWorkout) {
        val dist = existingWorkout?.distanceKm?.let {
            String.format(Locale.US, "%.2f", UnitFormatter.toDisplayDistanceValue(it, useMetric))
        }.orEmpty()
        mutableStateOf(dist)
    }
    var notesText by remember(existingWorkout) {
        mutableStateOf(existingWorkout?.notes.orEmpty())
    }
    var validationError by remember { mutableStateOf<String?>(null) }

    fun recalculateCalories(cat: WorkoutCategory, intensity: WorkoutIntensity, minsStr: String) {
        if (!caloriesManuallyEdited) {
            val mins = minsStr.toIntOrNull()?.coerceIn(1, 1440) ?: 30
            caloriesText = cat.estimateCalories(mins, intensity).toString()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingWorkout == null) "Log Workout" else "Edit Workout",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (onDelete != null) {
                    TextButton(
                        onClick = onDelete,
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("delete_workout_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete workout",
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Delete")
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = {
                    if (it.length <= 80) {
                        title = it
                        titleManuallyEdited = true
                    }
                },
                label = { Text("Workout title") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("workout_title_input")
            )

            Text("Category", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WorkoutCategory.entries.forEach { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = {
                            selectedCategory = category
                            if (!titleManuallyEdited) {
                                title = "${category.displayName} Workout"
                            }
                            recalculateCalories(category, selectedIntensity, durationText)
                        },
                        label = { Text(category.displayName) },
                        leadingIcon = {
                            Icon(
                                imageVector = category.icon(),
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }
            }

            Text("Intensity", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WorkoutIntensity.entries.forEach { intensity ->
                    FilterChip(
                        selected = selectedIntensity == intensity,
                        onClick = {
                            selectedIntensity = intensity
                            recalculateCalories(selectedCategory, intensity, durationText)
                        },
                        label = { Text(intensity.displayName) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = durationText,
                    onValueChange = { next ->
                        if (next.all { it.isDigit() } && next.length <= 4) {
                            durationText = next
                            recalculateCalories(selectedCategory, selectedIntensity, next)
                        }
                    },
                    label = { Text("Duration (min)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("workout_duration_input")
                )

                OutlinedTextField(
                    value = caloriesText,
                    onValueChange = { next ->
                        if (next.all { it.isDigit() } && next.length <= 5) {
                            caloriesText = next
                            caloriesManuallyEdited = true
                        }
                    },
                    label = { Text("Calories (kcal)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("workout_calories_input")
                )
            }

            if (selectedCategory.supportsDistance) {
                OutlinedTextField(
                    value = distanceText,
                    onValueChange = { distanceText = it },
                    label = { Text("Distance (${UnitFormatter.distanceUnitLabel(useMetric)}, optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = notesText,
                onValueChange = { if (it.length <= 500) notesText = it },
                label = { Text("Notes / sets & reps (optional)") },
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            if (validationError != null) {
                Text(
                    text = validationError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    val duration = durationText.toIntOrNull()
                    val calories = caloriesText.toIntOrNull()
                    val parsedDist = if (distanceText.isBlank()) {
                        null
                    } else {
                        distanceText.toDoubleOrNull()?.let {
                            UnitFormatter.fromDisplayDistanceToKm(it, useMetric)
                        }
                    }

                    when {
                        cleanTitle.isEmpty() -> validationError = "Please enter a workout title."
                        duration == null || duration !in 1..1440 ->
                            validationError = "Duration must be between 1 and 1,440 minutes."
                        calories == null || calories !in 0..10000 ->
                            validationError = "Calories must be between 0 and 10,000 kcal."
                        distanceText.isNotBlank() && (parsedDist == null || parsedDist < 0.0 || parsedDist > 500.0) ->
                            validationError = "Distance must be between 0 and 500 km."
                        else -> {
                            validationError = null
                            onSave(
                                cleanTitle,
                                selectedCategory,
                                selectedIntensity,
                                duration,
                                calories,
                                parsedDist,
                                notesText.trim().takeIf { it.isNotEmpty() }
                            )
                        }
                    }
                },
                enabled = !isSaving,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_workout_button")
            ) {
                Text(
                    text = if (isSaving) "Saving…" else if (existingWorkout == null) "Save Workout" else "Update Workout",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun StepEditorDialog(
    currentSteps: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var stepsInput by remember(currentSteps) { mutableStateOf(currentSteps.toString()) }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update Today's Steps") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = stepsInput,
                    onValueChange = { if (it.all(Char::isDigit) && it.length <= 6) stepsInput = it },
                    label = { Text("Step count") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.testTag("steps_input")
                )
                if (errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val value = stepsInput.toIntOrNull()
                    if (value == null || value !in 0..200000) {
                        errorText = "Enter steps between 0 and 200,000."
                    } else {
                        onConfirm(value)
                    }
                },
                modifier = Modifier.testTag("save_steps_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun WeightLogDialog(
    latestWeightKg: Double,
    useMetric: Boolean,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (weightKg: Double, note: String?) -> Unit
) {
    val initialDisplay = remember(latestWeightKg, useMetric) {
        String.format(Locale.US, "%.1f", UnitFormatter.toDisplayWeightValue(latestWeightKg, useMetric))
    }
    var weightText by remember { mutableStateOf(initialDisplay) }
    var noteText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Log Body Weight") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = weightText,
                    onValueChange = { weightText = it },
                    label = { Text("Weight (${UnitFormatter.weightUnitLabel(useMetric)})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.testTag("weight_input")
                )
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { if (it.length <= 200) noteText = it },
                    label = { Text("Note (optional)") },
                    singleLine = true
                )
                if (errorText != null) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = weightText.toDoubleOrNull()
                    val kg = parsed?.let { UnitFormatter.fromDisplayWeightToKg(it, useMetric) }
                    if (kg == null || kg < 20.0 || kg > 350.0) {
                        errorText = "Enter a valid weight (20–350 kg)."
                    } else {
                        onConfirm(kg, noteText.trim().takeIf { it.isNotEmpty() })
                    }
                },
                enabled = !isSaving,
                modifier = Modifier.testTag("save_weight_button")
            ) {
                Text(if (isSaving) "Saving…" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
