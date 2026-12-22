package com.mobilador.ff.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import com.mobilador.ff.R
import kotlin.math.roundToInt

/**
 * Painel flutuante de "Configurações" (chamado a partir do painel rápido).
 *
 * Substitui a antiga tela cheia de Configurações → Overlay/HUD: agora é uma
 * janela de overlay (TYPE_ACCESSIBILITY_OVERLAY, igual o painel rápido),
 * então o jogo continua visível e rodando atrás enquanto o usuário ajusta a
 * mira e a HUD. Tem 3 abas: "Mira / HUD" (abre primeiro — é o motivo de
 * entrar aqui vindo do painel rápido), "Geral" e "Diagnóstico". Dentro da
 * aba "Mira / HUD" tem o botão "Editar HUD", que abre a tela do jogo normal
 * (Editor de controles) para arrastar os botões mapeados para onde quiser.
 */
class EditHudOverlay(
    private val context: Context,
    private val callbacks: Callbacks,
) {
    interface Callbacks {
        fun editHudAimSuspended(): Boolean
        fun onEditHudAimSuspendedChange(suspended: Boolean)

        fun editHudOverlayEnabled(): Boolean
        fun onEditHudOverlayEnabledChange(enabled: Boolean)
        fun editHudOverlayOpacity(): Int
        fun onEditHudOverlayOpacityChange(value: Int)
        fun editHudMappingGuideEnabled(): Boolean
        fun onEditHudMappingGuideEnabledChange(enabled: Boolean)
        fun editHudFpsCounterEnabled(): Boolean
        fun onEditHudFpsCounterEnabledChange(enabled: Boolean)

        fun editHudTheme(): String
        fun onEditHudThemeChange(value: String)
        fun editHudLanguage(): String
        fun onEditHudLanguageChange(value: String)
        fun editHudAutoConnectUsb(): Boolean
        fun onEditHudAutoConnectUsbChange(enabled: Boolean)
        fun editHudAutoConnectBt(): Boolean
        fun onEditHudAutoConnectBtChange(enabled: Boolean)
        fun editHudVibrateOnConnect(): Boolean
        fun onEditHudVibrateOnConnectChange(enabled: Boolean)

        fun editHudDiagnosticsEnabled(): Boolean
        fun onEditHudDiagnosticsEnabledChange(enabled: Boolean)
        fun onEditHudOpenDiagnosticsReport()

        /** Abre a tela do jogo normal (Editor de controles) pra arrastar os botões mapeados. */
        fun onEditHudOpenControlEditor()
    }

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var panelView: View? = null
    private var panelParams: WindowManager.LayoutParams? = null
    private var selectedTab: Tab = Tab.AIM_HUD

    val isShowing: Boolean get() = panelView != null

    private enum class Tab { AIM_HUD, GENERAL, DIAGNOSTICS }

    fun toggle() {
        if (panelView != null) hide() else show()
    }

    fun show() {
        if (panelView != null) return
        selectedTab = Tab.AIM_HUD

        val metrics = context.resources.displayMetrics
        val widthPx = dp(PANEL_WIDTH_DP).coerceAtMost((metrics.widthPixels * 0.9f).roundToInt())

        val params = WindowManager.LayoutParams(
            widthPx,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            android.graphics.PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.CENTER
        }

        val view = buildView()
        panelView = view
        panelParams = params
        runCatching { windowManager.addView(view, params) }
    }

    fun hide() {
        panelView?.let { runCatching { windowManager.removeView(it) } }
        panelView = null
        panelParams = null
    }

    /** Chamado pelo serviço quando as preferências observadas mudam (ex.: ligadas pela bolha). */
    fun refresh() {
        if (panelView == null) return
        hide()
        show()
    }

    // ================================================================== Construção da UI

    private fun buildView(): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(16))
            background = GradientDrawable().apply {
                setColor(Color.argb(242, 28, 27, 31))
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.argb(60, 255, 255, 255))
            }
        }

        // ---- Cabeçalho ----
        root.addView(row {
            addView(label(context.getString(R.string.settings_action), bold = true, sizeSp = 15f).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(Button(context).apply {
                text = "×"
                textSize = 16f
                setTextColor(Color.WHITE)
                background = null
                setPadding(dp(8), 0, dp(8), 0)
                setOnClickListener { hide() }
            })
        })

        // ---- Abas ----
        root.addView(spacer(6))
        root.addView(tabRow())
        root.addView(spacer(8))

        // ---- Conteúdo da aba selecionada ----
        when (selectedTab) {
            Tab.AIM_HUD -> buildAimHudTab(root)
            Tab.GENERAL -> buildGeneralTab(root)
            Tab.DIAGNOSTICS -> buildDiagnosticsTab(root)
        }

        return root
    }

    private fun tabRow(): LinearLayout = row {
        addView(tabButton(context.getString(R.string.edit_hud_tab_aim_hud), Tab.AIM_HUD))
        addView(tabButton(context.getString(R.string.edit_hud_tab_general), Tab.GENERAL))
        addView(tabButton(context.getString(R.string.edit_hud_tab_diagnostics), Tab.DIAGNOSTICS))
    }

    private fun tabButton(text: String, tab: Tab): TextView = TextView(context).apply {
        this.text = text
        textSize = 11.5f
        setPadding(dp(2), dp(4), dp(10), dp(8))
        setTextColor(if (tab == selectedTab) Color.rgb(0xB7, 0x94, 0xF6) else Color.rgb(0x9A, 0x91, 0xA8))
        if (tab == selectedTab) setTypeface(typeface, android.graphics.Typeface.BOLD)
        setOnClickListener {
            if (selectedTab != tab) {
                selectedTab = tab
                rebuild()
            }
        }
    }

    private fun rebuild() {
        if (panelView == null) return
        hide()
        show()
    }

    // ---- Aba Mira / HUD ----

    private fun buildAimHudTab(root: LinearLayout) {
        root.addView(switchRow(
            title = context.getString(R.string.aim_suspend_title),
            subtitle = context.getString(R.string.aim_suspend_subtitle),
            checked = callbacks.editHudAimSuspended(),
            onChange = { callbacks.onEditHudAimSuspendedChange(it) },
        ))
        root.addView(switchRow(
            title = context.getString(R.string.show_hud_title),
            subtitle = context.getString(R.string.show_hud_subtitle),
            checked = callbacks.editHudOverlayEnabled(),
            onChange = { callbacks.onEditHudOverlayEnabledChange(it) },
        ))
        root.addView(switchRow(
            title = context.getString(R.string.mapping_guide_title),
            checked = callbacks.editHudMappingGuideEnabled(),
            onChange = { callbacks.onEditHudMappingGuideEnabledChange(it) },
        ))
        root.addView(switchRow(
            title = context.getString(R.string.fps_counter_title),
            checked = callbacks.editHudFpsCounterEnabled(),
            onChange = { callbacks.onEditHudFpsCounterEnabledChange(it) },
        ))
        if (callbacks.editHudOverlayEnabled()) {
            root.addView(spacer(4))
            root.addView(sliderRow(
                labelText = context.getString(R.string.overlay_opacity_label),
                progressPercent = callbacks.editHudOverlayOpacity(),
                onChange = { callbacks.onEditHudOverlayOpacityChange(it) },
            ))
        }
        root.addView(spacer(10))
        root.addView(smallButton(context.getString(R.string.edit_hud_action)) {
            callbacks.onEditHudOpenControlEditor()
            hide()
        })
    }

    // ---- Aba Geral ----

    private fun buildGeneralTab(root: LinearLayout) {
        root.addView(label(context.getString(R.string.theme_section_title), bold = true, sizeSp = 11.5f))
        root.addView(spacer(4))
        root.addView(chipRow(
            options = listOf("SYSTEM" to context.getString(R.string.theme_system), "LIGHT" to context.getString(R.string.theme_light), "DARK" to context.getString(R.string.theme_dark)),
            selected = callbacks.editHudTheme(),
            onSelect = { callbacks.onEditHudThemeChange(it) },
        ))
        root.addView(spacer(10))
        root.addView(label(context.getString(R.string.language_section_title), bold = true, sizeSp = 11.5f))
        root.addView(spacer(4))
        root.addView(chipRow(
            options = listOf("pt-BR" to "PT-BR", "en" to "EN", "es" to "ES"),
            selected = callbacks.editHudLanguage(),
            onSelect = { callbacks.onEditHudLanguageChange(it) },
        ))
        root.addView(spacer(10))
        root.addView(switchRow(
            title = context.getString(R.string.autoconnect_usb_title),
            subtitle = context.getString(R.string.autoconnect_usb_subtitle),
            checked = callbacks.editHudAutoConnectUsb(),
            onChange = { callbacks.onEditHudAutoConnectUsbChange(it) },
        ))
        root.addView(switchRow(
            title = context.getString(R.string.autoconnect_bt_title),
            subtitle = context.getString(R.string.autoconnect_bt_subtitle),
            checked = callbacks.editHudAutoConnectBt(),
            onChange = { callbacks.onEditHudAutoConnectBtChange(it) },
        ))
        root.addView(switchRow(
            title = context.getString(R.string.vibrate_on_connect_title),
            checked = callbacks.editHudVibrateOnConnect(),
            onChange = { callbacks.onEditHudVibrateOnConnectChange(it) },
        ))
    }

    // ---- Aba Diagnóstico ----

    private fun buildDiagnosticsTab(root: LinearLayout) {
        root.addView(switchRow(
            title = context.getString(R.string.diagnostics_enabled_title),
            checked = callbacks.editHudDiagnosticsEnabled(),
            onChange = { callbacks.onEditHudDiagnosticsEnabledChange(it) },
        ))
        root.addView(spacer(8))
        root.addView(smallButton(context.getString(R.string.diagnostics_row_title)) {
            callbacks.onEditHudOpenDiagnosticsReport()
            hide()
        })
    }

    // ---- Helpers de construção de UI ----

    private fun row(build: LinearLayout.() -> Unit): LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT,
        )
        build()
    }

    private fun label(text: String, bold: Boolean = false, sizeSp: Float = 13f): TextView = TextView(context).apply {
        this.text = text
        setTextColor(Color.WHITE)
        textSize = sizeSp
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

    private fun switchRow(
        title: String,
        subtitle: String? = null,
        checked: Boolean,
        onChange: (Boolean) -> Unit,
    ): LinearLayout = row {
        layoutParams = (layoutParams as LinearLayout.LayoutParams).apply { topMargin = dp(6) }
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            addView(label(title, sizeSp = 12.5f))
            if (subtitle != null) {
                addView(TextView(context).apply {
                    text = subtitle
                    setTextColor(Color.rgb(0x9A, 0x91, 0xA8))
                    textSize = 10f
                })
            }
        })
        addView(android.widget.Switch(context).apply {
            isChecked = checked
            setOnCheckedChangeListener { _, isChecked -> onChange(isChecked) }
        })
    }

    private fun chipRow(options: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit): LinearLayout =
        row {
            options.forEachIndexed { index, (value, text) ->
                addView(TextView(context).apply {
                    this.text = text
                    textSize = 11f
                    setPadding(dp(10), dp(5), dp(10), dp(5))
                    val on = value == selected
                    setTextColor(if (on) Color.WHITE else Color.rgb(0xB7, 0x94, 0xF6))
                    background = GradientDrawable().apply {
                        cornerRadius = dp(14).toFloat()
                        if (on) setColor(Color.rgb(0x7C, 0x3A, 0xED)) else {
                            setStroke(dp(1), Color.rgb(0x5B, 0x21, 0xB6))
                            setColor(Color.TRANSPARENT)
                        }
                    }
                    setOnClickListener { if (!on) onSelect(value) }
                    if (index > 0) (layoutParams as? LinearLayout.LayoutParams)?.marginStart = dp(6)
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                    ).apply { if (index > 0) marginStart = dp(6) }
                })
            }
        }

    private fun smallButton(text: String, onClick: () -> Unit): Button = Button(context).apply {
        this.text = text
        textSize = 11f
        setTextColor(Color.WHITE)
        setPadding(dp(4), dp(4), dp(4), dp(4))
        background = GradientDrawable().apply {
            setColor(Color.rgb(0x7C, 0x3A, 0xED))
            cornerRadius = dp(8).toFloat()
        }
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        setOnClickListener { onClick() }
    }

    private fun spacer(heightDp: Int = 10): View = View(context).apply {
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(heightDp))
    }

    private fun sliderRow(labelText: String, progressPercent: Int, onChange: (Int) -> Unit): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            )
            addView(label(labelText, sizeSp = 11f))
            addView(SeekBar(context).apply {
                max = 100
                progress = progressPercent.coerceIn(0, 100)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                        if (fromUser) onChange(progress)
                    }
                    override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                    override fun onStopTrackingTouch(seekBar: SeekBar?) {}
                })
            })
        }

    private fun dp(value: Int): Int =
        (value * context.resources.displayMetrics.density).roundToInt()

    companion object {
        private const val PANEL_WIDTH_DP = 300
    }
}
