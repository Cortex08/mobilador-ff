package com.mobilador.ff.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Dispositivo já visto pelo app. Guarda o par vendorId/productId
 * para classificação rápida e o último estado de compatibilidade.
 */
@Entity(tableName = "devices")
data class DeviceEntity(
    @PrimaryKey
    val descriptor: String,
    val name: String,
    val vendorId: Int,
    val productId: Int,
    val sources: Int,
    val keyboardType: Int,
    val transport: String,          // USB, BLUETOOTH, DESCONHECIDO
    val compatibility: String,      // COMPATIVEL, COMPATIBILIDADE_PARCIAL, NAO_SUPORTADO
    val lastSeenMs: Long,
    val firstSeenMs: Long,
)
