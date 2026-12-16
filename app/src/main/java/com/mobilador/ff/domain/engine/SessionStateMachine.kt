package com.mobilador.ff.domain.engine

import com.mobilador.ff.domain.model.SessionState

/**
 * Máquina de estados da sessão (Seção 6). Puro Kotlin; quem precisa de StateFlow
 * (SessionManager, camada Android) observa via [addListener].
 */
class SessionStateMachine(initial: SessionState = SessionState.IDLE) {

    var state: SessionState = initial
        private set

    private val listeners = mutableListOf<(SessionState, SessionState) -> Unit>()

    fun addListener(listener: (from: SessionState, to: SessionState) -> Unit) {
        listeners += listener
    }

    fun canTransition(target: SessionState): Boolean = target in ALLOWED[state].orEmpty()

    /** Transições inválidas são recusadas (retorna false) em vez de lançar exceção:
     *  eventos de dispositivo podem chegar fora de ordem e não podem derrubar o app. */
    fun transitionTo(target: SessionState): Boolean {
        if (!canTransition(target)) return false
        val from = state
        state = target
        listeners.forEach { it(from, target) }
        return true
    }

    companion object {
        val ALLOWED: Map<SessionState, Set<SessionState>> = mapOf(
            SessionState.IDLE to setOf(SessionState.DEVICE_CONNECTED, SessionState.ERROR),
            SessionState.DEVICE_CONNECTED to setOf(SessionState.CONFIGURING, SessionState.IDLE, SessionState.ERROR),
            SessionState.CONFIGURING to setOf(SessionState.READY, SessionState.DEVICE_CONNECTED, SessionState.ERROR),
            SessionState.READY to setOf(SessionState.ACTIVE, SessionState.CONFIGURING, SessionState.STOPPED, SessionState.ERROR),
            SessionState.ACTIVE to setOf(SessionState.PAUSED, SessionState.STOPPED, SessionState.ERROR),
            SessionState.PAUSED to setOf(SessionState.ACTIVE, SessionState.STOPPED, SessionState.ERROR),
            SessionState.ERROR to setOf(SessionState.IDLE, SessionState.STOPPED),
            SessionState.STOPPED to setOf(SessionState.IDLE),
        )
    }
}
