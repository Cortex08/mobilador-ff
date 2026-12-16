package com.mobilador.ff.domain.engine

import com.mobilador.ff.domain.model.NormalizedPoint

/**
 * Comando de alto nível produzido pelo [MappingEngine], independente de Android
 * (sem referência a AccessibilityService), para que a lógica de tradução
 * tecla/mouse → gesto seja testável em JUnit puro (Seção 18).
 *
 * Quem consome isto (o MobiladorAccessibilityService) decide como e quando
 * efetivamente chamar dispatchGesture.
 */
sealed class GestureCommand {
    abstract val strokeId: String

    data class Begin(override val strokeId: String, val point: NormalizedPoint) : GestureCommand()
    data class Move(override val strokeId: String, val point: NormalizedPoint) : GestureCommand()
    data class End(override val strokeId: String) : GestureCommand()

    /** Cancela um stroke sem completar o toque — usado em desconexão/erro (Seção 6). */
    data class Cancel(override val strokeId: String) : GestureCommand()
}
