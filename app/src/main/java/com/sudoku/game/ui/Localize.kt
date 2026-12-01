package com.sudoku.game.ui

import com.sudoku.core.Difficulty
import com.sudoku.game.R

/** Маппинг сложности из core-модуля на строковые ресурсы (локализация живёт в app-слое). */
fun Difficulty.labelRes(): Int = when (this) {
    Difficulty.EASY -> R.string.difficulty_easy
    Difficulty.MEDIUM -> R.string.difficulty_medium
    Difficulty.HARD -> R.string.difficulty_hard
    Difficulty.EXPERT -> R.string.difficulty_expert
}
