package com.mobilador.ff.overlay

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import com.mobilador.ff.R
import com.mobilador.ff.domain.model.SensitivitySettings
import com.mobilador.ff.domain.model.SessionState
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Bolha flutuante arrastável + painel rápido em jogo (Seção "botão flutuante").
 *
 * Duas janelas de overlay SEPARADAS da [HudOverlay] (que é só visual e não-touchable):
 * - [bubbleView]: um pequeno círculo arrastável (TYPE_ACCESSIBILITY_OVERLAY, do
 *   tamanho da própria bolha) — só ELA é tocável; o resto da tela continua livre
 *   para o jogo.
 * - [panelView]: o painel expandido (sensibilidade, HUD, sessão), também tocável,
 *   mostrado só enquanto o usuário o mantém aberto.
 *
 * Nenhuma das duas janelas rouba foco (`FLAG_NOT_FOCUSABLE`), então teclado e
 * mouse continuam sendo processados normalmente pelo serviço de acessibilidade.
 */
class QuickPanelOverlay(
    private val context: Context,
    private val callbacks: Callbacks,
) {
    interface Callbacks {
        fun quickPanelSessionState(): SessionState
        fun quickPanelSensitivity(): SensitivitySettings
        fun onQuickPanelHorizontalChange(value: Float)
        fun onQuickPanelVerticalChange(value: Float)
        /** Abre o painel flutuante de Configurações (mira, HUD, geral, diagnóstico). */
        fun onQuickPanelOpenSettings()
        fun onQuickPanelPositionChanged(xFraction: Float, yFraction: Float)
    }

    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var bubbleView: View? = null
    private var bubbleParams: WindowManager.LayoutParams? = null
    private var panelView: View? = null
    private var panelParams: WindowManager.LayoutParams? = null

    private var initialXFraction = 0.92f
    private var initialYFraction = 0.15f

    val isShowing: Boolean get() = bubbleView != null

    fun setInitialPosition(xFraction: Float, yFraction: Float) {
        initialXFraction = xFraction
        initialYFraction = yFraction
    }

    // ================================================================== Bolha

    fun show() {
        if (bubbleView != null) return
        val metrics = context.resources.displayMetrics
        val sizePx = dp(BUBBLE_SIZE_DP)

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            android.graphics.PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (initialXFraction * metrics.widthPixels - sizePx / 2f).roundToInt().coerceAtLeast(0)
            y = (initialYFraction * metrics.heightPixels - sizePx / 2f).roundToInt().coerceAtLeast(0)
        }

        val view = buildBubbleView()
        bubbleView = view
        bubbleParams = params
        runCatching { windowManager.addView(view, params) }
    }

    fun hide() {
        hidePanel()
        bubbleView?.let { runCatching { windowManager.removeView(it) } }
        bubbleView = null
        bubbleParams = null
    }

    /** Atualiza a cor da bolha para refletir o estado da sessão (chamado pelo serviço). */
    fun refresh() {
        (bubbleView?.background as? GradientDrawable)?.setColor(bubbleColorFor(callbacks.quickPanelSessionState()))
        rebuildPanelContentIfVisible()
    }

    private fun buildBubbleView(): View {
        // FrameLayout: o fundo oval colorido indica o estado da sessão (verde/
        // laranja/vermelho/roxo), e por cima mostra a logo do app (MobiX),
        // menor que a bolha para o anel colorido do estado continuar visível.
        val view = FrameLayout(context)
        view.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(bubbleColorFor(callbacks.quickPanelSessionState()))
            setStroke(dp(2), Color.argb(180, 255, 255, 255))
        }

        val logoSizePx = dp(BUBBLE_SIZE_DP - 16)
        val logo = ImageView(context).apply {
            setImageResource(R.drawable.app_logo)
            scaleType = ImageView.ScaleType.CENTER_CROP
            clipToOutline = true
            outlineProvider = object : android.view.ViewOutlineProvider() {
                override fun getOutline(v: View, outline: android.graphics.Outline) {
                    outline.setOval(0, 0, v.width, v.height)
                }
            }
        }
        view.addView(
            logo,
            FrameLayout.LayoutParams(logoSizePx, logoSizePx, Gravity.CENTER),
        )

        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0
        var dragged = false

        view.setOnTouchListener { v, event ->
            val params = bubbleParams ?: return@setOnTouchListener false
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = params.x
                    startY = params.y
                    dragged = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (abs(dx) > DRAG_SLOP_PX || abs(dy) > DRAG_SLOP_PX) dragged = true
                    if (dragged) {
                        params.x = (startX + dx).roundToInt()
                        params.y = (startY + dy).roundToInt()
                        runCatching { windowManager.updateViewLayout(v, params) }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (dragged) {
                        persistBubblePosition(params)
                    } else {
                        togglePanel()
                    }
                    true
                }
                else -> false
            }
        }
        return view
    }

    private fun persistBubblePosition(params: WindowManager.LayoutParams) {
        val metrics = context.resources.displayMetrics
        val sizePx = dp(BUBBLE_SIZE_DP)
        val xFraction = ((params.x + sizePx / 2f) / metrics.widthPixels).coerceIn(0f, 1f)
        val yFraction = ((params.y + sizePx / 2f) / metrics.heightPixels).coerceIn(0f, 1f)
        // Mantém em memória para a próxima vez que a bolha for exibida nesta
        // mesma instância do serviço (ex.: sessão parada e iniciada de novo),
        // além de persistir em disco via callback para sobreviver a reinícios.
        initialXFraction = xFraction
        initialYFraction = yFraction
        callbacks.onQuickPanelPositionChanged(xFraction, yFraction)
    }

    private fun bubbleColorFor(state: SessionState): Int = when (state) {
        SessionState.ACTIVE -> Color.rgb(0x2E, 0x9E, 0x5B)
        SessionState.PAUSED -> Color.rgb(0xFF, 0xA0, 0x00)
        SessionState.ERROR -> Color.rgb(0xD3, 0x2F, 0x2F)
        else -> Color.rgb(0x7C, 0x3A, 0xED)
    }

    // ================================================================== Painel

    private fun togglePanel() {
        if (panelView != null) hidePanel() else showPanel()
    }

    private fun showPanel() {
        if (panelView != null) return
        val bParams = bubbleParams ?: return

        val params = WindowManager.LayoutParams(
            dp(PANEL_WIDTH_DP),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            android.graphics.PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = (bParams.x - dp(PANEL_WIDTH_DP) + dp(BUBBLE_SIZE_DP)).coerceAtLeast(0)
            y = bParams.y + dp(BUBBLE_SIZE_DP) + dp(8)
        }

        val view = buildPanelView()
        panelView = view
        panelParams = params
        runCatching { windowManager.addView(view, params) }
    }

    private fun hidePanel() {
        panelView?.let { runCatching { windowManager.removeView(it) } }
        panelView = null
        panelParams = null
    }

    private fun rebuildPanelContentIfVisible() {
        if (panelView == null) return
        hidePanel()
        showPanel()
    }

    private fun buildPanelView(): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = GradientDrawable().apply {
                setColor(Color.argb(238, 28, 27, 31))
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.argb(60, 255, 255, 255))
            }
        }

        // ---- Cabeçalho ----
        root.addView(row {
            addView(label(context.getString(R.string.app_name), bold = true, sizeSp = 15f).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(Button(context).apply {
                text = "×"
                textSize = 16f
                setTextColor(Color.WHITE)
                background = null
                setPadding(dp(8), 0, dp(8), 0)
                setOnClickListener { hidePanel() }
            })
        })

        // ---- Sensibilidade (só os sliders — sem presets) ----
        root.addView(spacer())
        root.addView(label(context.getString(R.string.aim_section_title), bold = true))

        val sensitivity = callbacks.quickPanelSensitivity()
        root.addView(sliderRow(
            labelText = context.getString(R.string.label_horizontal),
            progressPercent = percentFromSensitivity(sensitivity.horizontal),
            onChange = { percent -> callbacks.onQuickPanelHorizontalChange(sensitivityFromPercent(percent)) },
        ))
        root.addView(sliderRow(
            labelText = context.getString(R.string.label_vertical),
            progressPercent = percentFromSensitivity(sensitivity.vertical),
            onChange = { percent -> callbacks.onQuickPanelVerticalChange(sensitivityFromPercent(percent)) },
        ))
        // ---- HUD ----
        // Mapeamento, FPS, mostrar HUD, opacidade e "Suspender mira" viraram
        // uma única tela (Configurações → Overlay/HUD) em vez de switches soltos aqui.
        root.addView(spacer())
        root.addView(smallButton(context.getString(R.string.settings_action)) {
            callbacks.onQuickPanelOpenSettings()
            hidePanel()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        })

        return root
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

    private fun smallButton(text: String, onClick: () -> Unit): Button = Button(context).apply {
        this.text = text
        textSize = 11f
        setTextColor(Color.WHITE)
        setPadding(dp(4), dp(4), dp(4), dp(4))
        background = GradientDrawable().apply {
            setColor(Color.rgb(0x7C, 0x3A, 0xED))
            cornerRadius = dp(8).toFloat()
        }
        setOnClickListener { onClick() }
    }

    private fun spacer(): View = View(context).apply {
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(10))
    }

    private fun sliderRow(labelText: String, progressPercent: Int, onChange: (Int) -> Unit): LinearLayout =
        LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT,
            ).apply { topMargin = dp(4) }
            addView(label(labelText))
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

    private fun percentFromSensitivity(value: Float): Int =
        (((value - com.mobilador.ff.domain.engine.SensitivityManager.MIN_VALUE) /
            (com.mobilador.ff.domain.engine.SensitivityManager.MAX_VALUE - com.mobilador.ff.domain.engine.SensitivityManager.MIN_VALUE)) * 100)
            .roundToInt().coerceIn(0, 100)

    private fun sensitivityFromPercent(percent: Int): Float {
        val min = com.mobilador.ff.domain.engine.SensitivityManager.MIN_VALUE
        val max = com.mobilador.ff.domain.engine.SensitivityManager.MAX_VALUE
        return min + (max - min) * (percent / 100f)
    }

    private fun dp(value: Int): Int =
        (value * context.resources.displayMetrics.density).roundToInt()

    companion object {
        private const val BUBBLE_SIZE_DP = 56
        private const val PANEL_WIDTH_DP = 240
        private const val DRAG_SLOP_PX = 12
    }
}
