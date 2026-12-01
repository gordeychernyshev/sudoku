package com.sudoku.game.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.sudoku.core.Board
import com.sudoku.core.Boards
import com.sudoku.core.Difficulty
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "sudoku")

/** Сериализуемый слепок незавершённой партии. */
data class SavedGame(
    val difficulty: Difficulty,
    val givens: Board,
    val values: Board,
    /** Заметки: битмаска кандидатов (биты 1..9) на клетку. */
    val notes: IntArray,
    val solution: Board,
    val mistakes: Int,
    val hintsUsed: Int,
    val elapsedSeconds: Long,
) {
    override fun equals(other: Any?) = this === other
    override fun hashCode() = System.identityHashCode(this)
}

data class DifficultyStats(
    val played: Int = 0,
    val won: Int = 0,
    val bestSeconds: Long = 0,
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

data class AppSettings(
    val highlightErrors: Boolean = true,
    val hideStatusBar: Boolean = false,
    val hideTimer: Boolean = false,
    val exitConfirm: Boolean = true,
    val mistakeLimit: Boolean = false,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val haptics: Boolean = true,
    val hintLimit: Boolean = false,
    val digitScale: Float = 1f,
)

class GameStorage(private val context: Context) {

    // --- активная игра ---

    private val kDifficulty = stringPreferencesKey("game_difficulty")
    private val kGivens = stringPreferencesKey("game_givens")
    private val kValues = stringPreferencesKey("game_values")
    private val kNotes = stringPreferencesKey("game_notes")
    private val kSolution = stringPreferencesKey("game_solution")
    private val kMistakes = intPreferencesKey("game_mistakes")
    private val kHints = intPreferencesKey("game_hints")
    private val kElapsed = longPreferencesKey("game_elapsed")

    suspend fun saveGame(g: SavedGame) {
        context.dataStore.edit { p ->
            p[kDifficulty] = g.difficulty.name
            p[kGivens] = encodeBoard(g.givens)
            p[kValues] = encodeBoard(g.values)
            p[kNotes] = g.notes.joinToString("") { it.toString(16).padStart(3, '0') }
            p[kSolution] = encodeBoard(g.solution)
            p[kMistakes] = g.mistakes
            p[kHints] = g.hintsUsed
            p[kElapsed] = g.elapsedSeconds
        }
    }

    suspend fun loadGame(): SavedGame? = runCatching {
        val p = context.dataStore.data.first()
        val difficulty = p[kDifficulty]?.let { Difficulty.valueOf(it) } ?: return null
        val givens = decodeBoard(p[kGivens] ?: return null)
        val values = decodeBoard(p[kValues] ?: return null)
        val notesRaw = p[kNotes] ?: return null
        val solution = decodeBoard(p[kSolution] ?: return null)
        require(notesRaw.length == Boards.CELLS * 3)
        val notes = IntArray(Boards.CELLS) { notesRaw.substring(it * 3, it * 3 + 3).toInt(16) }
        SavedGame(
            difficulty = difficulty,
            givens = givens,
            values = values,
            notes = notes,
            solution = solution,
            mistakes = p[kMistakes] ?: 0,
            hintsUsed = p[kHints] ?: 0,
            elapsedSeconds = p[kElapsed] ?: 0,
        )
    }.getOrNull()

    suspend fun clearGame() {
        context.dataStore.edit { p ->
            listOf(kDifficulty, kGivens, kValues, kNotes, kSolution, kMistakes, kHints, kElapsed)
                .forEach { p.remove(it) }
        }
    }

    /** Сложность сохранённой незавершённой партии, null если её нет. */
    val savedGameDifficulty: Flow<Difficulty?> = context.dataStore.data.map { p ->
        p[kDifficulty]?.let { runCatching { Difficulty.valueOf(it) }.getOrNull() }
    }

    // --- настройки ---

    private val kHighlightErrors = booleanPreferencesKey("settings_highlight_errors")
    private val kHideStatusBar = booleanPreferencesKey("settings_hide_status_bar")
    private val kHideTimer = booleanPreferencesKey("settings_hide_timer")
    private val kExitConfirm = booleanPreferencesKey("settings_exit_confirm")
    private val kMistakeLimit = booleanPreferencesKey("settings_mistake_limit")
    private val kTheme = stringPreferencesKey("settings_theme")
    private val kHaptics = booleanPreferencesKey("settings_haptics")
    private val kHintLimit = booleanPreferencesKey("settings_hint_limit")
    private val kDigitScale = floatPreferencesKey("settings_digit_scale")

    val appSettings: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            highlightErrors = p[kHighlightErrors] ?: true,
            hideStatusBar = p[kHideStatusBar] ?: false,
            hideTimer = p[kHideTimer] ?: false,
            exitConfirm = p[kExitConfirm] ?: true,
            mistakeLimit = p[kMistakeLimit] ?: false,
            theme = p[kTheme]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            haptics = p[kHaptics] ?: true,
            hintLimit = p[kHintLimit] ?: false,
            digitScale = p[kDigitScale] ?: 1f,
        )
    }

    suspend fun updateSettings(s: AppSettings) {
        context.dataStore.edit { p ->
            p[kHighlightErrors] = s.highlightErrors
            p[kHideStatusBar] = s.hideStatusBar
            p[kHideTimer] = s.hideTimer
            p[kExitConfirm] = s.exitConfirm
            p[kMistakeLimit] = s.mistakeLimit
            p[kTheme] = s.theme.name
            p[kHaptics] = s.haptics
            p[kHintLimit] = s.hintLimit
            p[kDigitScale] = s.digitScale
        }
    }

    // --- вызов дня ---

    private fun kDaily(date: String) = longPreferencesKey("daily_$date")

    /** Время прохождения вызова дня на [date], 0 если не пройден. */
    val dailyStatus: Flow<Pair<String, Long>> = context.dataStore.data.map { p ->
        val today = java.time.LocalDate.now().toString()
        today to (p[kDaily(today)] ?: 0L)
    }

    suspend fun recordDailyWin(date: String, seconds: Long) {
        context.dataStore.edit { p -> p[kDaily(date)] = seconds }
    }

    // --- статистика ---
    private fun kPlayed(d: Difficulty) = intPreferencesKey("stats_${d.name}_played")
    private fun kWon(d: Difficulty) = intPreferencesKey("stats_${d.name}_won")
    private fun kBest(d: Difficulty) = longPreferencesKey("stats_${d.name}_best")

    suspend fun recordStarted(difficulty: Difficulty) {
        context.dataStore.edit { p ->
            p[kPlayed(difficulty)] = (p[kPlayed(difficulty)] ?: 0) + 1
        }
    }

    suspend fun recordWin(difficulty: Difficulty, seconds: Long) {
        context.dataStore.edit { p ->
            p[kWon(difficulty)] = (p[kWon(difficulty)] ?: 0) + 1
            val best = p[kBest(difficulty)] ?: 0
            if (best == 0L || seconds < best) p[kBest(difficulty)] = seconds
        }
    }

    val stats: Flow<Map<Difficulty, DifficultyStats>> = context.dataStore.data.map { p ->
        Difficulty.entries.associateWith { d ->
            DifficultyStats(
                played = p[kPlayed(d)] ?: 0,
                won = p[kWon(d)] ?: 0,
                bestSeconds = p[kBest(d)] ?: 0,
            )
        }
    }

    private fun encodeBoard(b: Board) = b.joinToString("") { it.toString() }

    private fun decodeBoard(s: String): Board {
        require(s.length == Boards.CELLS)
        return Board(Boards.CELLS) { s[it] - '0' }
    }
}
