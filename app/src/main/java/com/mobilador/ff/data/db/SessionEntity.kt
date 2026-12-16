package com.mobilador.ff.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Registro de sessão de uso para diagnóstico e estatísticas.
 * Cada vez que o usuário ativa o mapeamento até desativar é uma sessão.
 */
@Entity(tableName = "sessions")
data class SessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val profileId: String,
    val profileName: String,
    val startedAt: Long,
    val endedAt: Long? = null,
    val endReason: String? = null,      // USER_STOPPED, DEVICE_DISCONNECTED, SERVICE_LOST, ERROR
    val deviceDescriptors: String,      // JSON array de descriptors
    val errorMessage: String? = null,
    val durationMs: Long? = null,
)
