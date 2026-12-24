package dev.tiago.tankoreader

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.annotation.StyleRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import dev.tiago.tankoreader.data.prefs.ThemeMode
import dev.tiago.tankoreader.domain.repository.LibraryScanner
import dev.tiago.tankoreader.ui.navigation.Route
import dev.tiago.tankoreader.ui.navigation.TankoNavHost
import dev.tiago.tankoreader.ui.theme.TankoReaderTheme
import dev.tiago.tankoreader.ui.theme.isDark
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    @Inject lateinit var scanner: LibraryScanner

    /** Set once the themed UI is composed; until then the splash stays on screen. */
    private var contentReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        // Before super.onCreate: shows the splash and then switches to postSplashScreenTheme.
        // The splash leaves as soon as the UI with the user's theme is composed (no artificial delay),
        // so no frame is drawn with the wrong background.
        installSplashScreen().setKeepOnScreenCondition { !contentReady }
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            when (val current = state) {
                // Preferences not loaded yet: the splash stays.
                MainUiState.Loading -> Unit
                is MainUiState.Ready -> {
                    val prefs = current.preferences
                    // Start destination is decided once; later preference changes must not reset navigation.
                    val start = remember {
                        if (prefs.onboardingCompleted) Route.Library() else Route.Onboarding
                    }
                    val darkTheme = prefs.themeMode.isDark()
                    LaunchedEffect(prefs.themeMode) { persistSplashTheme(prefs.themeMode) }
                    // System bar icons follow the app theme, not the system one.
                    DisposableEffect(darkTheme) {
                        val style = if (darkTheme) {
                            SystemBarStyle.dark(Color.TRANSPARENT)
                        } else {
                            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                        }
                        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                        onDispose {}
                    }
                    TankoReaderTheme(themeMode = prefs.themeMode, dynamicAccent = prefs.dynamicAccent) {
                        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                            TankoNavHost(startDestination = start)
                        }
                    }
                    SideEffect { contentReady = true }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        scanner.onAppForeground()
    }

    override fun onStop() {
        // A rotation recreates the activity without the user ever leaving the app.
        if (!isChangingConfigurations) scanner.onAppBackground()
        super.onStop()
    }

    /**
     * Android 12+: the system persists the splash theme, so the next cold start already shows the
     * right background and icon colors. The manifest default is the dark splash, which is also the
     * app default.
     */
    private fun persistSplashTheme(themeMode: ThemeMode) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        splashScreen.setSplashScreenTheme(splashThemeFor(themeMode))
    }

    @StyleRes
    private fun splashThemeFor(themeMode: ThemeMode): Int = when (themeMode) {
        ThemeMode.DARK -> R.style.Theme_TankoReader_Starting
        ThemeMode.LIGHT -> R.style.Theme_TankoReader_Starting_Light
        ThemeMode.SYSTEM -> R.style.Theme_TankoReader_Starting_System
    }
}
