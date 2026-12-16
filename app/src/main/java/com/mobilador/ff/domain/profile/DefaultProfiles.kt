package com.mobilador.ff.domain.profile

import com.mobilador.ff.domain.model.ControlMapping
import com.mobilador.ff.domain.model.ControlType
import com.mobilador.ff.domain.model.InputSource
import com.mobilador.ff.domain.model.KeyCodes
import com.mobilador.ff.domain.model.MappingProfile
import com.mobilador.ff.domain.model.MouseButtonType
import com.mobilador.ff.domain.model.NormalizedPoint
import com.mobilador.ff.domain.model.SensitivitySettings

/**
 * Layout padrão com as teclas da Seção 6. As POSIÇÕES são aproximações de um HUD
 * de tiro em terceira pessoa em paisagem — não são lidas do jogo (isso é proibido
 * pela Seção 15) e variam com o HUD personalizado de cada jogador. O usuário deve
 * ajustá-las no editor sobre uma captura de tela da própria partida.
 */
object DefaultProfiles {

    const val DEFAULT_NAME = "Free Fire — padrão"

    fun freeFire(id: String, now: Long, referenceWidth: Int = 1920, referenceHeight: Int = 1080, name: String = DEFAULT_NAME) =
        MappingProfile(
            id = id,
            name = name,
            controls = freeFireControls(),
            sensitivity = SensitivitySettings(),
            referenceWidth = referenceWidth,
            referenceHeight = referenceHeight,
            landscape = true,
            createdAt = now,
            updatedAt = now,
            isDefault = true,
        )

    fun freeFireControls(): List<ControlMapping> = listOf(
        ControlMapping(
            id = "joystick", label = "Movimento", type = ControlType.JOYSTICK,
            position = NormalizedPoint(0.16f, 0.70f), size = ControlMapping.DEFAULT_JOYSTICK_SIZE,
            up = key(KeyCodes.W), down = key(KeyCodes.S), left = key(KeyCodes.A), right = key(KeyCodes.D),
        ),
        ControlMapping(
            id = "aim", label = "Câmera / mira", type = ControlType.AIM,
            position = NormalizedPoint(0.62f, 0.42f), size = ControlMapping.DEFAULT_AIM_SIZE,
        ),
        tap("fire", "Disparar", 0.85f, 0.62f, mouse(MouseButtonType.LEFT), size = 0.08f),
        tap("scope", "Mirar", 0.92f, 0.42f, mouse(MouseButtonType.RIGHT)),
        tap("jump", "Pular", 0.93f, 0.76f, key(KeyCodes.SPACE)),
        tap("crouch", "Agachar", 0.80f, 0.88f, key(KeyCodes.C)),
        tap("prone", "Deitar", 0.88f, 0.90f, key(KeyCodes.Z)),
        tap("reload", "Recarregar", 0.72f, 0.84f, key(KeyCodes.R)),
        tap("interact", "Interagir", 0.60f, 0.64f, key(KeyCodes.F)),
        tap("weapon1", "Arma 1", 0.43f, 0.88f, key(KeyCodes.DIGIT_1)),
        tap("weapon2", "Arma 2", 0.55f, 0.88f, key(KeyCodes.DIGIT_2)),
        tap("backpack", "Mochila", 0.95f, 0.10f, key(KeyCodes.TAB)),
    )

    private fun key(code: Int) = InputSource.Key(code)
    private fun mouse(button: MouseButtonType) = InputSource.Mouse(button)

    private fun tap(id: String, label: String, x: Float, y: Float, source: InputSource, size: Float = ControlMapping.DEFAULT_TAP_SIZE) =
        ControlMapping(id = id, label = label, type = ControlType.TAP, position = NormalizedPoint(x, y), size = size, primary = source)
}
