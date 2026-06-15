package com.example.pulse.engine

import com.example.pulse.data.SessionDao
import com.example.pulse.data.SessionEntity
import com.example.pulse.data.SessionEventEntity
import com.example.pulse.ui.PulseAlertManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

import com.example.pulse.data.RecentWorkoutMemory

data class LapData(
    val lapNumber: Int,
    val durationMs: Long,
    val formattedDuration: String
)

data class WorkoutSessionReport(
    val session: SessionEntity,
    val events: List<SessionEventEntity>,
    val name: String,
    val modeName: String,
    val dateText: String,
    val startTimeFormatted: String,
    val activeTimeText: String,
    val pausedTimeText: String,
    val totalTimeText: String,
    val pausesCount: Int,
    val completedRounds: Int,
    val totalRounds: Int,
    val laps: List<LapData> = emptyList(),
    val fastestLap: String? = null,
    val slowestLap: String? = null,
    val averageLap: String? = null,
    val workDurationText: String? = null,
    val recoveryDurationText: String? = null,
    val totalWorkTimeText: String? = null,
    val totalRecoveryTimeText: String? = null,
    val timeline: List<String>,
    val notes: String? = null,
    val tags: List<String> = emptyList(),
    val recordIndicators: List<String> = emptyList()
)

class SessionEngine(
    val context: android.content.Context,
    private val sessionDao: SessionDao,
    private val recordDao: com.example.pulse.data.RecordDao,
    private val recoveryDao: com.example.pulse.data.RecoveryDao,
    private val alertCallback: AlertCallback?,
    private val scope: CoroutineScope
) {
    private val timerEngine = TimerEngine(scope, alertCallback)
    private val recentWorkoutMemory = RecentWorkoutMemory.getInstance(context)
    private val settingsManager = com.example.pulse.data.SettingsManager(context)

    val elapsedTime: StateFlow<Long> = timerEngine.elapsedTime
    val timerState: StateFlow<TimerState> = timerEngine.timerState
    val currentMode: StateFlow<TimerMode> = timerEngine.currentMode
    val currentPhase: StateFlow<WorkoutPhase> = timerEngine.currentPhase
    val currentRound: StateFlow<Int> = timerEngine.currentRound

    fun start() {
        timerEngine.start()
        saveRecoveryState()
    }
    
    fun pause() {
        timerEngine.pause()
        saveRecoveryState()
    }
    
    fun resume() {
        timerEngine.start()
        saveRecoveryState()
    }
    
    fun lap() = timerEngine.lap()
    
    fun endWorkPhase() {
        timerEngine.endWorkPhase()
        saveRecoveryState()
    }

    fun setMode(mode: TimerMode) {
        timerEngine.setMode(mode)
        val config = recentWorkoutMemory.getConfigForMode(mode)
        timerEngine.updateConfig(config)
    }

    fun updateBpm(bpm: Int) {
        val current = timerEngine.config
        val updated = current.copy(bpm = bpm.coerceIn(40, 300))
        timerEngine.updateConfig(updated)
        recentWorkoutMemory.saveConfig(currentMode.value, updated)
    }

    fun updateConfig(config: WorkoutConfig) {
        timerEngine.updateConfig(config)
        recentWorkoutMemory.saveConfig(currentMode.value, config)
    }

    fun formatTime(ms: Long): String = timerEngine.formatTime(ms)
    fun getWorkoutConfig(): WorkoutConfig = timerEngine.config

    fun endSession(customActiveDuration: Long? = null) {
        if (timerEngine.timerState.value == TimerState.IDLE) return
        scope.launch(Dispatchers.IO) {
            endSessionAsync(customActiveDuration)
        }
    }

    suspend fun endSessionAsync(customActiveDuration: Long? = null) {
        if (timerEngine.timerState.value == TimerState.IDLE) return
        val totalDuration = timerEngine.endSession(customActiveDuration)
        
        scope.launch(Dispatchers.IO) {
            recoveryDao.clearRecoveryState()
        }
        val modeName = timerEngine.currentMode.value.name.lowercase().replaceFirstChar {
            if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
        }
        val sessionName = "$modeName Session"
        
        val session = SessionEntity(
            name = sessionName,
            mode = timerEngine.currentMode.value,
            startTime = timerEngine.sessionStartTime,
            endTime = timerEngine.sessionEndTime,
            totalDuration = totalDuration,
            activeDuration = timerEngine.activeDuration,
            pausedDuration = timerEngine.pausedDuration
        )
        
        val events = timerEngine.events.map { 
            SessionEventEntity(
                sessionId = 0,
                eventType = it.type,
                timestamp = it.timestamp,
                metadata = it.metadata
            )
        }
        
        val sessionId = sessionDao.saveFullSession(session, events)
        updateRecordsAndStreaks(session, events, sessionId)
    }

    private suspend fun updateRecordsAndStreaks(session: SessionEntity, events: List<SessionEventEntity>, sessionId: Long) {
        // Update Streak
        val now = Calendar.getInstance()
        val lastWorkout = Calendar.getInstance().apply { timeInMillis = settingsManager.lastWorkoutDate }
        
        val isSameDay = now.get(Calendar.YEAR) == lastWorkout.get(Calendar.YEAR) &&
                       now.get(Calendar.DAY_OF_YEAR) == lastWorkout.get(Calendar.DAY_OF_YEAR)
        
        if (!isSameDay) {
            val yesterday = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
            val isNextDay = yesterday.get(Calendar.YEAR) == lastWorkout.get(Calendar.YEAR) &&
                            yesterday.get(Calendar.DAY_OF_YEAR) == lastWorkout.get(Calendar.DAY_OF_YEAR)
            
            if (isNextDay) {
                settingsManager.currentStreak += 1
            } else {
                settingsManager.currentStreak = 1
            }
            
            if (settingsManager.currentStreak > settingsManager.longestStreak) {
                settingsManager.longestStreak = settingsManager.currentStreak
            }
            settingsManager.lastWorkoutDate = System.currentTimeMillis()
        }

        // Update Records
        val mode = session.mode
        
        // General: Longest Session
        updateRecordIfBetter("LONGEST_SESSION", session.totalDuration.toDouble(), timerEngine.formatTime(session.totalDuration), session.startTime, sessionId)
        
        // General: Total Cumulative Stats (Optional but requested as records)
        // We'll use sessionId = 0 or -1 for cumulative records
        val allSessionsList = sessionDao.getAllSessions().firstOrNull() ?: emptyList()
        val totalSessions = allSessionsList.size
        val totalActiveTime = allSessionsList.sumOf { it.activeDuration }
        
        updateRecordIfBetter("MOST_TOTAL_SESSIONS", totalSessions.toDouble(), "$totalSessions Sessions", session.startTime, -1)
        updateRecordIfBetter("MOST_TOTAL_ACTIVE_TIME", totalActiveTime.toDouble(), formatSessionDuration(totalActiveTime), session.startTime, -1)

        when (mode) {
            TimerMode.STOPWATCH -> {
                val lapCount = events.count { it.eventType == "LAP" }
                updateRecordIfBetter("MOST_LAPS", lapCount.toDouble(), "$lapCount Laps", session.startTime, sessionId)
                updateRecordIfBetter("LONGEST_STOPWATCH", session.totalDuration.toDouble(), timerEngine.formatTime(session.totalDuration), session.startTime, sessionId)
            }
            TimerMode.INTERVALS, TimerMode.EMOM, TimerMode.TABATA -> {
                val rounds = events.count { it.eventType == "ROUND_COMPLETED" }
                val keyPrefix = when(mode) {
                    TimerMode.INTERVALS -> "INTERVALS"
                    TimerMode.EMOM -> "EMOM"
                    TimerMode.TABATA -> "TABATA"
                    else -> mode.name
                }
                updateRecordIfBetter("MOST_ROUNDS_$keyPrefix", rounds.toDouble(), "$rounds Rounds", session.startTime, sessionId)
                updateRecordIfBetter("LONGEST_$keyPrefix", session.totalDuration.toDouble(), timerEngine.formatTime(session.totalDuration), session.startTime, sessionId)
            }
            TimerMode.METRONOME -> {
                val bpm = timerEngine.config.bpm
                updateRecordIfBetter("HIGHEST_BPM", bpm.toDouble(), "$bpm BPM", session.startTime, sessionId)
                updateRecordIfBetter("LONGEST_METRONOME", session.totalDuration.toDouble(), timerEngine.formatTime(session.totalDuration), session.startTime, sessionId)
            }
            else -> {}
        }
    }

    private suspend fun updateRecordIfBetter(key: String, value: Double, display: String, date: Long, sessionId: Long) {
        val existing = recordDao.getRecordByKey(key)
        if (existing == null || value > existing.recordValue) {
            recordDao.insertOrUpdateRecord(com.example.pulse.data.RecordEntity(key, value, display, date, sessionId))
        }
    }

    suspend fun updateNotes(sessionId: Long, notes: String?) {
        sessionDao.updateSessionNotes(sessionId, notes)
    }

    suspend fun updateTags(sessionId: Long, tags: List<String>) {
        sessionDao.updateSessionTags(sessionId, if (tags.isEmpty()) null else tags.joinToString(","))
    }

    fun getAllSessions(): Flow<List<SessionEntity>> = sessionDao.getAllSessions()

    suspend fun deleteSessions(sessionIds: List<Long>) = withContext(Dispatchers.IO) {
        sessionDao.deleteFullSessions(sessionIds)
    }

    private fun saveRecoveryState() {
        if (timerEngine.timerState.value == TimerState.IDLE) return
        scope.launch(Dispatchers.IO) {
            val config = timerEngine.config
            val state = com.example.pulse.data.SessionRecoveryEntity(
                mode = timerEngine.currentMode.value,
                phase = timerEngine.currentPhase.value,
                round = timerEngine.currentRound.value,
                elapsedTime = timerEngine.elapsedTime.value,
                sessionStartTime = timerEngine.sessionStartTime,
                activeDuration = timerEngine.activeDuration,
                pausedDuration = timerEngine.pausedDuration,
                workDurationMs = config.workDurationMs,
                restDurationMs = config.restDurationMs,
                totalRounds = config.totalRounds,
                timerDurationMs = config.timerDurationMs,
                bpm = config.bpm,
                timestamp = System.currentTimeMillis()
            )
            recoveryDao.saveRecoveryState(state)
        }
    }

    suspend fun getRecoverableSession(): com.example.pulse.data.SessionRecoveryEntity? {
        return withContext(Dispatchers.IO) {
            recoveryDao.getRecoveryState()
        }
    }

    suspend fun restoreSession(state: com.example.pulse.data.SessionRecoveryEntity) {
        val config = WorkoutConfig(
            workDurationMs = state.workDurationMs,
            restDurationMs = state.restDurationMs,
            totalRounds = state.totalRounds,
            timerDurationMs = state.timerDurationMs,
            bpm = state.bpm
        )
        timerEngine.restoreState(
            mode = state.mode,
            phase = state.phase,
            round = state.round,
            elapsed = state.elapsedTime,
            sStartTime = state.sessionStartTime,
            aDuration = state.activeDuration,
            pDuration = state.pausedDuration,
            wConfig = config
        )
    }

    suspend fun discardRecoverableSession() = withContext(Dispatchers.IO) {
        recoveryDao.clearRecoveryState()
    }

    suspend fun generateReport(sessionId: Long): WorkoutSessionReport? = withContext(Dispatchers.IO) {
        val session = sessionDao.getSessionById(sessionId) ?: return@withContext null
        val events = sessionDao.getEventsForSession(sessionId)
        
        val pauseEventsCount = events.count { it.eventType == "PAUSE" }
        val completedRoundsCount = events.count { it.eventType == "ROUND_COMPLETED" }
        
        // Find total rounds from metadata or defaults
        val totalRounds = when (session.mode) {
            TimerMode.TABATA -> 8
            TimerMode.EMOM -> 10
            TimerMode.INTERVALS -> 10
            else -> 1
        }
        
        val dateText = formatSessionDate(session.startTime)
        val startTimeFormatted = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(session.startTime))
        
        // Professional Lap Calculation
        val lapEvents = events.filter { it.eventType == "LAP" }
        val laps = mutableListOf<LapData>()
        var lastLapTimestamp = session.startTime
        
        lapEvents.forEachIndexed { index, event ->
            val duration = event.timestamp - lastLapTimestamp
            laps.add(LapData(index + 1, duration, timerEngine.formatTime(duration)))
            lastLapTimestamp = event.timestamp
        }
        
        val fastestLap = laps.minByOrNull { it.durationMs }?.formattedDuration
        val slowestLap = laps.maxByOrNull { it.durationMs }?.formattedDuration
        val averageLap = if (laps.isNotEmpty()) timerEngine.formatTime(laps.map { it.durationMs }.average().toLong()) else null

        // Interval Stats
        var totalWorkTime = 0L
        var totalRestTime = 0L
        var lastIntervalStart = 0L
        var lastIntervalType = ""

        events.forEach { event ->
            if (event.eventType == "INTERVAL_STARTED") {
                lastIntervalStart = event.timestamp
                lastIntervalType = event.metadata ?: ""
            } else if (event.eventType == "INTERVAL_COMPLETED") {
                if (lastIntervalStart != 0L) {
                    val duration = event.timestamp - lastIntervalStart
                    if (lastIntervalType == "Work") totalWorkTime += duration
                    else if (lastIntervalType == "Rest") totalRestTime += duration
                }
            }
        }

        // True Event-Driven Timeline
        val timeline = events.mapNotNull { event ->
            val timeOffset = event.timestamp - session.startTime
            val formattedOffset = String.format("%02d:%02d", TimeUnit.MILLISECONDS.toMinutes(timeOffset), TimeUnit.MILLISECONDS.toSeconds(timeOffset) % 60)
            
            when (event.eventType) {
                "SESSION_STARTED" -> "[$formattedOffset] Session Started"
                "PAUSE" -> "[$formattedOffset] Paused"
                "RESUME" -> "[$formattedOffset] Resumed"
                "LAP" -> "[$formattedOffset] Lap ${laps.find { it.durationMs == (event.timestamp - (events.filter { it.timestamp < event.timestamp && (it.eventType == "LAP" || it.eventType == "SESSION_STARTED") }.lastOrNull()?.timestamp ?: session.startTime)) }?.lapNumber ?: ""}: ${event.metadata?.replace("Time: ", "")}"
                "ROUND_STARTED" -> "[$formattedOffset] ${event.metadata} Started"
                "ROUND_COMPLETED" -> "[$formattedOffset] ${event.metadata} Completed"
                "WORK_DONE" -> "[$formattedOffset] Work Completed Early"
                "TIMER_COMPLETED" -> "[$formattedOffset] Timer Finished"
                "SESSION_ENDED" -> "[$formattedOffset] Session Ended"
                else -> null
            }
        }
        
        // Fetch records for this session
        val recordIndicators = mutableListOf<String>()
        val allRecords = withContext(Dispatchers.IO) { recordDao.getAllRecords().firstOrNull() } ?: emptyList()
        
        allRecords.forEach { record ->
            if (record.sessionId == sessionId) {
                val name = record.recordKey.replace("_", " ").lowercase().split(" ").joinToString(" ") { 
                    it.replaceFirstChar { char -> if (char.isLowerCase()) char.titlecase(Locale.getDefault()) else char.toString() } 
                }
                recordIndicators.add(name)
            }
        }
        
        WorkoutSessionReport(
            session = session,
            events = events,
            name = session.name,
            modeName = session.mode.name.lowercase(),
            dateText = dateText,
            startTimeFormatted = startTimeFormatted,
            activeTimeText = formatSessionDuration(session.activeDuration),
            pausedTimeText = formatSessionDuration(session.pausedDuration),
            totalTimeText = formatSessionDuration(session.totalDuration),
            pausesCount = pauseEventsCount,
            completedRounds = completedRoundsCount,
            totalRounds = totalRounds,
            laps = laps,
            fastestLap = fastestLap,
            slowestLap = slowestLap,
            averageLap = averageLap,
            totalWorkTimeText = formatSessionDuration(totalWorkTime),
            totalRecoveryTimeText = formatSessionDuration(totalRestTime),
            timeline = timeline,
            notes = session.notes,
            tags = session.tags?.split(",")?.filter { it.isNotBlank() } ?: emptyList(),
            recordIndicators = recordIndicators
        )
    }

    private fun formatSessionDate(timestamp: Long): String {
        val date = Date(timestamp)
        val now = Calendar.getInstance()
        val sessionCal = Calendar.getInstance().apply { time = date }
        
        return when {
            now.get(Calendar.YEAR) == sessionCal.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == sessionCal.get(Calendar.DAY_OF_YEAR) -> "Today"
            
            now.get(Calendar.YEAR) == sessionCal.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) - sessionCal.get(Calendar.DAY_OF_YEAR) == 1 -> "Yesterday"
            
            else -> SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(date)
        }
    }

    private fun formatSessionDuration(ms: Long): String {
        val m = TimeUnit.MILLISECONDS.toMinutes(ms)
        val s = TimeUnit.MILLISECONDS.toSeconds(ms) % 60
        return String.format("%02d:%02d", m, s)
    }

    fun release() {
        (alertCallback as? PulseAlertManager)?.release()
    }
}
