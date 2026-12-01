package com.sudoku.game.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sudoku.core.Board
import com.sudoku.core.Boards
import com.sudoku.core.Difficulty
import com.sudoku.core.SudokuGenerator
import com.sudoku.game.data.AppSettings
import com.sudoku.game.data.DifficultyStats
import com.sudoku.game.data.GameStorage
import com.sudoku.game.data.SavedGame
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

data class CellState(
    val value: Int = 0,          // 0 — пусто
    val isGiven: Boolean = false,
    val notes: Set<Int> = emptySet(),
    val isError: Boolean = false,
)

data class GameUiState(
    val cells: List<CellState> = List(Boards.CELLS) { CellState() },
    val selected: Int = -1,
    val notesMode: Boolean = false,
    val difficulty: Difficulty = Difficulty.MEDIUM,
    val mistakes: Int = 0,
    val hintsUsed: Int = 0,
    val elapsedSeconds: Long = 0,
    val isGenerating: Boolean = true,
    val isWon: Boolean = false,
    val isLost: Boolean = false,
    /** Уже завершённые юниты (строки/колонки/блоки) — не мигают повторно. */
    val completedUnits: Set<UnitRef> = emptySet(),
    /** Юниты, завершённые последним ходом — для вспышки. */
    val flashUnits: Set<UnitRef> = emptySet(),
    val flashSeq: Int = 0,
    val canUndo: Boolean = false,
    val isDaily: Boolean = false,
    val highlightErrors: Boolean = true,
) {
    /** Сколько раз цифра [d] уже стоит на доске (верно или нет — для счётчика остатка). */
    fun remainingCount(d: Int): Int = 9 - cells.count { it.value == d }
}

private data class Snapshot(val cells: List<CellState>, val mistakes: Int)

/** Юнит доски: строка, колонка или блок 3×3. */
sealed interface UnitRef {
    data class Row(val i: Int) : UnitRef
    data class Col(val i: Int) : UnitRef
    data class Box(val i: Int) : UnitRef
}

class GameViewModel(app: Application) : AndroidViewModel(app) {

    private val storage = GameStorage(app)

    private val _state = MutableStateFlow(GameUiState())
    val state: StateFlow<GameUiState> = _state.asStateFlow()

    val stats: kotlinx.coroutines.flow.Flow<Map<Difficulty, DifficultyStats>> = storage.stats

    /** Дата вызова дня + время прохождения (0 = не пройден). */
    val dailyStatus = storage.dailyStatus

    /** Сложность сохранённой незавершённой партии для плашки «Продолжить» в меню. */
    val savedGameDifficulty = storage.savedGameDifficulty

    private var solution: Board? = null
    private val undoStack = ArrayDeque<Snapshot>()
    private var timerJob: Job? = null

    private val vibrator by lazy {
        getApplication<Application>().getSystemService(android.content.Context.VIBRATOR_SERVICE)
                as? android.os.Vibrator
    }

    /** Короткая вибрация — ошибка, волна — победа. */
    private fun buzz(win: Boolean) {
        if (!appSettings.value.haptics) return
        val v = vibrator ?: return
        if (!v.hasVibrator()) return
        if (win) {
            v.vibrate(android.os.VibrationEffect.createWaveform(longArrayOf(0, 150, 120, 400), -1))
        } else {
            v.vibrate(android.os.VibrationEffect.createOneShot(90,
                android.os.VibrationEffect.DEFAULT_AMPLITUDE))
        }
    }

    init {
        viewModelScope.launch {
            storage.appSettings.collect { settings ->
                _state.update { st -> st.copy(highlightErrors = settings.highlightErrors) }
            }
        }
        startAutosave()
    }

    val appSettings = storage.appSettings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    fun updateSettings(s: AppSettings) {
        viewModelScope.launch { storage.updateSettings(s) }
    }

    /** Продолжить сохранённую партию; если её нет — новая игра текущей сложности. */
    fun continueSavedGame() {
        viewModelScope.launch {
            val saved = storage.loadGame()
            if (saved != null && !Boards.isComplete(saved.values)) {
                restore(saved)
            } else {
                newGame(_state.value.difficulty)
            }
        }
    }

    /** Ежедневный вызов: пазл детерминирован датой — у всех одинаковый. */
    fun newDailyChallenge() {
        val today = java.time.LocalDate.now()
        val seed = today.year * 10000L + today.monthValue * 100L + today.dayOfMonth
        newGame(Difficulty.MEDIUM, seed = seed, daily = true)
    }

    fun newGame(difficulty: Difficulty, seed: Long? = null, daily: Boolean = false) {
        timerJob?.cancel()
        undoStack.clear()
        solution = null
        _state.update { it.copy(isGenerating = true, isWon = false, isLost = false, difficulty = difficulty,
            isDaily = daily, selected = -1, mistakes = 0, hintsUsed = 0,
            elapsedSeconds = 0, canUndo = false) }
        viewModelScope.launch(Dispatchers.Default) {
            val rng = seed?.let { Random(it) } ?: Random.Default
            val puzzle = SudokuGenerator(rng).generate(difficulty)
            solution = puzzle.solution
            val newCells = List(Boards.CELLS) { i ->
                CellState(value = puzzle.givens[i], isGiven = puzzle.givens[i] != 0)
            }
            _state.update {
                it.copy(
                    cells = newCells,
                    completedUnits = computeCompletedUnits(newCells, puzzle.solution),
                    isGenerating = false,
                )
            }
            storage.recordStarted(difficulty)
            startTimer()
        }
    }

    fun selectCell(index: Int) {
        if (index in 0 until Boards.CELLS) _state.update { it.copy(selected = index) }
    }

    fun inputDigit(digit: Int) {
        val s = _state.value
        if (s.isGenerating || s.isWon || s.isLost || s.selected < 0) return
        val cell = s.cells[s.selected]
        if (cell.isGiven) return

        if (s.notesMode) {
            if (cell.value != 0) return
            pushUndo()
            updateCell(s.selected) {
                it.copy(notes = if (digit in it.notes) it.notes - digit else it.notes + digit)
            }
            return
        }

        if (cell.value == digit) {
            erase() // повторный тап по той же цифре очищает
            return
        }

        pushUndo()
        val sol = solution
        val isError = sol != null && sol[s.selected] != digit && s.highlightErrors
        updateCell(s.selected) { it.copy(value = digit, notes = emptySet(), isError = isError) }
        if (isError) {
            _state.update { it.copy(mistakes = it.mistakes + 1) }
            buzz(win = false)
            if (appSettings.value.mistakeLimit && _state.value.mistakes >= 3) {
                timerJob?.cancel()
                _state.update { it.copy(isLost = true) }
                return
            }
        } else {
            clearNotesAround(s.selected, digit)
            flashCompletedUnits(s.selected)
        }
        checkWin()
    }

    fun erase() {
        val s = _state.value
        if (s.selected < 0 || s.isWon || s.isLost) return
        val cell = s.cells[s.selected]
        if (cell.isGiven || (cell.value == 0 && cell.notes.isEmpty())) return
        pushUndo()
        updateCell(s.selected) { CellState() }
    }

    fun toggleNotesMode() = _state.update { it.copy(notesMode = !it.notesMode) }

    fun undo() {
        val snap = undoStack.removeLastOrNull() ?: return
        _state.update {
            it.copy(cells = snap.cells, mistakes = snap.mistakes, isWon = false,
                canUndo = undoStack.isNotEmpty())
        }
    }

    fun hint() {
        val s = _state.value
        val sol = solution ?: return
        if (s.isGenerating || s.isWon || s.isLost) return
        if (appSettings.value.hintLimit && s.hintsUsed >= 3) return
        // подсказка заполняет выбранную пустую клетку, либо первую пустую
        val target = if (s.selected >= 0 && !s.cells[s.selected].isGiven &&
            s.cells[s.selected].value != sol[s.selected]) s.selected
        else (0 until Boards.CELLS).firstOrNull { i ->
            !s.cells[i].isGiven && s.cells[i].value != sol[i]
        } ?: return
        pushUndo()
        updateCell(target) { CellState(value = sol[target], isGiven = false) }
        clearNotesAround(target, sol[target])
        _state.update { it.copy(hintsUsed = it.hintsUsed + 1, selected = target) }
        flashCompletedUnits(target)
        checkWin()
    }

    // --- сохранение / восстановление ---

    private fun restore(saved: SavedGame) {
        solution = saved.solution
        val restoredCells = List(Boards.CELLS) { i ->
            val value = saved.values[i]
            CellState(
                value = value,
                isGiven = saved.givens[i] != 0,
                notes = maskToSet(saved.notes[i]),
                isError = value != 0 && saved.givens[i] == 0 && value != saved.solution[i] &&
                        _state.value.highlightErrors,
            )
        }
        _state.update {
            it.copy(
                cells = restoredCells,
                completedUnits = computeCompletedUnits(restoredCells, saved.solution),
                difficulty = saved.difficulty,
                mistakes = saved.mistakes,
                hintsUsed = saved.hintsUsed,
                elapsedSeconds = saved.elapsedSeconds,
                isGenerating = false,
                isWon = false,
                selected = -1,
                canUndo = false,
            )
        }
        startTimer()
    }

    @OptIn(FlowPreview::class)
    private fun startAutosave() {
        viewModelScope.launch {
            _state.debounce(500).collect { s ->
                val sol = solution ?: return@collect
                if (s.isGenerating) return@collect
                if (s.isWon || s.isLost) {
                    storage.clearGame()
                    return@collect
                }
                storage.saveGame(s.toSavedGame(sol))
            }
        }
    }

    private fun GameUiState.toSavedGame(sol: Board) = SavedGame(
        difficulty = difficulty,
        givens = Board(Boards.CELLS) { i -> if (cells[i].isGiven) cells[i].value else 0 },
        values = Board(Boards.CELLS) { i -> cells[i].value },
        notes = IntArray(Boards.CELLS) { i -> setToMask(cells[i].notes) },
        solution = sol,
        mistakes = mistakes,
        hintsUsed = hintsUsed,
        elapsedSeconds = elapsedSeconds,
    )

    private fun setToMask(set: Set<Int>): Int = set.fold(0) { acc, d -> acc or (1 shl d) }

    private fun maskToSet(mask: Int): Set<Int> =
        (1..9).filter { mask and (1 shl it) != 0 }.toSet()

    /** Юниты (строка/колонка/блок), заполненные полностью и верно. */
    private fun computeCompletedUnits(cells: List<CellState>, sol: Board): Set<UnitRef> {
        val units = mutableSetOf<UnitRef>()
        for (i in 0 until 9) {
            if ((0 until 9).all { c -> cells[i * 9 + c].value == sol[i * 9 + c] }) {
                units += UnitRef.Row(i)
            }
            if ((0 until 9).all { r -> cells[r * 9 + i].value == sol[r * 9 + i] }) {
                units += UnitRef.Col(i)
            }
            val br = (i / 3) * 3
            val bc = (i % 3) * 3
            if ((0 until 3).all { r ->
                    (0 until 3).all { c ->
                        cells[(br + r) * 9 + bc + c].value == sol[(br + r) * 9 + bc + c]
                    }
                }) {
                units += UnitRef.Box(i)
            }
        }
        return units
    }

    /** Помечает свежезавершённые юниты клетки [index] для вспышки-анимации. */
    private fun flashCompletedUnits(index: Int) {
        val s = _state.value
        val sol = solution ?: return
        val row = Boards.rowOf(index)
        val col = Boards.colOf(index)
        val box = Boards.boxOf(index)
        val br = (box / 3) * 3
        val bc = (box % 3) * 3
        val units = mutableSetOf<UnitRef>()
        if ((0 until 9).all { c -> s.cells[row * 9 + c].value == sol[row * 9 + c] }) {
            units += UnitRef.Row(row)
        }
        if ((0 until 9).all { r -> s.cells[r * 9 + col].value == sol[r * 9 + col] }) {
            units += UnitRef.Col(col)
        }
        if ((0 until 3).all { r ->
                (0 until 3).all { c ->
                    s.cells[(br + r) * 9 + bc + c].value == sol[(br + r) * 9 + bc + c]
                }
            }) {
            units += UnitRef.Box(box)
        }
        val fresh = units - s.completedUnits
        if (fresh.isNotEmpty()) {
            _state.update {
                it.copy(completedUnits = it.completedUnits + units,
                    flashUnits = fresh, flashSeq = it.flashSeq + 1)
            }
        }
    }

    // --- внутреннее ---

    private fun checkWin() {
        val s = _state.value
        val sol = solution ?: return
        val won = (0 until Boards.CELLS).all { s.cells[it].value == sol[it] }
        if (won) {
            timerJob?.cancel()
            _state.update { it.copy(isWon = true) }
            buzz(win = true)
            viewModelScope.launch {
                storage.recordWin(s.difficulty, seconds = s.elapsedSeconds)
                if (s.isDaily) {
                    storage.recordDailyWin(java.time.LocalDate.now().toString(), s.elapsedSeconds)
                }
            }
        }
    }

    private fun pushUndo() {
        undoStack.addLast(Snapshot(_state.value.cells, _state.value.mistakes))
        if (undoStack.size > 200) undoStack.removeFirst()
        _state.update { it.copy(canUndo = true) }
    }

    private fun updateCell(index: Int, transform: (CellState) -> CellState) {
        _state.update { st ->
            st.copy(cells = st.cells.toMutableList().also { it[index] = transform(it[index]) })
        }
    }

    private fun clearNotesAround(index: Int, digit: Int) {
        val row = Boards.rowOf(index)
        val col = Boards.colOf(index)
        val boxRow = (row / 3) * 3
        val boxCol = (col / 3) * 3
        _state.update { st ->
            st.copy(cells = st.cells.mapIndexed { i, cell ->
                val sameRow = Boards.rowOf(i) == row
                val sameCol = Boards.colOf(i) == col
                val sameBox = Boards.rowOf(i) in boxRow until boxRow + 3 &&
                        Boards.colOf(i) in boxCol until boxCol + 3
                if ((sameRow || sameCol || sameBox) && digit in cell.notes) {
                    cell.copy(notes = cell.notes - digit)
                } else cell
            })
        }
    }

    private fun startTimer() {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000)
                _state.update { it.copy(elapsedSeconds = it.elapsedSeconds + 1) }
            }
        }
    }
}
