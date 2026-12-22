package com.mobilador.ff.domain.engine

import com.mobilador.ff.domain.model.ControlMapping
import com.mobilador.ff.domain.model.ControlType
import com.mobilador.ff.domain.model.InputSource
import com.mobilador.ff.domain.model.KeyCodes
import com.mobilador.ff.domain.model.MappingProfile
import com.mobilador.ff.domain.model.MouseButtonType
import com.mobilador.ff.domain.model.NormalizedPoint
import com.mobilador.ff.domain.model.WheelDirection
import kotlin.math.hypot
import kotlin.math.sqrt

/** Modo do mouse: mira (move a câmera do jogo) ou cursor virtual (clica em menus). */
enum class InputMode { AIM, CURSOR }

/** Resultado de uma tecla: se deve ser consumida (não chegar ao jogo) e os gestos gerados. */
data class KeyResult(val consumed: Boolean, val commands: List<GestureCommand>)

/**
 * Motor de mapeamento (Seção 6). Converte entrada física em [GestureCommand]s de
 * alto nível. Puro Kotlin, single-thread, sem relógio próprio (o tempo é injetado),
 * para ser testável em JVM.
 *
 * Garantias exigidas pelo escopo:
 * - não duplica eventos: auto-repeat do teclado e botão já pressionado são ignorados;
 * - eventos simultâneos: cada ativação gera um stroke com id único;
 * - sem comandos presos: soltar algo que não estava pressionado não gera nada, e
 *   [releaseAll] cancela tudo (desconexão, pausa, troca de perfil, erro);
 * - nenhuma automação: todo gesto corresponde a uma ação física do usuário. Não há
 *   disparo automático, repetição programada, compensação de recuo nem ajuda de mira.
 */
class MappingEngine(
    profile: MappingProfile,
    private val idleAimTimeoutMs: Long = DEFAULT_IDLE_AIM_TIMEOUT_MS,
) {
    var profile: MappingProfile = profile
        private set
    // Começa suspensa (CURSOR): a sessão abre com o mouse virando cursor de
    // menu, e quem quiser mirar precisa desligar "Suspender mira" em
    // Configurações → Editar HUD. startSession() também força isto a cada
    // nova sessão (ver MobiladorAccessibilityService).
    var mode: InputMode = InputMode.CURSOR
        private set
    var cursor: NormalizedPoint = NormalizedPoint.CENTER
        private set

    /**
     * Cache do controle AIM do perfil atual, recalculado só quando o perfil muda
     * (ver [updateProfile]). Antes, [moveAim] fazia `profile.controls.firstOrNull{...}`
     * a cada chamada — ou seja, a cada delta bruto do mouse (taxa de polling do
     * mouse, podendo passar de 100/s), varrendo a lista de controles inteira em
     * cima do caminho mais quente do app.
     */
    private var aimControl: ControlMapping? = profile.controls.firstOrNull { it.type == ControlType.AIM }

    private var areaWidthPx = DEFAULT_AREA_WIDTH
    private var areaHeightPx = DEFAULT_AREA_HEIGHT
    private var strokeSeq = 0L

    private val pressedKeys = mutableSetOf<Int>()
    private val pressedMouse = mutableSetOf<MouseButtonType>()

    /** controlId → strokeId ativo (TAP, COMBO, JOYSTICK). */
    private val activeStrokeByControl = mutableMapOf<String, String>()

    /** Entrada física → controlId que ela iniciou (para soltar o controle certo). */
    private val ownerBySource = mutableMapOf<InputSource, String>()

    private enum class Direction { UP, DOWN, LEFT, RIGHT }
    private val joystickHeld = mutableMapOf<String, MutableSet<Direction>>()

    private var aimStrokeId: String? = null
    private var aimOffsetX = 0f
    private var aimOffsetY = 0f
    private var lastAimMoveMs = 0L

    private var cursorStrokeId: String? = null

    /** Quantos strokes este motor considera ativos (diagnóstico e testes). */
    val activeStrokeCount: Int
        get() = activeStrokeByControl.size + (if (aimStrokeId != null) 1 else 0) + (if (cursorStrokeId != null) 1 else 0)

    /** Tamanho em pixels da área de referência atual (muda com rotação/aparelho). */
    fun setArea(widthPx: Int, heightPx: Int) {
        if (widthPx <= 0 || heightPx <= 0) return
        areaWidthPx = widthPx.toFloat()
        areaHeightPx = heightPx.toFloat()
    }

    /** Troca de perfil: solta tudo antes, para nada ficar pressionado no layout antigo. */
    fun updateProfile(newProfile: MappingProfile): List<GestureCommand> {
        val released = releaseAll()
        profile = newProfile
        aimControl = newProfile.controls.firstOrNull { it.type == ControlType.AIM }
        return released
    }

    fun isBound(source: InputSource): Boolean =
        source == profile.cursorToggleKey || profile.controls.any { control ->
            when (control.type) {
                ControlType.TAP, ControlType.COMBO -> control.primary == source
                ControlType.JOYSTICK -> source == control.up || source == control.down || source == control.left || source == control.right
                ControlType.AIM -> false
            }
        }

    // ---------------------------------------------------------------- teclado

    fun onKey(keyCode: Int, down: Boolean): KeyResult {
        val source = InputSource.Key(keyCode)

        if (source == profile.cursorToggleKey) {
            if (down) {
                if (!pressedKeys.add(keyCode)) return KeyResult(true, emptyList()) // repeat
                return KeyResult(true, toggleMode())
            }
            pressedKeys.remove(keyCode)
            return KeyResult(true, emptyList())
        }

        return if (down) {
            if (!pressedKeys.add(keyCode)) KeyResult(isBound(source), emptyList()) // auto-repeat: nunca duplica
            else press(source)
        } else {
            pressedKeys.remove(keyCode)
            release(source)
        }
    }

    // ---------------------------------------------------------------- mouse

    fun onMouseButton(button: MouseButtonType, down: Boolean): List<GestureCommand> {
        if (down) {
            if (!pressedMouse.add(button)) return emptyList()
        } else {
            if (!pressedMouse.remove(button)) return emptyList()
        }
        val source = InputSource.Mouse(button)
        if (mode == InputMode.CURSOR) {
            return if (button == MouseButtonType.LEFT) {
                if (down) beginCursorClick() else endCursorClick()
            } else {
                emptyList()
            }
        }
        return if (down) press(source).commands else release(source).commands
    }

    /** Scroll gera um toque curto no controle associado (Begin + End no mesmo lote). */
    fun onWheel(direction: WheelDirection): List<GestureCommand> {
        val source = InputSource.Wheel(direction)
        val control = profile.controls.firstOrNull { it.type == ControlType.TAP && it.primary == source } ?: return emptyList()
        if (activeStrokeByControl.containsKey(control.id)) return emptyList()
        val id = newStrokeId(control.id)
        return listOf(GestureCommand.Begin(id, control.position), GestureCommand.End(id))
    }

    /** Deslocamento relativo do mouse em px (pointer capture). [nowMs] alimenta o timeout de inatividade. */
    fun onMouseMove(dx: Float, dy: Float, nowMs: Long): List<GestureCommand> {
        if ((dx == 0f && dy == 0f) || dx.isNaN() || dy.isNaN()) return emptyList()
        return when (mode) {
            InputMode.AIM -> moveAim(dx, dy, nowMs)
            InputMode.CURSOR -> moveCursor(dx, dy)
        }
    }

    /**
     * Chamado a cada quadro de despacho. Solta o dedo de mira depois de um tempo sem
     * movimento, para que o laço de despacho pare sozinho (Seção 12: sem laço contínuo
     * desnecessário) e a área de mira fique livre.
     */
    fun tick(nowMs: Long): List<GestureCommand> {
        val id = aimStrokeId ?: return emptyList()
        if (nowMs - lastAimMoveMs < idleAimTimeoutMs) return emptyList()
        aimStrokeId = null
        return listOf(GestureCommand.End(id))
    }

    // ---------------------------------------------------------------- modo

    fun toggleMode(): List<GestureCommand> =
        setMode(if (mode == InputMode.AIM) InputMode.CURSOR else InputMode.AIM)

    fun setMode(newMode: InputMode): List<GestureCommand> {
        if (newMode == mode) return emptyList()
        val commands = mutableListOf<GestureCommand>()
        if (newMode == InputMode.CURSOR) {
            commands += endAim()
            commands += releaseMouseOwned()
        } else {
            commands += endCursorClick()
        }
        mode = newMode
        return commands
    }

    /** Cancela tudo que estiver ativo. Idempotente: chamar duas vezes não gera nada na segunda. */
    fun releaseAll(): List<GestureCommand> {
        val commands = mutableListOf<GestureCommand>()
        activeStrokeByControl.values.forEach { commands += GestureCommand.Cancel(it) }
        aimStrokeId?.let { commands += GestureCommand.Cancel(it) }
        cursorStrokeId?.let { commands += GestureCommand.Cancel(it) }
        activeStrokeByControl.clear()
        ownerBySource.clear()
        joystickHeld.clear()
        pressedKeys.clear()
        pressedMouse.clear()
        aimStrokeId = null
        cursorStrokeId = null
        return commands
    }

    // ---------------------------------------------------------------- interno

    private fun isHeld(source: InputSource?): Boolean = when (source) {
        is InputSource.Key -> source.keyCode in pressedKeys
        is InputSource.Mouse -> source.button in pressedMouse
        else -> false
    }

    private fun press(source: InputSource): KeyResult {
        val combo = profile.controls.firstOrNull {
            it.type == ControlType.COMBO && it.primary == source && isHeld(it.modifier)
        }
        if (combo != null) return KeyResult(true, beginHold(combo, source))

        val tap = profile.controls.firstOrNull { it.type == ControlType.TAP && it.primary == source }
        if (tap != null) return KeyResult(true, beginHold(tap, source))

        for (joystick in profile.controls) {
            if (joystick.type != ControlType.JOYSTICK) continue
            val direction = directionOf(joystick, source) ?: continue
            return KeyResult(true, updateJoystick(joystick, direction, pressed = true))
        }

        // Modificadores só usados em combos passam adiante (não atrapalham digitação fora do jogo).
        val usedOnlyAsModifier = source is InputSource.Key && source.keyCode in KeyCodes.MODIFIERS
        return KeyResult(!usedOnlyAsModifier && isBound(source), emptyList())
    }

    private fun release(source: InputSource): KeyResult {
        val ownerId = ownerBySource.remove(source)
        if (ownerId != null) {
            val strokeId = activeStrokeByControl.remove(ownerId)
            return KeyResult(true, listOfNotNull(strokeId?.let { GestureCommand.End(it) }))
        }
        for (joystick in profile.controls) {
            if (joystick.type != ControlType.JOYSTICK) continue
            val direction = directionOf(joystick, source) ?: continue
            return KeyResult(true, updateJoystick(joystick, direction, pressed = false))
        }
        return KeyResult(isBound(source), emptyList())
    }

    private fun beginHold(control: ControlMapping, source: InputSource): List<GestureCommand> {
        if (activeStrokeByControl.containsKey(control.id)) return emptyList()
        val id = newStrokeId(control.id)
        activeStrokeByControl[control.id] = id
        ownerBySource[source] = control.id
        return listOf(GestureCommand.Begin(id, control.position))
    }

    private fun directionOf(control: ControlMapping, source: InputSource): Direction? = when (source) {
        control.up -> Direction.UP
        control.down -> Direction.DOWN
        control.left -> Direction.LEFT
        control.right -> Direction.RIGHT
        else -> null
    }

    private fun updateJoystick(control: ControlMapping, direction: Direction, pressed: Boolean): List<GestureCommand> {
        val held = joystickHeld.getOrPut(control.id) { mutableSetOf() }
        val changed = if (pressed) held.add(direction) else held.remove(direction)
        if (!changed) return emptyList()

        val vx = (if (Direction.RIGHT in held) 1f else 0f) - (if (Direction.LEFT in held) 1f else 0f)
        val vy = (if (Direction.DOWN in held) 1f else 0f) - (if (Direction.UP in held) 1f else 0f)
        val existing = activeStrokeByControl[control.id]

        if (vx == 0f && vy == 0f) {
            if (existing == null) return emptyList()
            activeStrokeByControl.remove(control.id)
            return listOf(GestureCommand.End(existing))
        }

        val length = sqrt(vx * vx + vy * vy) // diagonal com o mesmo alcance das direções retas
        val radiusY = control.size
        val radiusX = control.size * areaHeightPx / areaWidthPx
        val target = NormalizedPoint.clamped(
            control.position.x + vx / length * radiusX,
            control.position.y + vy / length * radiusY,
        )

        if (existing != null) return listOf(GestureCommand.Move(existing, target))
        val id = newStrokeId(control.id)
        activeStrokeByControl[control.id] = id
        return listOf(GestureCommand.Begin(id, control.position), GestureCommand.Move(id, target))
    }

    private fun moveAim(dx: Float, dy: Float, nowMs: Long): List<GestureCommand> {
        val aim = aimControl ?: return emptyList()
        val (sx, sy) = SensitivityManager.scaleAim(dx, dy, profile.sensitivity)
        val limit = aim.size * areaHeightPx * REANCHOR_FRACTION
        val commands = mutableListOf<GestureCommand>()

        var id = aimStrokeId
        if (id == null) {
            id = newStrokeId(aim.id)
            aimStrokeId = id
            aimOffsetX = 0f
            aimOffsetY = 0f
            commands += GestureCommand.Begin(id, aim.position)
        }

        var nx = aimOffsetX + sx
        var ny = aimOffsetY + sy
        if (hypot(nx, ny) > limit) {
            // Reancoragem: o dedo virtual chegou à borda da área de mira. Levanta e volta a
            // tocar no centro, continuando o movimento — é assim que um giro "infinito" é possível
            // com toque. Gera uma pequena descontinuidade (documentada em VIABILIDADE_TECNICA.md).
            commands += GestureCommand.End(id)
            id = newStrokeId(aim.id)
            aimStrokeId = id
            commands += GestureCommand.Begin(id, aim.position)
            val magnitude = hypot(sx, sy)
            val scale = if (magnitude > limit && magnitude > 0f) limit / magnitude else 1f
            nx = sx * scale
            ny = sy * scale
        }

        aimOffsetX = nx
        aimOffsetY = ny
        lastAimMoveMs = nowMs
        commands += GestureCommand.Move(id, offsetPoint(aim.position, nx, ny))
        return commands
    }

    private fun moveCursor(dx: Float, dy: Float): List<GestureCommand> {
        val (sx, sy) = SensitivityManager.scaleCursor(dx, dy, profile.sensitivity)
        cursor = NormalizedPoint.clamped(cursor.x + sx / areaWidthPx, cursor.y + sy / areaHeightPx)
        val id = cursorStrokeId ?: return emptyList()
        return listOf(GestureCommand.Move(id, cursor)) // arrastar com o botão pressionado
    }

    private fun beginCursorClick(): List<GestureCommand> {
        if (cursorStrokeId != null) return emptyList()
        val id = newStrokeId(CURSOR_STROKE_PREFIX)
        cursorStrokeId = id
        return listOf(GestureCommand.Begin(id, cursor))
    }

    private fun endCursorClick(): List<GestureCommand> {
        val id = cursorStrokeId ?: return emptyList()
        cursorStrokeId = null
        return listOf(GestureCommand.End(id))
    }

    private fun endAim(): List<GestureCommand> {
        val id = aimStrokeId ?: return emptyList()
        aimStrokeId = null
        return listOf(GestureCommand.End(id))
    }

    private fun releaseMouseOwned(): List<GestureCommand> {
        val commands = mutableListOf<GestureCommand>()
        val mouseSources = ownerBySource.keys.filterIsInstance<InputSource.Mouse>()
        for (source in mouseSources) {
            val controlId = ownerBySource.remove(source) ?: continue
            activeStrokeByControl.remove(controlId)?.let { commands += GestureCommand.End(it) }
        }
        return commands
    }

    private fun offsetPoint(base: NormalizedPoint, offsetXPx: Float, offsetYPx: Float): NormalizedPoint =
        NormalizedPoint.clamped(base.x + offsetXPx / areaWidthPx, base.y + offsetYPx / areaHeightPx)

    private fun newStrokeId(prefix: String): String = "$prefix#${++strokeSeq}"

    companion object {
        const val DEFAULT_IDLE_AIM_TIMEOUT_MS = 250L
        /** Fração do raio da área de mira em que o dedo é reancorado no centro. */
        const val REANCHOR_FRACTION = 0.85f
        const val CURSOR_STROKE_PREFIX = "cursor"
        private const val DEFAULT_AREA_WIDTH = 1920f
        private const val DEFAULT_AREA_HEIGHT = 1080f
    }
}
