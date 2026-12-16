package com.mobilador.ff.permissions

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import com.mobilador.ff.accessibility.MobiladorAccessibilityService

/**
 * Utilitário de permissões (Seção 14).
 *
 * Regra de ouro: NUNCA ativar serviços de acessibilidade sem consentimento explícito.
 * Este helper apenas verifica status e abre a tela de configuração — quem ativa é o
 * usuário, manualmente.
 */
object PermissionsHelper {

    // ---- Acessibilidade ----

    fun isAccessibilityServiceEnabled(context: Context): Boolean {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            ?: return false
        val enabled = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_GENERIC)
        val myId = "${context.packageName}/${MobiladorAccessibilityService::class.java.canonicalName}"
        return enabled.any { it.id == myId }
    }

    /** Abre as configurações de acessibilidade do Android para o usuário ativar manualmente. */
    fun openAccessibilitySettings(context: Context) {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    // ---- Overlay ----

    fun canDrawOverlays(context: Context): Boolean =
        Settings.canDrawOverlays(context)

    fun openOverlaySettings(context: Context) {
        val intent = Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            android.net.Uri.parse("package:${context.packageName}"),
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    // ---- Bluetooth ----

    fun hasBluetoothConnectPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            context.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        } else {
            true // Antes do Android 12, não precisa de permissão runtime
        }
    }

    // ---- Notificação (Android 13+) ----

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
                android.content.pm.PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    // ---- Resumo ----

    data class PermissionStatus(
        val accessibilityEnabled: Boolean,
        val overlayGranted: Boolean,
        val bluetoothGranted: Boolean,
        val notificationGranted: Boolean,
    ) {
        val allGranted: Boolean
            get() = accessibilityEnabled && overlayGranted && bluetoothGranted && notificationGranted

        /** Mínimo para funcionar: acessibilidade (overlay vem junto com TYPE_ACCESSIBILITY_OVERLAY). */
        val minimumGranted: Boolean
            get() = accessibilityEnabled
    }

    fun checkAll(context: Context): PermissionStatus = PermissionStatus(
        accessibilityEnabled = isAccessibilityServiceEnabled(context),
        overlayGranted = canDrawOverlays(context),
        bluetoothGranted = hasBluetoothConnectPermission(context),
        notificationGranted = hasNotificationPermission(context),
    )
}
