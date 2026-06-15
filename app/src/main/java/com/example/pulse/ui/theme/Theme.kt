package com.example.pulse.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryAccent,
    secondary = SecondaryText,
    tertiary = AlertRed,
    background = DarkBackground,
    surface = SurfaceCard,
    onPrimary = PrimaryText,
    onSecondary = DarkBackground,
    onTertiary = PrimaryText,
    onBackground = PrimaryText,
    onSurface = PrimaryText
)

private val LightColorScheme = lightColorScheme(
    primary = PrimaryAccent,
    secondary = Color(0xFF555555),
    tertiary = AlertRed,
    background = Color(0xFFF9F9F9),
    surface = Color(0xFFEEEEEE),
    onPrimary = Color.White,
    onSecondary = Color(0xFF141414),
    onTertiary = Color.White,
    onBackground = Color(0xFF121212),
    onSurface = Color(0xFF121212)
)

private val AmoledColorScheme = darkColorScheme(
    primary = PrimaryAccent,
    secondary = SecondaryText,
    tertiary = AlertRed,
    background = Color(0xFF000000),
    surface = Color(0xFF000000),
    surfaceVariant = Color(0xFF111111),
    onPrimary = PrimaryText,
    onSecondary = DarkBackground,
    onTertiary = PrimaryText,
    onBackground = PrimaryText,
    onSurface = PrimaryText
)

@Composable
fun PulseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    isAmoled: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        isAmoled -> AmoledColorScheme
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
