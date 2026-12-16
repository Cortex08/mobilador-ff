package com.mobilador.ff.domain.model

/**
 * Estados da sessão de mapeamento (Seção 6 do escopo).
 * Transições válidas são aplicadas por [com.mobilador.ff.domain.engine.SessionStateMachine].
 */
enum class SessionState {
    IDLE,
    DEVICE_CONNECTED,
    CONFIGURING,
    READY,
    ACTIVE,
    PAUSED,
    ERROR,
    STOPPED
}
