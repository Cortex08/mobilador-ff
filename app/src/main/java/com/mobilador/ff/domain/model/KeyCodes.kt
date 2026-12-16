package com.mobilador.ff.domain.model

/**
 * Espelho dos valores de android.view.KeyEvent.KEYCODE_* usados pelo app.
 * Os valores são públicos e estáveis na API do Android; repeti-los aqui mantém o
 * domínio testável em JVM puro (sem android.jar).
 */
object KeyCodes {
    const val DPAD_UP = 19
    const val DPAD_DOWN = 20
    const val DPAD_LEFT = 21
    const val DPAD_RIGHT = 22

    const val DIGIT_0 = 7
    const val DIGIT_1 = 8
    const val DIGIT_2 = 9
    const val DIGIT_3 = 10
    const val DIGIT_4 = 11
    const val DIGIT_5 = 12
    const val DIGIT_9 = 16

    const val A = 29
    const val C = 31
    const val D = 32
    const val E = 33
    const val F = 34
    const val G = 35
    const val Q = 45
    const val R = 46
    const val S = 47
    const val W = 51
    const val X = 52
    const val Z = 54

    const val COMMA = 55
    const val PERIOD = 56
    const val ALT_LEFT = 57
    const val ALT_RIGHT = 58
    const val SHIFT_LEFT = 59
    const val SHIFT_RIGHT = 60
    const val TAB = 61
    const val SPACE = 62
    const val ENTER = 66
    const val DEL = 67
    const val GRAVE = 68
    const val MINUS = 69
    const val EQUALS = 70
    const val LEFT_BRACKET = 71
    const val RIGHT_BRACKET = 72
    const val BACKSLASH = 73
    const val SEMICOLON = 74
    const val APOSTROPHE = 75
    const val SLASH = 76
    const val ESCAPE = 111
    const val CTRL_LEFT = 113
    const val CTRL_RIGHT = 114
    const val CAPS_LOCK = 115
    const val F1 = 131
    const val F12 = 142

    /** Limite superior aceito na importação de perfis (KeyEvent.getMaxKeyCode() é bem menor). */
    const val MAX_KEY_CODE = 1000

    val MODIFIERS: Set<Int> = setOf(ALT_LEFT, ALT_RIGHT, SHIFT_LEFT, SHIFT_RIGHT, CTRL_LEFT, CTRL_RIGHT)

    /** Rótulo de tecla como impresso no teclado (padrão internacional dos keycaps). */
    fun label(keyCode: Int): String = when (keyCode) {
        in A..Z -> ('A' + (keyCode - A)).toString()
        in DIGIT_0..DIGIT_9 -> ('0' + (keyCode - DIGIT_0)).toString()
        in F1..F12 -> "F${keyCode - F1 + 1}"
        SPACE -> "Space"
        TAB -> "Tab"
        ENTER -> "Enter"
        DEL -> "Backspace"
        ESCAPE -> "Esc"
        CAPS_LOCK -> "Caps"
        SHIFT_LEFT -> "L-Shift"
        SHIFT_RIGHT -> "R-Shift"
        CTRL_LEFT -> "L-Ctrl"
        CTRL_RIGHT -> "R-Ctrl"
        ALT_LEFT -> "L-Alt"
        ALT_RIGHT -> "R-Alt"
        GRAVE -> "`"
        MINUS -> "-"
        EQUALS -> "="
        LEFT_BRACKET -> "["
        RIGHT_BRACKET -> "]"
        BACKSLASH -> "\\"
        SEMICOLON -> ";"
        APOSTROPHE -> "'"
        SLASH -> "/"
        COMMA -> ","
        PERIOD -> "."
        DPAD_UP -> "↑"
        DPAD_DOWN -> "↓"
        DPAD_LEFT -> "←"
        DPAD_RIGHT -> "→"
        else -> "#$keyCode"
    }

    fun label(source: InputSource?): String = when (source) {
        null -> "—"
        is InputSource.Key -> label(source.keyCode)
        is InputSource.Mouse -> when (source.button) {
            MouseButtonType.LEFT -> "LMB"
            MouseButtonType.RIGHT -> "RMB"
            MouseButtonType.MIDDLE -> "MMB"
            MouseButtonType.BACK -> "M4"
            MouseButtonType.FORWARD -> "M5"
        }
        is InputSource.Wheel -> if (source.direction == WheelDirection.UP) "Wheel ↑" else "Wheel ↓"
    }
}
