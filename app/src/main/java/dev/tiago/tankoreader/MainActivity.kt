package dev.tiago.tankoreader

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewTreeObserver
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import dev.tiago.tankoreader.data.prefs.ThemeMode
import dev.tiago.tankoreader.ui.navigation.Route
import dev.tiago.tankoreader.ui.navigation.TankoNavHost
import dev.tiago.tankoreader.ui.theme.TankoReaderTheme
import dev.tiago.tankoreader.ui.theme.isDark

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    /** Set once the themed UI is composed; until then the first frame is held back. */
    private var contentReady = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        holdFirstFrameUntilContentReady()
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            when (val current = state) {
                // Preferences not loaded yet: the first frame is held (splash / window background stays).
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

    /**
     * Keeps the splash (Android 12+) or the window background on screen until the UI with the
     * user's theme is composed, so no frame is drawn with the wrong background.
     */
    private fun holdFirstFrameUntilContentReady() {
        val content = findViewById<View>(android.R.id.content)
        content.viewTreeObserver.addOnPreDrawListener(
            object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    if (!contentReady) return false
                    content.viewTreeObserver.removeOnPreDrawListener(this)
                    return true
                }
            },
        )
    }

    /**
     * Android 12+: the system persists the splash theme, so the next cold start already shows the
     * right background. The manifest default is the dark theme, which is also the app default.
     */
    private fun persistSplashTheme(themeMode: ThemeMode) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        splashScreen.setSplashScreenTheme(splashThemeFor(themeMode))
    }

    @StyleRes
    private fun splashThemeFor(themeMode: ThemeMode): Int = when (themeMode) {
        ThemeMode.DARK -> R.style.Theme_TankoReader
        ThemeMode.LIGHT -> R.style.Theme_TankoReader_Light
        ThemeMode.SYSTEM -> R.style.Theme_TankoReader_System
    }
}
