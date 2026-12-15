package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class WorkoutIntensity(val displayName: String, val multiplier: Double) {
    LIGHT("Light", 0.75),
    MODERATE("Moderate", 1.0),
    VIGOROUS("Vigorous", 1.35);

    companion object {
        fun safeFromName(raw: String?): WorkoutIntensity =
            entries.firstOrNull { it.name == raw } ?: MODERATE
    }
}

enum class WorkoutCategory(
    val displayName: String,
    val baseKcalPerMinute: Double,
    val supportsDistance: Boolean
) {
    RUNNING("Running", 11.2, true),
    CYCLING("Cycling", 8.8, true),
    STRENGTH("Strength", 6.5, false),
    HIIT("HIIT", 11.8, false),
    YOGA("Yoga", 3.6, false),
    SWIMMING("Swimming", 9.6, true),
    WALKING("Walking", 4.5, true),
    OTHER("Other", 6.0, false);

    fun estimateCalories(durationMinutes: Int, intensity: WorkoutIntensity): Int {
        val mins = durationMinutes.coerceAtLeast(1)
        return (mins * baseKcalPerMinute * intensity.multiplier).toInt().coerceIn(0, 10000)
    }

    companion object {
        fun safeFromName(raw: String?): WorkoutCategory =
            entries.firstOrNull { it.name == raw } ?: OTHER
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    val userId: String = "",
    val displayName: String = "Athlete",
    val email: String? = null,
    val photoUrl: String? = null,
    val dailyStepGoal: Long = 10000L,
    val dailyCalorieGoal: Long = 600L,
    val dailyActiveMinutesGoal: Long = 45L,
    val dailyWaterGoalMl: Long = 2500L,
    val weeklyWorkoutGoal: Long = 4L,
    val targetWeightKg: Double = 70.0,
    val useMetric: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WorkoutLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = WorkoutCategory.RUNNING.name,
    val intensity: String = WorkoutIntensity.MODERATE.name,
    val durationMinutes: Long = 30L,
    val caloriesBurned: Long = 200L,
    val distanceKm: Double? = null,
    val notes: String? = null,
    val dateKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val categoryEnum: WorkoutCategory
        get() = WorkoutCategory.safeFromName(category)

    val intensityEnum: WorkoutIntensity
        get() = WorkoutIntensity.safeFromName(intensity)
}

@Keep
@IgnoreExtraProperties
data class DailyLog(
    val userId: String = "",
    val dateKey: String = "",
    val steps: Long = 0L,
    val waterMl: Long = 0L,
    val manualActiveMinutes: Long = 0L,
    val manualCalories: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WeightLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val weightKg: Double = 70.0,
    val dateKey: String = "",
    val note: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object FitnessDateUtils {
    private fun dateKeyFormat(): SimpleDateFormat =
        SimpleDateFormat("yyyy-MM-dd", Locale.US)

    private fun shortDayFormat(): SimpleDateFormat =
        SimpleDateFormat("EEE", Locale.getDefault())

    private fun displayDateFormat(): SimpleDateFormat =
        SimpleDateFormat("EEE, MMM d", Locale.getDefault())

    fun todayKey(): String = dateKeyFormat().format(Date())

    fun todayDisplayDate(): String = displayDateFormat().format(Date())

    fun dateKeyDaysAgo(daysAgo: Int): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, -daysAgo)
        return dateKeyFormat().format(cal.time)
    }

    fun shortLabelForDateKey(dateKey: String): String {
        return try {
            val parsed = dateKeyFormat().parse(dateKey)
            if (parsed != null) shortDayFormat().format(parsed) else dateKey.takeLast(2)
        } catch (_: Exception) {
            dateKey.takeLast(2)
        }
    }

    fun displayDateForDateKey(dateKey: String): String {
        if (dateKey == todayKey()) return "Today"
        if (dateKey == dateKeyDaysAgo(1)) return "Yesterday"
        return try {
            val parsed = dateKeyFormat().parse(dateKey)
            if (parsed != null) displayDateFormat().format(parsed) else dateKey
        } catch (_: Exception) {
            dateKey
        }
    }

    fun lastNDaysKeys(days: Int): List<String> {
        return (days - 1 downTo 0).map { dateKeyDaysAgo(it) }
    }
}

object UnitFormatter {
    private const val KM_TO_MI = 0.621371
    private const val KG_TO_LB = 2.20462

    fun formatDistance(distanceKm: Double, useMetric: Boolean): String {
        return if (useMetric) {
            String.format(Locale.getDefault(), "%.2f km", distanceKm)
        } else {
            String.format(Locale.getDefault(), "%.2f mi", distanceKm * KM_TO_MI)
        }
    }

    fun toDisplayDistanceValue(distanceKm: Double, useMetric: Boolean): Double =
        if (useMetric) distanceKm else distanceKm * KM_TO_MI

    fun fromDisplayDistanceToKm(displayValue: Double, useMetric: Boolean): Double =
        if (useMetric) displayValue else displayValue / KM_TO_MI

    fun distanceUnitLabel(useMetric: Boolean): String = if (useMetric) "km" else "mi"

    fun formatWeight(weightKg: Double, useMetric: Boolean): String {
        return if (useMetric) {
            String.format(Locale.getDefault(), "%.1f kg", weightKg)
        } else {
            String.format(Locale.getDefault(), "%.1f lb", weightKg * KG_TO_LB)
        }
    }

    fun toDisplayWeightValue(weightKg: Double, useMetric: Boolean): Double =
        if (useMetric) weightKg else weightKg * KG_TO_LB

    fun fromDisplayWeightToKg(displayValue: Double, useMetric: Boolean): Double =
        if (useMetric) displayValue else displayValue / KG_TO_LB

    fun weightUnitLabel(useMetric: Boolean): String = if (useMetric) "kg" else "lb"

    fun formatWater(waterMl: Int, useMetric: Boolean): String {
        return if (useMetric) {
            if (waterMl >= 1000) {
                String.format(Locale.getDefault(), "%.2f L", waterMl / 1000.0)
            } else {
                "$waterMl ml"
            }
        } else {
            val oz = (waterMl * 0.033814).toInt()
            "$oz oz"
        }
    }

    fun formatElapsedTimer(totalSeconds: Long): String {
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }
}
