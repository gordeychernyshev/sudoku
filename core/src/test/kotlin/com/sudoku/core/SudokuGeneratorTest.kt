package com.sudoku.core

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SudokuGeneratorTest {

    @Test
    fun `generated puzzle has unique solution matching provided one`() {
        for (difficulty in Difficulty.entries) {
            val generator = SudokuGenerator(Random(42))
            val puzzle = generator.generate(difficulty)

            assertTrue(Boards.isValid(puzzle.givens), "Подсказки невалидны на $difficulty")
            assertTrue(Boards.isComplete(puzzle.solution))
            assertTrue(Boards.isValid(puzzle.solution))
            assertEquals(1, SudokuSolver.countSolutions(puzzle.givens, limit = 2),
                "Решение не единственно на $difficulty")

            // решение согласовано с подсказками
            for (i in 0 until Boards.CELLS) {
                if (puzzle.givens[i] != 0) {
                    assertEquals(puzzle.givens[i], puzzle.solution[i])
                }
            }
        }
    }

    @Test
    fun `clue count respects difficulty`() {
        val generator = SudokuGenerator(Random(7))
        for (difficulty in Difficulty.entries) {
            val puzzle = generator.generate(difficulty)
            val clues = puzzle.givens.count { it != 0 }
            assertTrue(clues >= 17, "Меньше 17 подсказок — невозможно для уникального судоку")
            // генератор может остановиться чуть выше цели, если дальше ломается уникальность
            assertTrue(clues <= difficulty.cluesTarget + 6,
                "Слишком много подсказок ($clues) для $difficulty")
        }
    }

    @Test
    fun `same seed gives same puzzle`() {
        val a = SudokuGenerator(Random(123)).generate(Difficulty.MEDIUM)
        val b = SudokuGenerator(Random(123)).generate(Difficulty.MEDIUM)
        assertTrue(a.givens.contentEquals(b.givens))
        assertTrue(a.solution.contentEquals(b.solution))
    }

    @Test
    fun `different seeds give different puzzles`() {
        val a = SudokuGenerator(Random(1)).generate(Difficulty.EASY)
        val b = SudokuGenerator(Random(2)).generate(Difficulty.EASY)
        assertTrue(!a.givens.contentEquals(b.givens))
    }

    @Test
    fun `generation is fast enough`() {
        val generator = SudokuGenerator(Random(99))
        val start = System.nanoTime()
        generator.generate(Difficulty.EXPERT)
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        assertTrue(elapsedMs < 2000, "Генерация эксперта заняла ${elapsedMs}мс, лимит 2000мс")
    }
}
