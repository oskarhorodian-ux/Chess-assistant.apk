package app.chessassistant.free

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.util.DisplayMetrics
import android.view.WindowManager

/** User-consented screen capture foundation; chess recognition is a separate stage. */
class ScreenCaptureService : Service() {
    private var projection: MediaProjection? = null
    private var reader: ImageReader? = null
    private var thread: HandlerThread? = null
    private var virtualDisplay: android.hardware.display.VirtualDisplay? = null
    private var lastDetectionAt = 0L
    private var stopping = false

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopCapture()
            stopSelf()
            return START_NOT_STICKY
        }
        val resultCode = intent?.getIntExtra(EXTRA_RESULT_CODE, 0) ?: 0
        val data = if (Build.VERSION.SDK_INT >= 33) intent?.getParcelableExtra(EXTRA_DATA, Intent::class.java)
        else { @Suppress("DEPRECATION") intent?.getParcelableExtra(EXTRA_DATA) }
        if (resultCode == 0 || data == null) { stopSelf(); return START_NOT_STICKY }

        createNotificationChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
        try {
            val manager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
            projection = manager.getMediaProjection(resultCode, data)
            projection?.registerCallback(object : MediaProjection.Callback() {
                override fun onStop() { stopCapture(); stopSelf() }
            }, Handler(mainLooper))

            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            (getSystemService(WINDOW_SERVICE) as WindowManager).defaultDisplay.getRealMetrics(metrics)
            val width = metrics.widthPixels.coerceAtLeast(1)
            val height = metrics.heightPixels.coerceAtLeast(1)
            thread = HandlerThread("ChessScreenCapture").apply { start() }
            reader = ImageReader.newInstance(width, height, PixelFormat.RGBA_8888, 2)
            reader?.setOnImageAvailableListener({ source ->
                source.acquireLatestImage()?.use { frame ->
                    val now = android.os.SystemClock.elapsedRealtime()
                    if (now - lastDetectionAt >= 900L) {
                        lastDetectionAt = now
                        try {
                            val plane = frame.planes[0]
                            val buffer = plane.buffer
                            val pixelStride = plane.pixelStride
                            val rowStride = plane.rowStride
                            val paddedWidth = frame.width + (rowStride - pixelStride * frame.width) / pixelStride
                            val raw = Bitmap.createBitmap(paddedWidth, frame.height, Bitmap.Config.ARGB_8888)
                            raw.copyPixelsFromBuffer(buffer)
                            val bitmap = Bitmap.createBitmap(raw, 0, 0, frame.width, frame.height)
                            if (bitmap !== raw) raw.recycle()
                            val board = ChessBoardDetector.detect(bitmap)
                            bitmap.recycle()
                            val status = Intent(ACTION_FRAME_INFO).setPackage(packageName)
                                .putExtra("frame_width", frame.width).putExtra("frame_height", frame.height)
                                .putExtra("board_found", board != null)
                            if (board != null) {
                                status.putExtra("board_left", board.left).putExtra("board_top", board.top)
                                    .putExtra("board_square_size", board.squareSize)
                                    .putExtra("board_confidence", board.confidence)
                            }
                            sendBroadcast(status)
                        } catch (e: Exception) {
                            sendBroadcast(Intent(ACTION_FRAME_INFO).setPackage(packageName)
                                .putExtra("frame_width", frame.width).putExtra("frame_height", frame.height)
                                .putExtra("board_found", false)
                                .putExtra("detection_error", e.message ?: "Не удалось обработать кадр"))
                        }
                    }
                }
            }, Handler(thread!!.looper))
            virtualDisplay = projection?.createVirtualDisplay(
                "ChessAssistantCapture", width, height, metrics.densityDpi,
                android.hardware.display.DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                reader?.surface, null, Handler(thread!!.looper)
            )
            sendBroadcast(Intent(ACTION_CAPTURE_STATUS).setPackage(packageName).putExtra("active", true))
        } catch (e: Exception) {
            sendBroadcast(Intent(ACTION_CAPTURE_STATUS).setPackage(packageName)
                .putExtra("active", false).putExtra("error", e.message ?: "Capture failed"))
            stopCapture()
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun buildNotification(): Notification {
        val b = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, CHANNEL_ID)
        else { @Suppress("DEPRECATION") Notification.Builder(this) }
        return b.setContentTitle("Chess Assistant")
            .setContentText("Захват экрана активен по твоему разрешению")
            .setSmallIcon(android.R.drawable.ic_menu_camera).setOngoing(true).build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            getSystemService(NotificationManager::class.java).createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Захват экрана", NotificationManager.IMPORTANCE_LOW))
        }
    }

    private fun stopCapture() {
        if (stopping) return
        stopping = true
        virtualDisplay?.release()
        virtualDisplay = null
        reader?.close()
        reader = null
        val activeProjection = projection
        projection = null
        activeProjection?.stop()
        thread?.quitSafely()
        thread = null
        sendBroadcast(Intent(ACTION_CAPTURE_STATUS).setPackage(packageName).putExtra("active", false))
        stopping = false
    }

    override fun onDestroy() { stopCapture(); super.onDestroy() }
    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "app.chessassistant.free.CAPTURE_START"
        const val ACTION_STOP = "app.chessassistant.free.CAPTURE_STOP"
        const val ACTION_CAPTURE_STATUS = "app.chessassistant.free.CAPTURE_STATUS"
        const val ACTION_FRAME_INFO = "app.chessassistant.free.FRAME_INFO"
        const val EXTRA_RESULT_CODE = "projection_result_code"
        const val EXTRA_DATA = "projection_data"
        private const val CHANNEL_ID = "chess_screen_capture"
        private const val NOTIFICATION_ID = 7321
    }
}