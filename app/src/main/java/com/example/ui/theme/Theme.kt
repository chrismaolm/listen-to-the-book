package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.model.NightModePreference

private val LightColorScheme = lightColorScheme(
    primary = MinimalAccent,
    onPrimary = Color.White,
    primaryContainer = MinimalAccentContainer,
    onPrimaryContainer = MinimalOnAccentContainer,
    secondary = MinimalAccent,
    onSecondary = Color.White,
    secondaryContainer = MinimalBlueSoft,
    onSecondaryContainer = MinimalBlueDeep,
    tertiary = MinimalInk,
    onTertiary = Color.White,
    background = MinimalWhite,
    onBackground = MinimalTextPrimary,
    surface = MinimalOffWhite,
    onSurface = MinimalTextPrimary,
    surfaceVariant = MinimalSurfaceSoft,
    onSurfaceVariant = MinimalTextSecondary,
    surfaceContainerLowest = MinimalOffWhite,
    surfaceContainerLow = MinimalWhite,
    surfaceContainer = MinimalWhite,
    surfaceContainerHigh = MinimalSurfaceSoft,
    outline = MinimalHairline,
    outlineVariant = MinimalHairline,
    error = ErrorCrimson
)

private val DarkColorScheme = darkColorScheme(
    primary = NightForestTeal,
    onPrimary = Color(0xFF002119),
    primaryContainer = NightForestTealContainer,
    onPrimaryContainer = NightOnTealContainer,
    secondary = NightAmber,
    onSecondary = Color(0xFF3B2200),
    secondaryContainer = NightAmberContainer,
    onSecondaryContainer = NightOnAmberContainer,
    background = NightObsidian,
    onBackground = NightInkPrimary,
    surface = NightObsidian,
    onSurface = NightInkPrimary,
    surfaceVariant = NightSurfaceVariant,
    onSurfaceVariant = NightInkSecondary,
    surfaceContainerLowest = NightObsidian,
    surfaceContainerLow = NightSurface,
    surfaceContainer = NightCard,
    surfaceContainerHigh = NightSurfaceVariant,
    outline = NightOutline,
    outlineVariant = NightOutline
)

val EchoShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun EchoReaderTheme(
    nightModePreference: NightModePreference = NightModePreference.SYSTEM,
    content: @Composable () -> Unit
) {
    val isDark = when (nightModePreference) {
        NightModePreference.SYSTEM -> isSystemInDarkTheme()
        NightModePreference.DAY -> false
        NightModePreference.NIGHT -> true
    }

    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !isDark
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !isDark
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = EchoTypography,
        shapes = EchoShapes,
        content = content
    )
}
