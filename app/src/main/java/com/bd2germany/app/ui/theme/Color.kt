package com.bd2germany.app.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Brand palette: Bangladesh green & red meet German gold on a deep night-sky navy.
val Navy950 = Color(0xFF070E20)
val Navy900 = Color(0xFF0B1630)
val Navy800 = Color(0xFF12224A)
val Navy700 = Color(0xFF1B2F63)

val BdGreen = Color(0xFF0FA36B)
val BdGreenLight = Color(0xFF34D399)
val BdRed = Color(0xFFF42A41)
val DeGold = Color(0xFFFFCE3A)
val DeRed = Color(0xFFDD0000)

val Ink = Color(0xFF0F172A)
val InkMuted = Color(0xFF64748B)
val Surface = Color(0xFFF7F8FC)
val SurfaceCard = Color(0xFFFFFFFF)
val Outline = Color(0xFFE2E8F0)

object Brand {
    val nightSky = Brush.verticalGradient(listOf(Navy950, Navy900, Navy800))
    val primaryButton = Brush.horizontalGradient(listOf(BdGreen, Color(0xFF14B8A6)))
    val goldAccent = Brush.horizontalGradient(listOf(DeGold, Color(0xFFFFA23A)))
    val header = Brush.linearGradient(listOf(Navy900, Navy700, Color(0xFF0E5A55)))
}
