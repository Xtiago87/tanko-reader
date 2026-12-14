package dev.tiago.tankoreader

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import dev.tiago.tankoreader.ui.navigation.Route
import dev.tiago.tankoreader.ui.navigation.TankoNavHost
import dev.tiago.tankoreader.ui.theme.TankoReaderTheme
import dev.tiago.tankoreader.ui.theme.isDark

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            when (val current = state) {
                // Window background is already black; nothing to draw until preferences load.
                MainUiState.Loading -> Unit
                is MainUiState.Ready -> {
                    val prefs = current.preferences
                    // Start destination is decided once; later preference changes must not reset navigation.
                    val start = remember {
                        if (prefs.onboardingCompleted) Route.Library else Route.Onboarding
                    }
                    val darkTheme = prefs.themeMode.isDark()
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
                }
            }
        }
    }
}
