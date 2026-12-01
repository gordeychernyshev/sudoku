package com.sudoku.game.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

data class SudokuPalette(
    val background: Color,
    val boardBackground: Color,
    val gridLine: Color,
    val gridLineStrong: Color,
    val givenText: Color,
    val userText: Color,
    val errorText: Color,
    val selectedCell: Color,
    val sameValueCell: Color,
    val peerCell: Color,
    val noteText: Color,
    val padButton: Color,
    val padText: Color,
    val padDisabled: Color,
    val accent: Color,
)

object SudokuTheme {
    val Light = SudokuPalette(
        background = Color(0xFFF4F5FB),
        boardBackground = Color(0xFFFFFFFF),
        gridLine = Color(0xFFE3E5F1),
        gridLineStrong = Color(0xFF2B2D42),
        givenText = Color(0xFF232946),
        userText = Color(0xFF4F5BD5),
        errorText = Color(0xFFE03131),
        selectedCell = Color(0xFFBFC6FF),
        sameValueCell = Color(0xFFDBDFFF),
        peerCell = Color(0xFFEFEFF7),
        noteText = Color(0xFF8A8FA8),
        padButton = Color(0xFFFFFFFF),
        padText = Color(0xFF4F5BD5),
        padDisabled = Color(0xFFC9CCDD),
        accent = Color(0xFF4F5BD5),
    )

    val Dark = SudokuPalette(
        background = Color(0xFF12131A),
        boardBackground = Color(0xFF1D1F2B),
        gridLine = Color(0xFF2E3145),
        gridLineStrong = Color(0xFF9BA3C7),
        givenText = Color(0xFFEDEFFF),
        userText = Color(0xFF8C97FF),
        errorText = Color(0xFFFF6B6B),
        selectedCell = Color(0xFF4A4F85),
        sameValueCell = Color(0xFF33365A),
        peerCell = Color(0xFF262839),
        noteText = Color(0xFF7C82A0),
        padButton = Color(0xFF262839),
        padText = Color(0xFF8C97FF),
        padDisabled = Color(0xFF3A3D52),
        accent = Color(0xFF8C97FF),
    )

    @Composable
    fun current(): SudokuPalette = if (LocalIsDark.current) Dark else Light
}

/** Реальный режим темы с учётом оверрайда пользователя. */
val LocalIsDark = compositionLocalOf { true }
