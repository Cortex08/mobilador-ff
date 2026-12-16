package com.mobilador.ff.data.repository

import com.mobilador.ff.data.dao.ProfileDao
import com.mobilador.ff.data.db.EntityMappers.toDomain
import com.mobilador.ff.data.db.EntityMappers.toEntity
import com.mobilador.ff.domain.model.MappingProfile
import com.mobilador.ff.domain.model.SensitivitySettings
import com.mobilador.ff.domain.repository.ProfileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ProfileRepositoryImpl @Inject constructor(
    private val dao: ProfileDao,
) : ProfileRepository {

    override fun observeAll(): Flow<List<MappingProfile>> =
        dao.observeAll().map { profiles ->
            profiles.map { entity ->
                val mappings = dao.getMappings(entity.id)
                val sensitivity = dao.getSensitivity(entity.id)
                entity.toDomain(mappings, sensitivity)
            }
        }

    override fun observeActive(): Flow<MappingProfile?> =
        dao.observeActive().map { entity ->
            entity?.let {
                val mappings = dao.getMappings(it.id)
                val sensitivity = dao.getSensitivity(it.id)
                it.toDomain(mappings, sensitivity)
            }
        }

    override suspend fun getAll(): List<MappingProfile> =
        dao.getAll().map { entity ->
            val mappings = dao.getMappings(entity.id)
            val sensitivity = dao.getSensitivity(entity.id)
            entity.toDomain(mappings, sensitivity)
        }

    override suspend fun getById(id: String): MappingProfile? {
        val entity = dao.getById(id) ?: return null
        val mappings = dao.getMappings(id)
        val sensitivity = dao.getSensitivity(id)
        return entity.toDomain(mappings, sensitivity)
    }

    override suspend fun getActive(): MappingProfile? {
        val entity = dao.getActive() ?: return null
        val mappings = dao.getMappings(entity.id)
        val sensitivity = dao.getSensitivity(entity.id)
        return entity.toDomain(mappings, sensitivity)
    }

    override suspend fun save(profile: MappingProfile) {
        val existing = dao.getById(profile.id)
        dao.upsert(profile.toEntity(isActive = existing?.isActive ?: false))
        dao.replaceMappings(
            profile.id,
            profile.controls.mapIndexed { i, c -> c.toEntity(profile.id, i) },
        )
    }

    override suspend fun setActive(id: String) {
        dao.setActive(id)
    }

    override suspend fun delete(id: String) {
        dao.delete(id) // cascade deleta mappings e sensitivity
    }

    override suspend fun count(): Int = dao.count()

    // ---- Sensitivity ----

    override suspend fun getSensitivity(profileId: String): SensitivitySettings =
        dao.getSensitivity(profileId)?.toDomain() ?: SensitivitySettings()

    override fun observeSensitivity(profileId: String): Flow<SensitivitySettings> =
        dao.observeSensitivity(profileId).map { it?.toDomain() ?: SensitivitySettings() }

    override suspend fun saveSensitivity(profileId: String, settings: SensitivitySettings) {
        dao.upsertSensitivity(settings.toEntity(profileId))
    }
}
