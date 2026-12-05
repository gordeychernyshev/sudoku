package com.sudoku.game.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sudoku.core.Boards
import com.sudoku.core.Difficulty
import com.sudoku.game.R

@Composable
fun GameScreen(vm: GameViewModel = viewModel(), onMenu: () -> Unit = {}) {
    val state by vm.state.collectAsState()
    val appSettings by vm.appSettings.collectAsState()
    val palette = SudokuTheme.current()
    var showNewGameDialog by remember { mutableStateOf(false) }

    BackHandler(onBack = onMenu)

    val isPortrait = LocalConfiguration.current.orientation ==
            android.content.res.Configuration.ORIENTATION_PORTRAIT

    var showWinDialog by remember { mutableStateOf(false) }
    LaunchedEffect(state.isWon) {
        showWinDialog = if (state.isWon) {
            kotlinx.coroutines.delay(1500)
            true
        } else {
            false
        }
    }

    Box(Modifier.fillMaxSize()) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        TopBar(state = state, palette = palette,
            hideTimer = appSettings.hideTimer,
            onNewGame = { showNewGameDialog = true },
            onMenu = onMenu)
        Spacer(Modifier.height(16.dp))

        if (state.isGenerating) {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = palette.accent)
                    Spacer(Modifier.height(12.dp))
                    Text(stringResource(R.string.generating), color = palette.noteText)
                }
            }
        } else if (isPortrait) {
            SudokuBoard(
                state = state,
                palette = palette,
                digitScale = appSettings.digitScale,
                onCellClick = vm::selectCell,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
            ActionRow(
                state = state,
                palette = palette,
                hintEnabled = !appSettings.hintLimit || state.hintsUsed < 3,
                onUndo = vm::undo,
                onErase = vm::erase,
                onNotes = vm::toggleNotesMode,
                onHint = vm::hint,
            )
            Spacer(Modifier.height(16.dp))
            NumberPad(state = state, palette = palette, onDigit = vm::inputDigit, columns = 9)
        } else {
            // альбомная: доска слева по высоте, управление справа
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SudokuBoard(
                    state = state,
                    palette = palette,
                    digitScale = appSettings.digitScale,
                    onCellClick = vm::selectCell,
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(1f),
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ActionRow(
                        state = state,
                        palette = palette,
                        hintEnabled = !appSettings.hintLimit || state.hintsUsed < 3,
                        onUndo = vm::undo,
                        onErase = vm::erase,
                        onNotes = vm::toggleNotesMode,
                        onHint = vm::hint,
                    )
                    Spacer(Modifier.height(16.dp))
                    NumberPad(state = state, palette = palette,
                        onDigit = vm::inputDigit, columns = 3)
                }
            }
        }
    }

        if (state.isWon && !showWinDialog) {
            WinBanner(palette)
        }
    }

    if (showNewGameDialog) {
        NewGameDialog(
            onDismiss = { showNewGameDialog = false },
            onPick = { difficulty ->
                showNewGameDialog = false
                vm.newGame(difficulty)
            },
        )
    }

    if (showWinDialog) {
        WinDialog(state = state, onNewGame = { showNewGameDialog = true })
    }
    if (state.isLost) {
        LoseDialog(
            onRetry = { vm.newGame(state.difficulty) },
            onMenu = onMenu,
        )
    }
}

@Composable
private fun TopBar(
    state: GameUiState,
    palette: SudokuPalette,
    hideTimer: Boolean,
    onNewGame: () -> Unit,
    onMenu: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                painter = painterResource(R.drawable.ic_menu),
                contentDescription = stringResource(R.string.cd_menu),
                tint = palette.givenText,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onMenu)
                    .padding(6.dp)
                    .size(24.dp),
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    if (state.isDaily) stringResource(R.string.daily_title)
                    else stringResource(state.difficulty.labelRes()),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.givenText,
                )
                Text(
                    stringResource(R.string.mistakes_hints, state.mistakes, state.hintsUsed),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.mistakes > 0) palette.errorText else palette.noteText,
                )
            }
        }
        if (!hideTimer) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = palette.padButton,
            ) {
                Text(
                    formatTime(state.elapsedSeconds),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    color = palette.givenText,
                )
            }
        }
        FilledTonalButton(onClick = onNewGame) { Text(stringResource(R.string.new_short)) }
    }
}

@Composable
private fun SudokuBoard(
    state: GameUiState,
    palette: SudokuPalette,
    digitScale: Float,
    onCellClick: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selected = state.selected
    val selectedValue = state.cells.getOrNull(selected)?.value ?: 0
    val lineThin = palette.gridLine
    val lineStrong = palette.gridLineStrong

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(10.dp))
            .background(palette.boardBackground),
    ) {
        Column(Modifier.fillMaxSize()) {
            for (row in 0 until 9) {
                Row(Modifier.weight(1f)) {
                    for (col in 0 until 9) {
                        val index = row * 9 + col
                        val cell = state.cells[index]
                        val isSelected = index == selected
                        val isPeer = selected >= 0 && !isSelected &&
                                (Boards.rowOf(selected) == row || Boards.colOf(selected) == col ||
                                        Boards.boxOf(selected) == Boards.boxOf(index))
                        val isSameValue = selectedValue != 0 && cell.value == selectedValue && !isSelected
                        CellView(
                            cell = cell,
                            palette = palette,
                            digitScale = digitScale,
                            background = when {
                                isSelected -> palette.selectedCell
                                isSameValue -> palette.sameValueCell
                                isPeer -> palette.peerCell
                                else -> Color.Transparent
                            },
                            onClick = { onCellClick(index) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
        // сетка и рамка поверх клеток — иначе подсветка заливает линии
        Box(
            Modifier
                .matchParentSize()
                .drawBehind {
                    val cell = size.width / 9f
                    for (i in 1..8) {
                        val strong = i % 3 == 0
                        val p = cell * i
                        val color = if (strong) lineStrong else lineThin
                        val width = if (strong) 3.5f else 1.5f
                        drawLine(color, Offset(p, 0f), Offset(p, size.height), strokeWidth = width)
                        drawLine(color, Offset(0f, p), Offset(size.width, p), strokeWidth = width)
                    }
                    val stroke = 3.dp.toPx()
                    val half = stroke / 2
                    drawRect(
                        color = lineStrong,
                        topLeft = Offset(half, half),
                        size = androidx.compose.ui.geometry.Size(
                            size.width - stroke, size.height - stroke,
                        ),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke),
                    )
                },
        )
        // вспышка свежезавершённых юнитов
        if (state.flashUnits.isNotEmpty()) {
            val flashAlpha = remember(state.flashSeq) { Animatable(0f) }
            LaunchedEffect(state.flashSeq) {
                if (state.flashSeq > 0) {
                    flashAlpha.snapTo(0.55f)
                    flashAlpha.animateTo(0f, tween(700, easing = LinearEasing))
                }
            }
            val flashColor = palette.accent
            Box(
                Modifier
                    .matchParentSize()
                    .drawBehind {
                        val cell = size.width / 9f
                        state.flashUnits.forEach { u ->
                            when (u) {
                                is UnitRef.Row -> drawRect(
                                    flashColor, Offset(0f, cell * u.i),
                                    Size(size.width, cell), alpha = flashAlpha.value,
                                )
                                is UnitRef.Col -> drawRect(
                                    flashColor, Offset(cell * u.i, 0f),
                                    Size(cell, size.height), alpha = flashAlpha.value,
                                )
                                is UnitRef.Box -> drawRect(
                                    flashColor,
                                    Offset(cell * (u.i % 3) * 3, cell * (u.i / 3) * 3),
                                    Size(cell * 3, cell * 3), alpha = flashAlpha.value,
                                )
                            }
                        }
                    },
            )
        }
    }
}

@Composable
private fun CellView(
    cell: CellState,
    palette: SudokuPalette,
    digitScale: Float,
    background: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .background(background)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        when {
            cell.value != 0 -> Text(
                text = cell.value.toString(),
                fontSize = (21 * digitScale).sp,
                fontWeight = if (cell.isGiven) FontWeight.Bold else FontWeight.Medium,
                color = when {
                    cell.isError -> palette.errorText
                    cell.isGiven -> palette.givenText
                    else -> palette.userText
                },
            )
            cell.notes.isNotEmpty() && cell.notes.size == 1 -> Text(
                text = cell.notes.first().toString(),
                fontSize = (16 * digitScale).sp,
                color = palette.noteText,
            )
            cell.notes.isNotEmpty() -> BoxWithConstraints(
                Modifier.fillMaxSize().padding(2.dp),
            ) {
                val noteSize = with(androidx.compose.ui.platform.LocalDensity.current) {
                    (maxWidth / 3 * 0.62f).toSp()
                }
                Column(Modifier.fillMaxSize()) {
                    for (r in 0 until 3) {
                        Row(Modifier.weight(1f)) {
                            for (c in 0 until 3) {
                                val d = r * 3 + c + 1
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.weight(1f).fillMaxHeight(),
                                ) {
                                    Text(
                                        text = if (d in cell.notes) d.toString() else "",
                                        fontSize = noteSize,
                                        lineHeight = noteSize,
                                        color = palette.noteText,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionRow(
    state: GameUiState,
    palette: SudokuPalette,
    hintEnabled: Boolean,
    onUndo: () -> Unit,
    onErase: () -> Unit,
    onNotes: () -> Unit,
    onHint: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        ActionButton(stringResource(R.string.action_undo), R.drawable.ic_undo, palette,
            enabled = state.canUndo, active = false, onClick = onUndo)
        ActionButton(stringResource(R.string.action_erase), R.drawable.ic_erase, palette,
            enabled = true, active = false, onClick = onErase)
        ActionButton(stringResource(R.string.action_notes), R.drawable.ic_notes, palette,
            enabled = true, active = state.notesMode, onClick = onNotes)
        ActionButton(stringResource(R.string.action_hint), R.drawable.ic_hint, palette,
            enabled = hintEnabled, active = false, onClick = onHint)
    }
}

@Composable
private fun ActionButton(
    label: String,
    iconRes: Int,
    palette: SudokuPalette,
    enabled: Boolean,
    active: Boolean,
    onClick: () -> Unit,
) {
    val color = when {
        !enabled -> palette.padDisabled
        active -> palette.accent
        else -> palette.noteText
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Icon(
            painter = painterResource(iconRes),
            contentDescription = label,
            tint = color,
            modifier = Modifier.size(26.dp),
        )
        Spacer(Modifier.height(2.dp))
        Text(label, fontSize = 11.sp, color = color)
    }
}

@Composable
private fun NumberPad(state: GameUiState, palette: SudokuPalette,
                      onDigit: (Int) -> Unit, columns: Int) {
    Column(Modifier.fillMaxWidth()) {
        (1..9).chunked(columns).forEach { rowDigits ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                rowDigits.forEach { d ->
                    NumberPadCell(
                        digit = d,
                        remaining = state.remainingCount(d),
                        palette = palette,
                        onClick = { onDigit(d) },
                    )
                }
            }
            if (rowDigits.last() < 9) Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun NumberPadCell(digit: Int, remaining: Int, palette: SudokuPalette,
                          onClick: () -> Unit) {
    val enabled = remaining > 0
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(36.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(palette.padButton)
            .clickable(enabled = enabled) { onClick() }
            .padding(vertical = 8.dp),
    ) {
        Text(
            text = digit.toString(),
            fontSize = 22.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (enabled) palette.padText else palette.padDisabled,
        )
        Text(
            text = remaining.toString(),
            fontSize = 10.sp,
            color = palette.noteText,
        )
    }
}

@Composable
fun NewGameDialog(onDismiss: () -> Unit, onPick: (Difficulty) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.menu_new_game)) },
        text = {
            Column {
                Difficulty.entries.forEach { d ->
                    TextButton(onClick = { onPick(d) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(d.labelRes()), modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun WinDialog(state: GameUiState, onNewGame: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.win_title)) },
        text = {
            Text(
                stringResource(
                    R.string.win_stats,
                    stringResource(state.difficulty.labelRes()),
                    formatTime(state.elapsedSeconds),
                    state.mistakes,
                    state.hintsUsed,
                )
            )
        },
        confirmButton = {
            Button(onClick = onNewGame) { Text(stringResource(R.string.win_again)) }
        },
    )
}

@Composable
fun StatsDialog(vm: GameViewModel, onDismiss: () -> Unit) {
    val stats by vm.stats.collectAsState(initial = emptyMap())
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.stats_title)) },
        text = {
            Column {
                Row(Modifier.padding(bottom = 6.dp)) {
                    StatHeaderCell(stringResource(R.string.stats_difficulty), Modifier.weight(1.4f))
                    StatHeaderCell(stringResource(R.string.stats_games), Modifier.weight(1f))
                    StatHeaderCell(stringResource(R.string.stats_wins), Modifier.weight(1f))
                    StatHeaderCell(stringResource(R.string.stats_best), Modifier.weight(1f))
                }
                Difficulty.entries.forEach { d ->
                    val s = stats[d] ?: return@forEach
                    Row(Modifier.padding(vertical = 3.dp)) {
                        StatCell(stringResource(d.labelRes()), Modifier.weight(1.4f))
                        StatCell("${s.played}", Modifier.weight(1f))
                        StatCell(
                            if (s.played > 0) stringResource(R.string.stats_wins_fmt, s.won, s.won * 100 / s.played)
                            else stringResource(R.string.stats_empty),
                            Modifier.weight(1f),
                        )
                        StatCell(
                            if (s.bestSeconds > 0) formatTime(s.bestSeconds)
                            else stringResource(R.string.stats_empty),
                            Modifier.weight(1f),
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
private fun StatHeaderCell(text: String, modifier: Modifier) {
    Text(text, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = modifier)
}

@Composable
private fun StatCell(text: String, modifier: Modifier) {
    Text(text, fontSize = 13.sp, modifier = modifier)
}

@Composable
private fun WinBanner(palette: SudokuPalette) {
    val scale = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        scale.animateTo(
            1f,
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessLow,
            ),
        )
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            stringResource(R.string.win_title),
            fontSize = 42.sp,
            fontWeight = FontWeight.Bold,
            color = palette.accent,
            modifier = Modifier.graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            },
        )
    }
}

@Composable
private fun LoseDialog(onRetry: () -> Unit, onMenu: () -> Unit) {
    AlertDialog(
        onDismissRequest = {},
        title = { Text(stringResource(R.string.lose_title)) },
        text = { Text(stringResource(R.string.lose_message)) },
        confirmButton = {
            Button(onClick = onRetry) { Text(stringResource(R.string.lose_retry)) }
        },
        dismissButton = {
            TextButton(onClick = onMenu) { Text(stringResource(R.string.to_menu)) }
        },
    )
}

private fun formatTime(seconds: Long): String = "%d:%02d".format(seconds / 60, seconds % 60)
