package com.mobilador.ff.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Perfil de mapeamento persistido. Os controles ficam em [MappingEntity].
 * A sensibilidade fica em [SensitivityEntity].
 */
@Entity(tableName = "profiles")
data class ProfileEntity(
    @PrimaryKey
    val id: String,
    val name: String,
    val referenceWidth: Int,
    val referenceHeight: Int,
    val referenceArea: String,          // FULL_SCREEN ou SAFE_AREA
    val cursorToggleKeyCode: Int?,      // null = padrão (ALT_LEFT)
    val createdAt: Long,
    val updatedAt: Long,
    val isActive: Boolean = false,      // apenas um ativo por vez
    val isDefault: Boolean = false,     // true para perfis padrão gerados pelo app (ex.: Free Fire)
    val backgroundImagePath: String? = null, // captura de tela local usada como fundo no editor
)
