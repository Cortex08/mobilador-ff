package com.mobilador.ff.domain.engine

import com.mobilador.ff.domain.model.SensitivityPreset
import com.mobilador.ff.domain.model.SensitivitySettings
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

/**
 * Regras de sensibilidade (Seção 5.5 / 7): presets Baixa/Média/Alta/Personalizada,
 * limites de valores, inversão de eixos e curva de aceleração opcional.
 * Nenhuma assistência de mira: a saída depende só do deslocamento que o usuário fez.
 */
object SensitivityManager {
    const val MIN_VALUE = 0.1f
    const val MAX_VALUE = 5.0f
    const val MIN_ACCELERATION = 1.0f
    const val MAX_ACCELERATION = 2.0f

    /** Teto do fator de aceleração, para um puxão brusco não "teleportar" a câmera. */
    private const val MAX_ACCEL_FACTOR = 4.0f

    fun preset(preset: SensitivityPreset): SensitivitySettings = applyPreset(SensitivitySettings(), preset)

    /** Aplica um preset preservando preferências que não fazem parte dele (inversão, aceleração). */
    fun applyPreset(current: SensitivitySettings, preset: SensitivityPreset): SensitivitySettings = when (preset) {
        SensitivityPreset.LOW -> current.copy(horizontal = 0.6f, vertical = 0.6f, movementMultiplier = 1.0f, cursorSpeed = 0.8f, preset = preset)
        SensitivityPreset.MEDIUM -> current.copy(horizontal = 1.0f, vertical = 1.0f, movementMultiplier = 1.0f, cursorSpeed = 1.0f, preset = preset)
        SensitivityPreset.HIGH -> current.copy(horizontal = 1.6f, vertical = 1.6f, movementMultiplier = 1.0f, cursorSpeed = 1.4f, preset = preset)
        SensitivityPreset.CUSTOM -> current.copy(preset = preset)
    }

    /** Limita todos os campos a faixas válidas (usado em edição e na importação de perfis). */
    fun sanitize(s: SensitivitySettings): SensitivitySettings = s.copy(
        horizontal = clampValue(s.horizontal),
        vertical = clampValue(s.vertical),
        movementMultiplier = clampValue(s.movementMultiplier),
        cursorSpeed = clampValue(s.cursorSpeed),
        acceleration = if (s.acceleration.isNaN()) MIN_ACCELERATION else s.acceleration.coerceIn(MIN_ACCELERATION, MAX_ACCELERATION),
    )

    /** Qualquer ajuste manual de valor transforma o perfil em "Personalizada". */
    fun edit(current: SensitivitySettings, change: (SensitivitySettings) -> SensitivitySettings): SensitivitySettings =
        sanitize(change(current)).copy(preset = SensitivityPreset.CUSTOM)

    /** Deslocamento do mouse (px) → deslocamento do dedo de mira (px de tela). */
    fun scaleAim(dx: Float, dy: Float, s: SensitivitySettings): Pair<Float, Float> {
        val sx = if (s.invertX) -dx else dx
        val sy = if (s.invertY) -dy else dy
        val accel = accelerationFactor(dx, dy, s)
        return (sx * s.horizontal * s.movementMultiplier * accel) to (sy * s.vertical * s.movementMultiplier * accel)
    }

    /** Deslocamento do mouse (px) → deslocamento do cursor virtual (px de tela). Sem inversão nem aceleração. */
    fun scaleCursor(dx: Float, dy: Float, s: SensitivitySettings): Pair<Float, Float> =
        (dx * s.cursorSpeed) to (dy * s.cursorSpeed)

    private fun accelerationFactor(dx: Float, dy: Float, s: SensitivitySettings): Float {
        if (!s.accelerationEnabled || s.acceleration <= 1.0f) return 1.0f
        val magnitude = sqrt(dx * dx + dy * dy)
        if (magnitude <= 0f) return 1.0f
        // m^(a-1): movimentos pequenos (<1px) ficam mais finos, grandes ficam mais rápidos.
        return min(magnitude.pow(s.acceleration - 1.0f), MAX_ACCEL_FACTOR)
    }

    private fun clampValue(v: Float): Float = if (v.isNaN()) 1.0f else v.coerceIn(MIN_VALUE, MAX_VALUE)
}
