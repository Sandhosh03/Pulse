package com.example.pulse.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.pulse.engine.TimerMode
import com.example.pulse.engine.WorkoutPhase

@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val mode: TimerMode,
    val startTime: Long,
    val endTime: Long,
    val totalDuration: Long,
    val activeDuration: Long,
    val pausedDuration: Long,
    val completionStatus: String = "COMPLETED",
    val notes: String? = null,
    val tags: String? = null
)

@Entity(tableName = "records")
data class RecordEntity(
    @PrimaryKey val recordKey: String,
    val recordValue: Double,
    val displayValue: String,
    val dateAchieved: Long,
    val sessionId: Long
)

@Entity(tableName = "session_recovery")
data class SessionRecoveryEntity(
    @PrimaryKey val id: Int = 1,
    val mode: TimerMode,
    val phase: WorkoutPhase,
    val round: Int,
    val elapsedTime: Long,
    val sessionStartTime: Long,
    val activeDuration: Long,
    val pausedDuration: Long,
    val workDurationMs: Long,
    val restDurationMs: Long,
    val totalRounds: Int,
    val timerDurationMs: Long,
    val bpm: Int,
    val timestamp: Long
)

@Entity(tableName = "session_events")
data class SessionEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sessionId: Long,
    val eventType: String,
    val timestamp: Long,
    val metadata: String? = null
)

@Entity(tableName = "presets")
data class PresetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val mode: TimerMode,
    val dateCreated: Long,
    val lastUsed: Long,
    val isFavorite: Boolean = false,
    val isStarter: Boolean = false,
    
    // Config fields
    val workDurationMs: Long = 0,
    val restDurationMs: Long = 0,
    val totalRounds: Int = 1,
    val timerDurationMs: Long = 0,
    val bpm: Int = 180,
    val soundProfile: String? = null
)
