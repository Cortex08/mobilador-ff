package com.mobilador.ff.integration

import android.content.Context
import android.content.Intent

/**
 * Nomes de pacote conhecidos do Free Fire (Seção "abrir o jogo"/ativação automática).
 *
 * `com.dts.freefireth` é o Garena Free Fire "clássico"; `com.dts.freefiremax` é o
 * Free Fire MAX. Dependendo do aparelho/região, o usuário pode ter só um dos dois
 * instalado (ou, raramente, os dois). Nenhum outro pacote é consultado — isto NÃO
 * usa QUERY_ALL_PACKAGES, apenas as entradas declaradas em <queries> no Manifest
 * para estes dois nomes específicos.
 */
object FreeFirePackages {
    const val CLASSIC = "com.dts.freefireth"
    const val MAX = "com.dts.freefiremax"

    val CANDIDATES = listOf(CLASSIC, MAX)

    /** Nome do pacote instalado, se houver algum dos dois. */
    fun installedPackage(context: Context): String? {
        val pm = context.packageManager
        return CANDIDATES.firstOrNull { pkg ->
            runCatching { pm.getPackageInfo(pkg, 0) }.isSuccess
        }
    }

    fun isForegroundPackage(packageName: String?): Boolean =
        packageName != null && packageName in CANDIDATES

    /** Intent de lançamento do jogo instalado, ou null se nenhum estiver presente. */
    fun launchIntent(context: Context): Intent? {
        val pkg = installedPackage(context) ?: return null
        return context.packageManager.getLaunchIntentForPackage(pkg)
    }

    /** Link da Play Store para instalar o Free Fire, usado quando nenhum pacote é encontrado. */
    fun playStoreIntent(): Intent =
        Intent(Intent.ACTION_VIEW, android.net.Uri.parse("market://details?id=$CLASSIC"))
}
