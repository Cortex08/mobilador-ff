package com.mobilador.ff.input

import android.content.Context
import android.graphics.PixelFormat
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import com.mobilador.ff.domain.model.MouseButtonType
import com.mobilador.ff.domain.model.WheelDirection

/**
 * Janela overlay minúscula (1×1 dp) cuja função é capturar o ponteiro do mouse
 * via requestPointerCapture() (API 26+). Quando capturado, o mouse fornece
 * deltas relativos (SOURCE_MOUSE_RELATIVE) em vez de coordenadas absolutas,
 * exatamente o que a mira do jogo precisa.
 *
 * A janela é hospedada pelo AccessibilityService:
 * - TYPE_ACCESSIBILITY_OVERLAY se o serviço estiver ativo (não precisa de SYSTEM_ALERT_WINDOW)
 * - TYPE_APPLICATION_OVERLAY como fallback (precisa de canDrawOverlays)
 *
 * Risco documentado (VIABILIDADE_TECNICA.md): o Free Fire pode perder o foco da
 * janela quando esta overlay captura o ponteiro. Testar em dispositivos reais.
 */
class PointerCaptureWindow(private val context: Context) {

    interface Listener {
        fun onMouseMove(dx: Float, dy: Float)
        fun onMouseButton(button: MouseButtonType, pressed: Boolean)
        fun onWheel(direction: WheelDirection)
    }

    var listener: Listener? = null

    private var windowManager: WindowManager? = null
    private var captureView: View? = null
    private var isCaptured = false

    /**
     * @param useAccessibilityOverlay true se chamado de dentro de um AccessibilityService ativo.
     */
    fun show(useAccessibilityOverlay: Boolean) {
        if (captureView != null) return

        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        windowManager = wm

        val overlayType = if (useAccessibilityOverlay) {
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        }

        val params = WindowManager.LayoutParams(
            1, 1,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            x = 0
            y = 0
        }

        val view = object : View(context) {
            override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
                if (event.source and InputDevice.SOURCE_MOUSE != 0 ||
                    event.source and InputDevice.SOURCE_MOUSE_RELATIVE != 0
                ) {
                    return handleMouseEvent(event)
                }
                return super.dispatchGenericMotionEvent(event)
            }
        }.apply {
            isFocusable = true
            isFocusableInTouchMode = true

            setOnFocusChangeListener { v, hasFocus ->
                if (hasFocus && !isCaptured) {
                    v.requestPointerCapture()
                }
            }

            setOnCapturedPointerListener { _, event ->
                // Este listener só é chamado enquanto a captura está de fato ativa
                // (contrato do Android), então já sabemos isCaptured = true aqui —
                // sem precisar consultar hasPointerCapture() (ver handleMouseEvent).
                isCaptured = true
                handleMouseEvent(event)
            }
        }

        captureView = view
        wm.addView(view, params)
        view.requestFocus()
    }

    fun hide() {
        captureView?.let { v ->
            if (isCaptured) {
                v.releasePointerCapture()
                isCaptured = false
            }
            windowManager?.removeView(v)
        }
        captureView = null
        windowManager = null
    }

    fun requestCapture() {
        captureView?.requestPointerCapture()
    }

    fun releaseCapture() {
        if (isCaptured) {
            captureView?.releasePointerCapture()
            isCaptured = false
        }
    }

    val isShowing: Boolean get() = captureView != null
    val isCapturing: Boolean get() = isCaptured

    private fun handleMouseEvent(event: MotionEvent): Boolean {
        val l = listener ?: return false

        when (event.actionMasked) {
            MotionEvent.ACTION_HOVER_MOVE, MotionEvent.ACTION_MOVE -> {
                // Soma amostras históricas para precisão em alta taxa de polling
                var dx = 0f
                var dy = 0f
                for (i in 0 until event.historySize) {
                    dx += event.getHistoricalX(i)
                    dy += event.getHistoricalY(i)
                }
                dx += event.x
                dy += event.y
                if (dx != 0f || dy != 0f) l.onMouseMove(dx, dy)
            }

            MotionEvent.ACTION_BUTTON_PRESS -> {
                buttonFromAction(event.actionButton)?.let { l.onMouseButton(it, true) }
            }

            MotionEvent.ACTION_BUTTON_RELEASE -> {
                buttonFromAction(event.actionButton)?.let { l.onMouseButton(it, false) }
            }

            MotionEvent.ACTION_SCROLL -> {
                val vScroll = event.getAxisValue(MotionEvent.AXIS_VSCROLL)
                if (vScroll > 0) l.onWheel(WheelDirection.UP)
                else if (vScroll < 0) l.onWheel(WheelDirection.DOWN)
            }
        }

        return true
    }

    private fun buttonFromAction(actionButton: Int): MouseButtonType? = when (actionButton) {
        MotionEvent.BUTTON_PRIMARY -> MouseButtonType.LEFT
        MotionEvent.BUTTON_SECONDARY -> MouseButtonType.RIGHT
        MotionEvent.BUTTON_TERTIARY -> MouseButtonType.MIDDLE
        MotionEvent.BUTTON_BACK -> MouseButtonType.BACK
        MotionEvent.BUTTON_FORWARD -> MouseButtonType.FORWARD
        else -> null
    }
}
