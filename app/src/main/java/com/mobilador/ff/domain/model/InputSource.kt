package com.mobilador.ff.domain.model

/**
 * Entrada física que pode ser associada a um controle (Seção 6).
 * Puro Kotlin: os códigos de tecla são os mesmos valores de android.view.KeyEvent
 * (ver [KeyCodes]), mas esta camada não depende do framework Android.
 */
sealed class InputSource {
    data class Key(val keyCode: Int) : InputSource()
    data class Mouse(val button: MouseButtonType) : InputSource()
    data class Wheel(val direction: WheelDirection) : InputSource()
}

enum class MouseButtonType { LEFT, RIGHT, MIDDLE, BACK, FORWARD }

enum class WheelDirection { UP, DOWN }

/** Serialização textual estável usada no banco (Room) e na exportação de perfis. */
object InputSourceCodec {

    fun encode(source: InputSource?): String? = when (source) {
        null -> null
        is InputSource.Key -> "key:${source.keyCode}"
        is InputSource.Mouse -> "mouse:${source.button.name}"
        is InputSource.Wheel -> "wheel:${source.direction.name}"
    }

    fun decode(value: String?): InputSource? {
        if (value.isNullOrBlank()) return null
        val parts = value.split(":", limit = 2)
        if (parts.size != 2) return null
        val kind = parts[0]
        val arg = parts[1]
        return when (kind) {
            "key" -> arg.toIntOrNull()?.takeIf { it in 1..KeyCodes.MAX_KEY_CODE }?.let { InputSource.Key(it) }
            "mouse" -> MouseButtonType.entries.firstOrNull { it.name == arg }?.let { InputSource.Mouse(it) }
            "wheel" -> WheelDirection.entries.firstOrNull { it.name == arg }?.let { InputSource.Wheel(it) }
            else -> null
        }
    }
}
