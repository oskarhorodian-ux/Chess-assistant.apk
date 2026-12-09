package app.chessassistant.free

import android.app.Service
import android.content.Intent
import android.content.BroadcastReceiver
import android.content.IntentFilter
import android.os.Build
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Floating controls for offline chess training.
 *
 * The toggles deliberately do not launch BoardActivity. Screen capture,
 * board recognition and arrow rendering are separate components and are
 * not reported as active until those components are connected.
 */
class ChessOverlayService : Service() {
    private lateinit var windowManager: WindowManager
    private var panel: View? = null
    private var minimizedIcon: View? = null
    private lateinit var params: WindowManager.LayoutParams
    private var minimized = false
    private var autoEnabled = false
    private var hintsEnabled = false
    private var autoButton: Button? = null
    private var hintsButton: Button? = null
    private var modeStatus: TextView? = null
    private var sideStatus: TextView? = null
    private var boardStatus: TextView? = null
    private var receiverRegistered = false
    private val captureReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: android.content.Context?, intent: Intent?) {
            if (intent?.action != ScreenCaptureService.ACTION_FRAME_INFO) return
            boardStatus?.text = if (intent.getBooleanExtra("board_found", false)) {
                val square = intent.getIntExtra("board_square_size", 0)
                val confidence = intent.getFloatExtra("board_confidence", 0f)
                "Доска найдена: 8×8 · клетка ${square}px · точность ${(confidence * 100).toInt()}%"
            } else {
                "Доска не найдена. Открой игровое поле целиком."
            }
        }
    }
    private var playerSide: String? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        params = WindowManager.LayoutParams(
            dp(230),
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.END
            x = dp(12)
            y = dp(120)
        }
        showPanel()
        val filter = IntentFilter(ScreenCaptureService.ACTION_FRAME_INFO)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(captureReceiver, filter, RECEIVER_NOT_EXPORTED)
        else {
            @Suppress("DEPRECATION")
            registerReceiver(captureReceiver, filter)
        }
        receiverRegistered = true
    }

    private fun showPanel() {
        if (panel != null) return

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(10))
            background = roundedBackground(0xEE20242B.toInt(), 18)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "♟ Chess Assistant"
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(dp(4), dp(4), dp(8), dp(8))
        }
        val minimize = Button(this).apply {
            text = "−"
            textSize = 18f
            contentDescription = "Свернуть в круглую иконку"
            setOnClickListener { minimizePanel() }
        }
        val close = Button(this).apply {
            text = "×"
            textSize = 16f
            contentDescription = "Закрыть окно"
            setOnClickListener { stopSelf() }
        }
        header.addView(title, LinearLayout.LayoutParams(0, dp(42), 1f))
        header.addView(minimize, LinearLayout.LayoutParams(dp(42), dp(42)))
        header.addView(close, LinearLayout.LayoutParams(dp(42), dp(42)))
        container.addView(header)

        autoButton = Button(this).apply {
            setOnClickListener {
                autoEnabled = !autoEnabled
                updateToggleButtons()
            }
        }
        hintsButton = Button(this).apply {
            setOnClickListener {
                hintsEnabled = !hintsEnabled
                updateToggleButtons()
            }
        }
        container.addView(autoButton, LinearLayout.LayoutParams(dp(210), dp(48)))
        container.addView(hintsButton, LinearLayout.LayoutParams(dp(210), dp(48)))

        val sideTitle = TextView(this).apply {
            text = "За какую сторону играешь?"
            textSize = 12f
            setTextColor(Color.WHITE)
            setPadding(dp(4), dp(10), dp(4), dp(4))
        }
        container.addView(sideTitle)

        val sideButtons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }
        sideButtons.addView(Button(this).apply {
            text = "♔ Белые"
            setOnClickListener {
                playerSide = "WHITE"
                updateToggleButtons()
            }
        }, LinearLayout.LayoutParams(0, dp(44), 1f).apply {
            marginEnd = dp(4)
        })
        sideButtons.addView(Button(this).apply {
            text = "♚ Чёрные"
            setOnClickListener {
                playerSide = "BLACK"
                updateToggleButtons()
            }
        }, LinearLayout.LayoutParams(0, dp(44), 1f).apply {
            marginStart = dp(4)
        })
        container.addView(sideButtons)

        sideStatus = TextView(this).apply {
            textSize = 11f
            setTextColor(0xFF9CCBFF.toInt())
            setPadding(dp(4), dp(4), dp(4), dp(2))
        }
        container.addView(sideStatus)

        boardStatus = TextView(this).apply {
            text = "Доска: ожидаю разрешённый захват экрана."
            textSize = 11f
            setTextColor(0xFFB7D7F5.toInt())
            setPadding(dp(4), dp(3), dp(4), dp(2))
        }
        container.addView(boardStatus)

        modeStatus = TextView(this).apply {
            textSize = 12f
            setTextColor(0xFFFFD166.toInt())
            setPadding(dp(4), dp(8), dp(4), dp(2))
            text = "Офлайн-режим. Поиск границ доски работает; распознавание фигур ещё не подключено."
        }
        container.addView(modeStatus)
        updateToggleButtons()

        header.setOnTouchListener(DragListener())
        panel = container
        minimized = false
        params.width = dp(230)
        params.height = WindowManager.LayoutParams.WRAP_CONTENT
        windowManager.addView(container, params)
    }

    private fun updateToggleButtons() {
        autoButton?.apply {
            text = if (autoEnabled) "Автоходы · ВКЛ" else "Автоходы · ВЫКЛ"
            backgroundTintList = ColorStateList.valueOf(
                if (autoEnabled) Color.rgb(35, 145, 75) else Color.rgb(175, 45, 45)
            )
            setTextColor(Color.WHITE)
        }
        hintsButton?.apply {
            text = if (hintsEnabled) "Подсказки · ВКЛ" else "Подсказки · ВЫКЛ"
            backgroundTintList = ColorStateList.valueOf(
                if (hintsEnabled) Color.rgb(35, 145, 75) else Color.rgb(175, 45, 45)
            )
            setTextColor(Color.WHITE)
        }
        sideStatus?.text = when (playerSide) {
            "WHITE" -> "Твоя сторона: белые"
            "BLACK" -> "Твоя сторона: чёрные"
            else -> "Сторона не выбрана — выбери её перед анализом."
        }
        modeStatus?.text = when {
            playerSide == null && (autoEnabled || hintsEnabled) ->
                "Сначала выбери сторону: белые или чёрные. Распознавание позиции ещё не подключено."
            autoEnabled && hintsEnabled ->
                "Режимы включены для ${if (playerSide == "WHITE") "белых" else "чёрных"}. Анализ доски ещё не подключён."
            autoEnabled ->
                "Автоходы включены для ${if (playerSide == "WHITE") "белых" else "чёрных"}. Выполнение ходов в Checkmate! ещё не подключено."
            hintsEnabled ->
                "Подсказки включены для ${if (playerSide == "WHITE") "белых" else "чёрных"}. Распознавание доски ещё не подключено."
            else ->
                "Режимы выключены. Выбери сторону для следующей партии."
        }
    }

    private fun stopModes() {
        autoEnabled = false
        hintsEnabled = false
        updateToggleButtons()
    }

    private fun minimizePanel() {
        val current = panel ?: return
        windowManager.removeView(current)
        panel = null
        autoButton = null
        hintsButton = null
        modeStatus = null
        sideStatus = null

        val icon = TextView(this).apply {
            text = "♟"
            textSize = 29f
            gravity = Gravity.CENTER
            setTextColor(0xFFFFD166.toInt())
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(0xFF20242B.toInt())
                setStroke(dp(2), 0xFFFFD166.toInt())
            }
            contentDescription = "Развернуть Chess Assistant"
            setOnTouchListener(DragListener())
        }
        minimizedIcon = icon
        minimized = true
        params.width = dp(58)
        params.height = dp(58)
        windowManager.addView(icon, params)
    }

    private fun expandPanel() {
        val icon = minimizedIcon ?: return
        windowManager.removeView(icon)
        minimizedIcon = null
        minimized = false
        showPanel()
    }

    private fun roundedBackground(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private inner class DragListener : View.OnTouchListener {
        private var startX = 0
        private var startY = 0
        private var touchX = 0f
        private var touchY = 0f

        override fun onTouch(view: View, event: MotionEvent): Boolean {
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    return true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = startX - (event.rawX - touchX).toInt()
                    params.y = startY + (event.rawY - touchY).toInt()
                    val activeView = if (minimized) minimizedIcon else panel
                    activeView?.let { windowManager.updateViewLayout(it, params) }
                    return true
                }
                MotionEvent.ACTION_UP -> {
                    if (minimized && kotlin.math.abs(event.rawX - touchX) < dp(6) &&
                        kotlin.math.abs(event.rawY - touchY) < dp(6)) {
                        expandPanel()
                    }
                    return true
                }
            }
            return false
        }
    }

    override fun onDestroy() {
        stopModes()
        panel?.let { if (it.isAttachedToWindow) windowManager.removeView(it) }
        minimizedIcon?.let { if (it.isAttachedToWindow) windowManager.removeView(it) }
        panel = null
        minimizedIcon = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
