package com.monuk7735.nope.remote.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.monuk7735.nope.remote.R

/** Plus Jakarta Sans (SIL OFL 1.1, see licenses/PlusJakartaSans-OFL.txt). */
val Jakarta = FontFamily(
    Font(R.font.jakarta_regular, FontWeight.Normal),
    // Three weights only (regular / semibold / bold); Medium falls back to semibold.
    Font(R.font.jakarta_semibold, FontWeight.Medium),
    Font(R.font.jakarta_semibold, FontWeight.SemiBold),
    Font(R.font.jakarta_bold, FontWeight.Bold),
    Font(R.font.jakarta_bold, FontWeight.ExtraBold),
)

/** Tabular figures for numbers that change in place (volume, counts). */
val Mono = FontFamily(Font(R.font.space_mono, FontWeight.Normal))

private fun style(size: Int, line: Int, weight: FontWeight, tracking: Double = 0.0) = TextStyle(
    fontFamily = Jakarta,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = tracking.sp,
)

/*
 * Hierarchy comes from size + weight + opacity, not from bolding everything:
 * headlines are tight and bold, body text is regular, labels are medium with a little air.
 */
val AppTypography = Typography(
    displayLarge = style(56, 62, FontWeight.Bold, -1.5),
    displayMedium = style(44, 50, FontWeight.Bold, -1.0),
    displaySmall = style(36, 42, FontWeight.Bold, -0.8),
    headlineLarge = style(32, 38, FontWeight.Bold, -0.6),
    headlineMedium = style(28, 34, FontWeight.Bold, -0.5),
    headlineSmall = style(24, 30, FontWeight.Bold, -0.3),
    titleLarge = style(20, 26, FontWeight.SemiBold, -0.2),
    titleMedium = style(16, 22, FontWeight.SemiBold, -0.1),
    titleSmall = style(14, 20, FontWeight.SemiBold),
    bodyLarge = style(16, 24, FontWeight.Normal),
    bodyMedium = style(14, 20, FontWeight.Normal),
    bodySmall = style(12, 16, FontWeight.Normal, 0.1),
    labelLarge = style(14, 20, FontWeight.SemiBold, 0.1),
    labelMedium = style(12, 16, FontWeight.SemiBold, 0.3),
    labelSmall = style(11, 14, FontWeight.SemiBold, 0.6),
)
