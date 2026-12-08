package app.chessassistant.free

import android.content.Context
import android.os.Handler
import android.os.Looper
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.util.concurrent.Executors

data class StockfishResult(
    val bestMove: String,
    val evaluation: String,
    val depth: Int
)

/**
 * Small, demand-started UCI wrapper for the official Stockfish 19 Android ARM64 build.
 * It uses one engine thread, a 32 MB hash and a bounded search time.
 */
class StockfishEngine(private val context: Context) {
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())
    @Volatile private var closed = false
    private var process: Process? = null
    private var input: BufferedWriter? = null
    private var output: BufferedReader? = null

    fun analyze(
        fen: String,
        moveTimeMs: Int,
        onResult: (StockfishResult) -> Unit,
        onError: (String) -> Unit
    ) {
        executor.execute {
            try {
                check(!closed) { "Движок остановлен." }
                startIfNeeded()
                send("position fen $fen")
                send("go movetime ${moveTimeMs.coerceIn(300, 1800)}")

                var evaluation = "оценка недоступна"
                var depth = 0
                var bestMove: String? = null
                while (!closed) {
                    val line = output?.readLine() ?: throw IllegalStateException("Процесс Stockfish завершился.")
                    if (line.startsWith("info ")) {
                        Regex("""\bdepth (\d+)""").find(line)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let {
                            depth = it
                        }
                        Regex("""\bscore cp (-?\d+)""").find(line)?.groupValues?.getOrNull(1)?.toIntOrNull()?.let {
                            evaluation = String.format(java.util.Locale.US, "%+.2f", it / 100.0)
                        }
                        Regex("""\bscore mate (-?\d+)""").find(line)?.groupValues?.getOrNull(1)?.let {
                            evaluation = "мат через $it"
                        }
                    }
                    if (line.startsWith("bestmove ")) {
                        bestMove = line.split(Regex("\\s+")).getOrNull(1)
                        break
                    }
                }
                val resultMove = bestMove?.takeIf { it != "(none)" && it != "0000" }
                    ?: throw IllegalStateException("Для этой позиции ход не найден.")
                if (!closed) mainHandler.post {
                    if (!closed) onResult(StockfishResult(resultMove, evaluation, depth))
                }
            } catch (error: Exception) {
                if (!closed) mainHandler.post { if (!closed) onError(error.message ?: "Неизвестная ошибка") }
            }
        }
    }

    private fun startIfNeeded() {
        if (process?.isAlive == true) return

        val engineDirectory = File(context.filesDir, "stockfish").apply { mkdirs() }
        val engineFile = File(engineDirectory, "stockfish")
        val networkFile = File(engineDirectory, "nn-1a298aa575a0.nnue")
        copyAssetIfMissing("stockfish/stockfish", engineFile)
        copyAssetIfMissing("stockfish/nn-1a298aa575a0.nnue", networkFile)

        check(engineFile.setExecutable(true) || engineFile.canExecute()) {
            "Не удалось подготовить исполняемый файл Stockfish."
        }

        val started = ProcessBuilder(engineFile.absolutePath)
            .directory(engineDirectory)
            .redirectErrorStream(true)
            .start()
        process = started
        output = BufferedReader(InputStreamReader(started.inputStream))
        input = BufferedWriter(OutputStreamWriter(started.outputStream))

        send("uci")
        readUntil("uciok")
        send("setoption name Threads value 1")
        send("setoption name Hash value 32")
        send("isready")
        readUntil("readyok")
    }

    private fun copyAssetIfMissing(assetName: String, destination: File) {
        if (destination.exists() && destination.length() > 0L) return
        context.assets.open(assetName).use { source ->
            destination.outputStream().use { target -> source.copyTo(target) }
        }
    }

    private fun send(command: String) {
        val writer = input ?: throw IllegalStateException("Канал Stockfish не готов.")
        writer.write(command)
        writer.newLine()
        writer.flush()
    }

    private fun readUntil(expected: String) {
        while (!closed) {
            val line = output?.readLine() ?: throw IllegalStateException("Stockfish не ответил на $expected.")
            if (line.trim() == expected) return
        }
        throw IllegalStateException("Движок остановлен.")
    }

    fun close() {
        closed = true
        try {
            input?.apply {
                write("quit")
                newLine()
                flush()
                close()
            }
        } catch (_: Exception) { }
        try { output?.close() } catch (_: Exception) { }
        process?.destroy()
        process = null
        executor.shutdownNow()
    }
}
