package dev.tiago.tankoreader.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalContext
import dev.tiago.tankoreader.data.prefs.ThemeMode

/** Dynamic color exists only on Android 12+; below that the option is hidden. */
val isDynamicAccentSupported: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** Resolves [ThemeMode] to dark or light for the current configuration. */
@Composable
fun ThemeMode.isDark(): Boolean = when (this) {
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
}

/**
 * App theme. Neutrals are fixed (pure black background in dark). With [dynamicAccent] on Android 12+,
 * only the tertiary roles (the accent) come from the system dynamic scheme.
 */
@Composable
fun TankoReaderTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    dynamicAccent: Boolean = false,
    content: @Composable () -> Unit,
) {
    val darkTheme = themeMode.isDark()
    val baseScheme = if (darkTheme) AmoledDarkColorScheme else AmoledLightColorScheme
    val baseExtras = if (darkTheme) DarkTankoColors else LightTankoColors

    val (colorScheme, extras) = if (dynamicAccent && isDynamicAccentSupported) {
        val context = LocalContext.current
        val dynamic = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        // Snackbar sits on inverseSurface, so its accent comes from the opposite dynamic scheme.
        val opposite = if (darkTheme) dynamicLightColorScheme(context) else dynamicDarkColorScheme(context)
        baseScheme.withAccentFrom(dynamic) to baseExtras.copy(inverseAccent = opposite.tertiary)
    } else {
        baseScheme to baseExtras
    }

    CompositionLocalProvider(LocalTankoColors provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TankoTypography,
            shapes = TankoShapes,
            content = content,
        )
    }
}

private fun ColorScheme.withAccentFrom(dynamic: ColorScheme): ColorScheme = copy(
    tertiary = dynamic.tertiary,
    onTertiary = dynamic.onTertiary,
    tertiaryContainer = dynamic.tertiaryContainer,
    onTertiaryContainer = dynamic.onTertiaryContainer,
)

/** Access to the extra tokens: `TankoTheme.colors.onSurfaceFaint`. */
object TankoTheme {
    val colors: TankoColors
        @Composable
        @ReadOnlyComposable
        get() = LocalTankoColors.current
}

/**
 * The reader is always black, also in the light theme. Keeps the current accent (fixed or dynamic)
 * and forces the dark neutrals.
 */
@Composable
fun ReaderTheme(content: @Composable () -> Unit) {
    val accent = MaterialTheme.colorScheme
    val isLight = accent.background != AmoledDarkColorScheme.background
    val scheme = if (isLight) {
        AmoledDarkColorScheme
    } else {
        AmoledDarkColorScheme.withAccentFrom(accent)
    }
    CompositionLocalProvider(LocalTankoColors provides DarkTankoColors) {
        MaterialTheme(colorScheme = scheme, typography = TankoTypography, shapes = TankoShapes, content = content)
    }
}
