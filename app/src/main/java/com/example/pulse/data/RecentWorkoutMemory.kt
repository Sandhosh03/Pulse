package com.example.pulse.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.example.pulse.engine.TimerMode
import com.example.pulse.engine.WorkoutConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

val Context.recentWorkoutDataStore: DataStore<Preferences> by preferencesDataStore(name = "recent_workout_memory")

class RecentWorkoutMemory(private val context: Context) {
    companion object {
        @Volatile
        private var INSTANCE: RecentWorkoutMemory? = null

        fun getInstance(context: Context): RecentWorkoutMemory {
            return INSTANCE ?: synchronized(this) {
                val instance = RecentWorkoutMemory(context.applicationContext)
                INSTANCE = instance
                instance
            }
        }
        
        // Keys
        private val TIMER_DURATION = longPreferencesKey("timer_duration")
        
        private val INTERVALS_WORK = longPreferencesKey("intervals_work")
        private val INTERVALS_REST = longPreferencesKey("intervals_rest")
        private val INTERVALS_ROUNDS = intPreferencesKey("intervals_rounds")
        
        private val EMOM_WORK = longPreferencesKey("emom_work")
        private val EMOM_ROUNDS = intPreferencesKey("emom_rounds")
        
        private val TABATA_WORK = longPreferencesKey("tabata_work")
        private val TABATA_REST = longPreferencesKey("tabata_rest")
        private val TABATA_ROUNDS = intPreferencesKey("tabata_rounds")
        
        private val METRONOME_BPM = intPreferencesKey("metronome_bpm")
    }

    // Cache of last used configs
    @Volatile
    var lastTimerDuration: Long = 5 * 60000L
        private set

    @Volatile
    var lastIntervalsWork: Long = 60000L
        private set
    @Volatile
    var lastIntervalsRest: Long = 30000L
        private set
    @Volatile
    var lastIntervalsRounds: Int = 10
        private set

    @Volatile
    var lastEmomWork: Long = 60000L
        private set
    @Volatile
    var lastEmomRounds: Int = 10
        private set

    @Volatile
    var lastTabataWork: Long = 20000L
        private set
    @Volatile
    var lastTabataRest: Long = 10000L
        private set
    @Volatile
    var lastTabataRounds: Int = 8
        private set

    @Volatile
    var lastMetronomeBpm: Int = 180
        private set

    init {
        try {
            runBlocking(Dispatchers.IO) {
                val prefs = context.recentWorkoutDataStore.data.first()
                lastTimerDuration = prefs[TIMER_DURATION] ?: (5 * 60000L)
                
                lastIntervalsWork = prefs[INTERVALS_WORK] ?: 60000L
                lastIntervalsRest = prefs[INTERVALS_REST] ?: 30000L
                lastIntervalsRounds = prefs[INTERVALS_ROUNDS] ?: 10
                
                lastEmomWork = prefs[EMOM_WORK] ?: 60000L
                lastEmomRounds = prefs[EMOM_ROUNDS] ?: 10
                
                lastTabataWork = prefs[TABATA_WORK] ?: 20000L
                lastTabataRest = prefs[TABATA_REST] ?: 10000L
                lastTabataRounds = prefs[TABATA_ROUNDS] ?: 8
                
                lastMetronomeBpm = prefs[METRONOME_BPM] ?: 180
            }
        } catch (e: Exception) {
            // Fallback
        }
        
        // Keep updated
        CoroutineScope(Dispatchers.IO).launch {
            context.recentWorkoutDataStore.data.collect { prefs ->
                lastTimerDuration = prefs[TIMER_DURATION] ?: (5 * 60000L)
                
                lastIntervalsWork = prefs[INTERVALS_WORK] ?: 60000L
                lastIntervalsRest = prefs[INTERVALS_REST] ?: 30000L
                lastIntervalsRounds = prefs[INTERVALS_ROUNDS] ?: 10
                
                lastEmomWork = prefs[EMOM_WORK] ?: 60000L
                lastEmomRounds = prefs[EMOM_ROUNDS] ?: 10
                
                lastTabataWork = prefs[TABATA_WORK] ?: 20000L
                lastTabataRest = prefs[TABATA_REST] ?: 10000L
                lastTabataRounds = prefs[TABATA_ROUNDS] ?: 8
                
                lastMetronomeBpm = prefs[METRONOME_BPM] ?: 180
            }
        }
    }

    fun saveConfig(mode: TimerMode, config: WorkoutConfig) {
        CoroutineScope(Dispatchers.IO).launch {
            context.recentWorkoutDataStore.edit { prefs ->
                when (mode) {
                    TimerMode.TIMER -> {
                        prefs[TIMER_DURATION] = config.timerDurationMs
                        lastTimerDuration = config.timerDurationMs
                    }
                    TimerMode.INTERVALS -> {
                        prefs[INTERVALS_WORK] = config.workDurationMs
                        prefs[INTERVALS_REST] = config.restDurationMs
                        prefs[INTERVALS_ROUNDS] = config.totalRounds
                        lastIntervalsWork = config.workDurationMs
                        lastIntervalsRest = config.restDurationMs
                        lastIntervalsRounds = config.totalRounds
                    }
                    TimerMode.EMOM -> {
                        prefs[EMOM_WORK] = config.workDurationMs
                        prefs[EMOM_ROUNDS] = config.totalRounds
                        lastEmomWork = config.workDurationMs
                        lastEmomRounds = config.totalRounds
                    }
                    TimerMode.TABATA -> {
                        prefs[TABATA_WORK] = config.workDurationMs
                        prefs[TABATA_REST] = config.restDurationMs
                        prefs[TABATA_ROUNDS] = config.totalRounds
                        lastTabataWork = config.workDurationMs
                        lastTabataRest = config.restDurationMs
                        lastTabataRounds = config.totalRounds
                    }
                    TimerMode.METRONOME -> {
                        prefs[METRONOME_BPM] = config.bpm
                        lastMetronomeBpm = config.bpm
                    }
                    else -> {}
                }
            }
        }
    }

    fun getConfigForMode(mode: TimerMode): WorkoutConfig {
        return when (mode) {
            TimerMode.TIMER -> WorkoutConfig(timerDurationMs = lastTimerDuration)
            TimerMode.INTERVALS -> WorkoutConfig(workDurationMs = lastIntervalsWork, restDurationMs = lastIntervalsRest, totalRounds = lastIntervalsRounds)
            TimerMode.EMOM -> WorkoutConfig(workDurationMs = lastEmomWork, restDurationMs = 0L, totalRounds = lastEmomRounds)
            TimerMode.TABATA -> WorkoutConfig(workDurationMs = lastTabataWork, restDurationMs = lastTabataRest, totalRounds = lastTabataRounds)
            TimerMode.METRONOME -> WorkoutConfig(bpm = lastMetronomeBpm)
            else -> WorkoutConfig()
        }
    }
}
