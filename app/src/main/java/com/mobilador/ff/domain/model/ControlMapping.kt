package com.mobilador.ff.domain.model

/**
 * Posição normalizada (0..1) dentro da área de referência (Seção 5.4): o layout
 * não é guardado em pixels absolutos, para funcionar em outras resoluções/proporções.
 */
data class NormalizedPoint(val x: Float, val y: Float) {
    init {
        require(x in 0f..1f) { "x fora de 0..1: $x" }
        require(y in 0f..1f) { "y fora de 0..1: $y" }
    }

    companion object {
        val CENTER = NormalizedPoint(0.5f, 0.5f)

        /** Cria um ponto sempre válido, limitando a 0..1 (NaN vira o centro). */
        fun clamped(x: Float, y: Float): NormalizedPoint = NormalizedPoint(
            if (x.isNaN()) 0.5f else x.coerceIn(0f, 1f),
            if (y.isNaN()) 0.5f else y.coerceIn(0f, 1f),
        )
    }
}

/**
 * Tipos de controle (Seção 6):
 * - TAP: segurar um ponto enquanto a entrada estiver pressionada (tecla, botão do mouse, scroll gera um toque curto);
 * - COMBO: igual ao TAP, mas só dispara com o modificador pressionado (ex.: Shift + R);
 * - JOYSTICK: quatro entradas de direção (W/A/S/D) movem um "dedo" a partir do centro do joystick virtual do jogo;
 * - AIM: área de mira controlada pelo movimento relativo do mouse.
 */
enum class ControlType { TAP, COMBO, JOYSTICK, AIM }

/**
 * Um controle do layout. Campos de entrada são opcionais porque cada tipo usa
 * um subconjunto (validado por ProfileValidator):
 * TAP → primary; COMBO → modifier + primary; JOYSTICK → up/down/left/right; AIM → nenhum.
 *
 * [size] é um raio normalizado pela ALTURA da área de referência (para que um
 * círculo continue circular em telas com proporções diferentes).
 */
data class ControlMapping(
    val id: String,
    val label: String,
    val type: ControlType,
    val position: NormalizedPoint,
    val size: Float = DEFAULT_TAP_SIZE,
    val primary: InputSource? = null,
    val modifier: InputSource? = null,
    val up: InputSource? = null,
    val down: InputSource? = null,
    val left: InputSource? = null,
    val right: InputSource? = null,
) {
    fun boundSources(): List<InputSource> = listOfNotNull(primary, modifier, up, down, left, right)

    companion object {
        const val DEFAULT_TAP_SIZE = 0.06f
        const val DEFAULT_JOYSTICK_SIZE = 0.14f
        const val DEFAULT_AIM_SIZE = 0.25f
        const val MIN_SIZE = 0.02f
        const val MAX_SIZE = 0.5f
        const val MAX_LABEL_LENGTH = 24
    }
}

/** Área da tela à qual as coordenadas normalizadas se referem (recortes de câmera / barras). */
enum class ReferenceArea { FULL_SCREEN, SAFE_AREA }

/** Perfil completo (Seção 5.6). */
data class MappingProfile(
    val id: String,
    val name: String,
    val controls: List<ControlMapping>,
    val sensitivity: SensitivitySettings = SensitivitySettings(),
    val referenceWidth: Int,
    val referenceHeight: Int,
    val landscape: Boolean = true,
    val referenceArea: ReferenceArea = ReferenceArea.FULL_SCREEN,
    /** Tecla que alterna entre mira (mouse controla a câmera) e cursor virtual. */
    val cursorToggleKey: InputSource? = InputSource.Key(KeyCodes.ALT_LEFT),
    val createdAt: Long,
    val updatedAt: Long,
    val isDefault: Boolean = false,
    /** Captura de tela do jogo usada só como fundo do editor (arquivo local; não é exportada). */
    val backgroundImagePath: String? = null,
)
