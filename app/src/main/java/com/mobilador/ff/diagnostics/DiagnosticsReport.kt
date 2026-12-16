package com.mobilador.ff.diagnostics

import android.content.Context
import android.os.Build
import com.mobilador.ff.accessibility.MobiladorAccessibilityService
import com.mobilador.ff.permissions.PermissionsHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Gera relatório de diagnóstico exportável (Seção 13).
 * Coleta informações do dispositivo, permissões, e estado do serviço
 * sem dados pessoais e sem identificadores de hardware.
 */
object DiagnosticsReport {

    fun generate(context: Context): String {
        val sb = StringBuilder()
        val ts = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US).format(Date())

        sb.appendLine("=== MOBILADOR FF — Relatório de Diagnóstico ===")
        sb.appendLine("Gerado em: $ts")
        sb.appendLine()

        // Dispositivo
        sb.appendLine("--- Dispositivo ---")
        sb.appendLine("Fabricante: ${Build.MANUFACTURER}")
        sb.appendLine("Modelo: ${Build.MODEL}")
        sb.appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
        sb.appendLine("Arquitetura: ${Build.SUPPORTED_ABIS.joinToString()}")
        sb.appendLine()

        // Tela
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as android.view.WindowManager
        val metrics = android.util.DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(metrics)
        sb.appendLine("--- Tela ---")
        sb.appendLine("Resolução: ${metrics.widthPixels} × ${metrics.heightPixels}")
        sb.appendLine("Densidade: ${metrics.densityDpi} dpi (${metrics.density}x)")
        sb.appendLine()

        // Permissões
        val perms = PermissionsHelper.checkAll(context)
        sb.appendLine("--- Permissões ---")
        sb.appendLine("Acessibilidade: ${if (perms.accessibilityEnabled) "ATIVADA" else "DESATIVADA"}")
        sb.appendLine("Overlay: ${if (perms.overlayGranted) "CONCEDIDA" else "NÃO CONCEDIDA"}")
        sb.appendLine("Bluetooth: ${if (perms.bluetoothGranted) "CONCEDIDA" else "NÃO CONCEDIDA"}")
        sb.appendLine("Notificação: ${if (perms.notificationGranted) "CONCEDIDA" else "NÃO CONCEDIDA"}")
        sb.appendLine()

        // Estado do serviço
        val service = MobiladorAccessibilityService.instance
        sb.appendLine("--- Serviço ---")
        if (service != null) {
            sb.appendLine("Instância: ativa")
            sb.appendLine("Sessão: ${if (service.isActive) "ATIVA" else "INATIVA"}")
            sb.appendLine("Estado: ${service.currentState}")
            sb.appendLine("Modo: ${service.currentMode}")
            sb.appendLine("Strokes ativos: ${service.activeStrokeCount}")
        } else {
            sb.appendLine("Instância: não conectada")
        }
        sb.appendLine()

        // App
        try {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            sb.appendLine("--- Aplicativo ---")
            sb.appendLine("Versão: ${pInfo.versionName}")
            @Suppress("DEPRECATION")
            sb.appendLine("Build: ${pInfo.versionCode}")
        } catch (_: Exception) { }

        sb.appendLine()
        sb.appendLine("=== Fim do relatório ===")
        return sb.toString()
    }
}
