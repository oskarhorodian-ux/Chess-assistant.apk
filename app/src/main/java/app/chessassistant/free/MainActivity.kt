package app.chessassistant.free

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(28, 32, 28, 32)
        }

        val title = TextView(this).apply {
            text = "Chess Assistant Free"
            textSize = 26f
            gravity = Gravity.CENTER
        }

        status = TextView(this).apply {
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 24)
        }

        val overlayButton = Button(this).apply {
            text = "Настройки плавающего окна"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                } else {
                    status.text = "Разрешение уже выдано. Плавающая панель появится в одном из следующих этапов."
                }
            }
        }

        layout.addView(title)
        layout.addView(status)
        layout.addView(overlayButton)
        setContentView(layout)
        refreshStatus()
    }

    override fun onResume() {
        super.onResume()
        if (::status.isInitialized) refreshStatus()
    }

    private fun refreshStatus() {
        status.text = if (Settings.canDrawOverlays(this)) {
            "Разрешение на отображение поверх окон выдано. Сейчас доступен только экран-заготовка."
        } else {
            "Пока это ранняя версия. Разрешение на плавающее окно можно выдать позже; приложение не будет включать его без вашего согласия."
        }
    }
}
