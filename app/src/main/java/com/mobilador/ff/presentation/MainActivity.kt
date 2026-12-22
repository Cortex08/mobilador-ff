package com.mobilador.ff.presentation

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.os.LocaleListCompat
import androidx.navigation.compose.rememberNavController
import com.mobilador.ff.data.datastore.AppPreferences
import com.mobilador.ff.presentation.navigation.MobiladorNavGraph
import com.mobilador.ff.presentation.navigation.Screen
import com.mobilador.ff.presentation.theme.MobiladorTheme
import com.mobilador.ff.presentation.theme.ThemeMode
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject
    lateinit var appPreferences: AppPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Vindo do botão "Configurações" do painel rápido (em jogo): pula a
        // splash/dashboard e abre direto em Configurações.
        val openSettingsDirectly = intent?.getBooleanExtra(EXTRA_OPEN_SETTINGS, false) == true
        // Vindo do botão "Editar HUD" dentro do painel flutuante de Configurações
        // (aba Mira/HUD): abre direto no Editor de controles do perfil ativo, pra
        // arrastar os botões mapeados pra onde quiser.
        val openEditorProfileId = intent?.getStringExtra(EXTRA_OPEN_EDITOR_PROFILE_ID)
        setContent {
            val themePreference by appPreferences.theme.collectAsState(initial = "SYSTEM")
            val languagePreference by appPreferences.language.collectAsState(initial = "pt-BR")

            // Aplica o idioma salvo via AppCompatDelegate (funciona em qualquer API, não só 33+).
            LaunchedEffect(languagePreference) {
                val locales = LocaleListCompat.forLanguageTags(languagePreference)
                if (AppCompatDelegate.getApplicationLocales() != locales) {
                    AppCompatDelegate.setApplicationLocales(locales)
                }
            }

            // Sincroniza a janela nativa (barra de status, values-night) com a
            // preferência de tema salva — sem isso, ela segue só o sistema e
            // destoa do MaterialTheme do Compose quando o usuário escolhe
            // LIGHT ou DARK manualmente em Configurações.
            LaunchedEffect(themePreference) {
                val nightMode = when (ThemeMode.fromPreference(themePreference)) {
                    ThemeMode.LIGHT -> AppCompatDelegate.MODE_NIGHT_NO
                    ThemeMode.DARK -> AppCompatDelegate.MODE_NIGHT_YES
                    ThemeMode.SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
                }
                if (AppCompatDelegate.getDefaultNightMode() != nightMode) {
                    AppCompatDelegate.setDefaultNightMode(nightMode)
                }
            }

            MobiladorTheme(themeMode = ThemeMode.fromPreference(themePreference)) {
                val navController = rememberNavController()
                MobiladorNavGraph(
                    navController = navController,
                    startDestination = when {
                        openEditorProfileId != null -> Screen.ControlEditor.createRoute(openEditorProfileId)
                        openSettingsDirectly -> Screen.Settings.route
                        else -> Screen.Splash.route
                    },
                )
            }
        }
    }

    companion object {
        /** Extra booleano: true faz a Activity abrir direto em Configurações. */
        const val EXTRA_OPEN_SETTINGS = "extra_open_settings"
        /** Extra string: id do perfil — faz a Activity abrir direto no Editor de controles desse perfil. */
        const val EXTRA_OPEN_EDITOR_PROFILE_ID = "extra_open_editor_profile_id"
    }
}
