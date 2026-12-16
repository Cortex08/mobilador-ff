package com.mobilador.ff.device

import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.input.InputManager
import android.hardware.usb.UsbManager
import android.os.Build
import android.view.InputDevice
import com.mobilador.ff.domain.device.PeripheralClassifier
import com.mobilador.ff.domain.device.PeripheralInfo
import com.mobilador.ff.domain.device.RawInputDevice

/**
 * Monitora conexão e desconexão de dispositivos de entrada (teclado, mouse)
 * via InputManager.InputDeviceListener e via broadcasts USB, e já entrega a
 * classificação (Seção 8) pronta — [PeripheralInfo] — para quem assina.
 *
 * Roda a partir de um Context de aplicação (não depende do AccessibilityService
 * estar ativo, para que o usuário veja o dispositivo detectado mesmo antes de
 * conceder a permissão de acessibilidade — ver assistente de primeira execução).
 */
class DeviceConnectionMonitor(private val context: Context) {

    interface Listener {
        fun onDevicesChanged(devices: List<PeripheralInfo>)
    }

    var listener: Listener? = null

    private var inputManager: InputManager? = null
    private var registered = false

    private val inputDeviceListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = scanDevices()
        override fun onInputDeviceRemoved(deviceId: Int) = scanDevices()
        override fun onInputDeviceChanged(deviceId: Int) = scanDevices()
    }

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            scanDevices()
        }
    }

    fun start() {
        if (registered) return
        val im = context.getSystemService(Context.INPUT_SERVICE) as InputManager
        inputManager = im
        im.registerInputDeviceListener(inputDeviceListener, null)

        val filter = IntentFilter().apply {
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(usbReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(usbReceiver, filter)
        }
        registered = true

        scanDevices()
    }

    fun stop() {
        if (!registered) return
        inputManager?.unregisterInputDeviceListener(inputDeviceListener)
        try { context.unregisterReceiver(usbReceiver) } catch (_: Exception) {}
        registered = false
    }

    fun scanDevices() {
        listener?.onDevicesChanged(getCurrentPeripherals())
    }

    /** Classificação pronta (Seção 8) dos dispositivos externos reconhecidos agora. */
    fun getCurrentPeripherals(): List<PeripheralInfo> {
        val usbIds = usbVendorProductIds()
        val bluetoothNames = bondedBluetoothNames()
        return getCurrentRawDevices().mapNotNull { raw ->
            PeripheralClassifier.classify(raw, usbIds, bluetoothNames)
        }
    }

    fun getCurrentRawDevices(): List<RawInputDevice> {
        val im = context.getSystemService(Context.INPUT_SERVICE) as InputManager
        // inputDeviceIds é IntArray (array primitivo); mapNotNull não tem overload
        // para IntArray no stdlib, por isso o .toList() antes.
        return im.inputDeviceIds.toList().mapNotNull { id ->
            val dev = InputDevice.getDevice(id) ?: return@mapNotNull null
            toRawInputDevice(dev)
        }
    }

    private fun toRawInputDevice(dev: InputDevice): RawInputDevice = RawInputDevice(
        id = dev.id,
        name = dev.name ?: "",
        descriptor = dev.descriptor ?: "",
        sources = dev.sources,
        keyboardType = dev.keyboardType,
        isVirtual = dev.isVirtual,
        isExternal = dev.isExternal,
        vendorId = dev.vendorId,
        productId = dev.productId,
    )

    private fun usbVendorProductIds(): Set<Pair<Int, Int>> {
        return try {
            val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
            usbManager?.deviceList?.values
                ?.map { it.vendorId to it.productId }
                ?.toSet()
                ?: emptySet()
        } catch (_: Exception) {
            emptySet()
        }
    }

    private fun bondedBluetoothNames(): Set<String> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val granted = context.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
            if (!granted) return emptySet()
        }
        return try {
            val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter: BluetoothAdapter? = bluetoothManager?.adapter
            adapter?.bondedDevices?.mapNotNull { it.name }?.toSet() ?: emptySet()
        } catch (_: Exception) {
            emptySet()
        }
    }
}
