package com.mobilador.ff.domain.engine

import com.mobilador.ff.domain.model.NormalizedPoint
import com.mobilador.ff.domain.model.ReferenceArea

/**
 * Converte coordenadas normalizadas do perfil em pixels reais da tela (Seção 5.4):
 * considera resolução, proporção e, se o perfil pedir, a área segura (recortes de
 * câmera e barras do sistema). Os valores vêm da tela física atual, na orientação atual.
 */
data class ScreenGeometry(
    val widthPx: Int,
    val heightPx: Int,
    val insetLeft: Int = 0,
    val insetTop: Int = 0,
    val insetRight: Int = 0,
    val insetBottom: Int = 0,
) {
    init {
        require(widthPx > 0 && heightPx > 0) { "dimensões de tela inválidas: ${widthPx}x$heightPx" }
    }

    data class Area(val left: Float, val top: Float, val width: Float, val height: Float)

    val isLandscape: Boolean get() = widthPx >= heightPx

    fun area(reference: ReferenceArea): Area = when (reference) {
        ReferenceArea.FULL_SCREEN -> Area(0f, 0f, widthPx.toFloat(), heightPx.toFloat())
        ReferenceArea.SAFE_AREA -> {
            val w = (widthPx - insetLeft - insetRight).coerceAtLeast(1)
            val h = (heightPx - insetTop - insetBottom).coerceAtLeast(1)
            Area(insetLeft.toFloat(), insetTop.toFloat(), w.toFloat(), h.toFloat())
        }
    }

    /** Ponto normalizado → pixel absoluto, sempre dentro da tela (dispatchGesture rejeita negativos). */
    fun toPixels(point: NormalizedPoint, reference: ReferenceArea): Pair<Float, Float> {
        val a = area(reference)
        val x = (a.left + point.x * a.width).coerceIn(0f, (widthPx - 1).toFloat())
        val y = (a.top + point.y * a.height).coerceIn(0f, (heightPx - 1).toFloat())
        return x to y
    }

    fun toNormalized(xPx: Float, yPx: Float, reference: ReferenceArea): NormalizedPoint {
        val a = area(reference)
        return NormalizedPoint.clamped((xPx - a.left) / a.width, (yPx - a.top) / a.height)
    }
}
