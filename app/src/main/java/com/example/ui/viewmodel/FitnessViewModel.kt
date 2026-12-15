package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.background.PersistedLiveSession
import com.example.data.background.TrackingStore
import com.example.data.firebase.FitnessRepository
import com.example.data.model.DailyLog
import com.example.data.model.FitnessDateUtils
import com.example.data.model.UserProfile
import com.example.data.model.WeightLog
import com.example.data.model.WorkoutCategory
import com.example.data.model.WorkoutIntensity
import com.example.data.model.WorkoutLog
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class TrendMetric(val label: String) {
    MINUTES("Active min"),
    CALORIES("Calories"),
    STEPS("Steps"),
    HYDRATION("Water (L)")
}

data class DailyTrendPoint(
    val dateKey: String,
    val dayLabel: String,
    val activeMinutes: Int,
    val calories: Int,
    val steps: Int,
    val waterMl: Int
)

data class FitnessDashboardData(
    val profile: UserProfile,
    val workouts: List<WorkoutLog>,
    val dailyLogs: List<DailyLog>,
    val weightLogs: List<WeightLog>,
    val todayDateKey: String,
    val todaySteps: Int,
    val todayWaterMl: Int,
    val todayActiveMinutes: Int,
    val todayCaloriesBurned: Int,
    val todayWorkouts: List<WorkoutLog>,
    val weeklyWorkoutCount: Int,
    val weeklyActiveMinutes: Int,
    val weeklyCaloriesBurned: Int,
    val currentStreakDays: Int,
    val last7DaysTrend: List<DailyTrendPoint>
)

data class LiveSessionState(
    val isActive: Boolean = false,
    val isPaused: Boolean = false,
    val category: WorkoutCategory = WorkoutCategory.RUNNING,
    val intensity: WorkoutIntensity = WorkoutIntensity.MODERATE,
    val title: String = "Running Session",
    val elapsedSeconds: Long = 0L
) {
    val estimatedCalories: Int
        get() {
            val minutes = (elapsedSeconds / 60.0).coerceAtLeast(if (elapsedSeconds > 0) 1.0 else 0.0)
            return (minutes * category.baseKcalPerMinute * intensity.multiplier).roundToInt()
        }
}

class FitnessViewModel(
    private val repository: FitnessRepository,
    private val trackingStore: TrackingStore,
    private val currentUserId: String,
    initialDisplayName: String,
    initialEmail: String?,
    initialPhotoUrl: String?
) : ViewModel() {

    private val _liveSession = MutableStateFlow(toUiLiveState(trackingStore.liveSession.value))
    val liveSession: StateFlow<LiveSessionState> = _liveSession.asStateFlow()

    val backgroundEnabled: StateFlow<Boolean> = trackingStore.backgroundEnabled
    val serviceRunning: StateFlow<Boolean> = trackingStore.serviceRunning

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private var timerJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(
                userId = currentUserId,
                displayName = initialDisplayName,
                email = initialEmail,
                photoUrl = initialPhotoUrl
            ).onFailure { error ->
                _statusBanner.value = error.localizedMessage ?: "Failed to initialize profile"
            }
            flushPendingSteps()
        }

        // Keep UI live session state synchronized with wall-clock TrackingStore
        viewModelScope.launch {
            trackingStore.liveSession.collect { persisted ->
                _liveSession.value = toUiLiveState(persisted)
                if (persisted.isActive && !persisted.isPaused) {
                    startTicker()
                } else {
                    timerJob?.cancel()
                }
            }
        }
    }

    private fun toUiLiveState(persisted: PersistedLiveSession): LiveSessionState =
        LiveSessionState(
            isActive = persisted.isActive,
            isPaused = persisted.isPaused,
            category = persisted.category,
            intensity = persisted.intensity,
            title = persisted.title,
            elapsedSeconds = persisted.computeElapsedSeconds()
        )

    val dashboardState: StateFlow<UiState<FitnessDashboardData>> = combine(
        repository.observeProfile(currentUserId),
        repository.observeWorkouts(currentUserId),
        repository.observeDailyLogs(currentUserId),
        repository.observeWeightLogs(currentUserId)
    ) { profile, workouts, dailyLogs, weightLogs ->
        val resolvedProfile = profile ?: UserProfile(
            userId = currentUserId,
            displayName = initialDisplayName.ifBlank { "Athlete" },
            email = initialEmail,
            photoUrl = initialPhotoUrl
        )
        val todayKey = FitnessDateUtils.todayKey()
        val dailyMap = dailyLogs.associateBy { it.dateKey }
        val workoutsByDate = workouts.groupBy { it.dateKey }

        val todayLog = dailyMap[todayKey]
        val todayWorkouts = workoutsByDate[todayKey].orEmpty()

        val todaySteps = (todayLog?.steps ?: 0L).toInt()
        trackingStore.syncDisplayStepsFromCloud(todaySteps)

        val todayWaterMl = (todayLog?.waterMl ?: 0L).toInt()
        val todayWorkoutMins = todayWorkouts.sumOf { it.durationMinutes.toInt() }
        val todayWorkoutCals = todayWorkouts.sumOf { it.caloriesBurned.toInt() }
        val stepBonusCals = (todaySteps * 0.04).roundToInt()

        val todayActiveMinutes = todayWorkoutMins + (todayLog?.manualActiveMinutes ?: 0L).toInt()
        val todayCaloriesBurned = todayWorkoutCals + (todayLog?.manualCalories ?: 0L).toInt() + stepBonusCals

        val last7Keys = FitnessDateUtils.lastNDaysKeys(7)
        val trendPoints = last7Keys.map { key ->
            val log = dailyMap[key]
            val dayWorkouts = workoutsByDate[key].orEmpty()
            val mins = dayWorkouts.sumOf { it.durationMinutes.toInt() } + (log?.manualActiveMinutes ?: 0L).toInt()
            val steps = (log?.steps ?: 0L).toInt()
            val cals = dayWorkouts.sumOf { it.caloriesBurned.toInt() } +
                (log?.manualCalories ?: 0L).toInt() +
                (steps * 0.04).roundToInt()
            val water = (log?.waterMl ?: 0L).toInt()
            DailyTrendPoint(
                dateKey = key,
                dayLabel = FitnessDateUtils.shortLabelForDateKey(key),
                activeMinutes = mins,
                calories = cals,
                steps = steps,
                waterMl = water
            )
        }

        val last7Set = last7Keys.toSet()
        val weeklyWorkouts = workouts.filter { it.dateKey in last7Set }

        val streakDays = computeStreakDays(
            workoutsByDate = workoutsByDate,
            dailyMap = dailyMap,
            stepGoal = resolvedProfile.dailyStepGoal.toInt()
        )

        UiState.Success(
            FitnessDashboardData(
                profile = resolvedProfile,
                workouts = workouts,
                dailyLogs = dailyLogs,
                weightLogs = weightLogs,
                todayDateKey = todayKey,
                todaySteps = todaySteps,
                todayWaterMl = todayWaterMl,
                todayActiveMinutes = todayActiveMinutes,
                todayCaloriesBurned = todayCaloriesBurned,
                todayWorkouts = todayWorkouts,
                weeklyWorkoutCount = weeklyWorkouts.size,
                weeklyActiveMinutes = trendPoints.sumOf { it.activeMinutes },
                weeklyCaloriesBurned = trendPoints.sumOf { it.calories },
                currentStreakDays = streakDays,
                last7DaysTrend = trendPoints
            )
        ) as UiState<FitnessDashboardData>
    }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing fitness dashboard", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to sync fitness data"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private fun computeStreakDays(
        workoutsByDate: Map<String, List<WorkoutLog>>,
        dailyMap: Map<String, DailyLog>,
        stepGoal: Int
    ): Int {
        var streak = 0
        for (daysAgo in 0..60) {
            val key = FitnessDateUtils.dateKeyDaysAgo(daysAgo)
            val hasWorkout = workoutsByDate[key]?.isNotEmpty() == true
            val metSteps = (dailyMap[key]?.steps ?: 0L) >= stepGoal
            if (hasWorkout || metSteps) {
                streak++
            } else if (daysAgo > 0) {
                break
            }
        }
        return streak
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun flushPendingSteps() {
        viewModelScope.launch {
            val (dateKey, pending) = trackingStore.peekPendingSteps()
            if (pending <= 0) return@launch
            repository.adjustDailySteps(currentUserId, dateKey, pending)
                .onSuccess { trackingStore.consumePendingSteps(dateKey, pending) }
        }
    }

    fun addWater(deltaMl: Int) {
        viewModelScope.launch {
            repository.adjustDailyWater(currentUserId, FitnessDateUtils.todayKey(), deltaMl)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not update hydration" }
        }
    }

    fun addSteps(deltaSteps: Int) {
        if (deltaSteps == 0) return
        viewModelScope.launch {
            repository.adjustDailySteps(currentUserId, FitnessDateUtils.todayKey(), deltaSteps)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not update steps" }
        }
    }

    fun setTodaySteps(steps: Int) {
        viewModelScope.launch {
            repository.setDailySteps(currentUserId, FitnessDateUtils.todayKey(), steps)
                .onSuccess {
                    trackingStore.syncDisplayStepsFromCloud(steps)
                    _statusBanner.value = "Steps updated"
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not update steps" }
        }
    }

    fun logWorkout(
        title: String,
        category: WorkoutCategory,
        intensity: WorkoutIntensity,
        durationMinutes: Int,
        caloriesBurned: Int,
        distanceKm: Double?,
        notes: String?,
        dateKey: String = FitnessDateUtils.todayKey(),
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addWorkout(
                userId = currentUserId,
                title = title,
                category = category,
                intensity = intensity,
                durationMinutes = durationMinutes,
                caloriesBurned = caloriesBurned,
                distanceKm = distanceKm,
                notes = notes,
                dateKey = dateKey
            )
            _isSaving.value = false
            result
                .onSuccess {
                    _statusBanner.value = "Workout saved"
                    onComplete()
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Could not save workout"
                }
        }
    }

    fun updateWorkout(
        workoutId: String,
        title: String,
        category: WorkoutCategory,
        intensity: WorkoutIntensity,
        durationMinutes: Int,
        caloriesBurned: Int,
        distanceKm: Double?,
        notes: String?,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateWorkout(
                userId = currentUserId,
                workoutId = workoutId,
                title = title,
                category = category,
                intensity = intensity,
                durationMinutes = durationMinutes,
                caloriesBurned = caloriesBurned,
                distanceKm = distanceKm,
                notes = notes
            )
            _isSaving.value = false
            result
                .onSuccess {
                    _statusBanner.value = "Workout updated"
                    onComplete()
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Could not update workout"
                }
        }
    }

    fun deleteWorkout(workoutId: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.deleteWorkout(currentUserId, workoutId)
            _isSaving.value = false
            result
                .onSuccess {
                    _statusBanner.value = "Workout deleted"
                    onComplete()
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Could not delete workout"
                }
        }
    }

    fun logWeight(weightKg: Double, note: String?, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.addWeightLog(
                userId = currentUserId,
                weightKg = weightKg,
                dateKey = FitnessDateUtils.todayKey(),
                note = note
            )
            _isSaving.value = false
            result
                .onSuccess {
                    _statusBanner.value = "Weight entry saved"
                    onComplete()
                }
                .onFailure {
                    _statusBanner.value = it.localizedMessage ?: "Could not log weight"
                }
        }
    }

    fun deleteWeightLog(logId: String) {
        viewModelScope.launch {
            repository.deleteWeightLog(currentUserId, logId)
                .onSuccess { _statusBanner.value = "Weight entry removed" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not remove weight entry" }
        }
    }

    fun saveGoals(
        displayName: String,
        dailyStepGoal: Int,
        dailyCalorieGoal: Int,
        dailyActiveMinutesGoal: Int,
        dailyWaterGoalMl: Int,
        weeklyWorkoutGoal: Int,
        targetWeightKg: Double,
        useMetric: Boolean
    ) {
        viewModelScope.launch {
            _isSaving.value = true
            val result = repository.updateGoals(
                userId = currentUserId,
                displayName = displayName,
                dailyStepGoal = dailyStepGoal,
                dailyCalorieGoal = dailyCalorieGoal,
                dailyActiveMinutesGoal = dailyActiveMinutesGoal,
                dailyWaterGoalMl = dailyWaterGoalMl,
                weeklyWorkoutGoal = weeklyWorkoutGoal,
                targetWeightKg = targetWeightKg,
                useMetric = useMetric
            )
            _isSaving.value = false
            result
                .onSuccess { _statusBanner.value = "Goals & preferences saved" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Could not save goals" }
        }
    }

    // --- Wall-Clock Persisted Live Workout Timer Controls ---

    fun startLiveSession(category: WorkoutCategory = WorkoutCategory.RUNNING) {
        trackingStore.startLiveSession(category)
    }

    fun updateLiveSessionMeta(
        title: String? = null,
        category: WorkoutCategory? = null,
        intensity: WorkoutIntensity? = null
    ) {
        trackingStore.updateLiveSessionMeta(title, category, intensity)
    }

    fun toggleLivePause() {
        trackingStore.toggleLivePause()
    }

    fun discardLiveSession() {
        timerJob?.cancel()
        trackingStore.clearLiveSession()
    }

    fun finishAndSaveLiveSession(
        distanceKm: Double?,
        notes: String?,
        onComplete: () -> Unit = {}
    ) {
        val persisted = trackingStore.liveSession.value
        if (!persisted.isActive) return
        timerJob?.cancel()
        val elapsedSecs = persisted.computeElapsedSeconds()
        val durationMins = ((elapsedSecs + 30L) / 60L).toInt().coerceIn(1, 1440)
        val calories = persisted.estimatedCalories().coerceIn(1, 10000)
        val title = persisted.title.trim().ifBlank { "${persisted.category.displayName} Session" }

        logWorkout(
            title = title,
            category = persisted.category,
            intensity = persisted.intensity,
            durationMinutes = durationMins,
            caloriesBurned = calories,
            distanceKm = distanceKm,
            notes = notes
        ) {
            trackingStore.clearLiveSession()
            onComplete()
        }
    }

    private fun startTicker() {
        if (timerJob?.isActive == true) return
        timerJob = viewModelScope.launch {
            while (true) {
                val persisted = trackingStore.liveSession.value
                _liveSession.value = toUiLiveState(persisted)
                if (!persisted.isActive || persisted.isPaused) break
                delay(1000L)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
    }

    private companion object {
        const val TAG = "FitnessViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
