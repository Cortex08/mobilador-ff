package com.mobilador.ff

import com.mobilador.ff.domain.model.*
import com.mobilador.ff.domain.profile.DefaultProfiles

/**
 * Dados de teste compartilhados entre os testes unitários.
 */
object TestFixtures {
    const val NOW = 1700000000000L
    const val LATER = 1700000060000L

    val KEY_W = InputSource.Key(KeyCodes.W)
    val KEY_A = InputSource.Key(KeyCodes.A)
    val KEY_S = InputSource.Key(KeyCodes.S)
    val KEY_D = InputSource.Key(KeyCodes.D)
    val KEY_SPACE = InputSource.Key(KeyCodes.SPACE)
    val KEY_R = InputSource.Key(KeyCodes.R)
    val KEY_C = InputSource.Key(KeyCodes.C)
    val KEY_F = InputSource.Key(KeyCodes.F)
    val KEY_TAB = InputSource.Key(KeyCodes.TAB)
    val KEY_ALT_LEFT = InputSource.Key(KeyCodes.ALT_LEFT)
    val KEY_SHIFT_LEFT = InputSource.Key(KeyCodes.SHIFT_LEFT)
    val KEY_1 = InputSource.Key(KeyCodes.DIGIT_1)

    val MOUSE_LEFT = InputSource.Mouse(MouseButtonType.LEFT)
    val MOUSE_RIGHT = InputSource.Mouse(MouseButtonType.RIGHT)
    val WHEEL_UP = InputSource.Wheel(WheelDirection.UP)

    fun defaultProfile(): MappingProfile = DefaultProfiles.freeFire("test-id", NOW)

    fun minimalProfile(): MappingProfile = MappingProfile(
        id = "minimal",
        name = "Minimal",
        controls = listOf(
            ControlMapping(
                id = "tap1",
                label = "Fire",
                type = ControlType.TAP,
                position = NormalizedPoint(0.85f, 0.62f),
                primary = MOUSE_LEFT,
            ),
            ControlMapping(
                id = "aim1",
                label = "Aim",
                type = ControlType.AIM,
                position = NormalizedPoint(0.6f, 0.5f),
                size = 0.25f,
            ),
            ControlMapping(
                id = "joy1",
                label = "Move",
                type = ControlType.JOYSTICK,
                position = NormalizedPoint(0.16f, 0.70f),
                size = 0.14f,
                up = KEY_W,
                down = KEY_S,
                left = KEY_A,
                right = KEY_D,
            ),
        ),
        referenceWidth = 1920,
        referenceHeight = 1080,
        createdAt = NOW,
        updatedAt = NOW,
    )

    fun profileWithCombo(): MappingProfile {
        val base = minimalProfile()
        return base.copy(
            controls = base.controls + ControlMapping(
                id = "combo1",
                label = "Combo",
                type = ControlType.COMBO,
                position = NormalizedPoint(0.5f, 0.5f),
                primary = KEY_R,
                modifier = KEY_SHIFT_LEFT,
            ),
        )
    }

    fun profileWithScroll(): MappingProfile {
        val base = minimalProfile()
        return base.copy(
            controls = base.controls + ControlMapping(
                id = "scroll1",
                label = "ScrollTap",
                type = ControlType.TAP,
                position = NormalizedPoint(0.5f, 0.3f),
                primary = WHEEL_UP,
            ),
        )
    }
}
