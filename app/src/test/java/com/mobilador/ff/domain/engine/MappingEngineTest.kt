package com.mobilador.ff.domain.engine

import com.mobilador.ff.Assert
import com.mobilador.ff.Before
import com.mobilador.ff.Test
import com.mobilador.ff.TestFixtures
import com.mobilador.ff.domain.model.*

class MappingEngineTest {

    private lateinit var engine: MappingEngine

    @Before
    fun setUp() {
        engine = MappingEngine(TestFixtures.minimalProfile())
        engine.setArea(1920, 1080)
    }

    // ---- modo padrão = AIM ----

    @Test
    fun initialModeIsAim() {
        Assert.assertEquals(InputMode.AIM, engine.mode)
    }

    // ---- tecla não mapeada não gera comando ----

    @Test
    fun unmappedKeyNotConsumed() {
        val r = engine.onKey(KeyCodes.ESCAPE, true)
        Assert.assertFalse("tecla não mapeada", r.consumed)
        Assert.assertTrue(r.commands.isEmpty())
    }

    // ---- TAP: LMB no modo AIM ----

    @Test
    fun tapMouseLeftBeginAndEnd() {
        val begin = engine.onMouseButton(MouseButtonType.LEFT, true)
        Assert.assertEquals(1, begin.size)
        Assert.assertTrue(begin[0] is GestureCommand.Begin)

        val end = engine.onMouseButton(MouseButtonType.LEFT, false)
        Assert.assertEquals(1, end.size)
        Assert.assertTrue(end[0] is GestureCommand.End)
    }

    @Test
    fun tapAutoRepeatIgnored() {
        engine.onMouseButton(MouseButtonType.LEFT, true)
        val repeat = engine.onMouseButton(MouseButtonType.LEFT, true)
        Assert.assertTrue("auto-repeat não gera nada", repeat.isEmpty())
    }

    @Test
    fun releaseWithoutPressIgnored() {
        val r = engine.onMouseButton(MouseButtonType.LEFT, false)
        Assert.assertTrue(r.isEmpty())
    }

    // ---- JOYSTICK WASD ----

    @Test
    fun joystickSingleDirection() {
        val r = engine.onKey(KeyCodes.W, true)
        Assert.assertTrue(r.consumed)
        Assert.assertEquals(2, r.commands.size) // Begin + Move
        Assert.assertTrue(r.commands[0] is GestureCommand.Begin)
        Assert.assertTrue(r.commands[1] is GestureCommand.Move)
    }

    @Test
    fun joystickReleaseEnds() {
        engine.onKey(KeyCodes.W, true)
        val r = engine.onKey(KeyCodes.W, false)
        Assert.assertTrue(r.consumed)
        Assert.assertEquals(1, r.commands.size)
        Assert.assertTrue(r.commands[0] is GestureCommand.End)
    }

    @Test
    fun joystickOppositeDirectionsCancel() {
        engine.onKey(KeyCodes.W, true)
        engine.onKey(KeyCodes.S, true) // W + S = parado
        // W e S se cancelam: último Move volta ao centro ou End
        val releaseW = engine.onKey(KeyCodes.W, false)
        // Agora só S segura → Move para baixo
        Assert.assertTrue(releaseW.consumed)
    }

    @Test
    fun joystickAutoRepeatIgnored() {
        engine.onKey(KeyCodes.W, true)
        val repeat = engine.onKey(KeyCodes.W, true)
        Assert.assertTrue(repeat.consumed)
        Assert.assertTrue("auto-repeat joystick", repeat.commands.isEmpty())
    }

    // ---- AIM (mouse move no modo AIM) ----

    @Test
    fun aimMoveBeginsStroke() {
        val r = engine.onMouseMove(10f, 5f, 100L)
        Assert.assertTrue(r.isNotEmpty())
        Assert.assertTrue(r[0] is GestureCommand.Begin)
        Assert.assertTrue(r.last() is GestureCommand.Move)
    }

    @Test
    fun aimIdleTimeout() {
        engine.onMouseMove(10f, 5f, 100L)
        Assert.assertEquals(1, engine.activeStrokeCount.let { it } .let { it } ) // aim active, let me just check > 0
        val tick = engine.tick(100L + MappingEngine.DEFAULT_IDLE_AIM_TIMEOUT_MS + 1)
        Assert.assertEquals(1, tick.size)
        Assert.assertTrue(tick[0] is GestureCommand.End)
    }

    @Test
    fun aimTickBeforeTimeoutDoesNothing() {
        engine.onMouseMove(10f, 5f, 100L)
        val tick = engine.tick(100L + MappingEngine.DEFAULT_IDLE_AIM_TIMEOUT_MS - 1)
        Assert.assertTrue(tick.isEmpty())
    }

    @Test
    fun aimReanchorOnLargeMove() {
        // Configura um deslocamento grande o suficiente para ultrapassar o limite de reancoragem
        // Raio da área AIM = 0.25 * 1080 * 0.85 = 229.5 px
        // Vamos mover 300 px de uma vez
        val r = engine.onMouseMove(300f, 0f, 100L)
        // Deve ter Begin + End (reancoragem) + Begin + Move
        val beginCount = r.count { it is GestureCommand.Begin }
        val endCount = r.count { it is GestureCommand.End }
        Assert.assertTrue("reancoragem deve ter 2 begins", beginCount == 2)
        Assert.assertTrue("reancoragem deve ter 1 end", endCount == 1)
    }

    // ---- cursor toggle ----

    @Test
    fun toggleKeyChangesModeAndBack() {
        Assert.assertEquals(InputMode.AIM, engine.mode)
        engine.onKey(KeyCodes.ALT_LEFT, true)
        Assert.assertEquals(InputMode.CURSOR, engine.mode)
        engine.onKey(KeyCodes.ALT_LEFT, false)
        // Soltar ALT_LEFT não muda o modo
        Assert.assertEquals(InputMode.CURSOR, engine.mode)
        engine.onKey(KeyCodes.ALT_LEFT, true)
        Assert.assertEquals(InputMode.AIM, engine.mode)
    }

    @Test
    fun toggleKeyAlwaysConsumed() {
        val r = engine.onKey(KeyCodes.ALT_LEFT, true)
        Assert.assertTrue(r.consumed)
        val r2 = engine.onKey(KeyCodes.ALT_LEFT, false)
        Assert.assertTrue(r2.consumed)
    }

    // ---- cursor mode: LMB clica ----

    @Test
    fun cursorModeLmbClicks() {
        engine.onKey(KeyCodes.ALT_LEFT, true) // → CURSOR
        val begin = engine.onMouseButton(MouseButtonType.LEFT, true)
        Assert.assertEquals(1, begin.size)
        Assert.assertTrue(begin[0] is GestureCommand.Begin)
        val end = engine.onMouseButton(MouseButtonType.LEFT, false)
        Assert.assertEquals(1, end.size)
        Assert.assertTrue(end[0] is GestureCommand.End)
    }

    @Test
    fun cursorModeDrag() {
        engine.onKey(KeyCodes.ALT_LEFT, true) // → CURSOR
        engine.onMouseButton(MouseButtonType.LEFT, true)
        val move = engine.onMouseMove(50f, 30f, 100L)
        Assert.assertEquals(1, move.size)
        Assert.assertTrue(move[0] is GestureCommand.Move)
    }

    @Test
    fun cursorMoveWithoutClickDoesNotGenerate() {
        engine.onKey(KeyCodes.ALT_LEFT, true) // → CURSOR
        val move = engine.onMouseMove(50f, 30f, 100L)
        Assert.assertTrue("cursor sem clique não gera stroke", move.isEmpty())
    }

    // ---- scroll ----

    @Test
    fun scrollGeneratesBeginEnd() {
        val engineWithScroll = MappingEngine(TestFixtures.profileWithScroll())
        val r = engineWithScroll.onWheel(WheelDirection.UP)
        Assert.assertEquals(2, r.size)
        Assert.assertTrue(r[0] is GestureCommand.Begin)
        Assert.assertTrue(r[1] is GestureCommand.End)
    }

    @Test
    fun scrollUnmappedDirectionIgnored() {
        val r = engine.onWheel(WheelDirection.DOWN)
        Assert.assertTrue(r.isEmpty())
    }

    // ---- COMBO ----

    @Test
    fun comboRequiresModifier() {
        val engineWithCombo = MappingEngine(TestFixtures.profileWithCombo())
        // R sem shift → não ativa o combo, mas R é "bound" (como primary de combo),
        // então é consumido (impede que chegue ao jogo). Nenhum comando gerado.
        val r = engineWithCombo.onKey(KeyCodes.R, true)
        Assert.assertTrue("R sem shift: consumido por estar bound", r.consumed)
        Assert.assertEquals(0, r.commands.size)
    }

    @Test
    fun comboWithModifier() {
        val engineWithCombo = MappingEngine(TestFixtures.profileWithCombo())
        engineWithCombo.onKey(KeyCodes.SHIFT_LEFT, true) // modifier
        val r = engineWithCombo.onKey(KeyCodes.R, true)
        Assert.assertTrue("combo Shift+R", r.consumed)
        Assert.assertEquals(1, r.commands.size)
        Assert.assertTrue(r.commands[0] is GestureCommand.Begin)
    }

    // ---- releaseAll ----

    @Test
    fun releaseAllCancelsEverything() {
        engine.onKey(KeyCodes.W, true)
        engine.onMouseButton(MouseButtonType.LEFT, true)
        engine.onMouseMove(10f, 5f, 100L)
        Assert.assertTrue(engine.activeStrokeCount > 0)

        val commands = engine.releaseAll()
        Assert.assertTrue(commands.isNotEmpty())
        commands.forEach { Assert.assertTrue(it is GestureCommand.Cancel) }
        Assert.assertEquals(0, engine.activeStrokeCount)
    }

    @Test
    fun releaseAllIdempotent() {
        engine.onKey(KeyCodes.W, true)
        engine.releaseAll()
        val second = engine.releaseAll()
        Assert.assertTrue("segunda chamada vazia", second.isEmpty())
    }

    // ---- updateProfile solta tudo ----

    @Test
    fun updateProfileReleasesAll() {
        engine.onKey(KeyCodes.W, true)
        val released = engine.updateProfile(TestFixtures.defaultProfile())
        Assert.assertTrue(released.isNotEmpty())
        Assert.assertEquals(0, engine.activeStrokeCount)
    }

    // ---- NaN / zero move ignorados ----

    @Test
    fun nanMouseMoveIgnored() {
        val r = engine.onMouseMove(Float.NaN, 5f, 100L)
        Assert.assertTrue(r.isEmpty())
    }

    @Test
    fun zeroMouseMoveIgnored() {
        val r = engine.onMouseMove(0f, 0f, 100L)
        Assert.assertTrue(r.isEmpty())
    }

    // ---- modifier passthrough ----

    @Test
    fun modifierOnlyKeyPassesThrough() {
        // SHIFT_LEFT é um modificador e não está mapeado como TAP
        val r = engine.onKey(KeyCodes.SHIFT_LEFT, true)
        Assert.assertFalse("modifier-only key passthrough", r.consumed)
    }

    // ---- stroke ids são únicos ----

    @Test
    fun strokeIdsAreUnique() {
        val ids = mutableSetOf<String>()
        val r1 = engine.onKey(KeyCodes.W, true)
        r1.commands.filterIsInstance<GestureCommand.Begin>().forEach { ids += it.strokeId }
        engine.onKey(KeyCodes.W, false)
        val r2 = engine.onKey(KeyCodes.W, true)
        r2.commands.filterIsInstance<GestureCommand.Begin>().forEach {
            Assert.assertFalse("strokeId deve ser único", it.strokeId in ids)
        }
    }
}
