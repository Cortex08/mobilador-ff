package com.mobilador.ff.domain.engine

import com.mobilador.ff.domain.model.NormalizedPoint

/**
 * Um trecho de movimento de um dedo virtual dentro de um quadro de despacho.
 * [continuation] = o dedo já estava na tela no quadro anterior (StrokeDescription.continueStroke).
 * [willContinue] = o dedo continua na tela depois deste quadro.
 */
data class StrokeSegment(
    val strokeId: String,
    val from: NormalizedPoint,
    val to: NormalizedPoint,
    val continuation: Boolean,
    val willContinue: Boolean,
)

/**
 * Por que isto existe: no Android, cada chamada de dispatchGesture cancela o gesto
 * que estava em andamento (documentação de AccessibilityService). Então não dá para
 * mandar "segura W" e "atira" como dois gestos independentes — o segundo cancelaria
 * o primeiro.
 *
 * Solução: todos os dedos virtuais ativos são enviados juntos, em um único
 * GestureDescription por quadro. Este rastreador decide, a cada quadro, o trecho de
 * cada dedo (de onde estava até onde deve estar), quais começam e quais terminam.
 * O despachador Android só converte isto em StrokeDescription e espera o quadro
 * terminar antes de mandar o próximo.
 */
class StrokeTracker(private val maxStrokes: Int = DEFAULT_MAX_STROKES) {

    private class State(
        var begin: NormalizedPoint,
        var target: NormalizedPoint,
        /** Último ponto efetivamente despachado; null = ainda não foi para a tela. */
        var last: NormalizedPoint?,
        var ending: Boolean,
    )

    private val strokes = LinkedHashMap<String, State>()

    /** Strokes descartados por exceder o limite de dedos simultâneos da plataforma. */
    var droppedStrokes: Int = 0
        private set

    val activeCount: Int get() = strokes.size

    fun hasPending(): Boolean = strokes.isNotEmpty()

    fun apply(command: GestureCommand) {
        when (command) {
            is GestureCommand.Begin -> {
                if (strokes.containsKey(command.strokeId)) return
                if (strokes.size >= maxStrokes) {
                    droppedStrokes++
                    return
                }
                strokes[command.strokeId] = State(command.point, command.point, null, false)
            }
            is GestureCommand.Move -> {
                val s = strokes[command.strokeId] ?: return
                if (!s.ending) s.target = command.point
            }
            is GestureCommand.End -> strokes[command.strokeId]?.ending = true
            is GestureCommand.Cancel -> {
                val s = strokes[command.strokeId] ?: return
                val last = s.last
                if (last == null) {
                    strokes.remove(command.strokeId) // nunca chegou à tela: some sem tocar
                } else {
                    s.target = last // levanta onde está, sem completar movimento pendente
                    s.ending = true
                }
            }
        }
    }

    fun applyAll(commands: List<GestureCommand>) = commands.forEach(::apply)

    /** Monta o próximo quadro e avança o estado. Lista vazia = nada a despachar. */
    fun nextFrame(): List<StrokeSegment> {
        if (strokes.isEmpty()) return emptyList()
        val segments = strokes.map { (id, s) ->
            val last = s.last
            if (last == null) {
                StrokeSegment(id, s.begin, s.target, continuation = false, willContinue = !s.ending)
            } else {
                StrokeSegment(id, last, s.target, continuation = true, willContinue = !s.ending)
            }
        }
        val iterator = strokes.values.iterator()
        while (iterator.hasNext()) {
            val s = iterator.next()
            if (s.ending) iterator.remove() else s.last = s.target
        }
        return segments
    }

    /**
     * O sistema cancelou o quadro (ex.: o usuário encostou o dedo na tela, ou outro
     * serviço despachou um gesto). Todos os dedos virtuais foram levantados; os que
     * ainda estão pressionados fisicamente voltam a tocar no próximo quadro.
     */
    fun onFrameCancelled() {
        strokes.values.forEach { s ->
            s.begin = s.target
            s.last = null
        }
    }

    fun clear() {
        strokes.clear()
    }

    companion object {
        /** GestureDescription.getMaxStrokeCount() é consultado em runtime; este é só o padrão. */
        const val DEFAULT_MAX_STROKES = 10
    }
}
