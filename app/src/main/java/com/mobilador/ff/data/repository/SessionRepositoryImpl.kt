package com.mobilador.ff.data.repository

import com.mobilador.ff.data.dao.SessionDao
import com.mobilador.ff.data.db.SessionEntity
import com.mobilador.ff.domain.repository.SessionRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionRepositoryImpl @Inject constructor(
    private val dao: SessionDao,
) : SessionRepository {

    override fun observeAll(): Flow<List<SessionEntity>> =
        dao.observeAll()

    override suspend fun getRecent(limit: Int): List<SessionEntity> =
        dao.getRecent(limit)

    override suspend fun startSession(
        profileId: String,
        profileName: String,
        deviceDescriptors: List<String>,
    ): Long {
        val entity = SessionEntity(
            profileId = profileId,
            profileName = profileName,
            startedAt = System.currentTimeMillis(),
            deviceDescriptors = deviceDescriptors.joinToString(","),
        )
        return dao.insert(entity)
    }

    override suspend fun finishSession(id: Long, reason: String, error: String?) {
        val session = dao.getById(id) ?: return
        val endedAt = System.currentTimeMillis()
        val duration = (endedAt - session.startedAt).coerceAtLeast(0L)
        dao.finish(id = id, endedAt = endedAt, reason = reason, duration = duration, error = error)
    }

    override suspend fun deleteOlderThan(beforeMs: Long): Int = dao.deleteOlderThan(beforeMs)

    override suspend fun count(): Int = dao.count()

    override suspend fun totalDurationMs(): Long = dao.totalDurationMs() ?: 0L
}
