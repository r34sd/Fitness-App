package com.example

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.background.TrackingStore
import com.example.data.firebase.FitnessRepository
import com.example.data.model.UnitFormatter
import com.example.data.model.WorkoutCategory
import com.example.data.model.WorkoutLog
import com.example.data.sensor.StepSensorManager
import com.example.data.updates.AppChangelogCatalog
import com.example.data.updates.AppUpdateCoordinator
import com.example.data.updates.AppUpdateStatus
import com.example.service.FitnessTrackingService
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.GoalsScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.screens.TodayDashboardScreen
import com.example.ui.screens.WorkoutsScreen
import com.example.ui.sheets.AppUpdatesCenterDialog
import com.example.ui.sheets.LiveWorkoutSheet
import com.example.ui.sheets.StepEditorDialog
import com.example.ui.sheets.UpdateRequiredPopupDialog
import com.example.ui.sheets.WeightLogDialog
import com.example.ui.sheets.WorkoutEditorSheet
import com.example.ui.theme.PulseFitTheme
import com.example.ui.viewmodel.FitnessDashboardData
import com.example.ui.viewmodel.FitnessViewModel
import com.example.ui.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class PulseFitTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    TODAY(R.string.nav_today, Icons.Rounded.Home, Icons.Outlined.Home, "nav_today"),
    WORKOUTS(
        R.string.nav_workouts,
        Icons.AutoMirrored.Rounded.DirectionsRun,
        Icons.AutoMirrored.Outlined.DirectionsRun,
        "nav_workouts"
    ),
    PROGRESS(R.string.nav_progress, Icons.Rounded.BarChart, Icons.Outlined.BarChart, "nav_progress"),
    GOALS(R.string.nav_goals, Icons.Rounded.Flag, Icons.Outlined.Flag, "nav_goals")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PulseFitTheme {
                AppContent()
            }
        }
    }
}

@Composable
fun AppContent(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = { /* AuthStateListener updates currentUser */ })
    } else {
        val uid = user.uid
        key(uid) {
            PulseFitAuthenticatedApp(
                currentUserId = uid,
                displayName = user.displayName ?: "Athlete",
                email = user.email,
                photoUrl = user.photoUrl?.toString()
            )
        }
    }
}

@Composable
private fun PulseFitAuthenticatedApp(
    currentUserId: String,
    displayName: String,
    email: String?,
    photoUrl: String?
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val trackingStore = remember(context) { TrackingStore.getInstance(context) }
    val appUpdateCoordinator = remember(context) { AppUpdateCoordinator(context) }
    val updateStatus by appUpdateCoordinator.status.collectAsStateWithLifecycle()

    val updateFlowLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            appUpdateCoordinator.checkForUpdates(userInitiated = false)
        }
    }

    DisposableEffect(appUpdateCoordinator, lifecycleOwner) {
        appUpdateCoordinator.registerListener()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                appUpdateCoordinator.checkForUpdates(userInitiated = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            appUpdateCoordinator.unregisterListener()
        }
    }

    val viewModel: FitnessViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                FitnessViewModel(
                    repository = FitnessRepository(db),
                    trackingStore = TrackingStore.getInstance(app),
                    currentUserId = currentUserId,
                    initialDisplayName = displayName,
                    initialEmail = email,
                    initialPhotoUrl = photoUrl
                )
            }
        }
    )

    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val liveSession by viewModel.liveSession.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val backgroundEnabled by viewModel.backgroundEnabled.collectAsStateWithLifecycle()
    val serviceRunning by viewModel.serviceRunning.collectAsStateWithLifecycle()

    val stepSensorManager = remember(context) { StepSensorManager(context) }
    var hasActivityPermission by remember {
        mutableStateOf(FitnessTrackingService.hasRequiredHealthPermissions(context))
    }

    val backgroundPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val activityGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
            results[Manifest.permission.ACTIVITY_RECOGNITION] == true ||
            FitnessTrackingService.hasRequiredHealthPermissions(context)
        hasActivityPermission = activityGranted
        if (activityGranted) {
            trackingStore.setBackgroundEnabled(true)
            FitnessTrackingService.startIfPermitted(context)
        }
    }

    fun requestBackgroundTrackingPermissions() {
        val perms = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(Manifest.permission.ACTIVITY_RECOGNITION)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (perms.isEmpty()) {
            hasActivityPermission = true
            trackingStore.setBackgroundEnabled(true)
            FitnessTrackingService.startIfPermitted(context)
        } else {
            backgroundPermissionLauncher.launch(perms.toTypedArray())
        }
    }

    fun toggleBackgroundTracking(enabled: Boolean) {
        trackingStore.setBackgroundEnabled(enabled)
        if (enabled) {
            if (hasActivityPermission) {
                FitnessTrackingService.startIfPermitted(context)
            } else {
                requestBackgroundTrackingPermissions()
            }
        } else {
            FitnessTrackingService.stop(context)
        }
    }

    // Automatically start background health tracking service when permitted & enabled
    LaunchedEffect(hasActivityPermission, backgroundEnabled) {
        if (hasActivityPermission && backgroundEnabled) {
            FitnessTrackingService.startIfPermitted(context)
        }
    }

    // Fallback foreground listener if background service is paused
    LaunchedEffect(hasActivityPermission, serviceRunning, stepSensorManager.hasHardwareStepSensor) {
        if (hasActivityPermission && !serviceRunning && stepSensorManager.hasHardwareStepSensor) {
            stepSensorManager.observeStepIncrements(trackingStore).collect {
                viewModel.flushPendingSteps()
            }
        }
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusBanner) {
        val message = statusBanner
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearBanner()
        }
    }

    var currentTab by rememberSaveable { mutableStateOf(PulseFitTab.TODAY) }
    var showLiveSheet by rememberSaveable { mutableStateOf(false) }
    var showWorkoutEditor by remember { mutableStateOf(false) }
    var workoutBeingEdited by remember { mutableStateOf<WorkoutLog?>(null) }
    var showStepDialog by rememberSaveable { mutableStateOf(false) }
    var showWeightDialog by rememberSaveable { mutableStateOf(false) }
    var showUpdatesCenterDialog by rememberSaveable {
        mutableStateOf(trackingStore.getLastSeenVersionCode() < AppChangelogCatalog.currentVersionCode)
    }
    var dismissedUpdateAlert by rememberSaveable { mutableStateOf(false) }

    val hasUpdateAvailable = updateStatus is AppUpdateStatus.UpdateAvailable ||
        updateStatus is AppUpdateStatus.DownloadedReadyToInstall

    BackHandler(enabled = currentTab != PulseFitTab.TODAY) {
        currentTab = PulseFitTab.TODAY
    }

    val successData = (dashboardState as? UiState.Success<FitnessDashboardData>)?.data

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 680.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                if (currentTab == PulseFitTab.WORKOUTS && successData != null) {
                    FloatingActionButton(
                        onClick = {
                            workoutBeingEdited = null
                            showWorkoutEditor = true
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("fab_add_workout")
                    ) {
                        Icon(imageVector = Icons.Rounded.Add, contentDescription = "Log workout")
                    }
                }
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar {
                        PulseFitTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        header = {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = stringResource(R.string.app_name),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .padding(vertical = 12.dp)
                                    .size(28.dp)
                            )
                        }
                    ) {
                        PulseFitTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    AnimatedVisibility(visible = liveSession.isActive && !showLiveSheet) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showLiveSheet = true }
                                .testTag("live_session_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "${liveSession.title} • ${
                                            UnitFormatter.formatElapsedTimer(liveSession.elapsedSeconds)
                                        }",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = if (liveSession.isPaused) "PAUSED" else "TAP TO OPEN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (val state = dashboardState) {
                            UiState.Loading -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator()
                                }
                            }

                            is UiState.Error -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = "Could not sync fitness data",
                                            style = MaterialTheme.typography.titleLarge
                                        )
                                        Text(
                                            text = state.message,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Button(onClick = {
                                            FitnessTrackingService.stop(context)
                                            signOut(credentialManager, scope)
                                        }) {
                                            Text("Switch Account")
                                        }
                                    }
                                }
                            }

                            is UiState.Success -> {
                                val data = state.data
                                when (currentTab) {
                                    PulseFitTab.TODAY -> TodayDashboardScreen(
                                        data = data,
                                        liveSession = liveSession,
                                        hasHardwareStepSensor = stepSensorManager.hasHardwareStepSensor,
                                        hasActivityPermission = hasActivityPermission,
                                        backgroundTrackingEnabled = backgroundEnabled,
                                        isServiceRunning = serviceRunning,
                                        hasUpdateAvailable = hasUpdateAvailable,
                                        onOpenUpdatesPopup = {
                                            showUpdatesCenterDialog = true
                                            appUpdateCoordinator.checkForUpdates(userInitiated = false)
                                        },
                                        onRequestActivityPermission = { requestBackgroundTrackingPermissions() },
                                        onToggleBackgroundTracking = { toggleBackgroundTracking(it) },
                                        onStartLiveSession = {
                                            viewModel.startLiveSession(WorkoutCategory.RUNNING)
                                            FitnessTrackingService.startIfPermitted(context)
                                            showLiveSheet = true
                                        },
                                        onOpenLiveSheet = { showLiveSheet = true },
                                        onOpenLogWorkout = {
                                            workoutBeingEdited = null
                                            showWorkoutEditor = true
                                        },
                                        onEditWorkout = { workout ->
                                            workoutBeingEdited = workout
                                            showWorkoutEditor = true
                                        },
                                        onAdjustWater = { delta -> viewModel.addWater(delta) },
                                        onAddSteps = { delta -> viewModel.addSteps(delta) },
                                        onEditSteps = { showStepDialog = true }
                                    )

                                    PulseFitTab.WORKOUTS -> WorkoutsScreen(
                                        data = data,
                                        onOpenLogWorkout = {
                                            workoutBeingEdited = null
                                            showWorkoutEditor = true
                                        },
                                        onEditWorkout = { workout ->
                                            workoutBeingEdited = workout
                                            showWorkoutEditor = true
                                        }
                                    )

                                    PulseFitTab.PROGRESS -> ProgressScreen(
                                        data = data,
                                        onOpenLogWeight = { showWeightDialog = true },
                                        onDeleteWeightLog = { id -> viewModel.deleteWeightLog(id) }
                                    )

                                    PulseFitTab.GOALS -> GoalsScreen(
                                        profile = data.profile,
                                        isSaving = isSaving,
                                        hasActivityPermission = hasActivityPermission,
                                        backgroundTrackingEnabled = backgroundEnabled,
                                        updateStatus = updateStatus,
                                        onOpenUpdatesCenter = {
                                            showUpdatesCenterDialog = true
                                        },
                                        onCheckForUpdates = {
                                            dismissedUpdateAlert = false
                                            appUpdateCoordinator.checkForUpdates(userInitiated = true)
                                            showUpdatesCenterDialog = true
                                        },
                                        onRequestActivityPermission = { requestBackgroundTrackingPermissions() },
                                        onToggleBackgroundTracking = { toggleBackgroundTracking(it) },
                                        onSaveGoals = { name, steps, cals, mins, water, weekly, weight, metric ->
                                            viewModel.saveGoals(
                                                displayName = name,
                                                dailyStepGoal = steps,
                                                dailyCalorieGoal = cals,
                                                dailyActiveMinutesGoal = mins,
                                                dailyWaterGoalMl = water,
                                                weeklyWorkoutGoal = weekly,
                                                targetWeightKg = weight,
                                                useMetric = metric
                                            )
                                        },
                                        onSignOut = {
                                            FitnessTrackingService.stop(context)
                                            signOut(credentialManager, scope)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showLiveSheet && liveSession.isActive) {
        LiveWorkoutSheet(
            liveSession = liveSession,
            useMetric = successData?.profile?.useMetric ?: true,
            isSaving = isSaving,
            onDismiss = { showLiveSheet = false },
            onUpdateMeta = { title, cat, intensity ->
                viewModel.updateLiveSessionMeta(title, cat, intensity)
            },
            onTogglePause = { viewModel.toggleLivePause() },
            onDiscard = {
                viewModel.discardLiveSession()
                showLiveSheet = false
            },
            onFinishAndSave = { distKm, notes ->
                viewModel.finishAndSaveLiveSession(distKm, notes) {
                    showLiveSheet = false
                }
            }
        )
    }

    if (showWorkoutEditor) {
        val editing = workoutBeingEdited
        WorkoutEditorSheet(
            existingWorkout = editing,
            useMetric = successData?.profile?.useMetric ?: true,
            isSaving = isSaving,
            onDismiss = {
                showWorkoutEditor = false
                workoutBeingEdited = null
            },
            onSave = { title, cat, intensity, mins, cals, distKm, notes ->
                if (editing == null) {
                    viewModel.logWorkout(
                        title = title,
                        category = cat,
                        intensity = intensity,
                        durationMinutes = mins,
                        caloriesBurned = cals,
                        distanceKm = distKm,
                        notes = notes
                    ) {
                        showWorkoutEditor = false
                    }
                } else {
                    viewModel.updateWorkout(
                        workoutId = editing.id,
                        title = title,
                        category = cat,
                        intensity = intensity,
                        durationMinutes = mins,
                        caloriesBurned = cals,
                        distanceKm = distKm,
                        notes = notes
                    ) {
                        showWorkoutEditor = false
                        workoutBeingEdited = null
                    }
                }
            },
            onDelete = if (editing != null) {
                {
                    viewModel.deleteWorkout(editing.id) {
                        showWorkoutEditor = false
                        workoutBeingEdited = null
                    }
                }
            } else {
                null
            }
        )
    }

    if (showStepDialog && successData != null) {
        StepEditorDialog(
            currentSteps = successData.todaySteps,
            onDismiss = { showStepDialog = false },
            onConfirm = { newSteps ->
                viewModel.setTodaySteps(newSteps)
                showStepDialog = false
            }
        )
    }

    if (showWeightDialog && successData != null) {
        val latestKg = successData.weightLogs.firstOrNull()?.weightKg
            ?: successData.profile.targetWeightKg
        WeightLogDialog(
            latestWeightKg = latestKg,
            useMetric = successData.profile.useMetric,
            isSaving = isSaving,
            onDismiss = { showWeightDialog = false },
            onConfirm = { kg, note ->
                viewModel.logWeight(kg, note) {
                    showWeightDialog = false
                }
            }
        )
    }

    if (showUpdatesCenterDialog) {
        AppUpdatesCenterDialog(
            updateStatus = updateStatus,
            onDismiss = {
                trackingStore.markVersionSeen(AppChangelogCatalog.currentVersionCode)
                showUpdatesCenterDialog = false
            },
            onCheckForUpdates = {
                appUpdateCoordinator.checkForUpdates(userInitiated = true)
            },
            onStartUpdate = { preferImmediate ->
                appUpdateCoordinator.startUpdateFlow(
                    launcher = updateFlowLauncher,
                    preferImmediate = preferImmediate
                )
            },
            onCompleteUpdate = {
                appUpdateCoordinator.completeFlexibleUpdate()
            },
            onOpenPlayStore = {
                appUpdateCoordinator.openPlayStoreListing(context)
            }
        )
    } else if (hasUpdateAvailable && !dismissedUpdateAlert) {
        UpdateRequiredPopupDialog(
            updateStatus = updateStatus,
            onDismiss = { dismissedUpdateAlert = true },
            onUpdateNow = {
                val status = updateStatus as? AppUpdateStatus.UpdateAvailable
                val preferImmediate = status != null && !status.isFlexibleAllowed && status.isImmediateAllowed
                appUpdateCoordinator.startUpdateFlow(
                    launcher = updateFlowLauncher,
                    preferImmediate = preferImmediate
                )
            },
            onCompleteUpdate = {
                appUpdateCoordinator.completeFlexibleUpdate()
            }
        )
    }
}
