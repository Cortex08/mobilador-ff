package com.mobilador.ff.presentation.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Identidade visual (reskin): fundo branco, detalhes roxo — tema padrão/claro.
private val MobiladorLightColors = lightColorScheme(
    background = Color(0xFFFFFFFF),
    surface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFF4EEFC),
    primary = Color(0xFF7C3AED),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFF4EEFC),
    onPrimaryContainer = Color(0xFF5B21B6),
    onBackground = Color(0xFF1C1B1F),
    onSurface = Color(0xFF1C1B1F),
    onSurfaceVariant = Color(0xFF5B21B6),
    secondary = Color(0xFF6B6273),
    error = Color(0xFFD32F2F),
    outline = Color(0xFFD9CCF2),
)

// Mesma identidade, em tema escuro (Seção 5 — Configurações): o roxo clareia
// para manter contraste sobre o fundo quase-preto.
private val MobiladorDarkColors = darkColorScheme(
    background = Color(0xFF121014),
    surface = Color(0xFF1E1B24),
    surfaceVariant = Color(0xFF2A2433),
    primary = Color(0xFFB794F6),
    onPrimary = Color(0xFF3B0B82),
    primaryContainer = Color(0xFF3B0B82),
    onPrimaryContainer = Color(0xFFE9DDFB),
    onBackground = Color(0xFFF5F6F8),
    onSurface = Color(0xFFF5F6F8),
    onSurfaceVariant = Color(0xFFD9CCF2),
    secondary = Color(0xFFA79EB0),
    error = Color(0xFFFF5252),
    outline = Color(0xFF4A3F5C),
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
