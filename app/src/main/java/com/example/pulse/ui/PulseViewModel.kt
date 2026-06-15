package com.example.pulse.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pulse.engine.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

data class WeatherState(
    val temperature: String = "28°C",
    val condition: String = "Sunny",
    val iconRes: String = "sunny"
)

class PulseViewModel(
    private val sessionEngine: SessionEngine
) : ViewModel() {

    val elapsedTime = sessionEngine.elapsedTime
    val timerState = sessionEngine.timerState
    val currentMode = sessionEngine.currentMode
    val currentPhase = sessionEngine.currentPhase
    val currentRound = sessionEngine.currentRound

    private val _currentTime = MutableStateFlow("")
    val currentTime: StateFlow<String> = _currentTime.asStateFlow()

    private val _greeting = MutableStateFlow("")
    val greeting: StateFlow<String> = _greeting.asStateFlow()

    private val _weather = MutableStateFlow(WeatherState())
    val weather: StateFlow<WeatherState> = _weather.asStateFlow()

    private val _bpm = MutableStateFlow(sessionEngine.getWorkoutConfig().bpm)
    val bpm: StateFlow<Int> = _bpm.asStateFlow()

    private val _recoverableSession = MutableStateFlow<com.example.pulse.data.SessionRecoveryEntity?>(null)
    val recoverableSession: StateFlow<com.example.pulse.data.SessionRecoveryEntity?> = _recoverableSession.asStateFlow()

    init {
        updateTimeAndGreeting()
        viewModelScope.launch {
            while (true) {
                updateTimeAndGreeting()
                delay(1000)
            }
        }
        checkForRecoverableSession()
    }

    private fun checkForRecoverableSession() {
        viewModelScope.launch {
            _recoverableSession.value = sessionEngine.getRecoverableSession()
        }
    }

    fun restoreSession() {
        viewModelScope.launch {
            recoverableSession.value?.let {
                sessionEngine.restoreSession(it)
                _recoverableSession.value = null
            }
        }
    }

    fun discardRecoverableSession() {
        viewModelScope.launch {
            sessionEngine.discardRecoverableSession()
            _recoverableSession.value = null
        }
    }

    private fun updateTimeAndGreeting() {
        val calendar = Calendar.getInstance()
        val hour = calendar.get(Calendar.HOUR_OF_DAY)
        
        _currentTime.value = SimpleDateFormat("HH:mm", Locale.getDefault()).format(calendar.time)
        
        _greeting.value = when (hour) {
            in 5..11 -> "Good Morning"
            in 12..16 -> "Good Afternoon"
            in 17..21 -> "Good Evening"
            else -> "Good Night"
        }
    }

    fun start() = sessionEngine.start()
    fun pause() = sessionEngine.pause()
    fun resume() = sessionEngine.resume()
    fun lap() = sessionEngine.lap()
    fun endWorkPhase() = sessionEngine.endWorkPhase()
    fun endSession(customActiveDuration: Long? = null) = sessionEngine.endSession(customActiveDuration)
    
    fun setMode(mode: TimerMode) {
        sessionEngine.setMode(mode)
        if (mode == TimerMode.METRONOME) {
            _bpm.value = sessionEngine.getWorkoutConfig().bpm
        }
    }
    
    fun updateBpm(newBpm: Int) {
        val bounded = newBpm.coerceIn(40, 300)
        _bpm.value = bounded
        sessionEngine.updateBpm(bounded)
    }

    fun incrementBpm() {
        updateBpm(_bpm.value + 1)
    }

    fun decrementBpm() {
        updateBpm(_bpm.value - 1)
    }

    fun updateConfig(config: WorkoutConfig) {
        sessionEngine.updateConfig(config)
        if (currentMode.value == TimerMode.METRONOME) {
            _bpm.value = config.bpm
        }
    }

    fun formatTime(ms: Long) = sessionEngine.formatTime(ms)
    fun getWorkoutConfig() = sessionEngine.getWorkoutConfig()
}
