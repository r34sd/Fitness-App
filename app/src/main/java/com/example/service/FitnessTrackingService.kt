package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.background.TrackingStore
import com.example.data.firebase.FitnessRepository
import com.example.data.model.UnitFormatter
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class FitnessTrackingService : Service(), SensorEventListener {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var store: TrackingStore
    private lateinit var repository: FitnessRepository
    private var sensorManager: SensorManager? = null
    private var activeSensor: Sensor? = null
    private var notificationJob: Job? = null
    private var syncJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        store = TrackingStore.getInstance(this)
        repository = FitnessRepository(this)
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        activeSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
            ?: sensorManager?.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopTrackingService()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_PAUSE -> {
                store.toggleLivePause()
                updateNotification()
                return START_STICKY
            }
        }

        if (!hasRequiredHealthPermissions(this) || !store.isBackgroundEnabled()) {
            stopSelf()
            return START_NOT_STICKY
        }

        try {
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_HEALTH
            } else {
                0
            }
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification(),
                fgsType
            )
            store.setServiceRunning(true)
        } catch (e: SecurityException) {
            Log.w(TAG, "Cannot start health foreground service without permission", e)
            store.setServiceRunning(false)
            stopSelf()
            return START_NOT_STICKY
        }

        registerStepSensor()
        startNotificationTicker()
        flushPendingStepsToCloud()

        return START_STICKY
    }

    private fun registerStepSensor() {
        val manager = sensorManager ?: return
        val sensor = activeSensor ?: return
        manager.unregisterListener(this)
        // Use SENSOR_DELAY_NORMAL with 0 maxReportLatency for reliable updates, or batching handled by OS in Doze
        manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_NORMAL)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val value = event?.values?.firstOrNull() ?: return
        val sensorType = event.sensor?.type ?: return
        val delta = when (sensorType) {
            Sensor.TYPE_STEP_COUNTER -> store.recordHardwareBootStepCounter(value.toInt())
            Sensor.TYPE_STEP_DETECTOR -> store.recordStepDetectorIncrement(value.toInt().coerceAtLeast(1))
            else -> 0
        }
        if (delta > 0) {
            updateNotification()
            flushPendingStepsToCloud()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun startNotificationTicker() {
        if (notificationJob?.isActive == true) return
        notificationJob = serviceScope.launch {
            while (true) {
                delay(15000L)
                updateNotification()
                flushPendingStepsToCloud()
            }
        }
    }

    private fun flushPendingStepsToCloud() {
        if (syncJob?.isActive == true) return
        syncJob = serviceScope.launch {
            val uid = Firebase.auth.currentUser?.uid ?: return@launch
            val (dateKey, pending) = store.peekPendingSteps()
            if (pending <= 0) return@launch
            repository.adjustDailySteps(uid, dateKey, pending)
                .onSuccess {
                    store.consumePendingSteps(dateKey, pending)
                }
        }
    }

    private fun updateNotification() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val live = store.liveSession.value
        val todaySteps = store.localTodaySteps.value

        val title: String
        val content: String
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_WORKOUT)
            .setPriority(NotificationCompat.PRIORITY_LOW)

        if (live.isActive) {
            val elapsed = UnitFormatter.formatElapsedTimer(live.computeElapsedSeconds())
            val kcal = live.estimatedCalories()
            title = if (live.isPaused) "${live.title} (Paused)" else "${live.title} • $elapsed"
            content = "~$kcal kcal • %,d steps today".format(todaySteps)

            val toggleIntent = PendingIntent.getService(
                this,
                1,
                Intent(this, FitnessTrackingService::class.java).apply { action = ACTION_TOGGLE_PAUSE },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            builder.addAction(
                0,
                if (live.isPaused) "Resume" else "Pause",
                toggleIntent
            )
        } else {
            title = "PulseFit Tracking Active"
            content = "%,d steps today • Monitoring while phone is closed".format(todaySteps)
        }

        return builder
            .setContentTitle(title)
            .setContentText(content)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.tracking_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.tracking_channel_desc)
                setShowBadge(false)
            }
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            nm?.createNotificationChannel(channel)
        }
    }

    private fun stopTrackingService() {
        sensorManager?.unregisterListener(this)
        notificationJob?.cancel()
        store.setServiceRunning(false)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        sensorManager?.unregisterListener(this)
        notificationJob?.cancel()
        store.setServiceRunning(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "FitnessTrackingService"
        private const val CHANNEL_ID = "pulsefit_health_tracking"
        private const val NOTIFICATION_ID = 4102
        const val ACTION_START = "com.example.action.START_TRACKING"
        const val ACTION_STOP = "com.example.action.STOP_TRACKING"
        const val ACTION_TOGGLE_PAUSE = "com.example.action.TOGGLE_LIVE_PAUSE"

        fun hasRequiredHealthPermissions(context: Context): Boolean {
            return Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.ACTIVITY_RECOGNITION
                ) == PackageManager.PERMISSION_GRANTED
        }

        fun startIfPermitted(context: Context) {
            val store = TrackingStore.getInstance(context)
            if (!store.isBackgroundEnabled() || !hasRequiredHealthPermissions(context)) return
            val intent = Intent(context, FitnessTrackingService::class.java).apply {
                action = ACTION_START
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to start FitnessTrackingService", e)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, FitnessTrackingService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}

class BootTrackingReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            FitnessTrackingService.startIfPermitted(context)
        }
    }
}
