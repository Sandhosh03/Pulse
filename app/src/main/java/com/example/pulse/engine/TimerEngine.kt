package com.example.pulse.engine

import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.TimeUnit

enum class TimerMode {
    STOPWATCH, TIMER, INTERVALS, EMOM, TABATA, METRONOME
}

enum class TimerState {
    IDLE, RUNNING, PAUSED
}

enum class WorkoutPhase {
    IDLE, WORK, REST, PREPARE
}

data class SessionEvent(
    val type: String,
    val timestamp: Long,
    val metadata: String? = null
)

data class WorkoutConfig(
    val workDurationMs: Long = 0,
    val restDurationMs: Long = 0,
    val totalRounds: Int = 1,
    val timerDurationMs: Long = 0,
    val bpm: Int = 180
)

interface AlertCallback {
    fun onPhaseImminent() // Beep for last 3 seconds
    fun onPhaseStarted()  // Start beep + vibration
    fun onWorkoutCompleted() // Final long alert
    fun onMetronomeTick() // Metronome short tick
}

class TimerEngine(
    private val scope: CoroutineScope,
    private val alertCallback: AlertCallback? = null
) {
    private val _elapsedTime = MutableStateFlow(0L)
    val elapsedTime: StateFlow<Long> = _elapsedTime.asStateFlow()

    private val _timerState = MutableStateFlow(TimerState.IDLE)
    val timerState: StateFlow<TimerState> = _timerState.asStateFlow()

    private val _currentMode = MutableStateFlow(TimerMode.STOPWATCH)
    val currentMode: StateFlow<TimerMode> = _currentMode.asStateFlow()

    private val _currentPhase = MutableStateFlow(WorkoutPhase.IDLE)
    val currentPhase: StateFlow<WorkoutPhase> = _currentPhase.asStateFlow()

    private val _currentRound = MutableStateFlow(0)
    val currentRound: StateFlow<Int> = _currentRound.asStateFlow()

    private val _events = CopyOnWriteArrayList<SessionEvent>()
    val events: List<SessionEvent> get() = _events.toList()

    private var job: Job? = null

    @Volatile
    private var startTime = 0L

    @Volatile
    var pausedTimeAtStart = 0L // Time remaining or elapsed when paused

    @Volatile
    private var lastBeatCount = -1L

    @Volatile
    private var lastAlertedSecond = -1

    @Volatile
    private var lastMetronomeTickTime = 0L
    
    // Session metadata
    @Volatile
    var sessionStartTime = 0L

    @Volatile
    var sessionEndTime = 0L

    @Volatile
    var sessionStartMono = 0L

    @Volatile
    var sessionEndMono = 0L

    @Volatile
    var activeDuration = 0L

    @Volatile
    var pausedDuration = 0L

    @Volatile
    var lastPauseTimestamp = 0L

    @Volatile
    var config = WorkoutConfig(timerDurationMs = 10 * 60 * 1000)
        private set

    @Synchronized
    fun restoreState(
        mode: TimerMode,
        phase: WorkoutPhase,
        round: Int,
        elapsed: Long,
        sStartTime: Long,
        aDuration: Long,
        pDuration: Long,
        wConfig: WorkoutConfig
    ) {
        _currentMode.value = mode
        _currentPhase.value = phase
        _currentRound.value = round
        _elapsedTime.value = elapsed
        sessionStartTime = sStartTime
        activeDuration = aDuration
        pausedDuration = pDuration
        config = wConfig
        
        // When restored, we start in PAUSED state
        _timerState.value = TimerState.PAUSED
        pausedTimeAtStart = if (mode == TimerMode.STOPWATCH) elapsed else {
             when(mode) {
                 TimerMode.TIMER -> config.timerDurationMs - elapsed
                 TimerMode.INTERVALS, TimerMode.TABATA, TimerMode.EMOM -> {
                     if (phase == WorkoutPhase.WORK) config.workDurationMs - elapsed
                     else config.restDurationMs - elapsed
                 }
                 else -> 0L
             }
        }
        lastPauseTimestamp = getMonotonicTime()
    }


    private fun getMonotonicTime(): Long = System.nanoTime() / 1_000_000L

    private fun getTickRateMs(): Long {
        return when (_currentMode.value) {
            TimerMode.METRONOME -> 10L
            TimerMode.STOPWATCH -> 30L
            else -> 100L
        }
    }

    @Synchronized
    fun setMode(mode: TimerMode) {
        if (_timerState.value != TimerState.IDLE) return
        _currentMode.value = mode
        resetEngineState()
    }

    @Synchronized
    fun updateConfig(newConfig: WorkoutConfig) {
        if (_timerState.value != TimerState.IDLE) {
            // Allow dynamic BPM changes while running
            if (newConfig.bpm != config.bpm) {
                config = config.copy(bpm = newConfig.bpm)
            }
            return
        }
        config = newConfig
        resetEngineState()
    }

    private fun resetEngineState() {
        _currentRound.value = if (isMultiRoundMode()) 1 else 0
        _currentPhase.value = if (isMultiRoundMode()) WorkoutPhase.IDLE else WorkoutPhase.IDLE
        
        _elapsedTime.value = when (_currentMode.value) {
            TimerMode.TIMER -> config.timerDurationMs
            TimerMode.INTERVALS, TimerMode.TABATA, TimerMode.EMOM -> config.workDurationMs
            TimerMode.METRONOME -> config.bpm.toLong()
            else -> 0L
        }
    }

    @Synchronized
    fun start() {
        if (_timerState.value == TimerState.RUNNING) return
        
        val nowWall = System.currentTimeMillis()
        val nowMono = getMonotonicTime()
        if (_timerState.value == TimerState.IDLE) {
            sessionStartTime = nowWall
            sessionStartMono = nowMono
            _events.clear()
            _events.add(SessionEvent("SESSION_STARTED", nowWall))
            startTime = nowMono
            activeDuration = 0
            pausedDuration = 0
            lastBeatCount = -1L
            lastAlertedSecond = -1
            
            if (_currentMode.value == TimerMode.METRONOME) {
                lastMetronomeTickTime = nowMono
                alertCallback?.onMetronomeTick()
            } else {
                lastMetronomeTickTime = 0L
            }
            
            if (isMultiRoundMode()) {
                _currentRound.value = 1
                _currentPhase.value = WorkoutPhase.WORK
                _events.add(SessionEvent("ROUND_STARTED", nowWall, "Round 1"))
                _events.add(SessionEvent("INTERVAL_STARTED", nowWall, "Work"))
                alertCallback?.onPhaseStarted()
            }
        } else if (_timerState.value == TimerState.PAUSED) {
            _events.add(SessionEvent("RESUME", nowWall))
            pausedDuration += (nowMono - lastPauseTimestamp)
            startTime = nowMono - pausedTimeAtStart
            
            if (_currentMode.value == TimerMode.METRONOME) {
                lastMetronomeTickTime = nowMono
                alertCallback?.onMetronomeTick()
            } else {
                lastMetronomeTickTime = 0L
            }
        }
        
        _timerState.value = TimerState.RUNNING
        
        job = scope.launch(Dispatchers.Default) {
            val tickRateMs = getTickRateMs()
            var nextTickTime = getMonotonicTime()
            
            while (isActive) {
                val currentNowMono = getMonotonicTime()
                val currentNowWall = System.currentTimeMillis()
                val elapsedSinceStart = currentNowMono - startTime
                
                when (_currentMode.value) {
                    TimerMode.STOPWATCH -> {
                        _elapsedTime.value = elapsedSinceStart
                    }
                    TimerMode.TIMER -> {
                        val remaining = config.timerDurationMs - elapsedSinceStart
                        if (remaining <= 0) {
                            _elapsedTime.value = 0
                            _events.add(SessionEvent("TIMER_COMPLETED", currentNowWall))
                            alertCallback?.onWorkoutCompleted()
                            withContext(Dispatchers.Main) { pause() }
                        } else {
                            _elapsedTime.value = remaining
                            
                            // Deterministic Alert Logic for Timer
                            val currentRemainingSecond = (remaining / 1000).toInt()
                            if (remaining in 1..3000 && currentRemainingSecond != lastAlertedSecond) {
                                lastAlertedSecond = currentRemainingSecond
                                alertCallback?.onPhaseImminent()
                            }
                        }
                    }
                    TimerMode.INTERVALS, TimerMode.TABATA, TimerMode.EMOM -> {
                        handleMultiPhaseWorkout(elapsedSinceStart, currentNowMono, currentNowWall)
                    }
                    TimerMode.METRONOME -> {
                        _elapsedTime.value = elapsedSinceStart
                        val beatIntervalMs = 60000L / config.bpm
                        if (lastMetronomeTickTime == 0L) {
                            lastMetronomeTickTime = currentNowMono
                            alertCallback?.onMetronomeTick()
                        } else {
                            val timeSinceLastTick = currentNowMono - lastMetronomeTickTime
                            if (timeSinceLastTick >= beatIntervalMs) {
                                if (timeSinceLastTick < beatIntervalMs + 50) {
                                    lastMetronomeTickTime += beatIntervalMs
                                } else {
                                    lastMetronomeTickTime = currentNowMono
                                }
                                alertCallback?.onMetronomeTick()
                            }
                        }
                    }
                }
                
                nextTickTime += tickRateMs
                val sleepTime = nextTickTime - getMonotonicTime()
                if (sleepTime > 0) delay(sleepTime) else yield()
            }
        }
    }

    private fun handleMultiPhaseWorkout(elapsedSincePhaseStart: Long, nowMono: Long, nowWall: Long) {
        val targetDuration = if (_currentPhase.value == WorkoutPhase.WORK) config.workDurationMs else config.restDurationMs
        val remaining = targetDuration - elapsedSincePhaseStart
        
        // Deterministic Alert Logic
        val currentRemainingSecond = (remaining / 1000).toInt()
        if (remaining in 1..3000 && currentRemainingSecond != lastAlertedSecond) {
            lastAlertedSecond = currentRemainingSecond
            alertCallback?.onPhaseImminent()
        }

        if (remaining <= 0) {
            lastAlertedSecond = -1 // Reset for next phase
            if (_currentPhase.value == WorkoutPhase.WORK) {
                _events.add(SessionEvent("INTERVAL_COMPLETED", nowWall, "Work"))
                if (config.restDurationMs > 0) {
                    // Switch to REST
                    _currentPhase.value = WorkoutPhase.REST
                    _events.add(SessionEvent("INTERVAL_STARTED", nowWall, "Rest"))
                    startTime = nowMono
                    _elapsedTime.value = config.restDurationMs
                    alertCallback?.onPhaseStarted()
                } else {
                    nextRound(nowMono, nowWall)
                }
            } else {
                // REST is finished
                _events.add(SessionEvent("INTERVAL_COMPLETED", nowWall, "Rest"))
                nextRound(nowMono, nowWall)
            }
        } else {
            _elapsedTime.value = remaining
        }
    }

    private fun nextRound(nowMono: Long, nowWall: Long) {
        _events.add(SessionEvent("ROUND_COMPLETED", nowWall, "Round ${_currentRound.value}"))
        if (_currentRound.value < config.totalRounds) {
            _currentRound.value++
            _currentPhase.value = WorkoutPhase.WORK
            _events.add(SessionEvent("ROUND_STARTED", nowWall, "Round ${_currentRound.value}"))
            _events.add(SessionEvent("INTERVAL_STARTED", nowWall, "Work"))
            startTime = nowMono
            _elapsedTime.value = config.workDurationMs
            alertCallback?.onPhaseStarted()
        } else {
            // Workout finished
            _elapsedTime.value = 0
            alertCallback?.onWorkoutCompleted()
            endSession()
        }
    }

    @Synchronized
    fun pause() {
        if (_timerState.value != TimerState.RUNNING) return
        val nowWall = System.currentTimeMillis()
        val nowMono = getMonotonicTime()
        job?.cancel()
        
        // In countdown modes, pausedTimeAtStart should store elapsed time in the phase
        pausedTimeAtStart = nowMono - startTime
        
        lastPauseTimestamp = nowMono
        _events.add(SessionEvent("PAUSE", nowWall))
        _timerState.value = TimerState.PAUSED
    }

    @Synchronized
    fun lap() {
        if (_timerState.value == TimerState.RUNNING && _currentMode.value == TimerMode.STOPWATCH) {
            val nowWall = System.currentTimeMillis()
            _events.add(SessionEvent("LAP", nowWall, "Time: ${formatTime(_elapsedTime.value)}"))
        }
    }

    @Synchronized
    fun endSession(customActiveDuration: Long? = null): Long {
        val nowWall = System.currentTimeMillis()
        val nowMono = getMonotonicTime()
        if (_timerState.value == TimerState.RUNNING) {
            pause()
        }
        if (customActiveDuration != null) {
            sessionEndTime = sessionStartTime + customActiveDuration + pausedDuration
            activeDuration = customActiveDuration
            sessionEndMono = sessionStartMono + customActiveDuration + pausedDuration
        } else {
            sessionEndTime = nowWall
            sessionEndMono = nowMono
            activeDuration = (sessionEndMono - sessionStartMono) - pausedDuration
        }
        _events.add(SessionEvent("SESSION_ENDED", nowWall))
        val totalDuration = sessionEndMono - sessionStartMono
        reset()
        return totalDuration
    }

    @Synchronized
    fun endWorkPhase() {
        if (_timerState.value != TimerState.RUNNING || _currentPhase.value != WorkoutPhase.WORK) return
        val nowWall = System.currentTimeMillis()
        val nowMono = getMonotonicTime()
        _events.add(SessionEvent("WORK_DONE", nowWall, "Manual completion"))
        _events.add(SessionEvent("INTERVAL_COMPLETED", nowWall, "Work"))
        
        if (config.restDurationMs > 0 || _currentMode.value == TimerMode.EMOM) {
            // Switch to REST or remain in round if EMOM (which is Work-only but rounds on minute)
            // For EMOM, even if restDuration is 0, we can treat the remainder of the minute as rest
            _currentPhase.value = WorkoutPhase.REST
            _events.add(SessionEvent("INTERVAL_STARTED", nowWall, "Rest"))
            
            // Calculate remaining time in this 'minute' or work phase
            val elapsedInPhase = nowMono - startTime
            val targetDuration = if (_currentMode.value == TimerMode.EMOM) 60000L else config.workDurationMs
            val restAdded = if (_currentMode.value == TimerMode.EMOM) (60000L - elapsedInPhase) else config.restDurationMs
            
            startTime = nowMono - (targetDuration - restAdded) // Offset startTime to make it look like we are in rest
            _elapsedTime.value = restAdded
            alertCallback?.onPhaseStarted()
        } else {
            nextRound(nowMono, nowWall)
        }
    }

    @Synchronized
    private fun reset() {
        job?.cancel()
        job = null
        _timerState.value = TimerState.IDLE
        resetEngineState()
    }

    private fun isMultiRoundMode(): Boolean = _currentMode.value in listOf(TimerMode.INTERVALS, TimerMode.EMOM, TimerMode.TABATA)

    fun formatTime(ms: Long): String {
        val hours = TimeUnit.MILLISECONDS.toHours(ms)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(ms) % 60
        val seconds = TimeUnit.MILLISECONDS.toSeconds(ms) % 60
        val centiseconds = (ms % 1000) / 10
        return if (hours > 0) {
            String.format("%02d:%02d:%02d.%02d", hours, minutes, seconds, centiseconds)
        } else {
            String.format("%02d:%02d.%02d", minutes, seconds, centiseconds)
        }
    }
}
