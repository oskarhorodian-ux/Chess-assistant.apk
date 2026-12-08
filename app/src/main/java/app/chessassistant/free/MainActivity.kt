package app.chessassistant.free

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        showLauncher()
    }

    override fun onResume() {
        super.onResume()
        // The permission status is refreshed when the user returns from Android settings.
    }

    private fun showLauncher() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(28), dp(22), dp(22))
        }
        root.addView(TextView(this).apply {
            text = "Chess Assistant Free"
            textSize = 25f
        })
        root.addView(TextView(this).apply {
            text = "Плавающая панель для офлайн-тренировок. Подсказки должны рисовать стрелки поверх текущей доски; автоходы используют только тот же лучший ход Stockfish."
            textSize = 16f
            setPadding(0, dp(14), 0, dp(20))
        })
        root.addView(Button(this).apply {
            text = "Разрешить плавающее окно"
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@MainActivity)) {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                    startActivity(intent)
                } else {
                    startOverlay()
                }
            }
        })
        root.addView(Button(this).apply {
            text = "Открыть плавающую панель"
            setOnClickListener {
                if (Settings.canDrawOverlays(this@MainActivity)) startOverlay()
                else Toast.makeText(
                    this@MainActivity,
                    "Сначала разреши отображение поверх других окон.",
                    Toast.LENGTH_LONG
                ).show()
            }
        })
        root.addView(TextView(this).apply {
            text = "Важно: сейчас готовы плавающая панель и переключатели. Захват экрана, распознавание фигур, стрелки поверх доски и выполнение хода ещё не подключены. Функции предназначены только для офлайн-тренировки и личного анализа."
            textSize = 13f
            setPadding(0, dp(20), 0, 0)
        })
        setContentView(root)
    }

    private fun startOverlay() {
        startService(Intent(this, ChessOverlayService::class.java))
        Toast.makeText(this, "Плавающая панель запущена.", Toast.LENGTH_SHORT).show()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
