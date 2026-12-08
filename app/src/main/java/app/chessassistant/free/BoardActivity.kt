package app.chessassistant.free

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.github.bhlangonijr.chesslib.Board
import com.github.bhlangonijr.chesslib.Piece
import com.github.bhlangonijr.chesslib.Side
import com.github.bhlangonijr.chesslib.Square
import com.github.bhlangonijr.chesslib.move.Move

class BoardActivity : Activity() {
    companion object {
        const val EXTRA_MODE = "board_mode"
    }

    private val chessBoard = Board()
    private var selected: Square? = null
    private var moveCount = 0
    private var hintMove: Move? = null
    private lateinit var boardGrid: GridLayout
    private lateinit var status: TextView
    private lateinit var modeInfo: TextView
    private lateinit var engineStatus: TextView
    private lateinit var hintButton: Button
    private lateinit var autoButton: Button
    private val squareButtons = mutableMapOf<Square, Button>()
    private var stockfish: StockfishEngine? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val mode = intent.getStringExtra(EXTRA_MODE) ?: "hints"
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setBackgroundColor(Color.rgb(25, 29, 36))
        }

        root.addView(TextView(this).apply {
            text = "♟ Офлайн-тренировка"
            textSize = 23f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
        }, LinearLayout.LayoutParams(-1, dp(52)))

        modeInfo = TextView(this).apply {
            text = if (mode == "auto") {
                "Автоходы: Stockfish 19 выполнит один лучший ход на этой офлайн-доске по нажатию."
            } else {
                "Подсказки: Stockfish 19 рассчитает лучший ход для текущей офлайн-позиции."
            }
            textSize = 14f
            setTextColor(Color.LTGRAY)
            setPadding(dp(4), dp(8), dp(4), dp(8))
        }
        root.addView(modeInfo)

        status = TextView(this).apply {
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, dp(8))
        }
        root.addView(status)

        boardGrid = GridLayout(this).apply {
            rowCount = 8
            columnCount = 8
            useDefaultMargins = false
        }
        root.addView(boardGrid, LinearLayout.LayoutParams(-1, 0, 1f).apply {
            gravity = Gravity.CENTER
        })

        engineStatus = TextView(this).apply {
            text = "Stockfish 19 готов к запуску. Анализ запускается только по нажатию."
            textSize = 13f
            setTextColor(0xFFFFD166.toInt())
            setPadding(dp(4), dp(8), dp(4), dp(8))
        }
        root.addView(engineStatus)

        val engineControls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        hintButton = Button(this).apply {
            text = "Подсказка"
            textSize = 12f
            setOnClickListener { runEngine(applyMove = false) }
        }
        autoButton = Button(this).apply {
            text = "Автоход"
            textSize = 12f
            setOnClickListener { runEngine(applyMove = true) }
        }
        engineControls.addView(hintButton, LinearLayout.LayoutParams(0, dp(48), 1f))
        engineControls.addView(autoButton, LinearLayout.LayoutParams(0, dp(48), 1f))
        root.addView(engineControls)

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        controls.addView(Button(this).apply {
            text = "Отменить"
            setOnClickListener {
                if (moveCount > 0) {
                    chessBoard.undoMove()
                    moveCount--
                    selected = null
                    hintMove = null
                    refreshBoard()
                }
            }
        }, LinearLayout.LayoutParams(0, dp(48), 1f))
        controls.addView(Button(this).apply {
            text = "Сначала"
            setOnClickListener {
                chessBoard.loadFromFen(Board().fen)
                moveCount = 0
                selected = null
                hintMove = null
                engineStatus.text = "Позиция сброшена. Stockfish запустится по запросу."
                refreshBoard()
            }
        }, LinearLayout.LayoutParams(0, dp(48), 1f))
        root.addView(controls)

        root.addView(Button(this).apply {
            text = "Закрыть доску"
            setOnClickListener { finish() }
        })

        setContentView(root)
        buildSquares()
        refreshBoard()
    }

    private fun buildSquares() {
        boardGrid.removeAllViews()
        squareButtons.clear()
        for (row in 0 until 8) {
            for (col in 0 until 8) {
                val square = Square.valueOf("${('a'.code + col).toChar()}${8 - row}".uppercase())
                val button = Button(this).apply {
                    isAllCaps = false
                    textSize = 27f
                    setPadding(0, 0, 0, 0)
                    minWidth = 0
                    minimumWidth = 0
                    minHeight = 0
                    minimumHeight = 0
                    setOnClickListener { onSquareTap(square) }
                }
                val params = GridLayout.LayoutParams(
                    GridLayout.spec(row, 1f),
                    GridLayout.spec(col, 1f)
                ).apply {
                    width = 0
                    height = 0
                    setMargins(dp(1), dp(1), dp(1), dp(1))
                }
                boardGrid.addView(button, params)
                squareButtons[square] = button
            }
        }
    }

    private fun onSquareTap(square: Square) {
        val current = selected
        if (current == null) {
            if (chessBoard.getPiece(square) != Piece.NONE &&
                chessBoard.getPiece(square).pieceSide == chessBoard.sideToMove) {
                selected = square
            }
            refreshBoard()
            return
        }

        if (current == square) {
            selected = null
            refreshBoard()
            return
        }

        val move = chessBoard.legalMoves().firstOrNull {
            it.from == current && it.to == square
        }
        if (move != null) {
            val chosenMove = chessBoard.legalMoves().firstOrNull {
                it.from == current && it.to == square &&
                    (it.promotion == Piece.WHITE_QUEEN || it.promotion == Piece.BLACK_QUEEN)
            } ?: move
            if (chessBoard.doMove(chosenMove)) moveCount++
            selected = null
            hintMove = null
            refreshBoard()
            return
        }

        if (chessBoard.getPiece(square) != Piece.NONE &&
            chessBoard.getPiece(square).pieceSide == chessBoard.sideToMove) {
            selected = square
        } else {
            selected = null
        }
        refreshBoard()
    }

    private fun runEngine(applyMove: Boolean) {
        if (chessBoard.isMated || chessBoard.isStaleMate) {
            engineStatus.text = "Партия уже завершена."
            return
        }
        val requestedFen = chessBoard.fen
        hintButton.isEnabled = false
        autoButton.isEnabled = false
        engineStatus.text = "Stockfish 19 анализирует позицию…"
        val engine = stockfish ?: StockfishEngine(this).also { stockfish = it }
        engine.analyze(
            fen = requestedFen,
            moveTimeMs = 900,
            onResult = { result ->
                hintButton.isEnabled = true
                autoButton.isEnabled = true
                if (isFinishing || isDestroyed) return@analyze
                if (chessBoard.fen != requestedFen) {
                    engineStatus.text = "Позиция изменилась — запусти анализ ещё раз."
                    return@analyze
                }
                val move = chessBoard.legalMoves().firstOrNull {
                    it.toString().equals(result.bestMove, ignoreCase = true)
                }
                if (move == null) {
                    engineStatus.text = "Stockfish вернул ход, который не прошёл проверку правил."
                    return@analyze
                }
                val evaluation = result.evaluation
                if (applyMove) {
                    if (chessBoard.doMove(move)) {
                        moveCount++
                        hintMove = null
                        engineStatus.text = "Автоход Stockfish 19: ${result.bestMove} · ${evaluation} · глубина ${result.depth}"
                        refreshBoard()
                    } else {
                        engineStatus.text = "Не удалось выполнить ход."
                    }
                } else {
                    hintMove = move
                    engineStatus.text = "Подсказка: ${result.bestMove} · ${evaluation} · глубина ${result.depth}"
                    refreshBoard()
                }
            },
            onError = { message ->
                hintButton.isEnabled = true
                autoButton.isEnabled = true
                if (!isFinishing && !isDestroyed) {
                    engineStatus.text = "Ошибка Stockfish: $message"
                }
            }
        )
    }

    private fun refreshBoard() {
        val legalTargets = selected?.let { from ->
            chessBoard.legalMoves().filter { it.from == from }.map { it.to }.toSet()
        } ?: emptySet()

        for ((square, button) in squareButtons) {
            val coordinate = square.toString().lowercase()
            val row = 8 - coordinate[1].digitToInt()
            val col = coordinate[0] - 'a'
            val light = (row + col) % 2 == 0
            val base = if (light) Color.rgb(232, 222, 198) else Color.rgb(105, 132, 112)
            val color = when {
                square == selected -> Color.rgb(238, 190, 83)
                square == hintMove?.from -> Color.rgb(235, 166, 70)
                square == hintMove?.to -> Color.rgb(110, 190, 150)
                square in legalTargets -> Color.rgb(160, 190, 110)
                else -> base
            }
            button.setBackgroundColor(color)
            val piece = chessBoard.getPiece(square)
            button.text = if (piece == Piece.NONE) {
                if (square in legalTargets) "·" else ""
            } else piece.fanSymbol
            button.setTextColor(
                if (piece == Piece.NONE) Color.DKGRAY
                else if (piece.pieceSide == Side.WHITE) Color.WHITE else Color.BLACK
            )
        }

        status.text = when {
            chessBoard.isMated -> "Мат. Игра окончена."
            chessBoard.isStaleMate -> "Пат. Ничья."
            chessBoard.isKingAttacked -> "Шах! Ход: ${chessBoard.sideToMove}"
            else -> "Ход: ${if (chessBoard.sideToMove == Side.WHITE) "белые" else "чёрные"}"
        }
    }

    override fun onDestroy() {
        stockfish?.close()
        stockfish = null
        super.onDestroy()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
