package com.bd2germany.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = BdGreen,
    onPrimary = Color.White,
    secondary = DeGold,
    onSecondary = Ink,
    tertiary = BdRed,
    background = Surface,
    onBackground = Ink,
    surface = SurfaceCard,
    onSurface = Ink,
    onSurfaceVariant = InkMuted,
    outline = Outline,
    error = DeRed,
)

@Composable
fun BD2GermanyTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = AppTypography,
        content = content,
    )
}
