package com.mobilador.ff.domain.engine

import com.mobilador.ff.domain.model.SessionState

/** Por que a sessão saiu de ACTIVE (registrado em SessionEntity e mostrado no HUD). */
enum class SessionEndReason { USER_STOPPED, USER_PAUSED, DEVICE_DISCONNECTED, SERVICE_LOST, ERROR }

/**
 * Regras da sessão, sem Android (Seção 6/8/11):
 * - os estados IDLE → DEVICE_CONNECTED → CONFIGURING → READY são derivados de três
 *   condições reais (periférico conectado, perfil carregado, serviço de acessibilidade ativo);
 * - ACTIVE só a pedido do usuário, a partir de READY;
 * - periférico desconectado durante a sessão → PAUSED (com retomada automática opcional);
 * - serviço de acessibilidade desativado durante a sessão → ERROR.
 */
class SessionCoordinator(
    val machine: SessionStateMachine = SessionStateMachine(),
    var autoResumeOnReconnect: Boolean = true,
) {
    var deviceConnected = false
        private set
    var profileReady = false
        private set
    var serviceAvailable = false
        private set
    var lastEndReason: SessionEndReason? = null
        private set
    var lastError: String? = null
        private set

    private var pausedByDisconnect = false

    val state: SessionState get() = machine.state

    fun onDevicesChanged(hasUsablePeripheral: Boolean) {
        deviceConnected = hasUsablePeripheral
        when (state) {
            SessionState.ACTIVE -> if (!hasUsablePeripheral) {
                if (machine.transitionTo(SessionState.PAUSED)) {
                    pausedByDisconnect = true
                    lastEndReason = SessionEndReason.DEVICE_DISCONNECTED
                }
            }
            SessionState.PAUSED -> if (hasUsablePeripheral && pausedByDisconnect && autoResumeOnReconnect && canRun()) {
                pausedByDisconnect = false
                machine.transitionTo(SessionState.ACTIVE)
            }
            else -> reconcile()
        }
    }

    fun onProfileReady(ready: Boolean) {
        profileReady = ready
        if (!ready && state.isRunning()) stop(SessionEndReason.ERROR)
        reconcile()
    }

    fun onServiceAvailability(available: Boolean) {
        serviceAvailable = available
        if (!available && state.isRunning()) {
            fail("Serviço de acessibilidade desativado durante a sessão")
            lastEndReason = SessionEndReason.SERVICE_LOST
            return
        }
        reconcile()
    }

    /** Usuário pediu para iniciar. */
    fun start(): Boolean {
        reconcile()
        if (state != SessionState.READY) return false
        pausedByDisconnect = false
        lastEndReason = null
        return machine.transitionTo(SessionState.ACTIVE)
    }

    fun pause(): Boolean {
        if (state != SessionState.ACTIVE) return false
        pausedByDisconnect = false
        lastEndReason = SessionEndReason.USER_PAUSED
        return machine.transitionTo(SessionState.PAUSED)
    }

    fun resume(): Boolean {
        if (state != SessionState.PAUSED || !canRun()) return false
        pausedByDisconnect = false
        return machine.transitionTo(SessionState.ACTIVE)
    }

    fun stop(reason: SessionEndReason = SessionEndReason.USER_STOPPED): Boolean {
        val s = state
        if (s != SessionState.ACTIVE && s != SessionState.PAUSED && s != SessionState.READY) return false
        lastEndReason = reason
        pausedByDisconnect = false
        machine.transitionTo(SessionState.STOPPED)
        machine.transitionTo(SessionState.IDLE)
        reconcile()
        return true
    }

    fun fail(message: String) {
        lastError = message
        lastEndReason = SessionEndReason.ERROR
        pausedByDisconnect = false
        machine.transitionTo(SessionState.ERROR)
    }

    /** Usuário reconheceu o erro: volta ao estado derivado das condições atuais. */
    fun acknowledgeError() {
        if (state != SessionState.ERROR) return
        machine.transitionTo(SessionState.IDLE)
        reconcile()
    }

    private fun canRun() = deviceConnected && profileReady && serviceAvailable

    private fun SessionState.isRunning() = this == SessionState.ACTIVE || this == SessionState.PAUSED

    /** Anda um degrau por vez na escada IDLE ↔ READY até o estado coerente com as condições. */
    private fun reconcile() {
        if (state !in LADDER) return
        val targetIndex = when {
            !deviceConnected -> 0
            !profileReady -> 1
            !serviceAvailable -> 2
            else -> 3
        }
        var guard = 0
        while (guard++ < LADDER.size) {
            val currentIndex = LADDER.indexOf(state)
            if (currentIndex == targetIndex) return
            val next = if (currentIndex < targetIndex) LADDER[currentIndex + 1] else LADDER[currentIndex - 1]
            if (!machine.transitionTo(next)) return
        }
    }

    companion object {
        private val LADDER = listOf(
            SessionState.IDLE,
            SessionState.DEVICE_CONNECTED,
            SessionState.CONFIGURING,
            SessionState.READY,
        )
    }
}
