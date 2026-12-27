package com.bd2germany.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.bd2germany.app.R

/** The website's typefaces (SIL Open Font License, assets/licences). Bangla text uses the phone's own font. */
private val Barlow = FontFamily(
    Font(R.font.barlow_regular, FontWeight.Normal),
    Font(R.font.barlow_medium, FontWeight.Medium),
    Font(R.font.barlow_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_bold, FontWeight.Bold),
)
private val BarlowHead = FontFamily(
    Font(R.font.barlow_semi_condensed_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_semi_condensed_bold, FontWeight.Bold),
)

private fun head(size: TextUnit, weight: FontWeight = FontWeight.Bold) = TextStyle(fontFamily = BarlowHead, fontWeight = weight, fontSize = size, lineHeight = size * 1.2f)
private fun text(size: TextUnit, lineHeight: TextUnit, weight: FontWeight = FontWeight.Normal) = TextStyle(fontFamily = Barlow, fontWeight = weight, fontSize = size, lineHeight = lineHeight)

val AppTypography = Typography(
    displaySmall = head(36.sp),
    headlineMedium = head(28.sp),
    headlineSmall = head(24.sp),
    titleLarge = head(22.sp),
    titleMedium = head(18.sp, FontWeight.SemiBold),
    titleSmall = head(16.sp, FontWeight.SemiBold),
    bodyLarge = text(17.sp, 24.sp),
    bodyMedium = text(15.sp, 21.sp),
    bodySmall = text(13.sp, 18.sp),
    labelLarge = text(15.sp, 20.sp, FontWeight.SemiBold),
    labelMedium = text(13.sp, 17.sp, FontWeight.Medium),
    labelSmall = text(12.sp, 16.sp, FontWeight.Medium),
)
