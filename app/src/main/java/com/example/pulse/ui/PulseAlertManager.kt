package com.example.pulse.ui

import android.content.Context
import android.content.SharedPreferences
import android.media.AudioAttributes
import android.media.SoundPool
import com.example.pulse.R
import com.example.pulse.data.SettingsManager
import com.example.pulse.engine.AlertCallback

class PulseAlertManager(context: Context) : AlertCallback, SharedPreferences.OnSharedPreferenceChangeListener {
    private val settingsManager = SettingsManager(context)
    private val prefs: SharedPreferences = context.getSharedPreferences("pulse_settings", Context.MODE_PRIVATE)
    private val hapticManager = HapticManager.getInstance(context)

    @Volatile
    private var isAudioEnabledCached = settingsManager.isAudioEnabled

    @Volatile
    private var isMetronomeSoundEnabledCached = settingsManager.isMetronomeSoundEnabled

    @Volatile
    private var selectedMetronomeSoundCached = settingsManager.selectedMetronomeSound

    @Volatile
    private var selectedWorkoutAlertSoundCached = settingsManager.selectedWorkoutAlertSound

    init {
        prefs.registerOnSharedPreferenceChangeListener(this)
    }

    override fun onSharedPreferenceChanged(sharedPreferences: SharedPreferences?, key: String?) {
        when (key) {
            "audio_enabled" -> isAudioEnabledCached = settingsManager.isAudioEnabled
            "metronome_sound_enabled" -> isMetronomeSoundEnabledCached = settingsManager.isMetronomeSoundEnabled
            "selected_metronome_sound" -> selectedMetronomeSoundCached = settingsManager.selectedMetronomeSound
            "selected_workout_alert_sound" -> selectedWorkoutAlertSoundCached = settingsManager.selectedWorkoutAlertSound
        }
    }

    companion object {
        private var sharedPool: SoundPool? = null
        private val sharedMap = HashMap<String, Int>()
        private var referenceCount = 0

        @Synchronized
        private fun acquirePool(context: Context): Pair<SoundPool, Map<String, Int>> {
            if (sharedPool == null) {
                val audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()

                sharedPool = SoundPool.Builder()
                    .setMaxStreams(8)
                    .setAudioAttributes(audioAttributes)
                    .build()

                val appContext = context.applicationContext
                sharedMap["sports_watch"] = sharedPool!!.load(appContext, R.raw.pulse_sports_watch, 1)
                sharedMap["woodblock"] = sharedPool!!.load(appContext, R.raw.pulse_woodblock, 1)
                sharedMap["digital_blip"] = sharedPool!!.load(appContext, R.raw.pulse_digital_blip, 1)
                sharedMap["heartbeat"] = sharedPool!!.load(appContext, R.raw.pulse_heartbeat, 1)
                sharedMap["sound1"] = sharedPool!!.load(appContext, R.raw.pulse_sound1, 1)
            }
            referenceCount++
            return Pair(sharedPool!!, sharedMap)
        }

        @Synchronized
        private fun releasePool() {
            referenceCount--
            if (referenceCount <= 0) {
                sharedPool?.release()
                sharedPool = null
                sharedMap.clear()
                referenceCount = 0
            }
        }
    }

    private val poolData = acquirePool(context)
    private val soundPool = poolData.first
    private val soundMap = poolData.second

    private fun playSound(soundKey: String) {
        val soundId = soundMap[soundKey]
        if (soundId != null && soundId != 0) {
            soundPool.play(soundId, 1f, 1f, 1, 0, 1f)
        }
    }

    fun playPreview(soundKey: String) {
        playSound(soundKey)
    }

    fun playCountdownBeep() {
        if (isAudioEnabledCached) {
            playSound("digital_blip")
        }
    }

    fun playCountdownGo() {
        if (isAudioEnabledCached) {
            playSound("sports_watch")
        }
    }

    override fun onPhaseImminent() {
        if (isAudioEnabledCached) {
            playSound(selectedWorkoutAlertSoundCached)
        }
    }

    override fun onPhaseStarted() {
        if (isAudioEnabledCached) {
            playSound(selectedWorkoutAlertSoundCached)
        }
        hapticManager.playPhaseTransition()
    }

    override fun onWorkoutCompleted() {
        if (isAudioEnabledCached) {
            playSound(selectedWorkoutAlertSoundCached)
        }
        hapticManager.playCompletion()
    }

    override fun onMetronomeTick() {
        if (isMetronomeSoundEnabledCached) {
            playSound(selectedMetronomeSoundCached)
        }
        hapticManager.playMetronomeTick()
    }

    fun release() {
        prefs.unregisterOnSharedPreferenceChangeListener(this)
        releasePool()
    }
}
