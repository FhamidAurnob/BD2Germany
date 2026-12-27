package com.bd2germany.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider

private fun Palette.on(base: ColorScheme) = base.copy(
    primary = primary,
    onPrimary = onPrimary,
    primaryContainer = primarySoft,
    onPrimaryContainer = ink,
    secondary = primary,
    onSecondary = onPrimary,
    secondaryContainer = primarySoft,
    onSecondaryContainer = ink,
    tertiary = accent,
    background = background,
    onBackground = ink,
    surface = card,
    onSurface = ink,
    surfaceVariant = cardAlt,
    onSurfaceVariant = inkMuted,
    // Dialogs, menus and sheets
    surfaceContainerLowest = card,
    surfaceContainerLow = card,
    surfaceContainer = card,
    surfaceContainerHigh = card,
    surfaceContainerHighest = cardAlt,
    surfaceTint = card,
    outline = outline,
    outlineVariant = outline,
    error = danger,
)

private val LightColors = LightPalette.on(lightColorScheme())
private val DarkColors = DarkPalette.on(darkColorScheme())

@Composable
fun BD2GermanyTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val next = if (dark) DarkPalette else LightPalette
    if (palette !== next) palette = next
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = AppTypography,
    ) {
        // Text placed straight on the page background, outside a card
        CompositionLocalProvider(LocalContentColor provides next.ink, content = content)
    }
}
