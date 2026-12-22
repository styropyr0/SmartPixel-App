package com.matrix.smartpixel.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.matrix.smartpixel.R

val SystemFont = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold)
)

private fun style(size: Int, line: Int, weight: FontWeight, spacing: Double) =
    TextStyle(fontFamily = SystemFont, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight, letterSpacing = spacing.sp)

val Typography = Typography(
    displayLarge = style(34, 41, FontWeight.Bold, 0.4),
    headlineLarge = style(28, 34, FontWeight.Bold, 0.36),
    headlineMedium = style(22, 28, FontWeight.Bold, 0.35),
    titleLarge = style(20, 25, FontWeight.SemiBold, 0.38),
    titleMedium = style(17, 22, FontWeight.SemiBold, -0.4),
    bodyLarge = style(17, 22, FontWeight.Normal, -0.4),
    bodyMedium = style(15, 20, FontWeight.Normal, -0.24),
    bodySmall = style(13, 18, FontWeight.Normal, -0.08),
    labelLarge = style(17, 22, FontWeight.Medium, -0.4),
    labelMedium = style(13, 18, FontWeight.Medium, -0.08),
    labelSmall = style(11, 13, FontWeight.Medium, 0.07)
)
