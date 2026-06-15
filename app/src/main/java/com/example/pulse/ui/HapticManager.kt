package com.example.pulse.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "pulse_haptics")

class HapticManager(private val context: Context) {
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
        vibratorManager?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    companion object {
        val HAPTIC_PROFILE_KEY = stringPreferencesKey("haptic_profile")
        val METRONOME_VIBRATION_KEY = booleanPreferencesKey("metronome_vibration")
        
        @Volatile
        private var INSTANCE: HapticManager? = null
        
        fun getInstance(context: Context): HapticManager {
            return INSTANCE ?: synchronized(this) {
                val instance = HapticManager(context.applicationContext)
                INSTANCE = instance
                instance
            }
        }
    }

    @Volatile
    var currentProfile: String = "Medium"
        private set

    @Volatile
    var isMetronomeVibrationEnabled: Boolean = false
        private set

    val hapticProfileFlow: Flow<String> = context.dataStore.data.map { it[HAPTIC_PROFILE_KEY] ?: "Medium" }
    val metronomeVibrationFlow: Flow<Boolean> = context.dataStore.data.map { it[METRONOME_VIBRATION_KEY] ?: false }

    init {
        // Collect the settings in a background scope to keep the volatile variables fresh
        CoroutineScope(Dispatchers.IO).launch {
            context.dataStore.data.collect { preferences ->
                currentProfile = preferences[HAPTIC_PROFILE_KEY] ?: "Medium"
                isMetronomeVibrationEnabled = preferences[METRONOME_VIBRATION_KEY] ?: false
            }
        }
    }

    fun setHapticProfile(profile: String) {
        CoroutineScope(Dispatchers.IO).launch {
            context.dataStore.edit { preferences ->
                preferences[HAPTIC_PROFILE_KEY] = profile
            }
        }
        currentProfile = profile
    }

    fun setMetronomeVibration(enabled: Boolean) {
        CoroutineScope(Dispatchers.IO).launch {
            context.dataStore.edit { preferences ->
                preferences[METRONOME_VIBRATION_KEY] = enabled
            }
        }
        isMetronomeVibrationEnabled = enabled
    }

    fun triggerVibration(durationMs: Long, amplitude: Int = VibrationEffect.DEFAULT_AMPLITUDE) {
        if (currentProfile == "Off") return
        if (vibrator == null || !vibrator.hasVibrator()) return
        
        try {
            val adjustedAmplitude = when (currentProfile) {
                "Light" -> (amplitude * 0.4f).toInt().coerceIn(1, 255)
                "Medium" -> amplitude
                "Strong" -> 255
                else -> amplitude
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(durationMs, adjustedAmplitude))
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(durationMs)
            }
        } catch (e: Exception) {
            // Safe fallback on unsupported devices
        }
    }

    fun playCountdownTick() {
        // Light vibration on 3, 2, 1
        triggerVibration(60L, 100)
    }

    fun playCountdownGo() {
        // Strong vibration on GO
        triggerVibration(600L, 255)
    }

    fun playPhaseTransition() {
        val duration = when (currentProfile) {
            "Light" -> 100L
            "Medium" -> 250L
            "Strong" -> 500L
            else -> 0L
        }
        if (duration > 0) {
            triggerVibration(duration, VibrationEffect.DEFAULT_AMPLITUDE)
        }
    }

    fun playCompletion() {
        val duration = when (currentProfile) {
            "Light" -> 400L
            "Medium" -> 800L
            "Strong" -> 1500L
            else -> 0L
        }
        if (duration > 0) {
            triggerVibration(duration, VibrationEffect.DEFAULT_AMPLITUDE)
        }
    }

    fun playMetronomeTick() {
        if (!isMetronomeVibrationEnabled) return
        val duration = when (currentProfile) {
            "Light" -> 10L
            "Medium" -> 20L
            "Strong" -> 35L
            else -> 0L
        }
        if (duration > 0) {
            triggerVibration(duration, 80)
        }
    }
    
    fun playPreview() {
        // Triggers sample vibration based on current profile
        when (currentProfile) {
            "Light" -> triggerVibration(80L, 100)
            "Medium" -> triggerVibration(200L, 180)
            "Strong" -> triggerVibration(400L, 255)
            else -> {}
        }
    }
}
