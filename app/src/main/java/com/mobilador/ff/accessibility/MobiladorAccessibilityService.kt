package com.mobilador.ff.accessibility

import android.accessibilityservice.AccessibilityService
import android.os.SystemClock
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.mobilador.ff.domain.device.PeripheralInfo
import com.mobilador.ff.domain.engine.GestureCommand
import com.mobilador.ff.domain.engine.InputMode
import com.mobilador.ff.domain.engine.MappingEngine
import com.mobilador.ff.domain.engine.ScreenGeometry
import com.mobilador.ff.domain.engine.SessionCoordinator
import com.mobilador.ff.domain.engine.SessionStateMachine
import com.mobilador.ff.domain.engine.StrokeTracker
import com.mobilador.ff.domain.engine.SensitivityManager
import com.mobilador.ff.domain.model.MappingProfile
import com.mobilador.ff.domain.model.MouseButtonType
import com.mobilador.ff.domain.model.ReferenceArea
import com.mobilador.ff.domain.model.SensitivityPreset
import com.mobilador.ff.domain.model.SensitivitySettings
import com.mobilador.ff.domain.model.SessionState
import com.mobilador.ff.domain.model.WheelDirection
import com.mobilador.ff.domain.profile.DefaultProfiles
import com.mobilador.ff.domain.repository.DeviceRepository
import com.mobilador.ff.domain.repository.ProfileRepository
import com.mobilador.ff.data.datastore.AppPreferences
import com.mobilador.ff.input.PointerCaptureWindow
import com.mobilador.ff.integration.FreeFirePackages
import com.mobilador.ff.overlay.HudOverlay
import com.mobilador.ff.overlay.QuickPanelOverlay
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt

/**
 * Serviço de acessibilidade (Seção 6/9): ponto central do Mobilador FF.
 *
 * Responsabilidades:
 * 1. Interceptar teclas (onKeyEvent) e deltas do mouse (via [PointerCaptureWindow]).
 * 2. Alimentar o [MappingEngine] com as entradas, gerando [GestureCommand]s.
 * 3. Acumular comandos no [StrokeTracker].
 * 4. Despachar quadros via [GestureDispatcher] na cadência correta
 *    (só despacha o próximo quadro quando o anterior termina).
 * 5. Hospedar a overlay [HudOverlay] (TYPE_ACCESSIBILITY_OVERLAY, sem permissão extra).
 * 6. Reagir a mudanças de dispositivo via [SessionCoordinator].
 *
 * Restrição de segurança: este serviço NUNCA é ativado programaticamente.
 * O usuário deve ativá-lo manualmente nas Configurações → Acessibilidade do Android,
 * dando consentimento explícito (Seção 14).
 *
 * Sem root, sem PC, sem emulador, sem internet.
 */
@AndroidEntryPoint
class MobiladorAccessibilityService : AccessibilityService() {

    @Inject lateinit var profileRepository: ProfileRepository
    @Inject lateinit var deviceRepository: DeviceRepository
    @Inject lateinit var appPreferences: AppPreferences

    // ---- Componentes ----
    private lateinit var engine: MappingEngine
    private lateinit var tracker: StrokeTracker
    private lateinit var dispatcher: GestureDispatcher
    private lateinit var coordinator: SessionCoordinator
    private lateinit var pointerWindow: PointerCaptureWindow
    private lateinit var hud: HudOverlay
    private lateinit var quickPanel: QuickPanelOverlay

    private var geometry: ScreenGeometry? = null
    private var referenceArea: ReferenceArea = ReferenceArea.FULL_SCREEN
    private var sessionActive = false

    // ---- Ativação automática ao detectar o Free Fire em primeiro plano ----
    private var freeFireForeground = false
    private var autoActivatedByGame = false

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    // ---- Singleton de acesso para a UI ----
    companion object {
        @Volatile
        var instance: MobiladorAccessibilityService? = null
            private set
    }

    // ================================================================== Lifecycle

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this

        // Inicializa com perfil padrão; substituído assim que o perfil ativo do banco carregar.
        val defaultProfile = DefaultProfiles.freeFire(
            id = java.util.UUID.randomUUID().toString(),
            now = System.currentTimeMillis(),
        )
        engine = MappingEngine(defaultProfile)
        tracker = StrokeTracker(maxStrokes = android.accessibilityservice.GestureDescription.getMaxStrokeCount())

        dispatcher = GestureDispatcher(this).apply {
            onFrameResult = { completed -> onGestureFrameResult(completed) }
        }

        coordinator = SessionCoordinator(
            machine = SessionStateMachine(),
            autoResumeOnReconnect = true,
        )

        pointerWindow = PointerCaptureWindow(this).apply {
            listener = mouseListener
        }

        hud = HudOverlay(this)
        quickPanel = QuickPanelOverlay(this, quickPanelCallbacks)

        updateScreenGeometry()
        coordinator.onServiceAvailability(true)
        // Perfil "pronto" assim que houver algum carregado (o padrão já conta).
        coordinator.onProfileReady(engine.profile.controls.isNotEmpty())

        observeActiveProfile()
        observeConnectedDevices()
        observeOverlayPreferences()
    }

    /**
     * Mantém a HUD (visual, não-touchable) e a posição inicial da bolha do
     * painel rápido em sincronia com as preferências salvas (Configurações →
     * Overlay/HUD, ou arrastar a bolha em jogo — ambos escrevem no mesmo
     * lugar). Corrige também um ponto em aberto: antes, as preferências de
     * HUD existiam na tela de Configurações mas nunca eram de fato aplicadas
     * à [HudOverlay] em tempo real.
     */
    private fun observeOverlayPreferences() {
        serviceScope.launch {
            val initialX = appPreferences.quickPanelX.first()
            val initialY = appPreferences.quickPanelY.first()
            quickPanel.setInitialPosition(initialX, initialY)
        }
        serviceScope.launch {
            combine(appPreferences.overlayEnabled, appPreferences.overlayOpacity) { enabled, opacity ->
                enabled to opacity
            }.collect { (enabled, opacity) ->
                hud.enabled = enabled
                hud.opacity = opacity / 100f
                if (sessionActive) {
                    if (enabled) hud.show() else hud.hide()
                }
                quickPanel.refresh()
            }
        }
    }

    // ================================================================== Painel rápido (botão flutuante)

    private val quickPanelCallbacks = object : QuickPanelOverlay.Callbacks {
        override fun quickPanelSessionState(): SessionState = coordinator.machine.state
        override fun quickPanelSensitivity(): SensitivitySettings = engine.profile.sensitivity
        override fun quickPanelHudEnabled(): Boolean = hud.enabled
        override fun quickPanelHudOpacityPercent(): Int = (hud.opacity * 100).roundToInt()
        override fun quickPanelAimSuspended(): Boolean = engine.mode == InputMode.CURSOR

        override fun onQuickPanelAimSuspendedChange(suspended: Boolean) {
            val commands = engine.setMode(if (suspended) InputMode.CURSOR else InputMode.AIM)
            if (commands.isNotEmpty()) processCommands(commands)
            quickPanel.refresh()
        }

        override fun quickPanelMappingGuideEnabled(): Boolean = hud.showMapping

        override fun onQuickPanelMappingGuideEnabledChange(enabled: Boolean) {
            hud.showMapping = enabled
            quickPanel.refresh()
        }

        override fun quickPanelFpsEnabled(): Boolean = hud.showFps

        override fun onQuickPanelFpsEnabledChange(enabled: Boolean) {
            hud.showFps = enabled
            quickPanel.refresh()
        }

        override fun onQuickPanelPauseResume() {
            if (coordinator.machine.state == SessionState.PAUSED) resumeSession() else pauseSession()
        }

        override fun onQuickPanelStop() = stopSession()

        override fun onQuickPanelApplyPreset(preset: SensitivityPreset) {
            applySensitivityChange { SensitivityManager.applyPreset(it, preset) }
        }

        override fun onQuickPanelHorizontalChange(value: Float) {
            applySensitivityChange { SensitivityManager.edit(it) { s -> s.copy(horizontal = value) } }
        }

        override fun onQuickPanelVerticalChange(value: Float) {
            applySensitivityChange { SensitivityManager.edit(it) { s -> s.copy(vertical = value) } }
        }

        override fun onQuickPanelHudEnabledChange(enabled: Boolean) {
            hud.enabled = enabled
            if (enabled) { if (sessionActive) hud.show() } else hud.hide()
            serviceScope.launch { appPreferences.setOverlayEnabled(enabled) }
        }

        override fun onQuickPanelHudOpacityChange(percent: Int) {
            hud.opacity = percent / 100f
            serviceScope.launch { appPreferences.setOverlayOpacity(percent) }
        }

        override fun onQuickPanelPositionChanged(xFraction: Float, yFraction: Float) {
            serviceScope.launch { appPreferences.setQuickPanelPosition(xFraction, yFraction) }
        }
    }

    /** Aplica uma mudança de sensibilidade de imediato (painel rápido) e persiste no perfil ativo. */
    private fun applySensitivityChange(change: (SensitivitySettings) -> SensitivitySettings) {
        val profileId = engine.profile.id
        val newSettings = change(engine.profile.sensitivity)
        updateProfile(engine.profile.copy(sensitivity = newSettings))
        quickPanel.refresh()
        serviceScope.launch { profileRepository.saveSensitivity(profileId, newSettings) }
    }

    private fun observeActiveProfile() {
        serviceScope.launch {
            profileRepository.observeActive().collect { profile: MappingProfile? ->
                if (profile != null) {
                    updateProfile(profile)
                    coordinator.onProfileReady(true)
                } else {
                    coordinator.onProfileReady(engine.profile.controls.isNotEmpty())
                }
            }
        }
    }

    private fun observeConnectedDevices() {
        serviceScope.launch {
            deviceRepository.getConnectedDevices().collect { devices: List<PeripheralInfo> ->
                coordinator.onDevicesChanged(devices.any { it.isUsable })
            }
        }
    }

    override fun onDestroy() {
        // Só limpa a referência estática se ainda for a desta instância: se o
        // serviço foi reiniciado rápido (ex.: usuário desligou/ligou a
        // acessibilidade), o onServiceConnected() da instância nova já rodou e
        // já setou `instance`, e o onDestroy() da instância velha, chegando
        // depois, não pode apagar a referência válida que a UI está usando.
        if (instance === this) instance = null
        stopSession()
        pointerWindow.hide()
        hud.hide()
        quickPanel.hide()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Detecta mudança de janela para atualizar geometria e para saber se o
        // Free Fire acabou de entrar ou sair do primeiro plano (ativação automática).
        if (event?.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            updateScreenGeometry()
            onForegroundPackageChanged(event.packageName?.toString())
        }
    }

    /**
     * Ativação automática da sessão (Seção "abrir o jogo"): ao detectar que o
     * Free Fire passou a ocupar a janela em primeiro plano, inicia a sessão
     * sozinha — sem exigir toque manual em "Iniciar sessão" — desde que as
     * condições de prontidão (dispositivo + perfil + serviço) já estejam
     * satisfeitas, isto é, [SessionCoordinator] já esteja em READY. Ao sair do
     * Free Fire, pausa automaticamente apenas a sessão que ela mesma iniciou,
     * para não interromper uma sessão que o usuário tenha começado manualmente
     * e queira manter mesmo trocando de app por um instante.
     */
    private fun onForegroundPackageChanged(packageName: String?) {
        val isFreeFireNow = FreeFirePackages.isForegroundPackage(packageName)
        if (isFreeFireNow == freeFireForeground) return
        freeFireForeground = isFreeFireNow

        if (isFreeFireNow) {
            if (!sessionActive && coordinator.machine.state == SessionState.READY) {
                autoActivatedByGame = true
                startSession()
            }
        } else {
            if (sessionActive && autoActivatedByGame) {
                autoActivatedByGame = false
                pauseSession()
            }
        }
    }

    override fun onInterrupt() {
        // O sistema pediu que o serviço seja interrompido
        pauseSession()
    }

    // ================================================================== Teclado

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (!sessionActive) return false

        val result = engine.onKey(event.keyCode, event.action == KeyEvent.ACTION_DOWN)
        if (result.commands.isNotEmpty()) {
            processCommands(result.commands)
        }
        return result.consumed
    }

    // ================================================================== Mouse (via PointerCaptureWindow)

    private val mouseListener = object : PointerCaptureWindow.Listener {
        override fun onMouseMove(dx: Float, dy: Float) {
            if (!sessionActive) return
            val commands = engine.onMouseMove(dx, dy, SystemClock.uptimeMillis())
            if (commands.isNotEmpty()) processCommands(commands)
            hud.cursorPosition = engine.cursor
        }

        override fun onMouseButton(button: MouseButtonType, pressed: Boolean) {
            if (!sessionActive) return
            val commands = engine.onMouseButton(button, pressed)
            if (commands.isNotEmpty()) processCommands(commands)
        }

        override fun onWheel(direction: WheelDirection) {
            if (!sessionActive) return
            val commands = engine.onWheel(direction)
            if (commands.isNotEmpty()) processCommands(commands)
        }
    }

    // ================================================================== Despacho quadro a quadro

    private fun processCommands(commands: List<GestureCommand>) {
        tracker.applyAll(commands)
        hud.activeStrokes = tracker.activeCount
        tryDispatchFrame()
    }

    private fun tryDispatchFrame() {
        if (dispatcher.isBusy) return // espera o anterior terminar
        val geo = geometry ?: return

        // Tick de timeout da mira
        val tickCommands = engine.tick(SystemClock.uptimeMillis())
        if (tickCommands.isNotEmpty()) tracker.applyAll(tickCommands)

        val segments = tracker.nextFrame()
        if (segments.isEmpty()) return

        dispatcher.geometry = geo
        dispatcher.referenceArea = referenceArea
        dispatcher.dispatchFrame(segments)
    }

    private fun onGestureFrameResult(completed: Boolean) {
        if (!completed) {
            // O sistema cancelou o gesto (toque do usuário ou outro serviço).
            // Reset dos strokes: recomeçam no próximo quadro.
            tracker.onFrameCancelled()
        }
        // Despacha o próximo quadro se houver pendências
        if (tracker.hasPending()) {
            tryDispatchFrame()
        }
    }

    // ================================================================== Sessão (API para a UI)

    fun startSession() {
        if (sessionActive) return
        sessionActive = true
        updateScreenGeometry()
        pointerWindow.show(useAccessibilityOverlay = true)
        hud.show()
        hud.state = SessionState.ACTIVE
        quickPanel.show()
        quickPanel.refresh()
        coordinator.start()
    }

    fun pauseSession() {
        if (!sessionActive) return
        val released = engine.releaseAll()
        if (released.isNotEmpty()) processCommands(released)
        tracker.clear()
        dispatcher.cancelPending()
        pointerWindow.releaseCapture()
        hud.state = SessionState.PAUSED
        coordinator.pause()
        sessionActive = false
        quickPanel.refresh()
    }

    fun resumeSession() {
        if (sessionActive) return
        sessionActive = true
        pointerWindow.requestCapture()
        hud.state = SessionState.ACTIVE
        coordinator.resume()
        quickPanel.refresh()
    }

    fun stopSession() {
        if (!sessionActive && coordinator.machine.state == SessionState.IDLE) return
        val released = engine.releaseAll()
        if (released.isNotEmpty()) {
            tracker.applyAll(released)
            // Tenta despachar os End/Cancel antes de parar
            val segments = tracker.nextFrame()
            if (segments.isNotEmpty()) dispatcher.dispatchFrame(segments)
        }
        tracker.clear()
        dispatcher.cancelPending()
        pointerWindow.hide()
        hud.hide()
        quickPanel.hide()
        sessionActive = false
        autoActivatedByGame = false
        coordinator.stop()
    }

    fun updateProfile(profile: com.mobilador.ff.domain.model.MappingProfile) {
        val released = engine.updateProfile(profile)
        if (released.isNotEmpty()) processCommands(released)
        hud.controls = profile.controls
    }

    fun setInputMode(mode: InputMode) {
        val commands = engine.setMode(mode)
        if (commands.isNotEmpty()) processCommands(commands)
        hud.mode = engine.mode
    }

    fun toggleInputMode() {
        val commands = engine.toggleMode()
        if (commands.isNotEmpty()) processCommands(commands)
        hud.mode = engine.mode
    }

    // ================================================================== Geometria

    private fun updateScreenGeometry() {
        val display = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            display ?: return
        } else {
            @Suppress("DEPRECATION")
            (getSystemService(WINDOW_SERVICE) as android.view.WindowManager).defaultDisplay
        }

        val metrics = android.util.DisplayMetrics()
        @Suppress("DEPRECATION")
        display.getRealMetrics(metrics)

        val geo = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            val windowMetrics = (getSystemService(WINDOW_SERVICE) as android.view.WindowManager)
                .currentWindowMetrics
            val insets = windowMetrics.windowInsets
                .getInsetsIgnoringVisibility(
                    android.view.WindowInsets.Type.systemBars()
                        or android.view.WindowInsets.Type.displayCutout()
                )
            ScreenGeometry(
                widthPx = metrics.widthPixels,
                heightPx = metrics.heightPixels,
                insetLeft = insets.left,
                insetTop = insets.top,
                insetRight = insets.right,
                insetBottom = insets.bottom,
            )
        } else {
            ScreenGeometry(
                widthPx = metrics.widthPixels,
                heightPx = metrics.heightPixels,
            )
        }

        geometry = geo
        engine.setArea(geo.widthPx, geo.heightPx)
        dispatcher.geometry = geo
    }

    // ================================================================== Estado (diagnóstico)

    val currentState: SessionState get() = coordinator.machine.state
    val currentMode: InputMode get() = engine.mode
    val activeStrokeCount: Int get() = engine.activeStrokeCount
    val isActive: Boolean get() = sessionActive
}
