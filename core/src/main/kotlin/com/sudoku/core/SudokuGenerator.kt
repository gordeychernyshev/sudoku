package com.sudoku.core

import kotlin.random.Random

enum class Difficulty(val cluesTarget: Int, val label: String) {
    EASY(44, "Лёгкий"),
    MEDIUM(36, "Средний"),
    HARD(31, "Сложный"),
    EXPERT(26, "Эксперт"),
}

data class Puzzle(
    /** Стартовая доска: 0 — пусто. */
    val givens: Board,
    /** Полное решение. */
    val solution: Board,
    val difficulty: Difficulty,
)

/**
 * Генератор пазлов с гарантией единственного решения.
 *
 * 1. Заполняет доску полностью (рандомизированный backtracking).
 * 2. Убирает клетки парами по центральной симметрии (красивее и быстрее),
 *    после каждого удаления проверяя солвером, что решение осталось единственным.
 */
class SudokuGenerator(private val random: Random = Random.Default) {

    fun generate(difficulty: Difficulty): Puzzle {
        val solution = generateFullBoard()
        val givens = solution.copyOf()
        carve(givens, difficulty.cluesTarget)
        return Puzzle(givens = givens, solution = solution, difficulty = difficulty)
    }

    private fun generateFullBoard(): Board {
        val board = Boards.empty()
        // Случайный первый ряд ломает симметрию и ускоряет рандомизацию.
        val firstRow = (1..9).shuffled(random)
        for (c in 0 until Boards.SIZE) board[c] = firstRow[c]
        fillRandom(board, Boards.SIZE)
        return board
    }

    private fun fillRandom(board: Board, from: Int): Boolean {
        var index = -1
        for (i in from until Boards.CELLS) {
            if (board[i] == 0) { index = i; break }
        }
        if (index < 0) return true
        val digits = (1..9).shuffled(random)
        for (d in digits) {
            if (Boards.canPlace(board, index, d)) {
                board[index] = d
                if (fillRandom(board, index + 1)) return true
            }
        }
        board[index] = 0
        return false
    }

    private fun carve(board: Board, cluesTarget: Int) {
        val cells = (0 until Boards.CELLS / 2).shuffled(random).toMutableList()
        var clues = Boards.CELLS
        for (i in cells) {
            if (clues <= cluesTarget) break
            val j = Boards.CELLS - 1 - i // симметричная клетка
            val backupI = board[i]
            val backupJ = board[j]
            board[i] = 0
            board[j] = 0
            val removed = if (backupI == backupJ && i == j) 1 else 2
            if (SudokuSolver.countSolutions(board, limit = 2) == 1) {
                clues -= removed
            } else {
                board[i] = backupI
                board[j] = backupJ
            }
        }
    }
}
