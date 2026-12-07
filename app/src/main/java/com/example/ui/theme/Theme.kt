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
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val ThawraDarkColorScheme = darkColorScheme(
    primary = SyrianGreenLight,
    onPrimary = SyrianWhite,
    primaryContainer = SyrianGreenContainerDark,
    onPrimaryContainer = SyrianGreenContainerLight,
    secondary = SyrianRedLight,
    onSecondary = SyrianWhite,
    secondaryContainer = SyrianRedContainerDark,
    onSecondaryContainer = SyrianRedContainerLight,
    tertiary = BasaltGold,
    onTertiary = SyrianBlack,
    background = SyrianBlack,
    onBackground = NeutralTextDark,
    surface = SyrianCharcoal,
    onSurface = NeutralTextDark,
    surfaceVariant = SyrianSurfaceDark,
    onSurfaceVariant = NeutralTextMutedDark,
    surfaceContainerLowest = SyrianBlack,
    surfaceContainerLow = SyrianCharcoal,
    surfaceContainer = SyrianSurfaceDark,
    surfaceContainerHigh = SyrianCardDark,
    outline = OutlineDark,
    error = SyrianRedLight,
    onError = SyrianWhite
)

private val ThawraLightColorScheme = lightColorScheme(
    primary = SyrianGreen,
    onPrimary = SyrianWhite,
    primaryContainer = SyrianGreenContainerLight,
    onPrimaryContainer = SyrianGreenDark,
    secondary = SyrianRed,
    onSecondary = SyrianWhite,
    secondaryContainer = SyrianRedContainerLight,
    onSecondaryContainer = SyrianRed,
    tertiary = BasaltGold,
    onTertiary = SyrianBlack,
    background = SyrianOffWhite,
    onBackground = NeutralTextLight,
    surface = SyrianWhite,
    onSurface = NeutralTextLight,
    surfaceVariant = SyrianSurfaceLight,
    onSurfaceVariant = NeutralTextMutedLight,
    surfaceContainerLowest = SyrianWhite,
    surfaceContainerLow = SyrianOffWhite,
    surfaceContainer = SyrianSurfaceLight,
    surfaceContainerHigh = SyrianCardLight,
    outline = OutlineLight,
    error = SyrianRed,
    onError = SyrianWhite
)

val ThawraShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ThawraPlusTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    // Strictly enforce Syrian flag color palette (Green, White, Red, Black) without dynamic purple fallback
    val colorScheme = if (darkTheme) ThawraDarkColorScheme else ThawraLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
                WindowCompat.getInsetsController(window, view).isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ThawraTypography,
        shapes = ThawraShapes,
        content = content
    )
}
