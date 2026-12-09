package app.chessassistant.free

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.media.projection.MediaProjectionManager
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private val captureRequestCode = 7401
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
        root.addView(Button(this).apply {
            text = "Разрешить захват экрана"
            setOnClickListener {
                val manager = getSystemService(MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
                startActivityForResult(manager.createScreenCaptureIntent(), captureRequestCode)
            }
        })
        root.addView(TextView(this).apply {
            text = "Сейчас подключена основа захвата экрана с отдельным разрешением Android. Распознавание фигур, определение стороны, стрелки и автоматическое выполнение ходов ещё не реализованы."
            textSize = 13f
            setPadding(0, dp(20), 0, 0)
        })
        setContentView(root)
    }

    private fun startOverlay() {
        startService(Intent(this, ChessOverlayService::class.java))
        Toast.makeText(this, "Плавающая панель запущена.", Toast.LENGTH_SHORT).show()
    }

    @Deprecated("Activity result API kept compatible with the existing minimal project")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == captureRequestCode && resultCode == RESULT_OK && data != null) {
            val service = Intent(this, ScreenCaptureService::class.java)
                .putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode)
                .putExtra(ScreenCaptureService.EXTRA_DATA, data)
            if (android.os.Build.VERSION.SDK_INT >= 26) startForegroundService(service)
            else startService(service)
            Toast.makeText(this, "Разрешение получено: захват экрана запускается.", Toast.LENGTH_LONG).show()
        } else if (requestCode == captureRequestCode) {
            Toast.makeText(this, "Захват экрана не разрешён.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
