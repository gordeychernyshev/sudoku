package com.sudoku.game.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sudoku.core.Difficulty
import com.sudoku.game.R
import com.sudoku.game.data.ThemeMode

@Composable
fun MenuScreen(vm: GameViewModel, onPlay: () -> Unit) {
    val palette = SudokuTheme.current()
    val savedDifficulty by vm.savedGameDifficulty.collectAsState(initial = null)
    val appSettings by vm.appSettings.collectAsState()
    var showNewGameDialog by remember { mutableStateOf(false) }
    var showStatsDialog by remember { mutableStateOf(false) }
    var showSettingsDialog by remember { mutableStateOf(false) }
    var showExitDialog by remember { mutableStateOf(false) }
    val activity = LocalContext.current as? android.app.Activity

    BackHandler {
        if (appSettings.exitConfirm) showExitDialog = true else activity?.finish()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(32.dp))
        Text(
            stringResource(R.string.app_name),
            fontSize = 36.sp,
            fontWeight = FontWeight.Bold,
            color = palette.givenText,
        )
        Spacer(Modifier.height(40.dp))

        savedDifficulty?.let { d ->
            MenuTile(
                title = stringResource(R.string.menu_continue),
                subtitle = stringResource(d.labelRes()),
                palette = palette,
                accent = true,
            ) {
                vm.continueSavedGame()
                onPlay()
            }
            Spacer(Modifier.height(12.dp))
        }

        MenuTile(stringResource(R.string.menu_new_game), stringResource(R.string.menu_new_game_sub), palette) {
            showNewGameDialog = true
        }
        Spacer(Modifier.height(12.dp))
        val dailyStatus by vm.dailyStatus.collectAsState(initial = "" to 0L)
        MenuTile(
            stringResource(R.string.menu_daily),
            if (dailyStatus.second > 0) stringResource(R.string.menu_daily_done, formatSeconds(dailyStatus.second))
            else stringResource(R.string.menu_daily_todo),
            palette,
        ) {
            vm.newDailyChallenge()
            onPlay()
        }
        Spacer(Modifier.height(12.dp))
        MenuTile(stringResource(R.string.menu_stats), stringResource(R.string.menu_stats_sub), palette) {
            showStatsDialog = true
        }
        Spacer(Modifier.height(12.dp))
        MenuTile(stringResource(R.string.menu_settings), null, palette) {
            showSettingsDialog = true
        }
    }

    if (showNewGameDialog) {
        NewGameDialog(
            onDismiss = { showNewGameDialog = false },
            onPick = { d ->
                showNewGameDialog = false
                vm.newGame(d)
                onPlay()
            },
        )
    }
    if (showStatsDialog) {
        StatsDialog(vm = vm, onDismiss = { showStatsDialog = false })
    }
    if (showSettingsDialog) {
        SettingsDialog(vm = vm, onDismiss = { showSettingsDialog = false })
    }
    if (showExitDialog) {
        AlertDialog(
            onDismissRequest = { showExitDialog = false },
            title = { Text(stringResource(R.string.exit_title)) },
            text = { Text(stringResource(R.string.exit_message)) },
            confirmButton = {
                TextButton(onClick = { activity?.finish() }) { Text(stringResource(R.string.exit_yes)) }
            },
            dismissButton = {
                TextButton(onClick = { showExitDialog = false }) { Text(stringResource(R.string.exit_no)) }
            },
        )
    }
}

private fun formatSeconds(seconds: Long): String = "%d:%02d".format(seconds / 60, seconds % 60)

@Composable
private fun MenuTile(
    title: String,
    subtitle: String?,
    palette: SudokuPalette,
    accent: Boolean = false,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (accent) palette.accent else palette.padButton)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
    ) {
        Text(
            title,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (accent) palette.padButton else palette.givenText,
        )
        if (subtitle != null) {
            Text(
                subtitle,
                fontSize = 13.sp,
                color = if (accent) palette.padButton.copy(alpha = 0.8f) else palette.noteText,
            )
        }
    }
}

@Composable
private fun SettingsDialog(vm: GameViewModel, onDismiss: () -> Unit) {
    val settings by vm.appSettings.collectAsState()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.menu_settings)) },
        text = {
            Column {
                SettingSwitch(stringResource(R.string.settings_errors), settings.highlightErrors) {
                    vm.updateSettings(settings.copy(highlightErrors = it))
                }
                SettingSwitch(stringResource(R.string.settings_hide_timer), settings.hideTimer) {
                    vm.updateSettings(settings.copy(hideTimer = it))
                }
                SettingSwitch(stringResource(R.string.settings_hide_status_bar), settings.hideStatusBar) {
                    vm.updateSettings(settings.copy(hideStatusBar = it))
                }
                SettingSwitch(stringResource(R.string.settings_exit_confirm), settings.exitConfirm) {
                    vm.updateSettings(settings.copy(exitConfirm = it))
                }
                SettingSwitch(stringResource(R.string.settings_mistake_limit), settings.mistakeLimit) {
                    vm.updateSettings(settings.copy(mistakeLimit = it))
                }
                SettingSwitch(stringResource(R.string.settings_hint_limit), settings.hintLimit) {
                    vm.updateSettings(settings.copy(hintLimit = it))
                }
                SettingSwitch(stringResource(R.string.settings_haptics), settings.haptics) {
                    vm.updateSettings(settings.copy(haptics = it))
                }
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.settings_digits), fontWeight = FontWeight.Bold)
                listOf(
                    1f to R.string.digits_normal,
                    1.15f to R.string.digits_large,
                    1.3f to R.string.digits_huge,
                ).forEach { (scale, labelRes) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                vm.updateSettings(settings.copy(digitScale = scale))
                            },
                    ) {
                        RadioButton(
                            selected = settings.digitScale == scale,
                            onClick = {
                                vm.updateSettings(settings.copy(digitScale = scale))
                            },
                        )
                        Text(stringResource(labelRes))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.settings_theme), fontWeight = FontWeight.Bold)
                ThemeMode.entries.forEach { mode ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                vm.updateSettings(settings.copy(theme = mode))
                            },
                    ) {
                        RadioButton(
                            selected = settings.theme == mode,
                            onClick = {
                                vm.updateSettings(settings.copy(theme = mode))
                            },
                        )
                        Text(
                            stringResource(
                                when (mode) {
                                    ThemeMode.SYSTEM -> R.string.theme_system
                                    ThemeMode.LIGHT -> R.string.theme_light
                                    ThemeMode.DARK -> R.string.theme_dark
                                }
                            )
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) } },
    )
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
