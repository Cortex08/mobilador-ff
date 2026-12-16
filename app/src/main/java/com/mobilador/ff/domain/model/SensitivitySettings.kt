package com.mobilador.ff.domain.model

enum class SensitivityPreset { LOW, MEDIUM, HIGH, CUSTOM }

/**
 * Sensibilidade por perfil (Seção 5.5 / 7). Valores são multiplicadores sobre o
 * deslocamento bruto do mouse, não "valores universais": o mesmo número se sente
 * diferente em aparelhos com resoluções e DPI de mouse diferentes.
 */
data class SensitivitySettings(
    val horizontal: Float = 1.0f,
    val vertical: Float = 1.0f,
    val movementMultiplier: Float = 1.0f,
    /** Velocidade do cursor virtual (modo cursor). */
    val cursorSpeed: Float = 1.0f,
    val invertX: Boolean = false,
    val invertY: Boolean = false,
    val accelerationEnabled: Boolean = false,
    /** Expoente da curva de aceleração (1.0 = linear). */
    val acceleration: Float = 1.2f,
    val preset: SensitivityPreset = SensitivityPreset.MEDIUM,
)
