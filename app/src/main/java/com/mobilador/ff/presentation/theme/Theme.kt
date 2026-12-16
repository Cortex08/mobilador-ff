package com.mobilador.ff.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Identidade visual da Seção 4: fundo preto, grafite, azul elétrico de destaque.
private val MobiladorDarkColors = darkColorScheme(
    background = Color(0xFF0A0A0C),
    surface = Color(0xFF17181C),
    primary = Color(0xFF2F7BFF),
    onBackground = Color(0xFFF5F6F8),
    onSurface = Color(0xFFF5F6F8),
    secondary = Color(0xFF9298A3),
    error = Color(0xFFFF5252),
)

// Variante clara da mesma identidade, para quem preferir tema claro (Seção 5 — Configurações).
private val MobiladorLightColors = lightColorScheme(
    background = Color(0xFFF5F6F8),
    surface = Color(0xFFFFFFFF),
    primary = Color(0xFF2F7BFF),
    onBackground = Color(0xFF17181C),
    onSurface = Color(0xFF17181C),
    secondary = Color(0xFF5B6168),
    error = Color(0xFFD32F2F),
)

/** Preferência de tema persistida (Seção 5 — Configurações). */
enum class ThemeMode {
    SYSTEM, LIGHT, DARK;

    companion object {
        fun fromPreference(value: String): ThemeMode = when (value) {
            "LIGHT" -> LIGHT
            "DARK" -> DARK
            else -> SYSTEM
        }
    }
}

@Composable
fun MobiladorTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val useDarkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    MaterialTheme(
        colorScheme = if (useDarkTheme) MobiladorDarkColors else MobiladorLightColors,
        content = content,
    )
}
