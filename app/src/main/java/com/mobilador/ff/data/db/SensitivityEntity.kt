package com.mobilador.ff.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Configuração de sensibilidade vinculada a um perfil.
 * Relação 1:1 com [ProfileEntity] — profileId é a PK.
 */
@Entity(
    tableName = "sensitivity",
    foreignKeys = [
        ForeignKey(
            entity = ProfileEntity::class,
            parentColumns = ["id"],
            childColumns = ["profileId"],
            onDelete = ForeignKey.CASCADE,
        )
    ],
    indices = [Index("profileId")]
)
data class SensitivityEntity(
    @PrimaryKey
    val profileId: String,
    val horizontal: Float,
    val vertical: Float,
    val movementMultiplier: Float,
    val cursorSpeed: Float,
    val invertX: Boolean,
    val invertY: Boolean,
    val accelerationEnabled: Boolean,
    val acceleration: Float,
    val preset: String,         // LOW, MEDIUM, HIGH, CUSTOM
)
