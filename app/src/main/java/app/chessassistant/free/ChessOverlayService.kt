package app.chessassistant.free

import android.app.Service
import android.content.Intent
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
import android.widget.Toast

class ChessOverlayService : Service() {
    private lateinit var windowManager: WindowManager
    private var panel: View? = null
    private var minimizedIcon: View? = null
    private lateinit var params: WindowManager.LayoutParams
    private var minimized = false

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        params = WindowManager.LayoutParams(
            dp(210),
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
            setTextColor(0xFFFFFFFF.toInt())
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

        val autoMoves = Button(this).apply {
            text = "Автоходы"
            setOnClickListener {
                Toast.makeText(
                    this@ChessOverlayService,
                    "Автоходы пока не подключены. Они будут работать только в офлайн-режиме.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
        val hints = Button(this).apply {
            text = "Подсказки"
            setOnClickListener {
                Toast.makeText(
                    this@ChessOverlayService,
                    "Подсказки Stockfish ещё не подключены.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
        container.addView(autoMoves, LinearLayout.LayoutParams(dp(190), dp(48)))
        container.addView(hints, LinearLayout.LayoutParams(dp(190), dp(48)))

        header.setOnTouchListener(DragListener())
        panel = container
        minimized = false
        params.width = dp(210)
        params.height = WindowManager.LayoutParams.WRAP_CONTENT
        windowManager.addView(container, params)
    }

    private fun minimizePanel() {
        val current = panel ?: return
        windowManager.removeView(current)
        panel = null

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
            setOnClickListener { expandPanel() }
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
