package com.example.data.background

import android.content.Context
import android.content.SharedPreferences
import com.example.data.model.FitnessDateUtils
import com.example.data.model.WorkoutCategory
import com.example.data.model.WorkoutIntensity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

data class PersistedLiveSession(
    val isActive: Boolean = false,
    val isPaused: Boolean = false,
    val startEpochMs: Long = 0L,
    val accumulatedPausedMs: Long = 0L,
    val pauseStartedEpochMs: Long = 0L,
    val category: WorkoutCategory = WorkoutCategory.RUNNING,
    val intensity: WorkoutIntensity = WorkoutIntensity.MODERATE,
    val title: String = "Running Session"
) {
    fun computeElapsedSeconds(nowMs: Long = System.currentTimeMillis()): Long {
        if (!isActive || startEpochMs <= 0L) return 0L
        val activePauseMs = if (isPaused && pauseStartedEpochMs > 0L) {
            (nowMs - pauseStartedEpochMs).coerceAtLeast(0L)
        } else {
            0L
        }
        val elapsedMs = (nowMs - startEpochMs - accumulatedPausedMs - activePauseMs).coerceAtLeast(0L)
        return elapsedMs / 1000L
    }

    fun estimatedCalories(nowMs: Long = System.currentTimeMillis()): Int {
        val elapsedSecs = computeElapsedSeconds(nowMs)
        val minutes = (elapsedSecs / 60.0).coerceAtLeast(if (elapsedSecs > 0) 1.0 else 0.0)
        return (minutes * category.baseKcalPerMinute * intensity.multiplier).roundToInt()
    }
}

class TrackingStore private constructor(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _liveSession = MutableStateFlow(readLiveSession())
    val liveSession: StateFlow<PersistedLiveSession> = _liveSession.asStateFlow()

    private val _backgroundEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_BG_ENABLED, true)
    )
    val backgroundEnabled: StateFlow<Boolean> = _backgroundEnabled.asStateFlow()

    private val _serviceRunning = MutableStateFlow(false)
    val serviceRunning: StateFlow<Boolean> = _serviceRunning.asStateFlow()

    private val _localTodaySteps = MutableStateFlow(readTodayLocalSteps())
    val localTodaySteps: StateFlow<Int> = _localTodaySteps.asStateFlow()

    fun setServiceRunning(running: Boolean) {
        _serviceRunning.value = running
    }

    fun setBackgroundEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_BG_ENABLED, enabled).apply()
        _backgroundEnabled.value = enabled
    }

    fun isBackgroundEnabled(): Boolean = prefs.getBoolean(KEY_BG_ENABLED, true)

    fun getLastSeenVersionCode(): Int = prefs.getInt(KEY_LAST_SEEN_VERSION_CODE, 0)

    fun markVersionSeen(versionCode: Int) {
        prefs.edit().putInt(KEY_LAST_SEEN_VERSION_CODE, versionCode).apply()
    }

    @Synchronized
    fun recordHardwareBootStepCounter(totalStepsSinceBoot: Int): Int {
        val todayKey = FitnessDateUtils.todayKey()
        val storedDate = prefs.getString(KEY_STEP_DATE, null)
        val lastBoot = prefs.getInt(KEY_LAST_BOOT_STEPS, -1)

        var todayAccumulated = if (storedDate == todayKey) {
            prefs.getInt(KEY_TODAY_LOCAL_STEPS, 0)
        } else {
            0
        }

        val delta = when {
            lastBoot < 0 -> 0 // Initial baseline calibration on first sensor reading
            totalStepsSinceBoot < lastBoot -> totalStepsSinceBoot.coerceAtLeast(0) // Device rebooted
            else -> (totalStepsSinceBoot - lastBoot).coerceAtLeast(0)
        }

        val clampedDelta = delta.coerceAtMost(50000)
        todayAccumulated = (todayAccumulated + clampedDelta).coerceIn(0, 200000)

        val pendingMapDate = prefs.getString(KEY_PENDING_DATE, todayKey)
        val currentPending = if (pendingMapDate == todayKey) {
            prefs.getInt(KEY_PENDING_STEPS, 0)
        } else {
            0
        }
        val nextPending = (currentPending + clampedDelta).coerceIn(0, 200000)

        prefs.edit()
            .putString(KEY_STEP_DATE, todayKey)
            .putInt(KEY_LAST_BOOT_STEPS, totalStepsSinceBoot)
            .putInt(KEY_TODAY_LOCAL_STEPS, todayAccumulated)
            .putString(KEY_PENDING_DATE, todayKey)
            .putInt(KEY_PENDING_STEPS, nextPending)
            .apply()

        _localTodaySteps.value = todayAccumulated
        return clampedDelta
    }

    @Synchronized
    fun recordStepDetectorIncrement(steps: Int): Int {
        if (steps <= 0) return 0
        val todayKey = FitnessDateUtils.todayKey()
        val storedDate = prefs.getString(KEY_STEP_DATE, null)
        val todayAccumulated = if (storedDate == todayKey) {
            prefs.getInt(KEY_TODAY_LOCAL_STEPS, 0)
        } else {
            0
        }
        val nextToday = (todayAccumulated + steps).coerceIn(0, 200000)

        val pendingDate = prefs.getString(KEY_PENDING_DATE, todayKey)
        val currentPending = if (pendingDate == todayKey) prefs.getInt(KEY_PENDING_STEPS, 0) else 0
        val nextPending = (currentPending + steps).coerceIn(0, 200000)

        prefs.edit()
            .putString(KEY_STEP_DATE, todayKey)
            .putInt(KEY_TODAY_LOCAL_STEPS, nextToday)
            .putString(KEY_PENDING_DATE, todayKey)
            .putInt(KEY_PENDING_STEPS, nextPending)
            .apply()

        _localTodaySteps.value = nextToday
        return steps
    }

    @Synchronized
    fun peekPendingSteps(): Pair<String, Int> {
        val date = prefs.getString(KEY_PENDING_DATE, FitnessDateUtils.todayKey()) ?: FitnessDateUtils.todayKey()
        val count = prefs.getInt(KEY_PENDING_STEPS, 0)
        return date to count
    }

    @Synchronized
    fun consumePendingSteps(expectedDate: String, syncedCount: Int) {
        val currentDate = prefs.getString(KEY_PENDING_DATE, null) ?: return
        if (currentDate != expectedDate) return
        val current = prefs.getInt(KEY_PENDING_STEPS, 0)
        val remaining = (current - syncedCount).coerceAtLeast(0)
        prefs.edit().putInt(KEY_PENDING_STEPS, remaining).apply()
    }

    @Synchronized
    fun syncDisplayStepsFromCloud(steps: Int) {
        val todayKey = FitnessDateUtils.todayKey()
        prefs.edit()
            .putString(KEY_STEP_DATE, todayKey)
            .putInt(KEY_TODAY_LOCAL_STEPS, steps.coerceIn(0, 200000))
            .apply()
        _localTodaySteps.value = steps.coerceIn(0, 200000)
    }

    // --- Wall-Clock Live Workout Session Persistence ---

    @Synchronized
    fun startLiveSession(category: WorkoutCategory) {
        val session = PersistedLiveSession(
            isActive = true,
            isPaused = false,
            startEpochMs = System.currentTimeMillis(),
            accumulatedPausedMs = 0L,
            pauseStartedEpochMs = 0L,
            category = category,
            intensity = WorkoutIntensity.MODERATE,
            title = "${category.displayName} Session"
        )
        writeLiveSession(session)
    }

    @Synchronized
    fun updateLiveSessionMeta(
        title: String? = null,
        category: WorkoutCategory? = null,
        intensity: WorkoutIntensity? = null
    ) {
        val cur = readLiveSession()
        if (!cur.isActive) return
        val nextCat = category ?: cur.category
        val nextTitle = title ?: if (category != null && cur.title == "${cur.category.displayName} Session") {
            "${nextCat.displayName} Session"
        } else {
            cur.title
        }
        writeLiveSession(
            cur.copy(
                title = nextTitle,
                category = nextCat,
                intensity = intensity ?: cur.intensity
            )
        )
    }

    @Synchronized
    fun toggleLivePause() {
        val cur = readLiveSession()
        if (!cur.isActive) return
        val now = System.currentTimeMillis()
        val next = if (cur.isPaused) {
            val pausedDuration = if (cur.pauseStartedEpochMs > 0L) {
                (now - cur.pauseStartedEpochMs).coerceAtLeast(0L)
            } else {
                0L
            }
            cur.copy(
                isPaused = false,
                accumulatedPausedMs = cur.accumulatedPausedMs + pausedDuration,
                pauseStartedEpochMs = 0L
            )
        } else {
            cur.copy(
                isPaused = true,
                pauseStartedEpochMs = now
            )
        }
        writeLiveSession(next)
    }

    @Synchronized
    fun clearLiveSession() {
        writeLiveSession(PersistedLiveSession())
    }

    private fun writeLiveSession(session: PersistedLiveSession) {
        prefs.edit()
            .putBoolean(KEY_LIVE_ACTIVE, session.isActive)
            .putBoolean(KEY_LIVE_PAUSED, session.isPaused)
            .putLong(KEY_LIVE_START_MS, session.startEpochMs)
            .putLong(KEY_LIVE_ACCUM_PAUSE_MS, session.accumulatedPausedMs)
            .putLong(KEY_LIVE_PAUSE_START_MS, session.pauseStartedEpochMs)
            .putString(KEY_LIVE_CATEGORY, session.category.name)
            .putString(KEY_LIVE_INTENSITY, session.intensity.name)
            .putString(KEY_LIVE_TITLE, session.title)
            .apply()
        _liveSession.value = session
    }

    private fun readLiveSession(): PersistedLiveSession {
        return PersistedLiveSession(
            isActive = prefs.getBoolean(KEY_LIVE_ACTIVE, false),
            isPaused = prefs.getBoolean(KEY_LIVE_PAUSED, false),
            startEpochMs = prefs.getLong(KEY_LIVE_START_MS, 0L),
            accumulatedPausedMs = prefs.getLong(KEY_LIVE_ACCUM_PAUSE_MS, 0L),
            pauseStartedEpochMs = prefs.getLong(KEY_LIVE_PAUSE_START_MS, 0L),
            category = WorkoutCategory.safeFromName(prefs.getString(KEY_LIVE_CATEGORY, null)),
            intensity = WorkoutIntensity.safeFromName(prefs.getString(KEY_LIVE_INTENSITY, null)),
            title = prefs.getString(KEY_LIVE_TITLE, "Running Session") ?: "Running Session"
        )
    }

    private fun readTodayLocalSteps(): Int {
        val todayKey = FitnessDateUtils.todayKey()
        return if (prefs.getString(KEY_STEP_DATE, null) == todayKey) {
            prefs.getInt(KEY_TODAY_LOCAL_STEPS, 0)
        } else {
            0
        }
    }

    companion object {
        private const val PREFS_NAME = "pulsefit_background_tracking"
        private const val KEY_BG_ENABLED = "bg_enabled"
        private const val KEY_LAST_SEEN_VERSION_CODE = "last_seen_version_code"
        private const val KEY_STEP_DATE = "step_date"
        private const val KEY_LAST_BOOT_STEPS = "last_boot_steps"
        private const val KEY_TODAY_LOCAL_STEPS = "today_local_steps"
        private const val KEY_PENDING_DATE = "pending_date"
        private const val KEY_PENDING_STEPS = "pending_steps"

        private const val KEY_LIVE_ACTIVE = "live_active"
        private const val KEY_LIVE_PAUSED = "live_paused"
        private const val KEY_LIVE_START_MS = "live_start_ms"
        private const val KEY_LIVE_ACCUM_PAUSE_MS = "live_accum_pause_ms"
        private const val KEY_LIVE_PAUSE_START_MS = "live_pause_start_ms"
        private const val KEY_LIVE_CATEGORY = "live_category"
        private const val KEY_LIVE_INTENSITY = "live_intensity"
        private const val KEY_LIVE_TITLE = "live_title"

        @Volatile
        private var instance: TrackingStore? = null

        fun getInstance(context: Context): TrackingStore {
            return instance ?: synchronized(this) {
                instance ?: TrackingStore(context).also { instance = it }
            }
        }
    }
}
