package dev.tiago.tankoreader.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import dev.tiago.tankoreader.R

// Fonts are bundled in res/font (variable TTFs, OFL). No downloadable fonts: the app is 100% offline.

private fun variableFont(resId: Int, weight: FontWeight) = Font(
    resId = resId,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

val InterTight = FontFamily(
    variableFont(R.font.inter_tight, FontWeight.SemiBold),
    variableFont(R.font.inter_tight, FontWeight.Bold),
    variableFont(R.font.inter_tight, FontWeight.ExtraBold),
)

val Inter = FontFamily(
    variableFont(R.font.inter, FontWeight.Normal),
    variableFont(R.font.inter, FontWeight.Medium),
    variableFont(R.font.inter, FontWeight.SemiBold),
)

private fun style(
    family: FontFamily,
    weight: FontWeight,
    size: Int,
    lineHeight: Int,
    letterSpacing: Double = 0.0,
) = TextStyle(
    fontFamily = family,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = letterSpacing.sp,
)

/** Typography from design-tokens.md, section 2. */
val TankoTypography = Typography(
    displaySmall = style(InterTight, FontWeight.SemiBold, 36, 44, -0.72),
    headlineMedium = style(InterTight, FontWeight.SemiBold, 28, 36, -0.42),
    headlineSmall = style(InterTight, FontWeight.SemiBold, 24, 32, -0.24),
    titleLarge = style(InterTight, FontWeight.SemiBold, 22, 28, -0.22),
    titleMedium = style(Inter, FontWeight.SemiBold, 16, 24),
    titleSmall = style(Inter, FontWeight.SemiBold, 14, 20),
    bodyLarge = style(Inter, FontWeight.Normal, 16, 24),
    bodyMedium = style(Inter, FontWeight.Normal, 14, 20),
    bodySmall = style(Inter, FontWeight.Normal, 12, 16),
    labelLarge = style(Inter, FontWeight.SemiBold, 14, 20, 0.14),
    labelMedium = style(Inter, FontWeight.Medium, 12, 16, 0.24),
    labelSmall = style(Inter, FontWeight.Medium, 11, 16, 0.66),
)

/** Extra styles outside Material's [Typography]. Apply uppercase / color at the call site. */
object TankoTextStyles {
    /** Group labels ("CONTINUAR LENDO"): uppercase, color onSurfaceVariant. */
    val overline = style(Inter, FontWeight.SemiBold, 11, 16, 1.54)

    /** App bar wordmark: "Tanko" in onSurface + "Reader" in onSurfaceFaint. */
    val wordmark = style(InterTight, FontWeight.Bold, 20, 28, -0.6)

    /** Tabular figures for counters and page numbers. */
    const val TABULAR_NUMBERS = "tnum"
}
