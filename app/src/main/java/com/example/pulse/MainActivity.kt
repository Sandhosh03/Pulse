package com.example.pulse

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.pulse.data.SettingsManager
import com.example.pulse.data.PresetEntity
import com.example.pulse.engine.SessionEngine
import com.example.pulse.engine.TimerMode
import com.example.pulse.engine.TimerState
import com.example.pulse.engine.WorkoutPhase
import com.example.pulse.ui.*
import com.example.pulse.ui.theme.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        WorkoutService.initialize(this)
        val sessionEngine = WorkoutService.sessionEngine
        
        requestNotificationPermission()
        
        setContent {
            val context = LocalContext.current
            val settingsManager = remember { com.example.pulse.data.SettingsManager(context) }
            var themeMode by remember { mutableStateOf(settingsManager.themeMode) }
            
            DisposableEffect(context) {
                val prefs = context.getSharedPreferences("pulse_settings", android.content.Context.MODE_PRIVATE)
                val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                    if (key == "theme_mode") {
                        themeMode = settingsManager.themeMode
                    }
                }
                prefs.registerOnSharedPreferenceChangeListener(listener)
                onDispose {
                    prefs.unregisterOnSharedPreferenceChangeListener(listener)
                }
            }

            PulseTheme(isAmoled = themeMode == "AMOLED") {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    PulseApp(sessionEngine)
                }
            }
        }
    }

    private fun requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val permission = "android.permission.POST_NOTIFICATIONS"
            if (checkSelfPermission(permission) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(permission), 101)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val settingsManager = SettingsManager(this)
        // Ensure screen on flag is respected if a workout is running and setting is enabled
        if (WorkoutService.isInitialized() && 
            WorkoutService.sessionEngine.timerState.value == TimerState.RUNNING && 
            settingsManager.isKeepScreenOnEnabled) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}

@Composable
fun PulseApp(sessionEngine: SessionEngine) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val settingsManager = remember { com.example.pulse.data.SettingsManager(context) }
    var isFirstRun by remember { mutableStateOf(settingsManager.isFirstRun) }

    if (isFirstRun) {
        OnboardingScreen(
            onFinish = {
                settingsManager.isFirstRun = false
                isFirstRun = false
            }
        )
    } else {
        // Recovery Dialog
        val viewModel: PulseViewModel = viewModel(factory = PulseViewModelFactory(context, sessionEngine))
        val recoverableSession by viewModel.recoverableSession.collectAsState()
        
        if (recoverableSession != null) {
            AlertDialog(
                onDismissRequest = { viewModel.discardRecoverableSession() },
                title = { Text("Recover Previous Session?", fontWeight = FontWeight.Black) },
                text = { Text("It looks like Pulse was interrupted. Would you like to resume your last workout?", color = MaterialTheme.colorScheme.secondary) },
                confirmButton = {
                    TextButton(onClick = { viewModel.restoreSession() }) {
                        Text("RECOVER", color = PrimaryAccent, fontWeight = FontWeight.Black)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { viewModel.discardRecoverableSession() }) {
                        Text("DISCARD", color = MaterialTheme.colorScheme.onSurface)
                    }
                },
                containerColor = MaterialTheme.colorScheme.surface
            )
        }

        NavHost(navController = navController, startDestination = "main") {
            composable("main") {
                MainTabScreen(
                    sessionEngine = sessionEngine,
                    onNavigateToReport = { sessionId -> navController.navigate("report/$sessionId") },
                    onWorkoutStarted = {
                        val intent = android.content.Intent(context, WorkoutService::class.java)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            context.startForegroundService(intent)
                        } else {
                            context.startService(intent)
                        }
                    }
                )
            }
            composable(
                "report/{sessionId}",
                arguments = listOf(navArgument("sessionId") { type = NavType.LongType })
            ) { backStackEntry ->
                val sessionId = backStackEntry.arguments?.getLong("sessionId") ?: 0L
                SessionReportScreen(
                    viewModel = viewModel(factory = PulseViewModelFactory(context, sessionEngine)),
                    sessionId = sessionId,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}

@Suppress("UNCHECKED_CAST")
class PulseViewModelFactory(
    private val context: android.content.Context,
    private val sessionEngine: SessionEngine
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(PulseViewModel::class.java) -> PulseViewModel(sessionEngine) as T
            modelClass.isAssignableFrom(HistoryViewModel::class.java) -> HistoryViewModel(sessionEngine) as T
            modelClass.isAssignableFrom(SessionReportViewModel::class.java) -> SessionReportViewModel(sessionEngine) as T
            modelClass.isAssignableFrom(PresetViewModel::class.java) -> PresetViewModel(context) as T
            else -> throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainTabScreen(
    sessionEngine: SessionEngine,
    onNavigateToReport: (Long) -> Unit,
    onWorkoutStarted: () -> Unit
) {
    var currentTab by remember { mutableStateOf("WORKOUT") }
    var isScreenLocked by remember { mutableStateOf(false) }

    BackHandler(enabled = currentTab != "WORKOUT" && !isScreenLocked) {
        currentTab = "WORKOUT"
    }
    val context = LocalContext.current
    val pulseViewModel: PulseViewModel = viewModel(factory = PulseViewModelFactory(context, sessionEngine))
    val historyViewModel: HistoryViewModel = viewModel(factory = PulseViewModelFactory(context, sessionEngine))
    val presetViewModel: PresetViewModel = viewModel(factory = PulseViewModelFactory(context, sessionEngine))

    var hasNotificationPermission by remember { mutableStateOf(true) }
    
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            hasNotificationPermission = context.checkSelfPermission("android.permission.POST_NOTIFICATIONS") == android.content.pm.PackageManager.PERMISSION_GRANTED
        }
    }

    val timerState by pulseViewModel.timerState.collectAsState()

    Scaffold(
        bottomBar = {
            if (!isScreenLocked) {
                PulseBottomBar(
                    currentTab = currentTab,
                    onTabSelected = { currentTab = it }
                )
            }
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            WorkoutBackground(isRunning = timerState == TimerState.RUNNING)
            
            Column(
                modifier = Modifier.fillMaxSize()
            ) {
                if (!hasNotificationPermission && currentTab == "WORKOUT") {
                    PermissionWarning()
                }
                
                Box(modifier = Modifier.weight(1f)) {
                    when (currentTab) {
                        "WORKOUT" -> {
                            PulseMainScreen(
                                viewModel = pulseViewModel,
                                presetViewModel = presetViewModel,
                                isScreenLocked = isScreenLocked,
                                onLockChanged = { isScreenLocked = it },
                                onWorkoutStarted = onWorkoutStarted
                            )
                        }
                        "HISTORY" -> {
                            HistoryScreen(
                                viewModel = historyViewModel,
                                onSessionClick = onNavigateToReport
                            )
                        }
                        "SETTINGS" -> {
                            SettingsScreen(viewModel = historyViewModel)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PermissionWarning() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(com.example.pulse.ui.theme.AlertRed.copy(alpha = 0.1f))
            .padding(vertical = 8.dp, horizontal = 24.dp)
    ) {
        Text(
            text = "Background controls disabled. Grant notification permission for reliable tracking.",
            color = com.example.pulse.ui.theme.AlertRed,
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
fun PulseMainScreen(
    viewModel: PulseViewModel,
    presetViewModel: PresetViewModel,
    isScreenLocked: Boolean,
    onLockChanged: (Boolean) -> Unit,
    onWorkoutStarted: () -> Unit
) {
    val elapsedTime by viewModel.elapsedTime.collectAsState()
    val timerState by viewModel.timerState.collectAsState()
    val currentMode by viewModel.currentMode.collectAsState()
    val currentPhase by viewModel.currentPhase.collectAsState()
    val currentRound by viewModel.currentRound.collectAsState()
    val currentTime by viewModel.currentTime.collectAsState()
    val greeting by viewModel.greeting.collectAsState()
    val weather by viewModel.weather.collectAsState()
    val bpm by viewModel.bpm.collectAsState()
    val config = viewModel.getWorkoutConfig()
    
    var showConfigDialog by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }
    var showEndConfirmDialog by remember { mutableStateOf(false) }
    var notedElapsedTime by remember { mutableStateOf(0L) }
    var countdownValue by remember { mutableStateOf(-1) }

    val presets by presetViewModel.presets.collectAsState()

    var showSavePresetDialog by remember { mutableStateOf(false) }
    var presetNameToSave by remember { mutableStateOf("") }

    var presetToRename by remember { mutableStateOf<PresetEntity?>(null) }
    var newPresetName by remember { mutableStateOf("") }

    var presetToDelete by remember { mutableStateOf<PresetEntity?>(null) }

    if (showSavePresetDialog) {
        AlertDialog(
            onDismissRequest = { showSavePresetDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(28.dp),
            title = {
                Text(
                    text = "SAVE AS PRESET",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                )
            },
            text = {
                OutlinedTextField(
                    value = presetNameToSave,
                    onValueChange = { presetNameToSave = it },
                    label = { Text("Preset Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrimaryAccent,
                        focusedLabelColor = PrimaryAccent,
                        cursorColor = PrimaryAccent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (presetNameToSave.isNotBlank()) {
                            presetViewModel.savePreset(
                                name = presetNameToSave,
                                mode = currentMode,
                                config = config
                            )
                            presetNameToSave = ""
                            showSavePresetDialog = false
                        }
                    }
                ) {
                    Text("SAVE", color = PrimaryAccent, fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showSavePresetDialog = false
                    }
                ) {
                    Text("CANCEL", color = MaterialTheme.colorScheme.onSurface)
                }
            }
        )
    }

    if (presetToRename != null) {
        AlertDialog(
            onDismissRequest = { presetToRename = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(28.dp),
            title = {
                Text(
                    text = "RENAME PRESET",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                )
            },
            text = {
                OutlinedTextField(
                    value = newPresetName,
                    onValueChange = { newPresetName = it },
                    label = { Text("New Name") },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrimaryAccent,
                        focusedLabelColor = PrimaryAccent,
                        cursorColor = PrimaryAccent
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val preset = presetToRename
                        if (preset != null && newPresetName.isNotBlank()) {
                            presetViewModel.updatePresetName(preset, newPresetName)
                            presetToRename = null
                            newPresetName = ""
                        }
                    }
                ) {
                    Text("RENAME", color = PrimaryAccent, fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        presetToRename = null
                    }
                ) {
                    Text("CANCEL", color = MaterialTheme.colorScheme.onSurface)
                }
            }
        )
    }

    if (presetToDelete != null) {
        AlertDialog(
            onDismissRequest = { presetToDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(28.dp),
            title = {
                Text(
                    text = "DELETE PRESET",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                )
            },
            text = {
                Text(
                    text = "Are you sure you want to delete '${presetToDelete?.name}'? This action cannot be undone.",
                    color = MaterialTheme.colorScheme.secondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val preset = presetToDelete
                        if (preset != null) {
                            presetViewModel.deletePreset(preset)
                            presetToDelete = null
                        }
                    }
                ) {
                    Text("DELETE", color = PrimaryAccent, fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        presetToDelete = null
                    }
                ) {
                    Text("CANCEL", color = MaterialTheme.colorScheme.onSurface)
                }
            }
        )
    }

    val context = LocalContext.current
    val settingsManager = remember { SettingsManager(context) }
    val alertManager = remember { PulseAlertManager(context) }
    val hapticManager = remember { HapticManager.getInstance(context) }

    LaunchedEffect(countdownValue) {
        if (countdownValue > 0) {
            alertManager.playCountdownBeep()
            hapticManager.playCountdownTick()
            kotlinx.coroutines.delay(1000L)
            countdownValue -= 1
        } else if (countdownValue == 0) {
            alertManager.playCountdownGo()
            hapticManager.playCountdownGo()
            viewModel.start()
            onWorkoutStarted()
            kotlinx.coroutines.delay(1000L)
            countdownValue = -1
        }
    }

    LaunchedEffect(timerState) {
        if (timerState == TimerState.IDLE) {
            onLockChanged(false)
            showEndConfirmDialog = false
        }
    }

    // Keep screen on logic
    KeepScreenOn(enabled = timerState == TimerState.RUNNING && settingsManager.isKeepScreenOnEnabled)

    if (showConfigDialog) {
        WorkoutConfigDialog(
            mode = currentMode,
            currentConfig = config,
            onDismiss = { showConfigDialog = false },
            onSave = { viewModel.updateConfig(it) }
        )
    }

    if (showHelpDialog) {
        HelpDialog(
            mode = currentMode,
            onDismiss = { showHelpDialog = false }
        )
    }

    if (showEndConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showEndConfirmDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = "END WORKOUT?",
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                )
            },
            text = {
                Text(
                    text = "Workout is running continuously in the background. Recorded split time: ${viewModel.formatTime(notedElapsedTime)}. Save this session?",
                    color = MaterialTheme.colorScheme.secondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.endSession(notedElapsedTime)
                        showEndConfirmDialog = false
                    }
                ) {
                    Text("SAVE", color = PrimaryAccent, fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showEndConfirmDialog = false
                    }
                ) {
                    Text("CANCEL", color = MaterialTheme.colorScheme.onSurface)
                }
            }
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.Transparent)) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // TOP SECTION: Subtle greeting + current time near it
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                GreetingHeader(greeting)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StatusPanel(
                        currentTime = currentTime,
                        weatherText = "${weather.temperature} ${weather.condition}"
                    )
                    if (timerState != TimerState.IDLE) {
                        Spacer(modifier = Modifier.width(16.dp))
                        LockIcon(onClick = { onLockChanged(true) })
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    HelpIcon(onClick = { showHelpDialog = true })
                }
            }

            Spacer(modifier = Modifier.height(48.dp))

            // MODE SELECTOR (Horizontal scrollable pill control)
            ModeSelector(
                currentMode = currentMode,
                onModeSelected = { viewModel.setMode(it) }
            )

            // MAIN WORKOUT AREA (60% height)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                val scrollState = rememberScrollState()
                Column(
                    modifier = if (timerState == TimerState.IDLE) Modifier.verticalScroll(scrollState) else Modifier,
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    if (currentMode == TimerMode.METRONOME) {
                        MetronomeLayout(
                            bpm = bpm,
                            elapsedTime = elapsedTime,
                            timerState = timerState,
                            onBpmChange = { viewModel.updateBpm(it) }
                        )
                    } else {
                        WorkoutInfo(
                            phase = currentPhase,
                            round = currentRound,
                            totalRounds = config.totalRounds,
                            onEditClick = { showConfigDialog = true }
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        MainDigitalDisplay(viewModel.formatTime(elapsedTime))
                    }
                    
                    Spacer(modifier = Modifier.height(32.dp))
                    
                    WorkoutStateInfoText(
                        mode = currentMode,
                        phase = currentPhase,
                        round = currentRound,
                        totalRounds = config.totalRounds,
                        bpm = bpm
                    )

                    if (timerState == TimerState.IDLE) {
                        Spacer(modifier = Modifier.height(24.dp))
                        QuickStartPanel(
                            presets = presets,
                            currentMode = currentMode,
                            onPresetSelect = { preset ->
                                presetViewModel.recordPresetUsed(preset)
                                viewModel.setMode(preset.mode)
                                viewModel.updateConfig(
                                    com.example.pulse.engine.WorkoutConfig(
                                        workDurationMs = preset.workDurationMs,
                                        restDurationMs = preset.restDurationMs,
                                        totalRounds = preset.totalRounds,
                                        timerDurationMs = preset.timerDurationMs,
                                        bpm = preset.bpm
                                    )
                                )
                            },
                            onFavoriteToggle = { presetViewModel.toggleFavorite(it) },
                            onRename = { preset ->
                                newPresetName = preset.name
                                presetToRename = preset
                            },
                            onDuplicate = { presetViewModel.duplicatePreset(it) },
                            onDelete = { presetToDelete = it },
                            onSaveCurrentClick = {
                                presetNameToSave = ""
                                showSavePresetDialog = true
                            }
                        )
                    }
                }
            }

            // BOTTOM SECTION (Tactile controls near bottom)
            ControlButtons(
                timerState = timerState,
                onStart = { 
                    val shouldCountdown = when (currentMode) {
                        TimerMode.STOPWATCH -> false
                        TimerMode.METRONOME -> settingsManager.isCountdownEnabled && settingsManager.isMetronomeCountdownEnabled
                        else -> settingsManager.isCountdownEnabled
                    }
                    if (shouldCountdown) {
                        countdownValue = settingsManager.countdownDuration
                    } else {
                        viewModel.start()
                        onWorkoutStarted()
                    }
                },
                onPause = { viewModel.pause() },
                onResume = { viewModel.resume() },
                onEndSession = { 
                    notedElapsedTime = elapsedTime
                    viewModel.resume()
                    showEndConfirmDialog = true
                },
                onLap = { viewModel.lap() },
                onWorkDone = { viewModel.endWorkPhase() },
                showLap = currentMode == TimerMode.STOPWATCH,
                showWorkDone = currentMode in listOf(TimerMode.INTERVALS, TimerMode.EMOM, TimerMode.TABATA) && currentPhase == WorkoutPhase.WORK
            )
            
            Spacer(modifier = Modifier.height(24.dp))
        }
        
        if (isScreenLocked) {
            LockOverlay(
                mode = currentMode,
                bpm = bpm,
                formattedTime = viewModel.formatTime(elapsedTime),
                onUnlock = { onLockChanged(false) }
            )
        }

        if (countdownValue >= 0) {
            CountdownOverlay(
                countdownValue = countdownValue,
                onCancel = { countdownValue = -1 }
            )
        }
    }
}

@Composable
fun WorkoutStateInfoText(
    mode: TimerMode,
    phase: WorkoutPhase,
    round: Int,
    totalRounds: Int,
    bpm: Int
) {
    val text = when (mode) {
        TimerMode.METRONOME -> "METRONOME   |   $bpm BPM"
        TimerMode.STOPWATCH -> "STOPWATCH"
        TimerMode.TIMER -> "TIMER"
        else -> {
            val phaseName = if (phase != WorkoutPhase.IDLE) phase.name else "PREPARE"
            "${mode.name}   |   ROUND $round / $totalRounds   |   $phaseName"
        }
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = SecondaryText,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
fun KeepScreenOn(enabled: Boolean) {
    val context = LocalContext.current
    DisposableEffect(enabled) {
        val window = (context as? Activity)?.window
        if (enabled) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}

