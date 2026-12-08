package app.chessassistant.free

import android.app.Activity
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

private data class ChessPosition(
    val squares: CharArray,
    var activeColor: Char = 'w',
    var castling: String = "KQkq",
    var enPassant: String = "-",
    var halfmove: Int = 0,
    var fullmove: Int = 1
) {
    fun toFen(): String {
        val rows = (0..7).map { rank ->
            val out = StringBuilder()
            var empty = 0
            for (file in 0..7) {
                val piece = squares[rank * 8 + file]
                if (piece == '.') empty++ else {
                    if (empty > 0) { out.append(empty); empty = 0 }
                    out.append(piece)
                }
            }
            if (empty > 0) out.append(empty)
            out.toString()
        }
        return "${rows.joinToString("/")} $activeColor ${castling.ifBlank { "-" }} $enPassant $halfmove $fullmove"
    }

    companion object {
        const val START_FEN = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1"
        private const val PIECES = "prnbqkPRNBQK"

        fun fromFen(fen: String): ChessPosition {
            val fields = fen.trim().split(Regex("\\s+"))
            require(fields.size == 6) { "В FEN должно быть 6 полей." }
            val ranks = fields[0].split("/")
            require(ranks.size == 8) { "В FEN должно быть 8 рядов." }
            val board = CharArray(64) { '.' }
            ranks.forEachIndexed { rank, row ->
                var file = 0
                row.forEach { ch ->
                    if (ch in '1'..'8') file += ch.digitToInt()
                    else {
                        require(ch in PIECES) { "Недопустимая фигура в FEN: $ch" }
                        require(file < 8) { "Слишком много клеток в ряду FEN." }
                        board[rank * 8 + file] = ch
                        file++
                    }
                    require(file <= 8) { "В ряду FEN больше 8 клеток." }
                }
                require(file == 8) { "Каждый ряд FEN должен содержать 8 клеток." }
            }
            require(fields[1] == "w" || fields[1] == "b") { "Цвет хода должен быть w или b." }
            require(fields[2] == "-" || fields[2].all { it in "KQkq" }) { "Некорректные права рокировки." }
            require(fields[3] == "-" || Regex("^[a-h][36]$").matches(fields[3])) { "Некорректное поле взятия на проходе." }
            val half = fields[4].toIntOrNull()
            val full = fields[5].toIntOrNull()
            require(half != null && half >= 0) { "Счётчик полуходов должен быть числом от 0." }
            require(full != null && full >= 1) { "Номер хода должен быть числом от 1." }
            return ChessPosition(board, fields[1][0], fields[2], fields[3], half, full)
        }
    }
}

class MainActivity : Activity() {
    private lateinit var boardView: ChessBoardView
    private lateinit var fenInput: EditText
    private lateinit var status: TextView
    private lateinit var position: ChessPosition

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        position = ChessPosition.fromFen(ChessPosition.START_FEN)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val title = TextView(this).apply {
            text = "Chess Assistant Free"
            textSize = 25f
            setPadding(0, 0, 0, dp(8))
        }
        val subtitle = TextView(this).apply {
            text = "Учебная доска • редактор позиции"
            textSize = 15f
            setPadding(0, 0, 0, dp(10))
        }
        boardView = ChessBoardView(this) { from, to -> movePiece(from, to) }.apply {
            setPosition(position)
            contentDescription = "Шахматная доска. Нажмите фигуру, затем клетку назначения."
        }
        fenInput = EditText(this).apply {
            textSize = 13f
            setSingleLine(false)
            minLines = 2
            setText(position.toFen())
            hint = "FEN позиции"
        }
        val loadFen = Button(this).apply {
            text = "Загрузить FEN"
            setOnClickListener {
                try {
                    position = ChessPosition.fromFen(fenInput.text.toString())
                    boardView.setPosition(position)
                    status.text = "FEN загружен. Выберите фигуру и клетку для перемещения."
                } catch (e: IllegalArgumentException) {
                    Toast.makeText(this@MainActivity, e.message ?: "Ошибка FEN", Toast.LENGTH_LONG).show()
                }
            }
        }
        val copyFen = Button(this).apply {
            text = "Обновить строку FEN"
            setOnClickListener { fenInput.setText(position.toFen()) }
        }
        val reset = Button(this).apply {
            text = "Начальная позиция"
            setOnClickListener {
                position = ChessPosition.fromFen(ChessPosition.START_FEN)
                boardView.setPosition(position)
                fenInput.setText(position.toFen())
                status.text = "Начальная позиция установлена."
            }
        }
        val flipTurn = Button(this).apply {
            text = "Сменить очередь хода"
            setOnClickListener {
                position.activeColor = if (position.activeColor == 'w') 'b' else 'w'
                position.enPassant = "-"
                boardView.invalidate()
                fenInput.setText(position.toFen())
                status.text = "Очередь хода: ${if (position.activeColor == 'w') "белые" else "чёрные"}."
            }
        }
        status = TextView(this).apply {
            textSize = 14f
            setPadding(0, dp(8), 0, dp(8))
            text = "Выберите фигуру, затем клетку назначения."
        }
        val note = TextView(this).apply {
            textSize = 12f
            text = "Важно: это редактор позиции, а не шахматный движок. Он пока не проверяет легальность ходов, шах, мат и рокировку. После ручного перемещения фигуры права рокировки и поле en passant сбрасываются."
            setPadding(0, dp(6), 0, dp(12))
        }

        content.addView(title)
        content.addView(subtitle)
        content.addView(boardView, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(340)))
        content.addView(status)
        content.addView(fenInput)
        content.addView(loadFen)
        content.addView(copyFen)
        content.addView(flipTurn)
        content.addView(reset)
        content.addView(note)
        scroll.addView(content)
        root.addView(scroll)
        setContentView(root)
    }

    private fun movePiece(from: Int, to: Int) {
        val piece = position.squares[from]
        val captured = position.squares[to]
        if (piece == '.') {
            status.text = "Сначала выберите клетку с фигурой."
            return
        }
        position.squares[to] = piece
        position.squares[from] = '.'
        if (piece.lowercaseChar() == 'p' || captured != '.') position.halfmove = 0
        else position.halfmove++
        if (position.activeColor == 'b') position.fullmove++
        position.activeColor = if (position.activeColor == 'w') 'b' else 'w'
        position.castling = "-"
        position.enPassant = "-"
        boardView.setPosition(position)
        fenInput.setText(position.toFen())
        status.text = "Фигура перемещена в редакторе. Легальность хода не проверялась."
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}

private class ChessBoardView(
    context: android.content.Context,
    private val onMove: (Int, Int) -> Unit
) : View(context) {
    private val light = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE9EDDA.toInt() }
    private val dark = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF779556.toInt() }
    private val piecePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        textSize = 36f
        typeface = android.graphics.Typeface.create("serif", android.graphics.Typeface.NORMAL)
    }
    private val selectedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFD54F.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }
    private var pieces = CharArray(64) { '.' }
    private var selected = -1
    private var cell = 1f

    fun setPosition(position: ChessPosition) {
        pieces = position.squares.copyOf()
        selected = -1
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val desired = width
        val height = resolveSize(desired, heightMeasureSpec)
        setMeasuredDimension(width, height)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        cell = minOf(width, height) / 8f
        val offsetX = (width - cell * 8) / 2f
        val offsetY = (height - cell * 8) / 2f
        for (rank in 0..7) for (file in 0..7) {
            val index = rank * 8 + file
            val left = offsetX + file * cell
            val top = offsetY + rank * cell
            canvas.drawRect(left, top, left + cell, top + cell, if ((rank + file) % 2 == 0) light else dark)
            if (index == selected) canvas.drawRect(left + 2, top + 2, left + cell - 2, top + cell - 2, selectedPaint)
            val symbol = when (pieces[index]) {
                'K' -> "♔"; 'Q' -> "♕"; 'R' -> "♖"; 'B' -> "♗"; 'N' -> "♘"; 'P' -> "♙"
                'k' -> "♚"; 'q' -> "♛"; 'r' -> "♜"; 'b' -> "♝"; 'n' -> "♞"; 'p' -> "♟"
                else -> ""
            }
            if (symbol.isNotEmpty()) {
                piecePaint.color = if (pieces[index].isUpperCase()) 0xFFFFFFFF.toInt() else 0xFF202020.toInt()
                piecePaint.setShadowLayer(1.5f, 0f, 1f, 0xFF333333.toInt())
                canvas.drawText(symbol, left + cell / 2f, top + cell * 0.76f, piecePaint)
                piecePaint.clearShadowLayer()
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_UP) return true
        val size = minOf(width, height).toFloat()
        val square = size / 8f
        val offsetX = (width - size) / 2f
        val offsetY = (height - size) / 2f
        val file = ((event.x - offsetX) / square).toInt()
        val rank = ((event.y - offsetY) / square).toInt()
        if (file !in 0..7 || rank !in 0..7) return true
        val index = rank * 8 + file
        if (selected == -1) {
            if (pieces[index] != '.') {
                selected = index
                invalidate()
            }
        } else if (selected == index) {
            selected = -1
            invalidate()
        } else {
            val from = selected
            selected = -1
            onMove(from, index)
            invalidate()
        }
        return true
    }
}
