package com.mobilador.ff.data.datastore

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "app_settings")

/**
 * Preferências globais do app via Jetpack DataStore.
 * Thread-safe e reativo (Flow).
 */
class AppPreferences(private val context: Context) {

    // ---- Chaves ----

    private object Keys {
        val THEME = stringPreferencesKey("theme")                   // SYSTEM, LIGHT, DARK
        val LANGUAGE = stringPreferencesKey("language")              // pt-BR, en, es
        val WIZARD_COMPLETED = booleanPreferencesKey("wizard_completed")
        val ACTIVE_PROFILE_ID = stringPreferencesKey("active_profile_id")
        val OVERLAY_OPACITY = intPreferencesKey("overlay_opacity")  // 0-100
        val OVERLAY_ENABLED = booleanPreferencesKey("overlay_enabled")
        val MAPPING_GUIDE_ENABLED = booleanPreferencesKey("mapping_guide_enabled")
        val FPS_COUNTER_ENABLED = booleanPreferencesKey("fps_counter_enabled")
        val DIAGNOSTICS_ENABLED = booleanPreferencesKey("diagnostics_enabled")
        val AUTO_CONNECT_USB = booleanPreferencesKey("auto_connect_usb")
        val AUTO_CONNECT_BT = booleanPreferencesKey("auto_connect_bt")
        val VIBRATE_ON_CONNECT = booleanPreferencesKey("vibrate_on_connect")
        // Posição salva do botão flutuante (bolha) do painel rápido em jogo,
        // como fração da largura/altura da tela (0f..1f) — assim funciona em
        // qualquer aparelho/rotação, sem depender de pixels absolutos.
        val QUICK_PANEL_X = floatPreferencesKey("quick_panel_x")
        val QUICK_PANEL_Y = floatPreferencesKey("quick_panel_y")
    }

    // ---- Leitura reativa ----

    val theme: Flow<String> = read(Keys.THEME, "SYSTEM")
    val language: Flow<String> = read(Keys.LANGUAGE, "pt-BR")
    val wizardCompleted: Flow<Boolean> = read(Keys.WIZARD_COMPLETED, false)
    val activeProfileId: Flow<String?> = readNullable(Keys.ACTIVE_PROFILE_ID)
    val overlayOpacity: Flow<Int> = read(Keys.OVERLAY_OPACITY, 80)
    val overlayEnabled: Flow<Boolean> = read(Keys.OVERLAY_ENABLED, true)
    // Desligados por padrão: na tela do jogo só devem aparecer a bolha do
    // painel rápido e, se o usuário ligar explicitamente aqui, o contador de FPS.
    val mappingGuideEnabled: Flow<Boolean> = read(Keys.MAPPING_GUIDE_ENABLED, false)
    val fpsCounterEnabled: Flow<Boolean> = read(Keys.FPS_COUNTER_ENABLED, false)
    val diagnosticsEnabled: Flow<Boolean> = read(Keys.DIAGNOSTICS_ENABLED, true)
    val autoConnectUsb: Flow<Boolean> = read(Keys.AUTO_CONNECT_USB, true)
    val autoConnectBt: Flow<Boolean> = read(Keys.AUTO_CONNECT_BT, true)
    val vibrateOnConnect: Flow<Boolean> = read(Keys.VIBRATE_ON_CONNECT, true)
    val quickPanelX: Flow<Float> = read(Keys.QUICK_PANEL_X, 0.92f)
    val quickPanelY: Flow<Float> = read(Keys.QUICK_PANEL_Y, 0.15f)

    // ---- Escrita ----

    suspend fun setTheme(value: String) = write(Keys.THEME, value)
    suspend fun setLanguage(value: String) = write(Keys.LANGUAGE, value)
    suspend fun setWizardCompleted(value: Boolean) = write(Keys.WIZARD_COMPLETED, value)
    suspend fun setActiveProfileId(value: String?) {
        context.dataStore.edit { prefs ->
            if (value == null) prefs.remove(Keys.ACTIVE_PROFILE_ID)
            else prefs[Keys.ACTIVE_PROFILE_ID] = value
        }
    }
    suspend fun setOverlayOpacity(value: Int) = write(Keys.OVERLAY_OPACITY, value.coerceIn(0, 100))
    suspend fun setOverlayEnabled(value: Boolean) = write(Keys.OVERLAY_ENABLED, value)
    suspend fun setMappingGuideEnabled(value: Boolean) = write(Keys.MAPPING_GUIDE_ENABLED, value)
    suspend fun setFpsCounterEnabled(value: Boolean) = write(Keys.FPS_COUNTER_ENABLED, value)
    suspend fun setDiagnosticsEnabled(value: Boolean) = write(Keys.DIAGNOSTICS_ENABLED, value)
    suspend fun setAutoConnectUsb(value: Boolean) = write(Keys.AUTO_CONNECT_USB, value)
    suspend fun setAutoConnectBt(value: Boolean) = write(Keys.AUTO_CONNECT_BT, value)
    suspend fun setVibrateOnConnect(value: Boolean) = write(Keys.VIBRATE_ON_CONNECT, value)
    suspend fun setQuickPanelPosition(xFraction: Float, yFraction: Float) {
        context.dataStore.edit { prefs ->
            prefs[Keys.QUICK_PANEL_X] = xFraction.coerceIn(0f, 1f)
            prefs[Keys.QUICK_PANEL_Y] = yFraction.coerceIn(0f, 1f)
        }
    }

    // ---- Helpers ----

    private fun <T> read(key: Preferences.Key<T>, default: T): Flow<T> =
        context.dataStore.data.map { it[key] ?: default }

    private fun <T> readNullable(key: Preferences.Key<T>): Flow<T?> =
        context.dataStore.data.map { it[key] }

    private suspend fun <T> write(key: Preferences.Key<T>, value: T) {
        context.dataStore.edit { it[key] = value }
    }
}
