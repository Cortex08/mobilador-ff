package com.mobilador.ff.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.view.Choreographer
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import com.mobilador.ff.domain.engine.InputMode
import com.mobilador.ff.domain.model.ControlMapping
import com.mobilador.ff.domain.model.ControlType
import com.mobilador.ff.domain.model.InputSource
import com.mobilador.ff.domain.model.MouseButtonType
import com.mobilador.ff.domain.model.NormalizedPoint
import com.mobilador.ff.domain.model.SessionState
import com.mobilador.ff.domain.model.WheelDirection

/**
 * Overlay HUD (Seção 10): exibe informações sobre a sessão ativa diretamente
 * na tela do jogo, sem roubar foco nem interceptar toques.
 *
 * Elementos:
 * - Indicador de estado (verde=ACTIVE, amarelo=PAUSED, vermelho=ERROR)
 * - Modo de entrada (AIM/CURSOR)
 * - Cursor virtual no modo CURSOR
 * - Contador de dedos virtuais ativos (diagnóstico)
 *
 * A janela usa TYPE_ACCESSIBILITY_OVERLAY, hospedada pelo serviço de acessibilidade,
 * e FLAG_NOT_TOUCHABLE + FLAG_NOT_FOCUSABLE para não interferir no jogo.
 */
class HudOverlay(private val context: Context) {

    // Os setters abaixo só chamam invalidate() quando o valor de fato muda: sem isso,
    // "hud.activeStrokes = tracker.activeCount" (chamado a CADA tecla/clique em
    // processCommands()) redesenhava o overlay inteiro mesmo quando a contagem era
    // igual à de antes — trabalho de desenho descartado no caminho mais quente do app.

    var state: SessionState = SessionState.IDLE
        set(value) { if (field != value) { field = value; hudView?.invalidate() } }

    var mode: InputMode = InputMode.AIM
        set(value) { if (field != value) { field = value; hudView?.invalidate() } }

    var cursorPosition: NormalizedPoint = NormalizedPoint.CENTER
        set(value) {
            if (field != value) {
                field = value
                if (mode == InputMode.CURSOR) hudView?.invalidate()
            }
        }

    var activeStrokes: Int = 0
        set(value) { if (field != value) { field = value; hudView?.invalidate() } }

    var opacity: Float = 0.7f
        set(value) {
            val coerced = value.coerceIn(0.1f, 1.0f)
            if (field != coerced) { field = coerced; hudView?.invalidate() }
        }

    var enabled: Boolean = true

    /** Controles do perfil ativo, usados para desenhar o guia de mapeamento (Seção 10.1). */
    var controls: List<ControlMapping> = emptyList()
        set(value) { if (field != value) { field = value; hudView?.invalidate() } }

    /** Liga/desliga o guia visual de teclas sobre o jogo (independente do indicador de estado). */
    var showMapping: Boolean = true
        set(value) { if (field != value) { field = value; hudView?.invalidate() } }

    /** Liga/desliga o contador de FPS no canto superior direito (Seção 10.2). */
    var showFps: Boolean = false
        set(value) {
            if (field != value) {
                field = value
                if (value) hudView?.startFpsCounter() else hudView?.stopFpsCounter()
            }
        }

    private var windowManager: WindowManager? = null
    private var hudView: HudView? = null

    fun show() {
        if (hudView != null || !enabled) return

        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        val view = HudView(context)
        hudView = view
        wm.addView(view, params)
        if (showFps) view.startFpsCounter()
    }

    fun hide() {
        hudView?.stopFpsCounter()
        hudView?.let { windowManager?.removeView(it) }
        hudView = null
        windowManager = null
    }

    val isShowing: Boolean get() = hudView != null

    // ---- Inner view ----

    private inner class HudView(ctx: Context) : View(ctx) {

        private val statePaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 28f
            setShadowLayer(4f, 0f, 0f, Color.BLACK)
        }
        private val cursorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        private val badgeFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(140, 20, 20, 30)
            style = Paint.Style.FILL
        }
        private val badgeStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(123, 44, 232) // roxo da identidade visual
            style = Paint.Style.STROKE
            strokeWidth = 3f
        }
        private val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            setShadowLayer(3f, 0f, 0f, Color.BLACK)
        }
        private val fpsPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.RIGHT
            textSize = 28f
            setShadowLayer(4f, 0f, 0f, Color.BLACK)
        }

        // ---- Contador de FPS (Seção 10.2) ----
        // Conta os callbacks de vsync entregues a esta janela via Choreographer: é a
        // mesma técnica usada por apps "FPS meter" sem root (não há API pública para
        // ler a taxa de quadros do jogo em si), então o número reflete a taxa de
        // atualização da tela/composição do sistema, não quadros internos do jogo.
        private var fpsFramesThisWindow = 0
        private var fpsWindowStartNanos = 0L
        private var lastFps = 0
        private var fpsCounterRunning = false
        private val fpsFrameCallback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!fpsCounterRunning) return
                if (fpsWindowStartNanos == 0L) fpsWindowStartNanos = frameTimeNanos
                fpsFramesThisWindow++
                val elapsedNanos = frameTimeNanos - fpsWindowStartNanos
                if (elapsedNanos >= 1_000_000_000L) {
                    lastFps = (fpsFramesThisWindow * 1_000_000_000.0 / elapsedNanos).toInt()
                    fpsFramesThisWindow = 0
                    fpsWindowStartNanos = frameTimeNanos
                    invalidate()
                }
                Choreographer.getInstance().postFrameCallback(this)
            }
        }

        fun startFpsCounter() {
            if (fpsCounterRunning) return
            fpsCounterRunning = true
            fpsFramesThisWindow = 0
            fpsWindowStartNanos = 0L
            Choreographer.getInstance().postFrameCallback(fpsFrameCallback)
        }

        fun stopFpsCounter() {
            fpsCounterRunning = false
            lastFps = 0
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)

            val alpha = (opacity * 255).toInt()

            // Guia visual de mapeamento: um badge com a tecla vinculada sobre cada
            // controle do perfil ativo, na posição real configurada (Seção 10.1).
            if (showMapping && controls.isNotEmpty()) {
                drawMappingGuide(canvas, alpha)
            }

            // Indicador de estado (canto superior esquerdo)
            statePaint.color = when (state) {
                SessionState.ACTIVE -> Color.argb(alpha, 0, 200, 0)
                SessionState.PAUSED -> Color.argb(alpha, 255, 200, 0)
                SessionState.ERROR -> Color.argb(alpha, 255, 50, 50)
                SessionState.READY -> Color.argb(alpha, 0, 150, 255)
                else -> Color.argb(alpha, 128, 128, 128)
            }
            canvas.drawCircle(INDICATOR_MARGIN + INDICATOR_RADIUS,
                INDICATOR_MARGIN + INDICATOR_RADIUS, INDICATOR_RADIUS, statePaint)

            // Texto de modo
            textPaint.alpha = alpha
            val modeText = if (mode == InputMode.AIM) "AIM" else "CURSOR"
            canvas.drawText(modeText,
                INDICATOR_MARGIN + INDICATOR_RADIUS * 2 + 12f,
                INDICATOR_MARGIN + INDICATOR_RADIUS + textPaint.textSize / 3,
                textPaint)

            // Contagem de strokes ativos (diagnóstico)
            if (activeStrokes > 0) {
                canvas.drawText("⬤ $activeStrokes",
                    INDICATOR_MARGIN + INDICATOR_RADIUS * 2 + 100f,
                    INDICATOR_MARGIN + INDICATOR_RADIUS + textPaint.textSize / 3,
                    textPaint)
            }

            // Contador de FPS (canto superior direito)
            if (showFps && fpsCounterRunning) {
                fpsPaint.alpha = alpha
                canvas.drawText("$lastFps FPS", width - INDICATOR_MARGIN, INDICATOR_MARGIN + fpsPaint.textSize, fpsPaint)
            }

            // Cursor virtual no modo CURSOR
            if (mode == InputMode.CURSOR) {
                val cx = cursorPosition.x * width
                val cy = cursorPosition.y * height
                cursorPaint.color = Color.argb(alpha, 255, 255, 255)
                canvas.drawCircle(cx, cy, CURSOR_OUTER_RADIUS, cursorPaint)
                canvas.drawLine(cx - CURSOR_CROSS_SIZE, cy, cx + CURSOR_CROSS_SIZE, cy, cursorPaint)
                canvas.drawLine(cx, cy - CURSOR_CROSS_SIZE, cx, cy + CURSOR_CROSS_SIZE, cursorPaint)
            }
        }

        private fun drawMappingGuide(canvas: Canvas, alpha: Int) {
            badgeFillPaint.alpha = (140 * (alpha / 255f)).toInt()
            badgeStrokePaint.alpha = alpha
            badgeTextPaint.alpha = alpha

            for (control in controls) {
                val cx = control.position.x * width
                val cy = control.position.y * height
                val badgeRadius = (control.size * height).coerceIn(MIN_BADGE_RADIUS, MAX_BADGE_RADIUS)
                badgeTextPaint.textSize = badgeRadius * 0.7f

                when (control.type) {
                    ControlType.JOYSTICK -> {
                        // Quatro badges menores ao redor do centro, um por direção (Cima/Baixo/Esquerda/Direita).
                        val offset = badgeRadius * 1.6f
                        val dirRadius = badgeRadius * 0.62f
                        drawBadge(canvas, cx, cy - offset, dirRadius, control.up)
                        drawBadge(canvas, cx, cy + offset, dirRadius, control.down)
                        drawBadge(canvas, cx - offset, cy, dirRadius, control.left)
                        drawBadge(canvas, cx + offset, cy, dirRadius, control.right)
                    }
                    ControlType.AIM -> {
                        // Mira segue o mouse: sem tecla fixa, sem badge (igual ao editor de controles).
                    }
                    ControlType.TAP, ControlType.COMBO -> {
                        drawBadge(canvas, cx, cy, badgeRadius, control.primary)
                    }
                }
            }
        }

        private fun drawBadge(canvas: Canvas, cx: Float, cy: Float, radius: Float, source: InputSource?) {
            if (source == null) return
            canvas.drawCircle(cx, cy, radius, badgeFillPaint)
            canvas.drawCircle(cx, cy, radius, badgeStrokePaint)
            val label = formatInputSourceShort(source)
            val textY = cy - (badgeTextPaint.descent() + badgeTextPaint.ascent()) / 2
            canvas.drawText(label, cx, textY, badgeTextPaint)
        }

        /** Rótulo curto para caber dentro de um badge pequeno (ex.: "W", "M1", "R↑"). */
        private fun formatInputSourceShort(source: InputSource): String = when (source) {
            is InputSource.Key -> KeyEvent.keyCodeToString(source.keyCode)
                .removePrefix("KEYCODE_")
                .let { if (it.length > 4) it.take(4) else it }
            is InputSource.Mouse -> when (source.button) {
                MouseButtonType.LEFT -> "M1"
                MouseButtonType.RIGHT -> "M2"
                MouseButtonType.MIDDLE -> "M3"
                MouseButtonType.BACK -> "M4"
                MouseButtonType.FORWARD -> "M5"
            }
            is InputSource.Wheel -> when (source.direction) {
                WheelDirection.UP -> "R\u2191"
                WheelDirection.DOWN -> "R\u2193"
            }
        }
    }

    companion object {
        private const val INDICATOR_MARGIN = 24f
        private const val INDICATOR_RADIUS = 12f
        private const val CURSOR_OUTER_RADIUS = 16f
        private const val CURSOR_CROSS_SIZE = 10f
        private const val MIN_BADGE_RADIUS = 26f
        private const val MAX_BADGE_RADIUS = 70f
    }
}
