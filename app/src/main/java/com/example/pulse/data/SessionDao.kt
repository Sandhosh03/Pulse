package com.example.pulse.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {
    @Insert
    suspend fun insertSession(session: SessionEntity): Long

    @Insert
    suspend fun insertEvents(events: List<SessionEventEntity>)

    @Query("SELECT * FROM sessions ORDER BY startTime DESC")
    fun getAllSessions(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions")
    suspend fun getAllSessionsSync(): List<SessionEntity>

    @Query("SELECT * FROM sessions WHERE id = :sessionId")
    suspend fun getSessionById(sessionId: Long): SessionEntity?

    @Query("SELECT * FROM session_events WHERE sessionId = :sessionId ORDER BY timestamp ASC")
    suspend fun getEventsForSession(sessionId: Long): List<SessionEventEntity>

    @Transaction
    suspend fun saveFullSession(session: SessionEntity, events: List<SessionEventEntity>): Long {
        val sessionId = insertSession(session)
        val eventsWithId = events.map { it.copy(sessionId = sessionId) }
        insertEvents(eventsWithId)
        return sessionId
    }

    @Query("UPDATE sessions SET notes = :notes WHERE id = :sessionId")
    suspend fun updateSessionNotes(sessionId: Long, notes: String?)

    @Query("UPDATE sessions SET tags = :tags WHERE id = :sessionId")
    suspend fun updateSessionTags(sessionId: Long, tags: String?)

    @Query("DELETE FROM sessions WHERE id IN (:sessionIds)")
    suspend fun deleteSessions(sessionIds: List<Long>)

    @Query("DELETE FROM session_events WHERE sessionId IN (:sessionIds)")
    suspend fun deleteEventsForSessions(sessionIds: List<Long>)

    @Transaction
    suspend fun deleteFullSessions(sessionIds: List<Long>) {
        deleteEventsForSessions(sessionIds)
        deleteSessions(sessionIds)
    }
}

@Dao
interface RecordDao {
    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateRecord(record: RecordEntity)

    @Query("SELECT * FROM records")
    fun getAllRecords(): Flow<List<RecordEntity>>

    @Query("SELECT * FROM records")
    suspend fun getAllRecordsSync(): List<RecordEntity>

    @Query("SELECT * FROM records WHERE recordKey = :key")
    suspend fun getRecordByKey(key: String): RecordEntity?
}

@Dao
interface RecoveryDao {
    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun saveRecoveryState(state: SessionRecoveryEntity)

    @Query("SELECT * FROM session_recovery WHERE id = 1")
    suspend fun getRecoveryState(): SessionRecoveryEntity?

    @Query("DELETE FROM session_recovery")
    suspend fun clearRecoveryState()
}
