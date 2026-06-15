package com.example.pulse.data

import com.example.pulse.engine.TimerMode
import kotlinx.coroutines.flow.Flow

class PresetRepository(private val presetDao: PresetDao) {

    val allPresets: Flow<List<PresetEntity>> = presetDao.getAllPresetsFlow()

    suspend fun getPresetById(id: Long): PresetEntity? = presetDao.getPresetById(id)

    suspend fun insertPreset(preset: PresetEntity): Long = presetDao.insertPreset(preset)

    suspend fun updatePreset(preset: PresetEntity) = presetDao.updatePreset(preset)

    suspend fun deletePreset(preset: PresetEntity) = presetDao.deletePreset(preset)

    suspend fun populateStartersIfEmpty() {
        val currentList = presetDao.getAllPresetsOnce()
        if (currentList.isEmpty()) {
            val now = System.currentTimeMillis()
            val starters = listOf(
                // Intervals
                PresetEntity(
                    name = "30s Run / 30s Rest",
                    mode = TimerMode.INTERVALS,
                    dateCreated = now,
                    lastUsed = now,
                    isStarter = true,
                    workDurationMs = 30000,
                    restDurationMs = 30000,
                    totalRounds = 10
                ),
                PresetEntity(
                    name = "1min Run / 1min Rest",
                    mode = TimerMode.INTERVALS,
                    dateCreated = now,
                    lastUsed = now,
                    isStarter = true,
                    workDurationMs = 60000,
                    restDurationMs = 60000,
                    totalRounds = 10
                ),
                PresetEntity(
                    name = "2min Run / 1min Rest",
                    mode = TimerMode.INTERVALS,
                    dateCreated = now,
                    lastUsed = now,
                    isStarter = true,
                    workDurationMs = 120000,
                    restDurationMs = 60000,
                    totalRounds = 8
                ),
                // EMOM
                PresetEntity(
                    name = "EMOM 10",
                    mode = TimerMode.EMOM,
                    dateCreated = now,
                    lastUsed = now,
                    isStarter = true,
                    workDurationMs = 60000,
                    restDurationMs = 0,
                    totalRounds = 10
                ),
                PresetEntity(
                    name = "EMOM 20",
                    mode = TimerMode.EMOM,
                    dateCreated = now,
                    lastUsed = now,
                    isStarter = true,
                    workDurationMs = 60000,
                    restDurationMs = 0,
                    totalRounds = 20
                ),
                // Tabata
                PresetEntity(
                    name = "Tabata Classic",
                    mode = TimerMode.TABATA,
                    dateCreated = now,
                    lastUsed = now,
                    isStarter = true,
                    workDurationMs = 20000,
                    restDurationMs = 10000,
                    totalRounds = 8
                ),
                PresetEntity(
                    name = "Tabata Extended",
                    mode = TimerMode.TABATA,
                    dateCreated = now,
                    lastUsed = now,
                    isStarter = true,
                    workDurationMs = 20000,
                    restDurationMs = 10000,
                    totalRounds = 16
                ),
                // Metronome
                PresetEntity(
                    name = "160 SPM",
                    mode = TimerMode.METRONOME,
                    dateCreated = now,
                    lastUsed = now,
                    isStarter = true,
                    bpm = 160,
                    soundProfile = "sports_watch"
                ),
                PresetEntity(
                    name = "170 SPM",
                    mode = TimerMode.METRONOME,
                    dateCreated = now,
                    lastUsed = now,
                    isStarter = true,
                    bpm = 170,
                    soundProfile = "sports_watch"
                ),
                PresetEntity(
                    name = "180 SPM",
                    mode = TimerMode.METRONOME,
                    dateCreated = now,
                    lastUsed = now,
                    isStarter = true,
                    bpm = 180,
                    soundProfile = "sports_watch"
                ),
                PresetEntity(
                    name = "190 SPM",
                    mode = TimerMode.METRONOME,
                    dateCreated = now,
                    lastUsed = now,
                    isStarter = true,
                    bpm = 190,
                    soundProfile = "sports_watch"
                )
            )
            starters.forEach { presetDao.insertPreset(it) }
        }
    }
}
