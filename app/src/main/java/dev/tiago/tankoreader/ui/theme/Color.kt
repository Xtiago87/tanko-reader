package dev.tiago.tankoreader.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Values come only from docs/design/design-tokens.md (section 1).

/** Accent ("brasa") used when the dynamic accent option is off. */
internal val BrasaDark = Color(0xFFFF6B3D)
internal val BrasaLight = Color(0xFFC2410C)

internal val AmoledDarkColorScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFF2F2F2),
    onPrimary = Color(0xFF000000),
    primaryContainer = Color(0xFF262626),
    onPrimaryContainer = Color(0xFFF2F2F2),
    inversePrimary = Color(0xFF0A0A0A),
    secondary = Color(0xFF9A9A9A),
    onSecondary = Color(0xFF000000),
    secondaryContainer = Color(0xFF1E1E1E),
    onSecondaryContainer = Color(0xFFF2F2F2),
    tertiary = BrasaDark,
    onTertiary = Color(0xFF000000),
    tertiaryContainer = Color(0xFF3A1A10),
    onTertiaryContainer = Color(0xFFFFDBCF),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF2F2F2),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF2F2F2),
    surfaceVariant = Color(0xFF1E1E1E),
    onSurfaceVariant = Color(0xFF9A9A9A),
    surfaceTint = Color.Transparent,
    inverseSurface = Color(0xFFF2F2F2),
    inverseOnSurface = Color(0xFF0A0A0A),
    error = Color(0xFFFF5A5F),
    onError = Color(0xFF000000),
    errorContainer = Color(0xFF2A0E10),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF2E2E2E),
    outlineVariant = Color(0xFF1C1C1C),
    scrim = Color(0xB8000000), // #000 at 72%
    surfaceBright = Color(0xFF262626),
    surfaceDim = Color(0xFF000000),
    surfaceContainerLowest = Color(0xFF0A0A0A),
    surfaceContainerLow = Color(0xFF111111),
    surfaceContainer = Color(0xFF171717),
    surfaceContainerHigh = Color(0xFF1E1E1E),
    surfaceContainerHighest = Color(0xFF262626),
)

internal val AmoledLightColorScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF0A0A0A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE0E0E0),
    onPrimaryContainer = Color(0xFF0A0A0A),
    inversePrimary = Color(0xFFF2F2F2),
    secondary = Color(0xFF5E5E5E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE8E8E8),
    onSecondaryContainer = Color(0xFF0A0A0A),
    tertiary = BrasaLight,
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFBE3D8),
    onTertiaryContainer = Color(0xFF4A1604),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF0A0A0A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0A0A0A),
    surfaceVariant = Color(0xFFE8E8E8),
    onSurfaceVariant = Color(0xFF5E5E5E),
    surfaceTint = Color.Transparent,
    inverseSurface = Color(0xFF1E1E1E),
    inverseOnSurface = Color(0xFFF2F2F2),
    error = Color(0xFFC62828),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFDECEC),
    onErrorContainer = Color(0xFF5F1010),
    outline = Color(0xFFD0D0D0),
    outlineVariant = Color(0xFFEAEAEA),
    scrim = Color(0x66000000), // #000 at 40%
    surfaceBright = Color(0xFFFFFFFF),
    surfaceDim = Color(0xFFE0E0E0),
    surfaceContainerLowest = Color(0xFFFAFAFA),
    surfaceContainerLow = Color(0xFFF4F4F4),
    surfaceContainer = Color(0xFFEEEEEE),
    surfaceContainerHigh = Color(0xFFE8E8E8),
    surfaceContainerHighest = Color(0xFFE0E0E0),
)

/** Tokens outside Material's [ColorScheme] ("Tokens extras" in design-tokens.md). */
@Immutable
data class TankoColors(
    val onSurfaceFaint: Color,
    val progressTrack: Color,
    val progressDone: Color,
    val readerBackground: Color,
    val readerScrim: Color,
    val coverStroke: Color,
    val inverseAccent: Color,
)

internal val DarkTankoColors = TankoColors(
    onSurfaceFaint = Color(0xFF767676),
    progressTrack = Color(0xFF262626),
    progressDone = Color(0xFF767676),
    readerBackground = Color(0xFF000000),
    readerScrim = Color(0xF0000000), // #000 at ~94%
    coverStroke = Color(0x0FFFFFFF), // #FFF at 6%
    inverseAccent = BrasaLight,
)

internal val LightTankoColors = TankoColors(
    onSurfaceFaint = Color(0xFF767676),
    progressTrack = Color(0xFFE3E3E3),
    progressDone = Color(0xFF767676),
    readerBackground = Color(0xFF000000),
    readerScrim = Color(0xF0000000),
    coverStroke = Color(0x0F000000), // #000 at 6%
    inverseAccent = BrasaDark,
)

val LocalTankoColors = staticCompositionLocalOf { DarkTankoColors }
