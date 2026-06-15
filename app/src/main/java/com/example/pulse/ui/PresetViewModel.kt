package com.example.pulse.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pulse.data.PresetEntity
import com.example.pulse.data.PresetRepository
import com.example.pulse.data.PulseDatabase
import com.example.pulse.engine.TimerMode
import com.example.pulse.engine.WorkoutConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PresetViewModel(context: Context) : ViewModel() {
    private val database = PulseDatabase.getDatabase(context.applicationContext)
    private val repository = PresetRepository(database.presetDao())

    val presets: StateFlow<List<PresetEntity>> = repository.allPresets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    init {
        viewModelScope.launch(Dispatchers.IO) {
            repository.populateStartersIfEmpty()
        }
    }

    fun savePreset(name: String, mode: TimerMode, config: WorkoutConfig, isFavorite: Boolean = false) {
        viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val preset = PresetEntity(
                name = name,
                mode = mode,
                dateCreated = now,
                lastUsed = now,
                isFavorite = isFavorite,
                workDurationMs = config.workDurationMs,
                restDurationMs = config.restDurationMs,
                totalRounds = config.totalRounds,
                timerDurationMs = config.timerDurationMs,
                bpm = config.bpm,
                soundProfile = "sports_watch"
            )
            repository.insertPreset(preset)
        }
    }

    fun toggleFavorite(preset: PresetEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updatePreset(preset.copy(isFavorite = !preset.isFavorite))
        }
    }

    fun updatePresetName(preset: PresetEntity, newName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updatePreset(preset.copy(name = newName))
        }
    }

    fun updatePresetConfig(preset: PresetEntity, config: WorkoutConfig) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updatePreset(
                preset.copy(
                    workDurationMs = config.workDurationMs,
                    restDurationMs = config.restDurationMs,
                    totalRounds = config.totalRounds,
                    timerDurationMs = config.timerDurationMs,
                    bpm = config.bpm
                )
            )
        }
    }

    fun deletePreset(preset: PresetEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.deletePreset(preset)
        }
    }

    fun duplicatePreset(preset: PresetEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val duplicate = preset.copy(
                id = 0, // Generate new key
                name = "${preset.name} (Copy)",
                dateCreated = now,
                lastUsed = now
            )
            repository.insertPreset(duplicate)
        }
    }

    fun recordPresetUsed(preset: PresetEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            repository.updatePreset(preset.copy(lastUsed = System.currentTimeMillis()))
        }
    }
}
