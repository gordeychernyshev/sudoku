package com.sudoku.game

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.sudoku.game.data.AppSettings
import com.sudoku.game.data.ThemeMode
import com.sudoku.game.ui.GameScreen
import com.sudoku.game.ui.GameViewModel
import com.sudoku.game.ui.LocalIsDark
import com.sudoku.game.ui.MenuScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val vm: GameViewModel = viewModel()
            val settings by vm.appSettings.collectAsState()

            val dark = when (settings.theme) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }
            StatusBarEffect(settings)

            CompositionLocalProvider(LocalIsDark provides dark) {
                MaterialTheme(
                    colorScheme = if (dark) darkColorScheme() else lightColorScheme(),
                ) {
                    Scaffold(modifier = Modifier.fillMaxSize()) { padding ->
                        Box(Modifier.padding(padding)) {
                            AppRoot(vm)
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun StatusBarEffect(settings: AppSettings) {
        LaunchedEffect(settings.hideStatusBar) {
            val controller: WindowInsetsControllerCompat =
                WindowCompat.getInsetsController(window, window.decorView)
            if (settings.hideStatusBar) {
                controller.systemBarsBehavior =
                    WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }
}

private enum class Screen { MENU, GAME }

@Composable
private fun AppRoot(vm: GameViewModel) {
    var screen by remember { mutableStateOf(Screen.MENU) }
    when (screen) {
        Screen.MENU -> MenuScreen(vm = vm, onPlay = { screen = Screen.GAME })
        Screen.GAME -> GameScreen(vm = vm, onMenu = { screen = Screen.MENU })
    }
}
