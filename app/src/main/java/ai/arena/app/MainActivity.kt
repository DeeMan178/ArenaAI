package ai.arena.app

import ai.arena.app.di.AppContainer
import ai.arena.app.presentation.navigation.ArenaNavHost
import ai.arena.app.presentation.theme.ArenaTheme
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

val LocalAppContainer = staticCompositionLocalOf<AppContainer> {
    error("AppContainer не инициализирован")
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Edge-to-edge: рисуем под системными панелями, фон — чистый AMOLED-чёрный.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
            navigationBarStyle = SystemBarStyle.dark(Color.Transparent.toArgb()),
        )

        val container = (application as ArenaApp).container
        setContent {
            ArenaTheme {
                CompositionLocalProvider(LocalAppContainer provides container) {
                    ArenaNavHost(container)
                }
            }
        }
    }
}
