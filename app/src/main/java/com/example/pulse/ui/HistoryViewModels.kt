package com.example.pulse.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.pulse.data.SessionEntity
import com.example.pulse.engine.SessionEngine
import com.example.pulse.engine.WorkoutSessionReport
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import com.example.pulse.engine.TimerMode
import java.util.Calendar

data class DashboardStats(
    val totalSessions: Int = 0,
    val totalActiveTime: Long = 0,
    val currentStreak: Int = 0,
    val longestStreak: Int = 0
)

class HistoryViewModel(private val sessionEngine: SessionEngine) : ViewModel() {
    private val settingsManager = com.example.pulse.data.SettingsManager(sessionEngine.context)
    private val backupManager = com.example.pulse.data.BackupManager(sessionEngine.context, com.example.pulse.data.PulseDatabase.getDatabase(sessionEngine.context))

    val allSessions: StateFlow<List<SessionEntity>> = sessionEngine.getAllSessions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _modeFilter = MutableStateFlow<TimerMode?>(null)
    val modeFilter = _modeFilter.asStateFlow()

    private val _dateFilter = MutableStateFlow<String>("ALL") // ALL, LAST_7, LAST_30
    val dateFilter = _dateFilter.asStateFlow()

    private val _tagFilter = MutableStateFlow<String?>(null)
    val tagFilter = _tagFilter.asStateFlow()

    val filteredSessions = combine(allSessions, _modeFilter, _dateFilter, _tagFilter) { sessions, mode, dateRange, tag ->
        sessions.filter { session ->
            val modeMatch = mode == null || session.mode == mode
            val tagMatch = tag == null || session.tags?.split(",")?.contains(tag) == true
            
            val dateMatch = when (dateRange) {
                "LAST_7" -> session.startTime > System.currentTimeMillis() - 7 * 24 * 60 * 60 * 1000L
                "LAST_30" -> session.startTime > System.currentTimeMillis() - 30 * 24 * 60 * 60 * 1000L
                else -> true
            }
            
            modeMatch && tagMatch && dateMatch
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val dashboardStats = allSessions.map { sessions ->
        DashboardStats(
            totalSessions = sessions.size,
            totalActiveTime = sessions.sumOf { it.activeDuration },
            currentStreak = settingsManager.currentStreak,
            longestStreak = settingsManager.longestStreak
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardStats())

    // Personal Records
    val records = com.example.pulse.data.PulseDatabase.getDatabase(sessionEngine.context).recordDao().getAllRecords()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val prSessionIds = records.map { list -> list.map { it.sessionId }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    fun setModeFilter(mode: TimerMode?) { _modeFilter.value = mode }
    fun setDateFilter(range: String) { _dateFilter.value = range }
    fun setTagFilter(tag: String?) { _tagFilter.value = tag }

    private val _selectedIds = MutableStateFlow<Set<Long>>(emptySet())
    val selectedIds = _selectedIds.asStateFlow()

    fun toggleSelection(sessionId: Long) {
        val current = _selectedIds.value
        if (current.contains(sessionId)) {
            _selectedIds.value = current - sessionId
        } else {
            _selectedIds.value = current + sessionId
        }
    }

    fun clearSelection() {
        _selectedIds.value = emptySet()
    }

    fun deleteSelectedSessions() {
        val idsToDelete = _selectedIds.value.toList()
        if (idsToDelete.isEmpty()) return
        
        viewModelScope.launch {
            sessionEngine.deleteSessions(idsToDelete)
            clearSelection()
        }
    }

    fun exportData(uri: android.net.Uri, format: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val result = if (format == "JSON") backupManager.exportToJson(uri) else backupManager.exportToCsv(uri)
            if (result) settingsManager.lastBackupDate = System.currentTimeMillis()
            onResult(result)
        }
    }

    fun importData(uri: android.net.Uri, onResult: (Result<Int>) -> Unit) {
        viewModelScope.launch {
            onResult(backupManager.importFromJson(uri))
        }
    }

    fun clearHistory(onComplete: () -> Unit) {
        viewModelScope.launch {
            val sessions = allSessions.value
            sessionEngine.deleteSessions(sessions.map { it.id })
            onComplete()
        }
    }
}

class SessionReportViewModel(private val sessionEngine: SessionEngine) : ViewModel() {
    private val _report = MutableStateFlow<WorkoutSessionReport?>(null)
    val report = _report.asStateFlow()

    fun loadSessionReport(sessionId: Long) {
        viewModelScope.launch {
            _report.value = sessionEngine.generateReport(sessionId)
        }
    }

    fun updateNotes(sessionId: Long, notes: String?) {
        viewModelScope.launch {
            sessionEngine.updateNotes(sessionId, notes)
            loadSessionReport(sessionId)
        }
    }

    fun updateTags(sessionId: Long, tags: List<String>) {
        viewModelScope.launch {
            sessionEngine.updateTags(sessionId, tags)
            loadSessionReport(sessionId)
        }
    }
}
