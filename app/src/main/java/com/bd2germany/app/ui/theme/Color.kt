package com.bd2germany.app.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** The website's colours (docs/css/style.css): navy, white and a little red, after German station signs. */
class Palette(
    val navy: Color,
    val background: Color,
    val card: Color,
    val cardAlt: Color,
    val ink: Color,
    val inkMuted: Color,
    val outline: Color,
    val primary: Color,
    val onPrimary: Color,
    val primarySoft: Color,
    val accent: Color,
    val good: Color,
    val warn: Color,
    val danger: Color,
    val info: Color,
    val gold: Color,
)

val LightPalette = Palette(
    navy = Color(0xFF0A1F44),
    background = Color(0xFFF2F5FA),
    card = Color.White,
    cardAlt = Color(0xFFE9EFF8),
    ink = Color(0xFF0E1B33),
    inkMuted = Color(0xFF52617A),
    outline = Color(0xFFD5DEEB),
    primary = Color(0xFF143B7A),
    onPrimary = Color.White,
    primarySoft = Color(0xFFDFE9F8),
    accent = Color(0xFFC8102E),
    good = Color(0xFF14713F),
    warn = Color(0xFF8A5200),
    danger = Color(0xFFB3192C),
    info = Color(0xFF0F6480),
    gold = Color(0xFFE0A100),
)

val DarkPalette = Palette(
    navy = Color(0xFF0D1B35),
    background = Color(0xFF081121),
    card = Color(0xFF101D34),
    cardAlt = Color(0xFF1A2A47),
    ink = Color(0xFFE8EEF8),
    inkMuted = Color(0xFFA2B2CB),
    outline = Color(0xFF263A5B),
    primary = Color(0xFF94B9F7),
    onPrimary = Color(0xFF07142B),
    primarySoft = Color(0xFF1B3158),
    accent = Color(0xFFE0304C),
    good = Color(0xFF69D69B),
    warn = Color(0xFFF0BE55),
    danger = Color(0xFFFF8794),
    info = Color(0xFF6FCBE6),
    gold = Color(0xFFF0BE55),
)

/** Follows the phone's light or dark mode, set by BD2GermanyTheme. */
internal var palette by mutableStateOf(LightPalette)

// Read these where they are used, not in a top-level val: they change with light and dark mode.

/** Page headers. Always dark, so text on it is always white. */
val Navy: Color get() = palette.navy

/** Text, icons and marks in the brand colour, and filled buttons with [OnPrimary] on top. */
val Primary: Color get() = palette.primary
val OnPrimary: Color get() = palette.onPrimary
val PrimarySoft: Color get() = palette.primarySoft

/** The little red. For decoration; problems use [Danger]. */
val Accent: Color get() = palette.accent
val Good: Color get() = palette.good
val Warn: Color get() = palette.warn
val Danger: Color get() = palette.danger
val Info: Color get() = palette.info
val Gold: Color get() = palette.gold
val Ink: Color get() = palette.ink
val InkMuted: Color get() = palette.inkMuted
val Outline: Color get() = palette.outline

/** The red that is readable on [Navy] in both modes, as in the website's logo. */
val RedOnNavy = Color(0xFFFF5A70)
val MutedOnNavy = Color(0xFFB4C4E0)
