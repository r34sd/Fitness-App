package com.example.data.updates

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.example.BuildConfig
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class ReleaseChangeItem(
    val title: String,
    val detail: String
)

data class AppReleaseNote(
    val versionCode: Int,
    val versionName: String,
    val releaseTitle: String,
    val releaseDate: String,
    val summary: String,
    val changes: List<ReleaseChangeItem>
)

object AppChangelogCatalog {
    val currentVersionCode: Int get() = BuildConfig.VERSION_CODE
    val currentVersionName: String get() = BuildConfig.VERSION_NAME

    val releases: List<AppReleaseNote> = listOf(
        AppReleaseNote(
            versionCode = 3,
            versionName = "1.2.0",
            releaseTitle = "Vice Sunset Vibe & In-App Updates",
            releaseDate = "Dec 2026",
            summary = "Introduces the Vice City neon twilight visual overhaul, in-app What's New release summaries, and live Play Store update prompts.",
            changes = listOf(
                ReleaseChangeItem(
                    title = "Vice Neon Sunset Theme",
                    detail = "Deep twilight plum surfaces paired with neon magenta, electric cyan, and sunset gold accents across rings, charts, and cards."
                ),
                ReleaseChangeItem(
                    title = "Bebas Neue Display & Custom Artwork",
                    detail = "Bold condensed athletic headlines paired with newly generated tropical sunset illustrations on Sign-In and Workouts."
                ),
                ReleaseChangeItem(
                    title = "In-App Update Pop-ups & Changelog",
                    detail = "Automatic What's New summary modal on new versions, plus Google Play In-App Update detection and one-tap install prompts."
                )
            )
        ),
        AppReleaseNote(
            versionCode = 2,
            versionName = "1.1.0",
            releaseTitle = "24/7 Background Fitness Tracking",
            releaseDate = "Dec 2026",
            summary = "Keeps step counting and active workout timers running reliably even while your phone screen is locked or the app is closed.",
            changes = listOf(
                ReleaseChangeItem(
                    title = "Health Foreground Service",
                    detail = "Continuous hardware pedometer tracking via FOREGROUND_SERVICE_HEALTH with automatic cloud step queue syncing."
                ),
                ReleaseChangeItem(
                    title = "Wall-Clock Live Workout Persistence",
                    detail = "Active workout timers survive screen lock and app restarts, with Pause/Resume controls directly in the ongoing notification."
                ),
                ReleaseChangeItem(
                    title = "Background Controls",
                    detail = "Quick permission onboarding and pause/resume switches on the Today dashboard and Goals screen."
                )
            )
        ),
        AppReleaseNote(
            versionCode = 1,
            versionName = "1.0.0",
            releaseTitle = "PulseFit Launch",
            releaseDate = "Dec 2026",
            summary = "Core fitness tracking foundation with Google Sign-In, Firestore real-time sync, and daily activity analytics.",
            changes = listOf(
                ReleaseChangeItem(
                    title = "Daily Activity Rings & Hydration",
                    detail = "Track steps, active calories, active minutes, and water intake with customizable daily targets."
                ),
                ReleaseChangeItem(
                    title = "Workouts & Live Timer",
                    detail = "Log 8 workout categories with intensity-based calorie estimates, distance tracking, and full edit/search history."
                ),
                ReleaseChangeItem(
                    title = "7-Day Trends & Body Weight",
                    detail = "Interactive weekly bar charts, streak tracking, body weight sparkline, and Metric/Imperial unit support."
                )
            )
        )
    )
}

sealed interface AppUpdateStatus {
    data object Idle : AppUpdateStatus
    data object Checking : AppUpdateStatus
    data object UpToDate : AppUpdateStatus
    data class UpdateAvailable(
        val availableVersionCode: Int,
        val isImmediateAllowed: Boolean,
        val isFlexibleAllowed: Boolean,
        val stalenessDays: Int?
    ) : AppUpdateStatus
    data class Downloading(val progressPercent: Int) : AppUpdateStatus
    data object DownloadedReadyToInstall : AppUpdateStatus
    data class StoreUnavailable(val message: String) : AppUpdateStatus
    data class Error(val message: String) : AppUpdateStatus
}

class AppUpdateCoordinator(context: Context) {
    private val appContext = context.applicationContext
    private val appUpdateManager: AppUpdateManager = AppUpdateManagerFactory.create(appContext)

    private val _status = MutableStateFlow<AppUpdateStatus>(AppUpdateStatus.Idle)
    val status: StateFlow<AppUpdateStatus> = _status.asStateFlow()

    private var cachedUpdateInfo: AppUpdateInfo? = null

    private val installListener = InstallStateUpdatedListener { state ->
        when (state.installStatus()) {
            InstallStatus.DOWNLOADING -> {
                val total = state.totalBytesToDownload()
                val pct = if (total > 0L) {
                    ((state.bytesDownloaded() * 100L) / total).toInt().coerceIn(0, 100)
                } else {
                    0
                }
                _status.value = AppUpdateStatus.Downloading(pct)
            }
            InstallStatus.DOWNLOADED -> {
                _status.value = AppUpdateStatus.DownloadedReadyToInstall
            }
            InstallStatus.INSTALLED -> {
                _status.value = AppUpdateStatus.UpToDate
            }
            InstallStatus.FAILED -> {
                _status.value = AppUpdateStatus.Error("Update download failed (code ${state.installErrorCode()}).")
            }
            InstallStatus.CANCELED -> {
                val info = cachedUpdateInfo
                if (info != null && info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE) {
                    _status.value = AppUpdateStatus.UpdateAvailable(
                        availableVersionCode = info.availableVersionCode(),
                        isImmediateAllowed = info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE),
                        isFlexibleAllowed = info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE),
                        stalenessDays = info.clientVersionStalenessDays()
                    )
                } else {
                    _status.value = AppUpdateStatus.Idle
                }
            }
            else -> Unit
        }
    }

    fun registerListener() {
        appUpdateManager.registerListener(installListener)
    }

    fun unregisterListener() {
        appUpdateManager.unregisterListener(installListener)
    }

    fun checkForUpdates(userInitiated: Boolean = false) {
        if (userInitiated) {
            _status.value = AppUpdateStatus.Checking
        }
        appUpdateManager.appUpdateInfo
            .addOnSuccessListener { info ->
                cachedUpdateInfo = info
                when {
                    info.installStatus() == InstallStatus.DOWNLOADED -> {
                        _status.value = AppUpdateStatus.DownloadedReadyToInstall
                    }
                    info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE ||
                        info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS -> {
                        _status.value = AppUpdateStatus.UpdateAvailable(
                            availableVersionCode = info.availableVersionCode(),
                            isImmediateAllowed = info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE),
                            isFlexibleAllowed = info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE),
                            stalenessDays = info.clientVersionStalenessDays()
                        )
                    }
                    else -> {
                        _status.value = AppUpdateStatus.UpToDate
                    }
                }
            }
            .addOnFailureListener { error ->
                Log.w(TAG, "Play In-App Update check unavailable: ${error.message}")
                cachedUpdateInfo = null
                _status.value = if (userInitiated) {
                    AppUpdateStatus.StoreUnavailable(
                        "Google Play In-App Updates require an active Play Store listing for this build. Current version v${AppChangelogCatalog.currentVersionName} (${AppChangelogCatalog.currentVersionCode}) is installed."
                    )
                } else {
                    AppUpdateStatus.UpToDate
                }
            }
    }

    fun startUpdateFlow(
        launcher: ActivityResultLauncher<IntentSenderRequest>,
        preferImmediate: Boolean = false
    ) {
        val info = cachedUpdateInfo ?: run {
            checkForUpdates(userInitiated = true)
            return
        }
        val updateType = when {
            preferImmediate && info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) -> AppUpdateType.IMMEDIATE
            info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE) -> AppUpdateType.FLEXIBLE
            info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE) -> AppUpdateType.IMMEDIATE
            else -> {
                openPlayStoreListing(appContext)
                return
            }
        }
        try {
            appUpdateManager.startUpdateFlowForResult(
                info,
                launcher,
                AppUpdateOptions.newBuilder(updateType).build()
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start Play update flow", e)
            _status.value = AppUpdateStatus.Error(e.localizedMessage ?: "Unable to launch app update.")
        }
    }

    fun completeFlexibleUpdate() {
        appUpdateManager.completeUpdate()
    }

    fun openPlayStoreListing(context: Context) {
        val packageName = context.packageName
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$packageName")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val webIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/apps/details?id=$packageName")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(marketIntent)
        } catch (_: ActivityNotFoundException) {
            try {
                context.startActivity(webIntent)
            } catch (e: Exception) {
                _status.value = AppUpdateStatus.Error("No Play Store or browser app available to open listing.")
            }
        }
    }

    companion object {
        private const val TAG = "AppUpdateCoordinator"
    }
}
