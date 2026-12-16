package com.mobilador.ff.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Controle individual dentro de um perfil.
 * Cada controle é uma linha; a posição e o binding são campos planos.
 */
@Entity(
    tableName = "mappings",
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
data class MappingEntity(
    @PrimaryKey
    val id: String,
    val profileId: String,
    val label: String,
    val type: String,               // TAP, COMBO, JOYSTICK, AIM
    val positionX: Float,
    val positionY: Float,
    val size: Float,
    val primaryEncoded: String?,    // InputSourceCodec.encode()
    val modifierEncoded: String?,
    val upEncoded: String?,         // joystick apenas
    val downEncoded: String?,
    val leftEncoded: String?,
    val rightEncoded: String?,
    val sortOrder: Int = 0,
)
