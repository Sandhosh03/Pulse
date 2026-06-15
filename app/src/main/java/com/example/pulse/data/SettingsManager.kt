package com.example.pulse.data

import android.content.Context
import android.content.SharedPreferences

class SettingsManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("pulse_settings", Context.MODE_PRIVATE)

    var isAudioEnabled: Boolean
        get() = prefs.getBoolean("audio_enabled", true)
        set(value) = prefs.edit().putBoolean("audio_enabled", value).apply()

    var isMetronomeSoundEnabled: Boolean
        get() = prefs.getBoolean("metronome_sound_enabled", true)
        set(value) = prefs.edit().putBoolean("metronome_sound_enabled", value).apply()

    var isKeepScreenOnEnabled: Boolean
        get() = prefs.getBoolean("keep_screen_on", true)
        set(value) = prefs.edit().putBoolean("keep_screen_on", value).apply()

    var selectedMetronomeSound: String
        get() = prefs.getString("selected_metronome_sound", "sports_watch") ?: "sports_watch"
        set(value) = prefs.edit().putString("selected_metronome_sound", value).apply()

    var selectedWorkoutAlertSound: String
        get() = prefs.getString("selected_workout_alert_sound", "sports_watch") ?: "sports_watch"
        set(value) = prefs.edit().putString("selected_workout_alert_sound", value).apply()

    var isCountdownEnabled: Boolean
        get() = prefs.getBoolean("countdown_enabled", true)
        set(value) = prefs.edit().putBoolean("countdown_enabled", value).apply()

    var isMetronomeCountdownEnabled: Boolean
        get() = prefs.getBoolean("metronome_countdown_enabled", false)
        set(value) = prefs.edit().putBoolean("metronome_countdown_enabled", value).apply()

    var countdownDuration: Int
        get() = prefs.getInt("countdown_duration", 3)
        set(value) = prefs.edit().putInt("countdown_duration", value).apply()

    var themeMode: String
        get() = prefs.getString("theme_mode", "PULSE_DARK") ?: "PULSE_DARK"
        set(value) = prefs.edit().putString("theme_mode", value).apply()

    var currentStreak: Int
        get() = prefs.getInt("current_streak", 0)
        set(value) = prefs.edit().putInt("current_streak", value).apply()

    var longestStreak: Int
        get() = prefs.getInt("longest_streak", 0)
        set(value) = prefs.edit().putInt("longest_streak", value).apply()

    var lastWorkoutDate: Long
        get() = prefs.getLong("last_workout_date", 0L)
        set(value) = prefs.edit().putLong("last_workout_date", value).apply()

    var autoSaveSessions: Boolean
        get() = prefs.getBoolean("auto_save_sessions", true)
        set(value) = prefs.edit().putBoolean("auto_save_sessions", value).apply()

    var lastBackupDate: Long
        get() = prefs.getLong("last_backup_date", 0L)
        set(value) = prefs.edit().putLong("last_backup_date", value).apply()

    var isFirstRun: Boolean
        get() = prefs.getBoolean("is_first_run", true)
        set(value) = prefs.edit().putBoolean("is_first_run", value).apply()
}
