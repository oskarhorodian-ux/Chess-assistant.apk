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
        val status = TextView(this).apply {
            text = "Начальная версия проекта готова. Следующий этап — шахматная доска и подключение Stockfish 19."
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, 24, 0, 24)
        }
        val overlayButton = Button(this).apply {
            text = "Разрешение на плавающее окно"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                } else {
                    status.text = "Разрешение на плавающее окно уже выдано."
                }
            }
        }

        layout.addView(title)
        layout.addView(status)
        layout.addView(overlayButton)
        setContentView(layout)
    }
}
