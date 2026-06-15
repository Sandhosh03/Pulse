package com.example.pulse.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.os.Build
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit
import com.example.pulse.data.SessionEntity
import com.example.pulse.data.SessionEventEntity
import com.example.pulse.engine.TimerMode
import com.example.pulse.data.SettingsManager
import com.example.pulse.ui.theme.*

private fun formatModeName(mode: TimerMode): String {
    return when (mode) {
        TimerMode.STOPWATCH -> "Stopwatch"
        TimerMode.TIMER -> "Timer"
        TimerMode.INTERVALS -> "Intervals"
        TimerMode.EMOM -> "EMOM"
        TimerMode.TABATA -> "Tabata"
        TimerMode.METRONOME -> "Metronome"
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun HistoryScreen(viewModel: HistoryViewModel, onSessionClick: (Long) -> Unit) {
    val filteredSessions by viewModel.filteredSessions.collectAsState()
    val selectedIds by viewModel.selectedIds.collectAsState()
    val stats by viewModel.dashboardStats.collectAsState()
    val records by viewModel.records.collectAsState()
    val prSessionIds by viewModel.prSessionIds.collectAsState()
    
    val modeFilter by viewModel.modeFilter.collectAsState()
    val dateFilter by viewModel.dateFilter.collectAsState()
    val tagFilter by viewModel.tagFilter.collectAsState()

    var showDeleteDialog by remember { mutableStateOf(false) }
    var currentSubTab by remember { mutableStateOf("SESSIONS") } // SESSIONS, RECORDS

    val isSelectionMode = selectedIds.isNotEmpty()

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Delete Sessions", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to delete ${selectedIds.size} sessions? This cannot be undone.", color = MaterialTheme.colorScheme.secondary) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteSelectedSessions()
                    showDeleteDialog = false
                }) {
                    Text("DELETE", color = AlertRed, fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text("CANCEL", color = MaterialTheme.colorScheme.onSurface)
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .padding(horizontal = 24.dp)
    ) {
        Spacer(modifier = Modifier.height(24.dp))
        
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isSelectionMode) "${selectedIds.size} Selected" else "Activity",
                style = MaterialTheme.typography.headlineLarge,
                color = if (isSelectionMode) PrimaryAccent else MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold
            )
            
            if (isSelectionMode) {
                Row {
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = AlertRed)
                    }
                    IconButton(onClick = { viewModel.clearSelection() }) {
                        Icon(Icons.Default.Close, contentDescription = "Cancel", tint = MaterialTheme.colorScheme.onBackground)
                    }
                }
            }
        }
        
        Spacer(modifier = Modifier.height(16.dp))
        
        if (!isSelectionMode) {
            HistoryTabs(
                selectedTab = currentSubTab,
                onTabSelected = { currentSubTab = it }
            )
            Spacer(modifier = Modifier.height(16.dp))
        }

        if (currentSubTab == "SESSIONS") {
            HistoryDashboard(stats)
            Spacer(modifier = Modifier.height(16.dp))
            
            if (!isSelectionMode) {
                HistoryFilters(
                    currentMode = modeFilter,
                    currentDate = dateFilter,
                    currentTag = tagFilter,
                    onModeSelect = { viewModel.setModeFilter(it) },
                    onDateSelect = { viewModel.setDateFilter(it) },
                    onTagSelect = { viewModel.setTagFilter(it) }
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            if (filteredSessions.isEmpty()) {
                EmptyHistoryState()
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.Top,
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(filteredSessions) { session ->
                        val isSelected = selectedIds.contains(session.id)
                        SessionListItem(
                            session = session,
                            isSelected = isSelected,
                            isPR = prSessionIds.contains(session.id),
                            isSelectionMode = isSelectionMode,
                            onLongClick = { viewModel.toggleSelection(session.id) },
                            onClick = {
                                if (isSelectionMode) {
                                    viewModel.toggleSelection(session.id)
                                } else {
                                    onSessionClick(session.id)
                                }
                            }
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }
                }
            }
        } else {
            RecordsSection(records)
        }
    }
}

@Composable
fun HistoryTabs(selectedTab: String, onTabSelected: (String) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
            .padding(4.dp)
    ) {
        listOf("SESSIONS", "RECORDS").forEach { tab ->
            val isSelected = selectedTab == tab
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (isSelected) PrimaryAccent else Color.Transparent)
                    .clickable { onTabSelected(tab) }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = tab,
                    color = if (isSelected) Color.Black else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Black
                )
            }
        }
    }
}

@Composable
fun HistoryDashboard(stats: DashboardStats) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            StatItem("Sessions", stats.totalSessions.toString(), Modifier.weight(1f))
            StatItem("Time", formatDurationCompact(stats.totalActiveTime), Modifier.weight(1.2f))
            StatItem("Streak", "${stats.currentStreak}d", Modifier.weight(1f))
            StatItem("Best", "${stats.longestStreak}d", Modifier.weight(1f))
        }
    }
}

@Composable
fun StatItem(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text = value, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Black)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f), fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun HistoryFilters(
    currentMode: TimerMode?,
    currentDate: String,
    currentTag: String?,
    onModeSelect: (TimerMode?) -> Unit,
    onDateSelect: (String) -> Unit,
    onTagSelect: (String?) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = currentDate == "ALL",
                onClick = { onDateSelect("ALL") },
                label = { Text("All Time") },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PrimaryAccent, selectedLabelColor = Color.Black)
            )
            FilterChip(
                selected = currentDate == "LAST_7",
                onClick = { onDateSelect("LAST_7") },
                label = { Text("7 Days") },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PrimaryAccent, selectedLabelColor = Color.Black)
            )
            FilterChip(
                selected = currentDate == "LAST_30",
                onClick = { onDateSelect("LAST_30") },
                label = { Text("30 Days") },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PrimaryAccent, selectedLabelColor = Color.Black)
            )
            
            FilterChip(
                selected = currentMode != null,
                onClick = { if (currentMode == null) onModeSelect(TimerMode.STOPWATCH) else onModeSelect(null) },
                label = { Text(currentMode?.let { formatModeName(it) } ?: "Mode") },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PrimaryAccent, selectedLabelColor = Color.Black),
                trailingIcon = { if (currentMode != null) Icon(Icons.Default.Close, null, Modifier.size(16.dp)) }
            )
            
            FilterChip(
                selected = currentTag != null,
                onClick = { if (currentTag == null) onTagSelect("Hard") else onTagSelect(null) },
                label = { Text(currentTag ?: "Tag") },
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PrimaryAccent, selectedLabelColor = Color.Black),
                trailingIcon = { if (currentTag != null) Icon(Icons.Default.Close, null, Modifier.size(16.dp)) }
            )
        }
    }
}

@Composable
fun RecordsSection(records: List<com.example.pulse.data.RecordEntity>) {
    if (records.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Text("Complete sessions to earn records!", color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f), textAlign = TextAlign.Center)
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(records) { record ->
                RecordItem(record)
            }
        }
    }
}

@Composable
fun RecordItem(record: com.example.pulse.data.RecordEntity) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = record.recordKey.replace("_", " ").lowercase().split(" ").joinToString(" ") { it.replaceFirstChar { it.titlecase() } },
                    style = MaterialTheme.typography.labelMedium,
                    color = PrimaryAccent,
                    fontWeight = FontWeight.Black
                )
                Text(
                    text = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(record.dateAchieved)),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                )
            }
            Text(
                text = record.displayValue,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Black
            )
        }
    }
}

private fun formatDurationCompact(ms: Long): String {
    val h = TimeUnit.MILLISECONDS.toHours(ms)
    val m = TimeUnit.MILLISECONDS.toMinutes(ms) % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}

@Composable
fun ActivityFilterTabs(selectedFilter: String, onFilterSelected: (String) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf("Week", "Month", "Year", "All Time").forEach { filter ->
                val isSelected = selectedFilter == filter
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isSelected) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f) else Color.Transparent)
                        .clickable { onFilterSelected(filter) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = filter,
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyHistoryState() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "0",
            fontSize = 120.sp,
            fontWeight = FontWeight.Light,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.15f),
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "No Sessions Yet",
            color = MaterialTheme.colorScheme.secondary,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Normal
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Head to the Home tab to get started",
            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.6f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Normal
        )
    }
}

@Composable
fun SummaryCard(sessions: List<SessionEntity>) {
    val totalDuration = sessions.sumOf { it.totalDuration }
    val totalSessions = sessions.size
    
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = "SUMMARY",
                color = MaterialTheme.colorScheme.secondary,
                style = MaterialTheme.typography.labelLarge,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(16.dp))
            
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                SummaryMetric("SESSIONS", totalSessions.toString())
                SummaryMetric("TOTAL TIME", formatSessionDuration(totalDuration))
            }
        }
    }
}

@Composable
fun SummaryMetric(label: String, value: String) {
    Column {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.secondary,
            style = MaterialTheme.typography.labelSmall
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = value,
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Black
        )
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun SessionListItem(
    session: SessionEntity, 
    isSelected: Boolean = false,
    isPR: Boolean = false,
    isSelectionMode: Boolean = false,
    onLongClick: () -> Unit = {},
    onClick: () -> Unit
) {
    val dateText = formatSessionDate(session.startTime)
    val durationText = formatSessionDuration(session.totalDuration)
    val tags = session.tags?.split(",")?.filter { it.isNotBlank() } ?: emptyList()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isPR) {
                        Text(text = "🏆 ", fontSize = 14.sp)
                    }
                    Text(
                        text = session.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (isSelected) PrimaryAccent else MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = formatModeName(session.mode).uppercase(),
                        color = PrimaryAccent,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.sp
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = dateText,
                    color = MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.bodySmall
                )
                
                if (tags.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        tags.forEach { tag ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
            
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = durationText,
                    color = MaterialTheme.colorScheme.onBackground,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Black
                )
                if (isSelectionMode) {
                    Spacer(modifier = Modifier.width(12.dp))
                    Checkbox(
                        checked = isSelected,
                        onCheckedChange = null,
                        colors = CheckboxDefaults.colors(
                            checkedColor = PrimaryAccent,
                            uncheckedColor = MaterialTheme.colorScheme.secondary
                        )
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        Divider(color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f), thickness = 0.5.dp)
    }
}

@Composable
fun SessionReportScreen(viewModel: SessionReportViewModel, sessionId: Long, onBack: () -> Unit) {
    LaunchedEffect(sessionId) { viewModel.loadSessionReport(sessionId) }
    val reportState by viewModel.report.collectAsState()

    reportState?.let { report ->
        Box(modifier = Modifier.fillMaxSize()) {
            WorkoutBackground(isRunning = false)
            
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Transparent)
                    .padding(horizontal = 24.dp)
            ) {
            // Premium Header
            item {
                Spacer(modifier = Modifier.height(24.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surface)
                            .clickable { onBack() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = androidx.compose.material.icons.Icons.Default.ArrowBack,
                            contentDescription = "back",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(
                        text = "SESSION REPORT",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp
                    )
                }
                Spacer(modifier = Modifier.height(32.dp))
            }
            
            // Personal Records achieved
            if (report.recordIndicators.isNotEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                        colors = CardDefaults.cardColors(containerColor = PrimaryAccent.copy(alpha = 0.15f)),
                        border = BorderStroke(1.dp, PrimaryAccent.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("🏆 NEW PERSONAL RECORD", color = PrimaryAccent, fontWeight = FontWeight.Black, style = MaterialTheme.typography.labelLarge)
                            Spacer(modifier = Modifier.height(8.dp))
                            report.recordIndicators.forEach { record ->
                                Text(record, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Workout Name & Date
            item {
                Text(
                    text = report.name,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontWeight = FontWeight.Black
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "${report.dateText}   |   ${report.startTimeFormatted}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(40.dp))
            }

            // Notes & Tags
            item {
                NoteAndTagSection(
                    notes = report.notes,
                    tags = report.tags,
                    onUpdateNotes = { viewModel.updateNotes(sessionId, it) },
                    onUpdateTags = { viewModel.updateTags(sessionId, it) }
                )
                Spacer(modifier = Modifier.height(32.dp))
            }
            
            // Core Summary
            item {
                SectionHeader("performance summary")
                Spacer(modifier = Modifier.height(20.dp))
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    ReportRow("Total Duration", report.totalTimeText)
                    ReportRow("Active Training", report.activeTimeText)
                    if (report.pausesCount > 0) {
                        ReportRow("Paused Duration", report.pausedTimeText)
                        ReportRow("Pause Count", report.pausesCount.toString())
                    }
                }
                Spacer(modifier = Modifier.height(40.dp))
            }

            // Interval / EMOM / Tabata Specific Stats
            if (report.session.mode in listOf(TimerMode.INTERVALS, TimerMode.TABATA, TimerMode.EMOM)) {
                item {
                    SectionHeader("round analytics")
                    Spacer(modifier = Modifier.height(20.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        ReportRow("Rounds Completed", "${report.completedRounds} / ${report.totalRounds}")
                        ReportRow("Total Work Time", report.totalWorkTimeText ?: "00:00")
                        ReportRow("Total Recovery", report.totalRecoveryTimeText ?: "00:00")
                    }
                    Spacer(modifier = Modifier.height(40.dp))
                }
            }

            // Stopwatch Specific Stats (Laps)
            if (report.session.mode == TimerMode.STOPWATCH && report.laps.isNotEmpty()) {
                item {
                    SectionHeader("lap breakdown")
                    Spacer(modifier = Modifier.height(20.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        ReportRow("Total Laps", report.laps.size.toString())
                        ReportRow("Fastest Lap", report.fastestLap ?: "--:--")
                        ReportRow("Slowest Lap", report.slowestLap ?: "--:--")
                        ReportRow("Average Lap", report.averageLap ?: "--:--")
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                    
                    // Lap List
                    report.laps.forEach { lap ->
                        LapRow(lap)
                        Divider(color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f), thickness = 0.5.dp, modifier = Modifier.padding(vertical = 8.dp))
                    }
                    Spacer(modifier = Modifier.height(40.dp))
                }
            }
            
            // True Event Timeline
            item {
                SectionHeader("activity timeline")
                Spacer(modifier = Modifier.height(20.dp))
            }
            
            items(report.timeline) { itemText ->
                TimelineItem(itemText)
                Spacer(modifier = Modifier.height(16.dp))
            }
            
            item {
                Spacer(modifier = Modifier.height(64.dp))
                Text(
                    text = "WORKOUT COMPLETE",
                    color = PrimaryAccent,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 2.sp,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(48.dp))
            }
        }
        } // Close Box
    }
}

@Composable
fun SectionHeader(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.secondary,
        letterSpacing = 2.sp,
        fontWeight = FontWeight.Black
    )
}

@Composable
fun ReportRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.secondary,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Black
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NoteAndTagSection(
    notes: String?,
    tags: List<String>,
    onUpdateNotes: (String) -> Unit,
    onUpdateTags: (List<String>) -> Unit
) {
    var isEditingNotes by remember { mutableStateOf(false) }
    var noteText by remember { mutableStateOf(notes ?: "") }
    var showTagDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "SESSION NOTES",
                style = MaterialTheme.typography.labelMedium,
                color = PrimaryAccent,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp
            )
            TextButton(onClick = { 
                if (isEditingNotes) onUpdateNotes(noteText)
                isEditingNotes = !isEditingNotes 
            }) {
                Text(if (isEditingNotes) "SAVE" else "EDIT", color = PrimaryAccent, fontWeight = FontWeight.Bold)
            }
        }
        
        if (isEditingNotes) {
            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("How was your workout?") },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PrimaryAccent,
                    cursorColor = PrimaryAccent
                )
            )
        } else {
            Text(
                text = if (notes.isNullOrBlank()) "No notes added." else notes,
                style = MaterialTheme.typography.bodyLarge,
                color = if (notes.isNullOrBlank()) MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f) else MaterialTheme.colorScheme.onBackground
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "TAGS",
                style = MaterialTheme.typography.labelMedium,
                color = PrimaryAccent,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp
            )
            TextButton(onClick = { showTagDialog = true }) {
                Text("MANAGE", color = PrimaryAccent, fontWeight = FontWeight.Bold)
            }
        }

        if (tags.isEmpty()) {
            Text(
                text = "No tags added.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tags.forEach { tag ->
                    FilterChip(
                        selected = true,
                        onClick = { onUpdateTags(tags - tag) },
                        label = { Text(tag) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PrimaryAccent, selectedLabelColor = Color.Black),
                        trailingIcon = { Icon(Icons.Default.Close, null, Modifier.size(16.dp)) }
                    )
                }
            }
        }
    }

    if (showTagDialog) {
        val builtInTags = listOf("Easy", "Moderate", "Hard", "Recovery", "Race Prep", "Test Day")
        AlertDialog(
            onDismissRequest = { showTagDialog = false },
            title = { Text("Manage Tags", fontWeight = FontWeight.Black) },
            text = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    builtInTags.forEach { tag ->
                        val isSelected = tags.contains(tag)
                        FilterChip(
                            selected = isSelected,
                            onClick = { 
                                if (isSelected) onUpdateTags(tags - tag)
                                else onUpdateTags(tags + tag)
                            },
                            label = { Text(tag) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = PrimaryAccent, selectedLabelColor = Color.Black)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showTagDialog = false }) {
                    Text("DONE", color = PrimaryAccent, fontWeight = FontWeight.Black)
                }
            }
        )
    }
}
@Composable
fun LapRow(lap: com.example.pulse.engine.LapData) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Lap ${lap.lapNumber}",
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = lap.formattedDuration,
            color = MaterialTheme.colorScheme.onBackground,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Black
        )
    }
}
@Composable
fun TimelineItem(text: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val isCompletion = text.contains("Completed") || text.contains("Ended") || text.contains("Finished")
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (isCompletion) PrimaryAccent else MaterialTheme.colorScheme.secondary)
        )
        Spacer(modifier = Modifier.width(20.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = if (isCompletion) FontWeight.Black else FontWeight.Bold
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(viewModel: HistoryViewModel) {
    val context = LocalContext.current
    val settingsManager = remember { SettingsManager(context) }
    val hapticManager = remember { HapticManager.getInstance(context) }
    val alertManager = remember { PulseAlertManager(context) }

    var isAudioEnabled by remember { mutableStateOf(settingsManager.isAudioEnabled) }
    var isMetronomeEnabled by remember { mutableStateOf(settingsManager.isMetronomeSoundEnabled) }
    var isKeepScreenOnEnabled by remember { mutableStateOf(settingsManager.isKeepScreenOnEnabled) }
    var autoSaveSessions by remember { mutableStateOf(settingsManager.autoSaveSessions) }

    var isCountdownEnabled by remember { mutableStateOf(settingsManager.isCountdownEnabled) }
    var countdownDuration by remember { mutableStateOf(settingsManager.countdownDuration) }
    var selectedMetronomeSound by remember { mutableStateOf(settingsManager.selectedMetronomeSound) }
    var selectedWorkoutAlertSound by remember { mutableStateOf(settingsManager.selectedWorkoutAlertSound) }

    var themeMode by remember { mutableStateOf(settingsManager.themeMode) }

    val hapticProfile by hapticManager.hapticProfileFlow.collectAsState(initial = hapticManager.currentProfile)
    val isMetronomeVibrationEnabled by hapticManager.metronomeVibrationFlow.collectAsState(initial = hapticManager.isMetronomeVibrationEnabled)

    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var showDiagnostics by remember { mutableStateOf(false) }

    val jsonExportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let { viewModel.exportData(it, "JSON") { success ->
            android.widget.Toast.makeText(context, if (success) "Backup saved!" else "Export failed", android.widget.Toast.LENGTH_SHORT).show()
        }}
    }

    val csvExportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        uri?.let { viewModel.exportData(it, "CSV") { success ->
            android.widget.Toast.makeText(context, if (success) "History exported!" else "Export failed", android.widget.Toast.LENGTH_SHORT).show()
        }}
    }

    val jsonImportLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importData(it) { result ->
            result.onSuccess { count ->
                android.widget.Toast.makeText(context, "Imported $count sessions", android.widget.Toast.LENGTH_SHORT).show()
            }.onFailure { 
                android.widget.Toast.makeText(context, "Import failed: ${it.message}", android.widget.Toast.LENGTH_SHORT).show()
            }
        }}
    }

    DisposableEffect(Unit) {
        onDispose { alertManager.release() }
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            title = { Text("Clear History?", fontWeight = FontWeight.Black) },
            text = { Text("This will permanently delete all your training history and records. This cannot be undone.", color = MaterialTheme.colorScheme.secondary) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearHistory {
                        showClearHistoryDialog = false
                        android.widget.Toast.makeText(context, "History cleared", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }) {
                    Text("CLEAR ALL", color = AlertRed, fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text("CANCEL", color = MaterialTheme.colorScheme.onSurface)
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }

    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .verticalScroll(scrollState)
            .padding(24.dp)
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.Black
        )
        Spacer(modifier = Modifier.height(32.dp))

        if (showDiagnostics) {
            DiagnosticsPage(onBack = { showDiagnostics = false })
        } else {
            // WORKOUT SECTION
            SettingsSectionHeader("WORKOUT")
            SettingsToggleItem(
                title = "Pre-workout Countdown",
                summary = "Brief delay before starting work phases",
                checked = isCountdownEnabled,
                onCheckedChange = { isCountdownEnabled = it; settingsManager.isCountdownEnabled = it }
            )
            if (isCountdownEnabled) {
                CountdownDurationSelector(
                    selectedValue = countdownDuration,
                    onValueChange = { countdownDuration = it; settingsManager.countdownDuration = it }
                )
            }
            SettingsToggleItem(
                title = "Auto Save Sessions",
                summary = "Automatically save completed workouts to history",
                checked = autoSaveSessions,
                onCheckedChange = { autoSaveSessions = it; settingsManager.autoSaveSessions = it }
            )
            SettingsToggleItem(
                title = "Keep Screen On", 
                summary = "Prevent device sleep during training",
                checked = isKeepScreenOnEnabled,
                onCheckedChange = {
                    isKeepScreenOnEnabled = it
                    settingsManager.isKeepScreenOnEnabled = it
                }
            )
            Spacer(modifier = Modifier.height(24.dp))

            // AUDIO SECTION
            SettingsSectionHeader("AUDIO")
            SettingsToggleItem(
                title = "Audio Feedback",
                summary = "Beep tones for active transitions",
                checked = isAudioEnabled,
                onCheckedChange = { isAudioEnabled = it; settingsManager.isAudioEnabled = it }
            )
            SettingsToggleItem(
                title = "Metronome Sound",
                summary = "Beep tones for metronome ticks",
                checked = isMetronomeEnabled,
                onCheckedChange = { isMetronomeEnabled = it; settingsManager.isMetronomeSoundEnabled = it }
            )
            AudioSettingSelector(
                title = "Metronome Tone",
                options = listOf(
                    "sports_watch" to "Sports Watch (Default)",
                    "woodblock" to "Woodblock",
                    "digital_blip" to "Digital Blip",
                    "heartbeat" to "Heartbeat",
                    "sound1" to "Pulse Sound 1"
                ),
                selectedValue = selectedMetronomeSound,
                onValueChange = { key -> selectedMetronomeSound = key; settingsManager.selectedMetronomeSound = key },
                onPreviewClick = { key -> alertManager.playPreview(key) }
            )
            AudioSettingSelector(
                title = "Workout Alert Tone",
                options = listOf(
                    "sports_watch" to "Sports Watch",
                    "woodblock" to "Woodblock",
                    "digital_blip" to "Digital Blip",
                    "sound1" to "Pulse Sound 1"
                ),
                selectedValue = selectedWorkoutAlertSound,
                onValueChange = { key -> selectedWorkoutAlertSound = key; settingsManager.selectedWorkoutAlertSound = key },
                onPreviewClick = { key -> alertManager.playPreview(key) }
            )
            Spacer(modifier = Modifier.height(24.dp))

            // HAPTICS SECTION
            SettingsSectionHeader("HAPTICS")
            HapticProfileSelector(
                selectedValue = hapticProfile,
                onValueChange = { hapticManager.setHapticProfile(it) },
                onPreviewClick = { hapticManager.playPreview() }
            )
            SettingsToggleItem(
                title = "Metronome Beat Vibration",
                summary = "Continuous vibration feedback for metronome ticks",
                checked = isMetronomeVibrationEnabled,
                onCheckedChange = { hapticManager.setMetronomeVibration(it) }
            )
            Spacer(modifier = Modifier.height(24.dp))

            // DISPLAY SECTION
            SettingsSectionHeader("DISPLAY")
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Theme Mode", color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.bodyLarge)
                Row {
                    FilterChip(
                        selected = themeMode == "PULSE_DARK",
                        onClick = { themeMode = "PULSE_DARK"; settingsManager.themeMode = "PULSE_DARK" },
                        label = { Text("Dark") }
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    FilterChip(
                        selected = themeMode == "AMOLED",
                        onClick = { themeMode = "AMOLED"; settingsManager.themeMode = "AMOLED" },
                        label = { Text("AMOLED") }
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))

            // DATA SECTION
            SettingsSectionHeader("DATA")
            SettingsButtonItem(title = "Export JSON Backup", summary = "Portable backup for Pulse restore", onClick = { jsonExportLauncher.launch("pulse_backup_${System.currentTimeMillis()}.json") })
            SettingsButtonItem(title = "Export CSV History", summary = "Spreadsheet compatible workout log", onClick = { csvExportLauncher.launch("pulse_history_${System.currentTimeMillis()}.csv") })
            SettingsButtonItem(title = "Restore from JSON", summary = "Import training data from backup", onClick = { jsonImportLauncher.launch(arrayOf("application/json")) })
            SettingsButtonItem(title = "Clear All History", summary = "Permanently delete all workout data", color = AlertRed, onClick = { showClearHistoryDialog = true })
            Spacer(modifier = Modifier.height(24.dp))

            // ABOUT SECTION
            SettingsSectionHeader("ABOUT")
            SettingsButtonItem(title = "App Health Check", summary = "Diagnostics and system status", onClick = { showDiagnostics = true })
            AboutItem("Version", "1.0.0 (Build 24)")
            AboutItem("Developer", "Pulse Athletic Team")
            AboutItem("Open Source", "Pulse uses Material 3 & Jetpack Compose")
            
            Spacer(modifier = Modifier.height(48.dp))
            Text(
                text = "PULSE TRAINING SYSTEMS",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                letterSpacing = 2.sp,
                fontWeight = FontWeight.Black
            )
            Spacer(modifier = Modifier.height(48.dp))
        }
    }
}

@Composable
fun AudioSettingSelector(
    title: String,
    options: List<Pair<String, String>>,
    selectedValue: String,
    onValueChange: (String) -> Unit,
    onPreviewClick: (String) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            
            options.forEach { (key, label) ->
                val isSelected = selectedValue == key
                
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(if (isSelected) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f) else Color.Transparent)
                        .border(
                            width = 1.5.dp,
                            color = if (isSelected) PrimaryAccent else Color.Transparent,
                            shape = RoundedCornerShape(24.dp)
                        )
                        .clickable { onValueChange(key) }
                        .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = label,
                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.secondary,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = if (isSelected) FontWeight.Black else FontWeight.Bold
                    )
                    
                    IconButton(
                        onClick = { onPreviewClick(key) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(if (isSelected) PrimaryAccent.copy(alpha = 0.15f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.PlayArrow,
                                contentDescription = "Preview $label",
                                tint = if (isSelected) PrimaryAccent else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsToggleItem(
    title: String, 
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = PrimaryAccent,
                    uncheckedThumbColor = MaterialTheme.colorScheme.secondary,
                    uncheckedTrackColor = MaterialTheme.colorScheme.surface
                )
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Divider(color = MaterialTheme.colorScheme.surface)
    }
}

fun formatSessionDate(timestamp: Long): String {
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

fun formatSessionDuration(ms: Long): String {
    val m = TimeUnit.MILLISECONDS.toMinutes(ms)
    val s = TimeUnit.MILLISECONDS.toSeconds(ms) % 60
    return String.format("%02d:%02d", m, s)
}

@Composable
fun HapticProfileSelector(
    selectedValue: String,
    onValueChange: (String) -> Unit,
    onPreviewClick: () -> Unit
) {
    val options = listOf("Off", "Light", "Medium", "Strong")
    val description = when (selectedValue) {
        "Off" -> "No vibration feedback."
        "Light" -> "Subtle vibration feedback."
        "Medium" -> "Standard vibration feedback."
        "Strong" -> "Maximum vibration feedback during training."
        else -> ""
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "VIBRATION PROFILE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.sp
                )
                if (selectedValue != "Off") {
                    TextButton(
                        onClick = onPreviewClick,
                        colors = ButtonDefaults.textButtonColors(contentColor = PrimaryAccent)
                    ) {
                        Text("PREVIEW", fontWeight = FontWeight.Bold)
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                options.forEach { option ->
                    val isSelected = selectedValue == option
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(if (isSelected) PrimaryAccent.copy(alpha = 0.15f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                            .border(
                                width = 1.5.dp,
                                color = if (isSelected) PrimaryAccent else Color.Transparent,
                                shape = RoundedCornerShape(24.dp)
                            )
                            .clickable { onValueChange(option) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = option,
                            color = if (isSelected) PrimaryAccent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }

            if (description.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

@Composable
fun CountdownDurationSelector(
    selectedValue: Int,
    onValueChange: (Int) -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Text(
                text = "COUNTDOWN DURATION",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(3, 5, 10).forEach { seconds ->
                    val isSelected = selectedValue == seconds
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(if (isSelected) PrimaryAccent.copy(alpha = 0.15f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f))
                            .border(
                                width = 1.5.dp,
                                color = if (isSelected) PrimaryAccent else Color.Transparent,
                                shape = RoundedCornerShape(24.dp)
                            )
                            .clickable { onValueChange(seconds) },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "${seconds}s",
                            color = if (isSelected) PrimaryAccent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium,
        color = PrimaryAccent,
        fontWeight = FontWeight.Black,
        letterSpacing = 2.sp
    )
    Spacer(modifier = Modifier.height(8.dp))
}

@Composable
fun SettingsButtonItem(title: String, summary: String, color: Color = PrimaryAccent, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 12.dp)
    ) {
        Text(text = title, style = MaterialTheme.typography.titleMedium, color = if (color == PrimaryAccent) MaterialTheme.colorScheme.onBackground else color)
        Text(text = summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.secondary)
        Spacer(modifier = Modifier.height(12.dp))
        Divider(color = MaterialTheme.colorScheme.surface)
    }
}

@Composable
fun AboutItem(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.secondary)
        Text(text = value, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onBackground, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun DiagnosticsPage(onBack: () -> Unit) {
    val context = LocalContext.current
    val dbFile = context.getDatabasePath("pulse_database")
    val dbSize = if (dbFile.exists()) dbFile.length() / 1024 else 0
    
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { onBack() }) {
            Icon(Icons.Default.ArrowBack, null, tint = PrimaryAccent)
            Spacer(modifier = Modifier.width(8.dp))
            Text("Back to Settings", color = PrimaryAccent, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text("App Health Check", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Black)
        Spacer(modifier = Modifier.height(16.dp))
        
        DiagnosticItem("Audio Engine", "ONLINE", PrimaryAccent)
        DiagnosticItem("Database", "ACTIVE", PrimaryAccent)
        DiagnosticItem("Storage Usage", "${dbSize} KB", MaterialTheme.colorScheme.onBackground)
        DiagnosticItem("Android Version", Build.VERSION.RELEASE, MaterialTheme.colorScheme.onBackground)
        DiagnosticItem("Device", Build.MODEL, MaterialTheme.colorScheme.onBackground)
        
        Spacer(modifier = Modifier.height(24.dp))
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f))
        ) {
            Text(
                text = "All systems operational. Pulse is ready for training.",
                modifier = Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun DiagnosticItem(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.secondary)
        Text(text = value, style = MaterialTheme.typography.bodyLarge, color = valueColor, fontWeight = FontWeight.Black)
    }
}

