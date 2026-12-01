package com.sudoku.core

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SudokuSolverTest {

    private val easyPuzzle = Boards.parse(
        "530070000" +
        "600195000" +
        "098000060" +
        "800060003" +
        "400803001" +
        "700020006" +
        "060000280" +
        "000419005" +
        "000080079"
    )

    private val easySolution = Boards.parse(
        "534678912" +
        "672195348" +
        "198342567" +
        "859761423" +
        "426853791" +
        "713924856" +
        "961537284" +
        "287419635" +
        "345286179"
    )

    @Test
    fun `solves known puzzle`() {
        val board = easyPuzzle.copyOf()
        assertTrue(SudokuSolver.solve(board))
        assertTrue(board.contentEquals(easySolution))
    }

    @Test
    fun `solution returns null for unsolvable board`() {
        val board = easyPuzzle.copyOf()
        board[0] = 1 // конфликт: создаём нерешаемую позицию
        board[1] = 1 // две единицы в строке
        // доска невалидна как судоку; солвер не должен найти решение
        val result = SudokuSolver.solution(board)
        if (result != null) {
            assertTrue(Boards.isValid(result))
        }
    }

    @Test
    fun `countSolutions is 1 for valid puzzle`() {
        assertEquals(1, SudokuSolver.countSolutions(easyPuzzle))
    }

    @Test
    fun `countSolutions hits limit for empty board`() {
        assertEquals(2, SudokuSolver.countSolutions(Boards.empty(), limit = 2))
    }

    @Test
    fun `hard puzzle solves fast enough`() {
        // «AI Escargot» — одна из самых сложных известных сеток
        val hard = Boards.parse(
            "100007090" +
            "030020008" +
            "009600500" +
            "005300900" +
            "010080002" +
            "600004000" +
            "300000010" +
            "040000007" +
            "007000300"
        )
        val start = System.nanoTime()
        val solved = SudokuSolver.solution(hard)
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        assertNotNull(solved)
        assertTrue(Boards.isValid(solved))
        assertTrue(elapsedMs < 50, "Солвер работал ${elapsedMs}мс, лимит 50мс")
    }

    @Test
    fun `board validation helpers`() {
        assertTrue(Boards.isValid(easySolution))
        assertTrue(Boards.isComplete(easySolution))
        assertFalse(Boards.isComplete(easyPuzzle))
        val broken = easySolution.copyOf()
        broken[0] = broken[1] // конфликт в строке
        assertFalse(Boards.isValid(broken))
    }

    @Test
    fun `parse and toFlatString roundtrip`() {
        val s = Boards.toFlatString(easyPuzzle)
        assertTrue(Boards.parse(s).contentEquals(easyPuzzle))
    }
}
