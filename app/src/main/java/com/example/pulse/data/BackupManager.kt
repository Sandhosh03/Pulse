package com.example.pulse.data

import android.content.Context
import android.net.Uri
import com.example.pulse.engine.TimerMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.*

data class SessionBackup(
    val sessions: List<SessionEntity>,
    val events: List<SessionEventEntity>,
    val records: List<RecordEntity>
)

class BackupManager(private val context: Context, private val database: PulseDatabase) {

    suspend fun exportToJson(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val sessions = database.sessionDao().getAllSessionsSync()
            val allEvents = mutableListOf<SessionEventEntity>()
            sessions.forEach { 
                allEvents.addAll(database.sessionDao().getEventsForSession(it.id))
            }
            val records = database.recordDao().getAllRecordsSync()

            val root = JSONObject()
            
            val sessionsArray = JSONArray()
            sessions.forEach { s ->
                val obj = JSONObject()
                obj.put("id", s.id)
                obj.put("name", s.name)
                obj.put("mode", s.mode.name)
                obj.put("startTime", s.startTime)
                obj.put("endTime", s.endTime)
                obj.put("totalDuration", s.totalDuration)
                obj.put("activeDuration", s.activeDuration)
                obj.put("pausedDuration", s.pausedDuration)
                obj.put("notes", s.notes ?: "")
                obj.put("tags", s.tags ?: "")
                sessionsArray.put(obj)
            }
            root.put("sessions", sessionsArray)

            val eventsArray = JSONArray()
            allEvents.forEach { e ->
                val obj = JSONObject()
                obj.put("sessionId", e.sessionId)
                obj.put("eventType", e.eventType)
                obj.put("timestamp", e.timestamp)
                obj.put("metadata", e.metadata ?: "")
                eventsArray.put(obj)
            }
            root.put("events", eventsArray)

            val recordsArray = JSONArray()
            records.forEach { r ->
                val obj = JSONObject()
                obj.put("recordKey", r.recordKey)
                obj.put("recordValue", r.recordValue)
                obj.put("displayValue", r.displayValue)
                obj.put("dateAchieved", r.dateAchieved)
                obj.put("sessionId", r.sessionId)
                recordsArray.put(obj)
            }
            root.put("records", recordsArray)

            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                OutputStreamWriter(outputStream).use { writer ->
                    writer.write(root.toString(4))
                }
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun exportToCsv(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        try {
            val sessions = database.sessionDao().getAllSessionsSync()
            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                OutputStreamWriter(outputStream).use { writer ->
                    writer.write("Date,Name,Mode,Total Duration,Active Duration,Notes,Tags\n")
                    val df = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
                    sessions.forEach { s ->
                        val date = df.format(Date(s.startTime))
                        val total = formatDuration(s.totalDuration)
                        val active = formatDuration(s.activeDuration)
                        writer.write("$date,\"${s.name}\",${s.mode},\"$total\",\"$active\",\"${s.notes ?: ""}\",\"${s.tags ?: ""}\"\n")
                    }
                }
            }
            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    suspend fun importFromJson(uri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        try {
            val jsonString = context.contentResolver.openInputStream(uri)?.use { inputStream ->
                inputStream.bufferedReader().use { it.readText() }
            } ?: return@withContext Result.failure(Exception("Failed to read file"))

            val root = JSONObject(jsonString)
            val sessionsArray = root.getJSONArray("sessions")
            val eventsArray = root.getJSONArray("events")
            val recordsArray = root.optJSONArray("records")

            val existingSessions = database.sessionDao().getAllSessionsSync()
            
            // For duplicate protection, we'll check startTime and mode
            val sessionMapping = mutableMapOf<Long, Long>() // Old ID to New ID

            for (i in 0 until sessionsArray.length()) {
                val obj = sessionsArray.getJSONObject(i)
                val startTime = obj.getLong("startTime")
                val modeStr = obj.getString("mode")
                val mode = TimerMode.valueOf(modeStr)
                
                if (existingSessions.none { it.startTime == startTime && it.mode == mode }) {
                    val entity = SessionEntity(
                        name = obj.getString("name"),
                        mode = mode,
                        startTime = startTime,
                        endTime = obj.getLong("endTime"),
                        totalDuration = obj.getLong("totalDuration"),
                        activeDuration = obj.getLong("activeDuration"),
                        pausedDuration = obj.getLong("pausedDuration"),
                        notes = obj.optString("notes").takeIf { it.isNotEmpty() },
                        tags = obj.optString("tags").takeIf { it.isNotEmpty() }
                    )
                    val newId = database.sessionDao().insertSession(entity)
                    sessionMapping[obj.getLong("id")] = newId
                }
            }

            for (i in 0 until eventsArray.length()) {
                val obj = eventsArray.getJSONObject(i)
                val oldSessionId = obj.getLong("sessionId")
                val newSessionId = sessionMapping[oldSessionId] ?: continue
                
                val event = SessionEventEntity(
                    sessionId = newSessionId,
                    eventType = obj.getString("eventType"),
                    timestamp = obj.getLong("timestamp"),
                    metadata = obj.optString("metadata").takeIf { it.isNotEmpty() }
                )
                database.sessionDao().insertEvents(listOf(event))
            }

            if (recordsArray != null) {
                for (i in 0 until recordsArray.length()) {
                    val obj = recordsArray.getJSONObject(i)
                    val record = RecordEntity(
                        recordKey = obj.getString("recordKey"),
                        recordValue = obj.getDouble("recordValue"),
                        displayValue = obj.getString("displayValue"),
                        dateAchieved = obj.getLong("dateAchieved"),
                        sessionId = sessionMapping[obj.getLong("sessionId")] ?: -1
                    )
                    database.recordDao().insertOrUpdateRecord(record)
                }
            }

            Result.success(sessionMapping.size)
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(e)
        }
    }

    private fun formatDuration(ms: Long): String {
        val m = ms / 60000
        val s = (ms % 60000) / 1000
        return String.format("%02d:%02d", m, s)
    }
}
