package app.chessassistant.free

import android.app.Activity
import com.github.bhlangonijr.chesslib.move.MoveList
import android.widget.Toast
import android.widget.ScrollView
import android.widget.EditText
import android.content.Context
import android.content.ClipboardManager
import android.content.ClipData
import android.app.AlertDialog
import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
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
    private var startingFen = Board().fen
    private var moveList = MoveList(startingFen)
    private lateinit var boardGrid: GridLayout
    private lateinit var status: TextView
    private lateinit var modeInfo: TextView
    private lateinit var historyText: TextView
    private val squareButtons = mutableMapOf<Square, Button>()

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
                "Режим «Автоходы»: доска готова. Подключение Stockfish и автоматического хода — следующий этап."
            } else {
                "Режим «Подсказки»: выбери фигуру, чтобы увидеть её разрешённые ходы."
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
        val boardParams = LinearLayout.LayoutParams(-1, 0, 1f).apply {
            gravity = Gravity.CENTER
        }
        root.addView(boardGrid, boardParams)

        root.addView(TextView(this).apply {
            text = "История ходов"
            textSize = 14f
            setTextColor(0xFFFFD166.toInt())
        })
        historyText = TextView(this).apply {
            text = "Пока ходов нет"
            textSize = 13f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(dp(6), dp(4), dp(6), dp(4))
        }
        root.addView(ScrollView(this).apply { addView(historyText) },
            LinearLayout.LayoutParams(-1, dp(52)))

        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        controls.addView(Button(this).apply {
            text = "Отменить"
            setOnClickListener {
                if (moveList.isNotEmpty()) {
                    chessBoard.undoMove()
                    moveList.removeLast()
                    selected = null
                    refreshBoard()
                }
            }
        }, LinearLayout.LayoutParams(0, dp(48), 1f))
        controls.addView(Button(this).apply {
            text = "Сначала"
            setOnClickListener {
                loadPosition(Board().fen)
            }
        }, LinearLayout.LayoutParams(0, dp(48), 1f))
        root.addView(controls)

        val dataControls = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        dataControls.addView(Button(this).apply {
            text = "Импорт FEN"
            textSize = 11f
            setOnClickListener { showFenImport() }
        }, LinearLayout.LayoutParams(0, dp(44), 1f))
        dataControls.addView(Button(this).apply {
            text = "Экспорт FEN"
            textSize = 11f
            setOnClickListener { showCopyDialog("FEN", chessBoard.fen) }
        }, LinearLayout.LayoutParams(0, dp(44), 1f))
        dataControls.addView(Button(this).apply {
            text = "Экспорт PGN"
            textSize = 11f
            setOnClickListener { exportPgn() }
        }, LinearLayout.LayoutParams(0, dp(44), 1f))
        root.addView(dataControls)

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

        val candidateMoves = chessBoard.legalMoves().filter {
            it.from == current && it.to == square
        }
        if (candidateMoves.isNotEmpty()) {
            val move = candidateMoves.firstOrNull {
                it.promotion == Piece.WHITE_QUEEN || it.promotion == Piece.BLACK_QUEEN
            } ?: candidateMoves.first()
            if (chessBoard.doMove(move)) moveList.add(move)
            selected = null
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
        historyText.text = try {
            if (moveList.isEmpty()) "Пока ходов нет" else moveList.toSanWithMoveNumbers()
        } catch (_: Exception) {
            moveList.joinToString(" ") { it.toString() }
        }
    }

    private fun showFenImport() {
        val input = EditText(this).apply {
            hint = "Вставь FEN-позицию"
            setText(chessBoard.fen)
            textSize = 13f
        }
        AlertDialog.Builder(this)
            .setTitle("Импорт позиции FEN")
            .setView(input)
            .setNegativeButton("Отмена", null)
            .setPositiveButton("Загрузить") { _, _ ->
                try {
                    val testBoard = Board()
                    testBoard.loadFromFen(input.text.toString().trim())
                    loadPosition(testBoard.fen)
                } catch (_: Exception) {
                    Toast.makeText(this, "Не удалось прочитать FEN.", Toast.LENGTH_LONG).show()
                }
            }
            .show()
    }

    private fun loadPosition(fen: String) {
        try {
            chessBoard.loadFromFen(fen)
            startingFen = chessBoard.fen
            moveList = MoveList(startingFen)
            selected = null
            refreshBoard()
        } catch (_: Exception) {
            Toast.makeText(this, "Некорректная шахматная позиция.", Toast.LENGTH_LONG).show()
        }
    }

    private fun exportPgn() {
        val san = try {
            if (moveList.isEmpty()) "" else moveList.toSanWithMoveNumbers()
        } catch (_: Exception) {
            Toast.makeText(this, "Не удалось сформировать PGN.", Toast.LENGTH_LONG).show()
            return
        }
        val headers = if (startingFen == Board().fen) {
            "[Event \\"Chess Assistant Training\\"]\\n[Result \\"*\\"]\\n\\n"
        } else {
            "[Event \\"Chess Assistant Training\\"]\\n[SetUp \\"1\\"]\\n[FEN \\"$startingFen\\"]\\n[Result \\"*\\"]\\n\\n"
        }
        showCopyDialog("PGN", headers + san + if (san.isBlank()) "*" else " *")
    }

    private fun showCopyDialog(title: String, value: String) {
        AlertDialog.Builder(this)
            .setTitle("Экспорт $title")
            .setMessage(value)
            .setNegativeButton("Закрыть", null)
            .setPositiveButton("Копировать") { _, _ ->
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText(title, value))
                Toast.makeText(this, "$title скопирован", Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
