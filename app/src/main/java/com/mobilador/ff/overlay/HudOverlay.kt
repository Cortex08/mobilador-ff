package com.mobilador.ff.overlay

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import com.mobilador.ff.domain.engine.InputMode
import com.mobilador.ff.domain.model.NormalizedPoint
import com.mobilador.ff.domain.model.SessionState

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

    var state: SessionState = SessionState.IDLE
        set(value) { field = value; hudView?.invalidate() }

    var mode: InputMode = InputMode.AIM
        set(value) { field = value; hudView?.invalidate() }

    var cursorPosition: NormalizedPoint = NormalizedPoint.CENTER
        set(value) { field = value; if (mode == InputMode.CURSOR) hudView?.invalidate() }

    var activeStrokes: Int = 0
        set(value) { field = value; hudView?.invalidate() }

    var opacity: Float = 0.7f
        set(value) { field = value.coerceIn(0.1f, 1.0f); hudView?.invalidate() }

    var enabled: Boolean = true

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
    }

    fun hide() {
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

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)

            val alpha = (opacity * 255).toInt()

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
    }

    companion object {
        private const val INDICATOR_MARGIN = 24f
        private const val INDICATOR_RADIUS = 12f
        private const val CURSOR_OUTER_RADIUS = 16f
        private const val CURSOR_CROSS_SIZE = 10f
    }
}
