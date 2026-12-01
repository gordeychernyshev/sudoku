package com.sudoku.core

/** Доска 9×9 в виде плоского массива: 0 — пустая клетка, 1–9 — цифра. Индекс = row * 9 + col. */
typealias Board = IntArray

object Boards {
    const val SIZE = 9
    const val CELLS = 81

    fun empty(): Board = IntArray(CELLS)

    fun rowOf(index: Int) = index / SIZE
    fun colOf(index: Int) = index % SIZE
    fun boxOf(index: Int) = (rowOf(index) / 3) * 3 + (colOf(index) / 3)

    /** Можно ли поставить [digit] в клетку [index] без конфликтов. */
    fun canPlace(board: Board, index: Int, digit: Int): Boolean {
        val row = rowOf(index)
        val col = colOf(index)
        for (i in 0 until SIZE) {
            if (board[row * SIZE + i] == digit) return false
            if (board[i * SIZE + col] == digit) return false
        }
        val boxRow = (row / 3) * 3
        val boxCol = (col / 3) * 3
        for (r in boxRow until boxRow + 3) {
            for (c in boxCol until boxCol + 3) {
                if (board[r * SIZE + c] == digit) return false
            }
        }
        return true
    }

    /** Битовая маска кандидатов для клетки [index] (бит d = цифра d допустима). 0, если клетка занята. */
    fun candidatesMask(board: Board, index: Int): Int {
        if (board[index] != 0) return 0
        var used = 0
        val row = rowOf(index)
        val col = colOf(index)
        for (i in 0 until SIZE) {
            used = used or (1 shl board[row * SIZE + i])
            used = used or (1 shl board[i * SIZE + col])
        }
        val boxRow = (row / 3) * 3
        val boxCol = (col / 3) * 3
        for (r in boxRow until boxRow + 3) {
            for (c in boxCol until boxCol + 3) {
                used = used or (1 shl board[r * SIZE + c])
            }
        }
        return 0x3FE and used.inv() // биты 1..9
    }

    fun isComplete(board: Board): Boolean = board.all { it in 1..9 }

    fun isValid(board: Board): Boolean {
        for (i in 0 until CELLS) {
            val v = board[i]
            if (v !in 0..9) return false
            if (v != 0) {
                board[i] = 0
                val ok = canPlace(board, i, v)
                board[i] = v
                if (!ok) return false
            }
        }
        return true
    }

    fun parse(s: String): Board {
        val digits = s.filter { it.isDigit() || it == '.' }
        require(digits.length == CELLS) { "Ожидается 81 символ, получено ${digits.length}" }
        return Board(CELLS) { if (digits[it] == '.') 0 else digits[it] - '0' }
    }

    fun toFlatString(board: Board): String =
        board.joinToString("") { if (it == 0) "." else it.toString() }
}
