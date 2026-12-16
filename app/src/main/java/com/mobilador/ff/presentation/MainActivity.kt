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

            MobiladorTheme(themeMode = ThemeMode.fromPreference(themePreference)) {
                val navController = rememberNavController()
                MobiladorNavGraph(navController = navController)
            }
        }
    }
}
