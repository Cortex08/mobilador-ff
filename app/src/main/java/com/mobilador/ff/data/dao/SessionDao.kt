package com.mobilador.ff.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.mobilador.ff.data.db.SessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SessionDao {

    @Query("SELECT * FROM sessions ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<SessionEntity>>

    @Query("SELECT * FROM sessions ORDER BY startedAt DESC LIMIT :limit")
    suspend fun getRecent(limit: Int = 50): List<SessionEntity>

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun getById(id: Long): SessionEntity?

    @Insert
    suspend fun insert(session: SessionEntity): Long

    @Update
    suspend fun update(session: SessionEntity)

    @Query("UPDATE sessions SET endedAt = :endedAt, endReason = :reason, durationMs = :duration, errorMessage = :error WHERE id = :id")
    suspend fun finish(id: Long, endedAt: Long, reason: String, duration: Long, error: String? = null)

    @Query("DELETE FROM sessions WHERE startedAt < :beforeMs")
    suspend fun deleteOlderThan(beforeMs: Long): Int

    @Query("SELECT COUNT(*) FROM sessions")
    suspend fun count(): Int

    @Query("SELECT SUM(durationMs) FROM sessions WHERE endedAt IS NOT NULL")
    suspend fun totalDurationMs(): Long?
}
