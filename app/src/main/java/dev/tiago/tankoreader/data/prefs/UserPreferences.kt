package dev.tiago.tankoreader.data.prefs

enum class ThemeMode { LIGHT, DARK, SYSTEM }

/** Global preferences stored in DataStore. Per-series settings live in Room. */
data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val dynamicAccent: Boolean = false,
    val onboardingCompleted: Boolean = false,
    /** "Travar orientação" in the reader. Global, not per series (AGENTS.md §5). */
    val lockOrientation: Boolean = false,
)
