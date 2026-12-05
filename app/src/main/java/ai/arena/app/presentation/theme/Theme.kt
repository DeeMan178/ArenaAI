package ai.arena.app.presentation.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Строгая тёмная тема: фон #000000, поверхности #131314 / #1E1F20,
 * акцент #A8C7FA. Динамические цвета Material You отключены намеренно.
 */
private val ArenaDarkColors = darkColorScheme(
    primary = AccentBlue,
    onPrimary = OnAccent,
    primaryContainer = ColorTokens.PrimaryContainer,
    onPrimaryContainer = AccentBlueSoft,
    inversePrimary = AccentBlue,

    secondary = AccentViolet,
    onSecondary = OnAccent,
    secondaryContainer = ColorTokens.SecondaryContainer,
    onSecondaryContainer = AccentBlueSoft,

    tertiary = SuccessGreen,
    onTertiary = OnAccent,

    background = PureBlack,
    onBackground = TextPrimary,

    surface = PureBlack,
    onSurface = TextPrimary,
    surfaceVariant = Graphite,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = PureBlack,
    surfaceContainerLow = ColorTokens.SurfaceLow,
    surfaceContainer = Graphite,
    surfaceContainerHigh = SurfaceDark,
    surfaceContainerHighest = SurfaceDarkElevated,

    error = ErrorRed,
    onError = ColorTokens.OnError,
    errorContainer = ColorTokens.ErrorContainer,
    onErrorContainer = ColorTokens.OnErrorContainer,

    outline = ColorTokens.Outline,
    outlineVariant = DividerDark,
    scrim = PureBlack,
    surfaceTint = AccentBlue,
    inverseSurface = TextPrimary,
    inverseOnSurface = PureBlack,
)

private object ColorTokens {
    val PrimaryContainer = androidx.compose.ui.graphics.Color(0xFF1E2A44)
    val SecondaryContainer = androidx.compose.ui.graphics.Color(0xFF2A2350)
    val SurfaceLow = androidx.compose.ui.graphics.Color(0xFF0B0B0C)
    val OnError = androidx.compose.ui.graphics.Color(0xFF3B0000)
    val ErrorContainer = androidx.compose.ui.graphics.Color(0xFF3A1414)
    val OnErrorContainer = androidx.compose.ui.graphics.Color(0xFFFFDADA)
    val Outline = androidx.compose.ui.graphics.Color(0xFF3C4043)
}

@Composable
fun ArenaTheme(content: @Composable () -> Unit) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            // Иконки системных панелей всегда светлые — фон под ними чёрный.
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = false
                isAppearanceLightNavigationBars = false
            }
        }
    }

    MaterialTheme(
        colorScheme = ArenaDarkColors,
        typography = ArenaTypography,
        content = content,
    )
}
