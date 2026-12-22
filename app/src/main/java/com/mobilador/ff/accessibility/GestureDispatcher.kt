package com.mobilador.ff.accessibility

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Handler
import android.os.Looper
import com.mobilador.ff.domain.engine.ScreenGeometry
import com.mobilador.ff.domain.engine.StrokeSegment
import com.mobilador.ff.domain.engine.StrokeTracker
import com.mobilador.ff.domain.model.ReferenceArea

/**
 * Converte [StrokeSegment]s gerados pelo [StrokeTracker] em um
 * [GestureDescription] e o despacha via [AccessibilityService.dispatchGesture].
 *
 * Regras-chave (Seção 6, VIABILIDADE_TECNICA.md):
 *
 * 1. dispatchGesture CANCELA qualquer gesto em andamento — logo, todos os dedos
 *    virtuais devem estar em um único GestureDescription por quadro.
 *
 * 2. Cada quadro é despachado somente depois que o anterior termina (onCompleted).
 *    Se for cancelado (onCancelled), o StrokeTracker reseta e recomeça.
 *
 * 3. Duração por segmento: FRAME_DURATION_MS. Curto o bastante para parecer
 *    responsivo, longo o bastante para o sistema processar.
 *
 * 4. Coordenadas sempre ≥ 0 e < (width, height) da tela. dispatchGesture rejeita
 *    coordenadas fora da tela.
 */
class GestureDispatcher(
    private val service: AccessibilityService,
) {

    var geometry: ScreenGeometry? = null
    var referenceArea: ReferenceArea = ReferenceArea.FULL_SCREEN

    private val handler = Handler(Looper.getMainLooper())
    private var dispatching = false

    /**
     * Último [GestureDescription.StrokeDescription] despachado de cada dedo virtual
     * (chave = strokeId), necessário para de fato chamar `continueStroke()` nele no
     * quadro seguinte (ver bug corrigido em [dispatchFrame]: antes disto, todo quadro
     * criava um StrokeDescription novo do zero mesmo quando [StrokeSegment.continuation]
     * era true, então o sistema via cada quadro como um toque novo — daí a sensação de
     * entrada "travada"/não contínua, em vez de um dedo realmente segurado na tela).
     */
    private val activeDescriptions = HashMap<String, GestureDescription.StrokeDescription>()

    /** Listener chamado quando um quadro termina (sucesso ou cancelamento). */
    var onFrameResult: ((completed: Boolean) -> Unit)? = null

    private val gestureCallback = object : AccessibilityService.GestureResultCallback() {
        override fun onCompleted(gestureDescription: GestureDescription?) {
            dispatching = false
            onFrameResult?.invoke(true)
        }

        override fun onCancelled(gestureDescription: GestureDescription?) {
            dispatching = false
            // O sistema cancelou: todos os dedos levantaram. As StrokeDescription
            // guardadas não são mais a continuação de nada — descarta.
            activeDescriptions.clear()
            onFrameResult?.invoke(false)
        }
    }

    /** True se um gesto está sendo processado pelo sistema. */
    val isBusy: Boolean get() = dispatching

    /**
     * Monta e despacha um quadro. Retorna false se não havia nada para despachar
     * ou se um quadro anterior ainda está em andamento.
     */
    fun dispatchFrame(segments: List<StrokeSegment>): Boolean {
        if (segments.isEmpty() || dispatching) return false
        val geo = geometry ?: return false

        val builder = GestureDescription.Builder()
        val maxStrokes = GestureDescription.getMaxStrokeCount()
        var count = 0

        for (seg in segments) {
            if (count >= maxStrokes) break

            val (fromX, fromY) = geo.toPixels(seg.from, referenceArea)
            val (toX, toY) = geo.toPixels(seg.to, referenceArea)

            val path = Path().apply {
                moveTo(fromX, fromY)
                lineTo(toX, toY)
            }

            val previous = if (seg.continuation) activeDescriptions[seg.strokeId] else null
            val stroke = if (previous != null) {
                @Suppress("NewApi") // minSdk 29 ≥ API 26 (continueStroke)
                previous.continueStroke(path, 0L, FRAME_DURATION_MS, seg.willContinue)
            } else {
                // Primeiro quadro deste dedo (ou não tínhamos o anterior, por segurança):
                // começa um toque novo de fato.
                GestureDescription.StrokeDescription(
                    path, 0L, FRAME_DURATION_MS, seg.willContinue,
                )
            }

            if (seg.willContinue) {
                activeDescriptions[seg.strokeId] = stroke
            } else {
                activeDescriptions.remove(seg.strokeId)
            }

            builder.addStroke(stroke)
            count++
        }

        return try {
            dispatching = true
            service.dispatchGesture(builder.build(), gestureCallback, handler)
        } catch (e: Exception) {
            dispatching = false
            false
        }
    }

    /** Cancela qualquer gesto em andamento (desconexão, pausa). */
    fun cancelPending() {
        // Não há API para cancelar um gesto em andamento; simplesmente deixamos
        // ele completar/cancelar naturalmente e ignoramos o callback.
        dispatching = false
        activeDescriptions.clear()
    }

    companion object {
        /**
         * Duração de cada segmento de stroke em ms.
         * ~16ms ≈ 1 frame a 60Hz. Valores menores podem ser ignorados pelo sistema;
         * maiores adicionam latência perceptível.
         */
        const val FRAME_DURATION_MS = 16L
    }
}
