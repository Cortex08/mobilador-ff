package com.mobilador.ff.domain.device

import com.mobilador.ff.Assert
import com.mobilador.ff.Before
import com.mobilador.ff.Test

class DeviceManagerTest {

    // --- PeripheralClassifier ---

    private fun makeRaw(
        id: Int = 1,
        name: String = "Device",
        descriptor: String = "desc",
        sources: Int = 0,
        keyboardType: Int = PeripheralClassifier.KEYBOARD_TYPE_ALPHABETIC,
        isVirtual: Boolean = false,
        isExternal: Boolean = true,
        vendorId: Int = 0,
        productId: Int = 0,
    ) = RawInputDevice(id, name, descriptor, sources, keyboardType, isVirtual, isExternal, vendorId, productId)

    @Test
    fun classifyAlphabeticKeyboard() {
        val device = makeRaw(
            descriptor = "kb-001",
            name = "Generic Keyboard",
            sources = PeripheralClassifier.SOURCE_KEYBOARD,
            keyboardType = PeripheralClassifier.KEYBOARD_TYPE_ALPHABETIC
        )
        val info = PeripheralClassifier.classify(device, emptySet(), emptySet())
        Assert.assertNotNull("classificado", info)
        Assert.assertTrue("é teclado", info!!.isKeyboard)
        Assert.assertFalse("não é mouse", info.isMouse)
    }

    @Test
    fun classifyMouse() {
        val device = makeRaw(
            descriptor = "ms-001",
            name = "Generic Mouse",
            sources = PeripheralClassifier.SOURCE_MOUSE
        )
        val info = PeripheralClassifier.classify(device, emptySet(), emptySet())
        Assert.assertNotNull("classificado", info)
        Assert.assertTrue("é mouse", info!!.isMouse)
    }

    @Test
    fun classifyComboDevice() {
        val device = makeRaw(
            descriptor = "combo-001",
            name = "KB+Mouse Combo",
            sources = PeripheralClassifier.SOURCE_KEYBOARD or PeripheralClassifier.SOURCE_MOUSE
        )
        val info = PeripheralClassifier.classify(device, emptySet(), emptySet())
        Assert.assertNotNull("classificado", info)
        Assert.assertTrue("é teclado", info!!.isKeyboard)
        Assert.assertTrue("é mouse", info.isMouse)
    }

    @Test
    fun classifyDetectsUsbTransport() {
        val device = makeRaw(
            descriptor = "usb-kb",
            name = "USB Keyboard",
            vendorId = 0x046D,
            productId = 0xC31C,
            sources = PeripheralClassifier.SOURCE_KEYBOARD
        )
        val usbIds = setOf(0x046D to 0xC31C)
        val info = PeripheralClassifier.classify(device, usbIds, emptySet())
        Assert.assertNotNull(info)
        Assert.assertEquals(ConnectionTransport.USB, info!!.transport)
    }

    @Test
    fun classifyDetectsBluetoothTransport() {
        val device = makeRaw(
            descriptor = "bt-kb",
            name = "BT Keyboard Pro",
            sources = PeripheralClassifier.SOURCE_KEYBOARD
        )
        val btNames = setOf("BT Keyboard Pro")
        val info = PeripheralClassifier.classify(device, emptySet(), btNames)
        Assert.assertNotNull(info)
        Assert.assertEquals(ConnectionTransport.BLUETOOTH, info!!.transport)
    }

    @Test
    fun classifyUnknownTransportDefault() {
        val device = makeRaw(
            descriptor = "unk-001",
            name = "Unknown Device",
            sources = PeripheralClassifier.SOURCE_KEYBOARD
        )
        val info = PeripheralClassifier.classify(device, emptySet(), emptySet())
        Assert.assertNotNull(info)
        Assert.assertEquals(ConnectionTransport.DESCONHECIDO, info!!.transport)
    }

    @Test
    fun virtualDeviceReturnsNull() {
        val device = makeRaw(
            descriptor = "virt-001",
            name = "Virtual KB",
            sources = PeripheralClassifier.SOURCE_KEYBOARD,
            isVirtual = true
        )
        val info = PeripheralClassifier.classify(device, emptySet(), emptySet())
        Assert.assertNull("virtual retorna null", info)
    }

    @Test
    fun nonExternalDeviceReturnsNull() {
        val device = makeRaw(
            descriptor = "int-001",
            name = "Internal KB",
            sources = PeripheralClassifier.SOURCE_KEYBOARD,
            isExternal = false
        )
        val info = PeripheralClassifier.classify(device, emptySet(), emptySet())
        Assert.assertNull("não-externo retorna null", info)
    }

    @Test
    fun gamepadIsNotSupported() {
        val device = makeRaw(
            descriptor = "gp-001",
            name = "Gamepad",
            sources = PeripheralClassifier.SOURCE_GAMEPAD,
            keyboardType = 0
        )
        val info = PeripheralClassifier.classify(device, emptySet(), emptySet())
        Assert.assertNotNull(info)
        Assert.assertEquals(PeripheralConnectionState.NAO_SUPORTADO, info!!.state)
        Assert.assertFalse("gamepad não é usable", info.isUsable)
    }

    // --- DeviceRegistry ---

    private lateinit var registry: DeviceRegistry

    @Before
    fun setUp() {
        registry = DeviceRegistry()
    }

    private fun makeInfo(
        descriptor: String,
        isKeyboard: Boolean = false,
        isMouse: Boolean = false,
        state: PeripheralConnectionState = PeripheralConnectionState.COMPATIVEL,
    ) = PeripheralInfo(
        descriptor = descriptor,
        inputDeviceId = 1,
        name = "Device $descriptor",
        isKeyboard = isKeyboard,
        isMouse = isMouse,
        transport = ConnectionTransport.USB,
        state = state,
        vendorId = null,
        productId = null,
    )

    @Test
    fun emptyRegistryHasNoDevices() {
        Assert.assertTrue(registry.snapshot().isEmpty())
        Assert.assertFalse(registry.hasUsable())
    }

    @Test
    fun updateAddsNewDevice() {
        val kb = makeInfo("kb1", isKeyboard = true)
        val changes = registry.update(listOf(kb))
        Assert.assertTrue("tem conexões", changes.connected.isNotEmpty())
        Assert.assertTrue(changes.disconnected.isEmpty())
        Assert.assertEquals(1, registry.snapshot().size)
        Assert.assertTrue(registry.hasUsable())
    }

    @Test
    fun updateRemovesDisconnectedDevice() {
        val kb = makeInfo("kb1", isKeyboard = true)
        registry.update(listOf(kb))
        Assert.assertEquals(1, registry.snapshot().size)
        // Atualiza com lista vazia → dispositivo desconectado
        val changes = registry.update(emptyList())
        Assert.assertTrue("tem desconexões", changes.disconnected.isNotEmpty())
        Assert.assertFalse(registry.hasUsable())
    }

    @Test
    fun updateMergesByDescriptor() {
        val kb1 = makeInfo("kb1", isKeyboard = true)
        registry.update(listOf(kb1))

        // Mesmo descriptor → merge
        val kb2 = makeInfo("kb1", isKeyboard = true, isMouse = true)
        val changes = registry.update(listOf(kb2))
        Assert.assertEquals(1, registry.snapshot().filter { it.state != PeripheralConnectionState.DESCONECTADO }.size)
    }

    @Test
    fun multipleDevicesTracked() {
        val kb = makeInfo("kb1", isKeyboard = true)
        val mouse = makeInfo("ms1", isMouse = true)
        registry.update(listOf(kb, mouse))
        Assert.assertTrue(registry.hasUsable())
        // snapshot tem pelo menos os 2 conectados
        Assert.assertTrue(registry.snapshot().size >= 2)
    }

    @Test
    fun hasUsableFalseForNonSupportedDevices() {
        val unsupported = makeInfo("gp1", state = PeripheralConnectionState.NAO_SUPORTADO)
        registry.update(listOf(unsupported))
        Assert.assertFalse("não-suportado não é usable", registry.hasUsable())
    }

    @Test
    fun seedPopulatesEverSeen() {
        val kb = makeInfo("kb-seed", isKeyboard = true)
        registry.seed(listOf(kb))
        // snapshot mostra como desconectado
        val snap = registry.snapshot()
        Assert.assertEquals(1, snap.size)
        Assert.assertEquals(PeripheralConnectionState.DESCONECTADO, snap[0].state)
    }

    @Test
    fun reconnectedDeviceDetected() {
        val kb = makeInfo("kb-reconn", isKeyboard = true)
        registry.seed(listOf(kb))
        // Conecta pela primeira vez → reconexão
        val changes = registry.update(listOf(kb))
        Assert.assertTrue("é reconexão", changes.reconnected.isNotEmpty())
    }
}
