package dev.tiago.tankoreader.ui.theme

import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import dev.tiago.tankoreader.data.prefs.ThemeMode

/** Dynamic color exists only on Android 12+; below that the option is hidden. */
val isDynamicAccentSupported: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/** Whether "Cor do sistema no destaque" is in effect (option on and supported). */
private val LocalDynamicAccent = staticCompositionLocalOf { false }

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
    val useDynamic = dynamicAccent && isDynamicAccentSupported
    TankoColorsProvider(dark = themeMode.isDark(), dynamicAccent = useDynamic) {
        CompositionLocalProvider(LocalDynamicAccent provides useDynamic, content = content)
    }
}

/**
 * The reader is always black, also in the light theme: dark neutrals, keeping the accent choice
 * (fixed "brasa" or the dynamic dark accent).
 */
@Composable
fun ReaderTheme(content: @Composable () -> Unit) {
    TankoColorsProvider(dark = true, dynamicAccent = LocalDynamicAccent.current, content = content)
}

@Composable
private fun TankoColorsProvider(dark: Boolean, dynamicAccent: Boolean, content: @Composable () -> Unit) {
    val (colorScheme, extras) = if (dynamicAccent && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicAccentColors(LocalContext.current, dark)
    } else if (dark) {
        AmoledDarkColorScheme to DarkTankoColors
    } else {
        AmoledLightColorScheme to LightTankoColors
    }
    CompositionLocalProvider(LocalTankoColors provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = tankoTypography(LocalLayoutDirection.current),
            shapes = TankoShapes,
            content = content,
        )
    }
}

@RequiresApi(Build.VERSION_CODES.S)
private fun dynamicAccentColors(context: Context, dark: Boolean): Pair<ColorScheme, TankoColors> {
    val dynamicDark = dynamicDarkColorScheme(context)
    val dynamicLight = dynamicLightColorScheme(context)
    // Snackbar sits on inverseSurface, so its accent comes from the opposite dynamic scheme.
    return if (dark) {
        AmoledDarkColorScheme.withAccentFrom(dynamicDark) to
            DarkTankoColors.copy(inverseAccent = dynamicLight.tertiary)
    } else {
        AmoledLightColorScheme.withAccentFrom(dynamicLight) to
            LightTankoColors.copy(inverseAccent = dynamicDark.tertiary)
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
