package com.mobilador.ff.domain.repository

import com.mobilador.ff.domain.model.MappingProfile
import com.mobilador.ff.domain.model.SensitivitySettings
import kotlinx.coroutines.flow.Flow

/**
 * Contrato de persistência de perfis de mapeamento.
 * Implementado pela camada de dados; domínio depende apenas desta interface.
 */
interface ProfileRepository {
    fun observeAll(): Flow<List<MappingProfile>>
    fun observeActive(): Flow<MappingProfile?>
    suspend fun getAll(): List<MappingProfile>
    suspend fun getById(id: String): MappingProfile?
    suspend fun getActive(): MappingProfile?
    suspend fun save(profile: MappingProfile)
    suspend fun setActive(id: String)
    suspend fun delete(id: String)
    suspend fun count(): Int

    // Sensibilidade
    suspend fun getSensitivity(profileId: String): SensitivitySettings
    fun observeSensitivity(profileId: String): Flow<SensitivitySettings>
    suspend fun saveSensitivity(profileId: String, settings: SensitivitySettings)
}
