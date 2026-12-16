package com.mobilador.ff.domain.device

/** Estados da Seção 5.3. */
enum class PeripheralConnectionState { DESCONECTADO, CONECTADO, COMPATIVEL, COMPATIBILIDADE_PARCIAL, NAO_SUPORTADO }

enum class ConnectionTransport { USB, BLUETOOTH, DESCONHECIDO }

/**
 * Cópia, em dados simples, do que android.view.InputDevice expõe. A camada Android
 * preenche isto; a classificação abaixo é pura e testável.
 */
data class RawInputDevice(
    val id: Int,
    val name: String,
    val descriptor: String,
    val sources: Int,
    val keyboardType: Int,
    val isVirtual: Boolean,
    val isExternal: Boolean,
    val vendorId: Int,
    val productId: Int,
)

data class PeripheralInfo(
    /** InputDevice.getDescriptor(): identificador estável entre reconexões do mesmo aparelho. */
    val descriptor: String,
    val inputDeviceId: Int?,
    val name: String,
    val isKeyboard: Boolean,
    val isMouse: Boolean,
    val transport: ConnectionTransport,
    val state: PeripheralConnectionState,
    val vendorId: Int?,
    val productId: Int?,
) {
    val isUsable: Boolean get() = state == PeripheralConnectionState.COMPATIVEL || state == PeripheralConnectionState.COMPATIBILIDADE_PARCIAL
}

/**
 * Classificação (Seção 8). Diferencia o que a Seção 8 pede para não confundir:
 * - "pareado" Bluetooth sem conexão não aparece no InputManager → não entra aqui;
 * - "reconhecido pelo Android" = aparece como InputDevice externo;
 * - "utilizável pelo app" = teclado alfabético ou mouse ([PeripheralInfo.isUsable]).
 */
object PeripheralClassifier {
    // Valores públicos de android.view.InputDevice.
    const val SOURCE_KEYBOARD = 0x00000101
    const val SOURCE_MOUSE = 0x00002002
    const val SOURCE_MOUSE_RELATIVE = 0x00020004
    const val SOURCE_TOUCHPAD = 0x00100008
    const val SOURCE_GAMEPAD = 0x00000401
    const val SOURCE_JOYSTICK = 0x01000010
    const val KEYBOARD_TYPE_NON_ALPHABETIC = 1
    const val KEYBOARD_TYPE_ALPHABETIC = 2

    /**
     * @param usbIds pares (vendorId, productId) presentes em UsbManager.getDeviceList()
     * @param bluetoothNames nomes de dispositivos Bluetooth conectados/pareados (se houver permissão)
     * @return null para o que não é periférico externo (botões de volume, teclado virtual etc.)
     */
    fun classify(device: RawInputDevice, usbIds: Set<Pair<Int, Int>>, bluetoothNames: Set<String>): PeripheralInfo? {
        if (device.isVirtual || !device.isExternal) return null

        val s = device.sources
        val isKeyboard = has(s, SOURCE_KEYBOARD) && device.keyboardType == KEYBOARD_TYPE_ALPHABETIC
        val isMouse = has(s, SOURCE_MOUSE) || has(s, SOURCE_MOUSE_RELATIVE)
        val isKeypadOnly = has(s, SOURCE_KEYBOARD) && device.keyboardType == KEYBOARD_TYPE_NON_ALPHABETIC
        val isGameController = has(s, SOURCE_GAMEPAD) || has(s, SOURCE_JOYSTICK)
        val isTouchpadOnly = has(s, SOURCE_TOUCHPAD) && !isMouse

        val state = when {
            isKeyboard || isMouse -> PeripheralConnectionState.COMPATIVEL
            isKeypadOnly && !isGameController -> PeripheralConnectionState.COMPATIBILIDADE_PARCIAL
            isGameController || isTouchpadOnly -> PeripheralConnectionState.NAO_SUPORTADO
            else -> return null
        }

        val transport = when {
            device.vendorId != 0 && (device.vendorId to device.productId) in usbIds -> ConnectionTransport.USB
            device.name in bluetoothNames -> ConnectionTransport.BLUETOOTH
            else -> ConnectionTransport.DESCONHECIDO
        }

        return PeripheralInfo(
            descriptor = device.descriptor.ifBlank { "id:${device.id}" },
            inputDeviceId = device.id,
            name = device.name.ifBlank { "Dispositivo sem nome" },
            isKeyboard = isKeyboard || isKeypadOnly,
            isMouse = isMouse,
            transport = transport,
            state = state,
            vendorId = device.vendorId.takeIf { it != 0 },
            productId = device.productId.takeIf { it != 0 },
        )
    }

    private fun has(sources: Int, source: Int) = (sources and source) == source
}

data class DeviceChanges(
    val connected: List<PeripheralInfo>,
    val disconnected: List<PeripheralInfo>,
    /** Subconjunto de [connected] que já tinha sido visto antes (reconexão). */
    val reconnected: List<PeripheralInfo>,
) {
    val isEmpty: Boolean get() = connected.isEmpty() && disconnected.isEmpty()
}

/**
 * Detecta conexões, desconexões e reconexões entre duas leituras (Seção 5.3 / 8).
 * Periféricos já vistos e ausentes continuam listados como DESCONECTADO.
 */
class DeviceRegistry {
    private val current = LinkedHashMap<String, PeripheralInfo>()
    private val everSeen = LinkedHashMap<String, PeripheralInfo>()

    fun seed(known: List<PeripheralInfo>) {
        known.forEach { everSeen[it.descriptor] = it.copy(state = PeripheralConnectionState.DESCONECTADO, inputDeviceId = null) }
    }

    fun update(now: List<PeripheralInfo>): DeviceChanges {
        // Um mesmo periférico pode aparecer como dois InputDevice (ex.: receptor 2-em-1);
        // agrupa pelo descritor e soma as capacidades.
        val merged = LinkedHashMap<String, PeripheralInfo>()
        now.forEach { info ->
            val prev = merged[info.descriptor]
            merged[info.descriptor] = if (prev == null) info else prev.copy(
                isKeyboard = prev.isKeyboard || info.isKeyboard,
                isMouse = prev.isMouse || info.isMouse,
                state = best(prev.state, info.state),
            )
        }

        val connected = merged.values.filter { it.descriptor !in current }
        val disconnected = current.values.filter { it.descriptor !in merged }
        val reconnected = connected.filter { it.descriptor in everSeen }

        current.clear()
        current.putAll(merged)
        merged.values.forEach { everSeen[it.descriptor] = it }
        return DeviceChanges(connected, disconnected, reconnected)
    }

    /** Conectados primeiro, depois os conhecidos desconectados. */
    fun snapshot(): List<PeripheralInfo> =
        current.values.toList() + everSeen.values
            .filter { it.descriptor !in current }
            .map { it.copy(state = PeripheralConnectionState.DESCONECTADO, inputDeviceId = null) }

    fun hasUsable(): Boolean = current.values.any { it.isUsable }

    private fun best(a: PeripheralConnectionState, b: PeripheralConnectionState): PeripheralConnectionState {
        val order = listOf(
            PeripheralConnectionState.COMPATIVEL,
            PeripheralConnectionState.COMPATIBILIDADE_PARCIAL,
            PeripheralConnectionState.CONECTADO,
            PeripheralConnectionState.NAO_SUPORTADO,
            PeripheralConnectionState.DESCONECTADO,
        )
        return if (order.indexOf(a) <= order.indexOf(b)) a else b
    }
}
