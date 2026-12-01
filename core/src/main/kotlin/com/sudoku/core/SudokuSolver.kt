package com.sudoku.core

/**
 * Backtracking-солвер с эвристикой MRV (выбираем клетку с минимумом кандидатов).
 * Достаточно быстр для любых корректных судоку: единицы миллисекунд на JVM.
 */
object SudokuSolver {

    /** Решает [board] на месте. Возвращает true, если решение найдено. Входная доска не изменяется при неудаче. */
    fun solve(board: Board): Boolean {
        val work = board.copyOf()
        val solved = solveInPlace(work)
        if (solved) work.copyInto(board)
        return solved
    }

    /** Возвращает решение доски или null, если решения нет. */
    fun solution(board: Board): Board? {
        val work = board.copyOf()
        return if (solveInPlace(work)) work else null
    }

    private fun solveInPlace(board: Board): Boolean {
        val index = findBestEmpty(board)
        if (index < 0) return true // пустых клеток нет — решено
        var mask = Boards.candidatesMask(board, index)
        while (mask != 0) {
            val bit = mask and (-mask)
            mask = mask xor bit
            board[index] = Integer.numberOfTrailingZeros(bit)
            if (solveInPlace(board)) return true
        }
        board[index] = 0
        return false
    }

    /** Считает число решений, останавливаясь на [limit] (нам важно только 0 / 1 / «больше одного»). */
    fun countSolutions(board: Board, limit: Int = 2): Int {
        val work = board.copyOf()
        return countRec(work, limit)
    }

    private fun countRec(board: Board, limit: Int): Int {
        if (limit <= 0) return 0
        val index = findBestEmpty(board)
        if (index < 0) return 1
        var total = 0
        var mask = Boards.candidatesMask(board, index)
        while (mask != 0) {
            val bit = mask and (-mask)
            mask = mask xor bit
            board[index] = Integer.numberOfTrailingZeros(bit)
            total += countRec(board, limit - total)
            if (total >= limit) {
                board[index] = 0
                return total
            }
        }
        board[index] = 0
        return total
    }

    /** Индекс пустой клетки с минимальным числом кандидатов или -1, если пустых нет. */
    private fun findBestEmpty(board: Board): Int {
        var best = -1
        var bestCount = 10
        for (i in 0 until Boards.CELLS) {
            if (board[i] != 0) continue
            val count = Integer.bitCount(Boards.candidatesMask(board, i))
            if (count < bestCount) {
                bestCount = count
                best = i
                if (count <= 1) break
            }
        }
        return best
    }
}
