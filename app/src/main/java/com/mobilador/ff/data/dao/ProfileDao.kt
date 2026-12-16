package com.mobilador.ff.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.mobilador.ff.data.db.MappingEntity
import com.mobilador.ff.data.db.ProfileEntity
import com.mobilador.ff.data.db.SensitivityEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {

    // ---- Profiles ----

    @Query("SELECT * FROM profiles ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles ORDER BY updatedAt DESC")
    suspend fun getAll(): List<ProfileEntity>

    @Query("SELECT * FROM profiles WHERE id = :id")
    suspend fun getById(id: String): ProfileEntity?

    @Query("SELECT * FROM profiles WHERE isActive = 1 LIMIT 1")
    suspend fun getActive(): ProfileEntity?

    @Query("SELECT * FROM profiles WHERE isActive = 1 LIMIT 1")
    fun observeActive(): Flow<ProfileEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(profile: ProfileEntity)

    @Query("UPDATE profiles SET isActive = 0 WHERE isActive = 1")
    suspend fun deactivateAll()

    @Query("UPDATE profiles SET isActive = 1 WHERE id = :id")
    suspend fun activate(id: String)

    @Transaction
    suspend fun setActive(id: String) {
        deactivateAll()
        activate(id)
    }

    @Query("DELETE FROM profiles WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT COUNT(*) FROM profiles")
    suspend fun count(): Int

    // ---- Mappings (controles do perfil) ----

    @Query("SELECT * FROM mappings WHERE profileId = :profileId ORDER BY sortOrder")
    suspend fun getMappings(profileId: String): List<MappingEntity>

    @Query("SELECT * FROM mappings WHERE profileId = :profileId ORDER BY sortOrder")
    fun observeMappings(profileId: String): Flow<List<MappingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMappings(mappings: List<MappingEntity>)

    @Query("DELETE FROM mappings WHERE profileId = :profileId")
    suspend fun deleteMappings(profileId: String)

    @Transaction
    suspend fun replaceMappings(profileId: String, mappings: List<MappingEntity>) {
        deleteMappings(profileId)
        upsertMappings(mappings)
    }

    // ---- Sensitivity ----

    @Query("SELECT * FROM sensitivity WHERE profileId = :profileId")
    suspend fun getSensitivity(profileId: String): SensitivityEntity?

    @Query("SELECT * FROM sensitivity WHERE profileId = :profileId")
    fun observeSensitivity(profileId: String): Flow<SensitivityEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSensitivity(sensitivity: SensitivityEntity)
}
