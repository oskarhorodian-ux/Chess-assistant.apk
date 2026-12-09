package app.chessassistant.free

import android.graphics.Bitmap
import kotlin.math.sqrt

data class DetectedBoard(val left: Int, val top: Int, val squareSize: Int, val confidence: Float)

/** Detects the 8x8 tan/brown board geometry only; it does not classify pieces. */
object ChessBoardDetector {
    private val light = intArrayOf(239, 217, 183)
    private val dark = intArrayOf(180, 136, 102)

    fun detect(source: Bitmap): DetectedBoard? {
        val scale = 0.5f
        val image = Bitmap.createScaledBitmap(source, (source.width * scale).toInt().coerceAtLeast(1),
            (source.height * scale).toInt().coerceAtLeast(1), true)
        try {
            val w = image.width
            val h = image.height
            val base = w / 8
            if (base < 24 || h < base * 8) return null
            var best: DetectedBoard? = null
            var bestScore = 0f
            val minSize = (base * 0.88f).toInt().coerceAtLeast(24)
            val maxSize = (base * 1.02f).toInt().coerceAtMost(h / 8)
            val maxLeft = (w * 0.08f).toInt()
            for (size in minSize..maxSize) {
                val maxX = minOf(maxLeft, w - size * 8)
                for (left in 0..maxX step 2) {
                    for (top in 0..(h - size * 8) step 3) {
                        val score = scoreGrid(image, left, top, size)
                        if (score > bestScore) {
                            bestScore = score
                            best = DetectedBoard((left / scale).toInt(), (top / scale).toInt(),
                                (size / scale).toInt(), score)
                        }
                    }
                }
            }
            return best?.takeIf { it.confidence >= 0.68f }
        } finally {
            image.recycle()
        }
    }

    private fun scoreGrid(bitmap: Bitmap, left: Int, top: Int, size: Int): Float {
        var correct = 0
        var total = 0
        val offsets = intArrayOf((size * 0.22f).toInt(), (size * 0.78f).toInt())
        for (row in 0 until 8) for (col in 0 until 8) {
            val expectedLight = (row + col) % 2 == 0
            val target = if (expectedLight) light else dark
            for (dy in offsets) for (dx in offsets) {
                val pixel = bitmap.getPixel(left + col * size + dx, top + row * size + dy)
                val r = (pixel shr 16) and 255
                val g = (pixel shr 8) and 255
                val b = pixel and 255
                val dl = colorDistance(r, g, b, light)
                val dd = colorDistance(r, g, b, dark)
                val expected = if (expectedLight) dl else dd
                val other = if (expectedLight) dd else dl
                if (expected < 62 && expected + 8 < other) correct++
                total++
            }
        }
        return correct.toFloat() / total
    }

    private fun colorDistance(r: Int, g: Int, b: Int, c: IntArray): Float {
        val dr = r - c[0]
        val dg = g - c[1]
        val db = b - c[2]
        return sqrt((dr * dr + dg * dg + db * db).toFloat())
    }
}
