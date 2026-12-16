package com.mobilador.ff.domain.repository

import com.mobilador.ff.data.db.SessionEntity
import kotlinx.coroutines.flow.Flow

interface SessionRepository {
    fun observeAll(): Flow<List<SessionEntity>>
    suspend fun getRecent(limit: Int = 50): List<SessionEntity>
    suspend fun startSession(profileId: String, profileName: String, deviceDescriptors: List<String>): Long
    suspend fun finishSession(id: Long, reason: String, error: String? = null)
    suspend fun deleteOlderThan(beforeMs: Long): Int
    suspend fun count(): Int
    suspend fun totalDurationMs(): Long
}
