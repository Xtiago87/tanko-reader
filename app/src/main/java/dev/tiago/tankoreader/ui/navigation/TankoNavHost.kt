package dev.tiago.tankoreader.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import dev.tiago.tankoreader.BuildConfig
import dev.tiago.tankoreader.ui.debug.RendererDebugScreen
import dev.tiago.tankoreader.ui.folders.LibraryFoldersScreen
import dev.tiago.tankoreader.ui.group.GroupScreen
import dev.tiago.tankoreader.ui.library.LibraryScreen
import dev.tiago.tankoreader.ui.onboarding.OnboardingRoute
import dev.tiago.tankoreader.ui.reader.ReaderScreen
import dev.tiago.tankoreader.ui.series.SeriesScreen
import dev.tiago.tankoreader.ui.settings.SettingsRoute

// Placeholder IDs until the library scan exists (Phase 4).
private const val SAMPLE_GROUP_ID = 1L
private const val SAMPLE_SERIES_ID = 2L
private const val SAMPLE_DOCUMENT_ID = 1L

/**
 * Navigates only while [entry] is the resumed destination. A second tap during the transition
 * (entry no longer resumed) is ignored, so double taps never stack the same screen twice.
 */
private fun NavController.navigateFrom(entry: NavBackStackEntry, route: Route) {
    if (entry.lifecycle.currentState == Lifecycle.State.RESUMED) navigate(route)
}

/** Back only from the resumed destination, so a double tap on "Voltar" pops just one screen. */
private fun NavController.popFrom(entry: NavBackStackEntry) {
    if (entry.lifecycle.currentState == Lifecycle.State.RESUMED) popBackStack()
}

@Composable
fun TankoNavHost(
    startDestination: Route,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
    ) {
        composable<Route.Onboarding> {
            // OnboardingViewModel already guarantees a single call; navigate unconditionally so the
            // jump is never dropped if the save finishes while the entry is not yet resumed.
            OnboardingRoute(
                onFinished = {
                    navController.navigate(Route.Library) {
                        popUpTo<Route.Onboarding> { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }
        composable<Route.Library> { entry ->
            LibraryScreen(
                onOpenGroup = { navController.navigateFrom(entry, Route.Group(SAMPLE_GROUP_ID)) },
                onOpenSeries = { navController.navigateFrom(entry, Route.Series(SAMPLE_SERIES_ID)) },
                onOpenSettings = { navController.navigateFrom(entry, Route.Settings) },
                onOpenRendererDebug = if (BuildConfig.DEBUG) {
                    { navController.navigateFrom(entry, Route.RendererDebug) }
                } else {
                    null
                },
            )
        }
        composable<Route.Group> { entry ->
            val route = entry.toRoute<Route.Group>()
            GroupScreen(
                folderId = route.folderId,
                onOpenSeries = { navController.navigateFrom(entry, Route.Series(SAMPLE_SERIES_ID)) },
                onBack = { navController.popFrom(entry) },
            )
        }
        composable<Route.Series> { entry ->
            val route = entry.toRoute<Route.Series>()
            SeriesScreen(
                folderId = route.folderId,
                onOpenChapter = { navController.navigateFrom(entry, Route.Reader(SAMPLE_DOCUMENT_ID)) },
                onBack = { navController.popFrom(entry) },
            )
        }
        composable<Route.Reader> { entry ->
            val route = entry.toRoute<Route.Reader>()
            ReaderScreen(documentId = route.documentId, onBack = { navController.popFrom(entry) })
        }
        composable<Route.Settings> { entry ->
            SettingsRoute(
                onOpenLibraryFolders = { navController.navigateFrom(entry, Route.LibraryFolders) },
                onBack = { navController.popFrom(entry) },
            )
        }
        composable<Route.LibraryFolders> { entry ->
            LibraryFoldersScreen(
                onBack = { navController.popFrom(entry) },
                // "Ajustes" in the rail goes back to Settings.
                onOpenSettings = { navController.popFrom(entry) },
            )
        }
        if (BuildConfig.DEBUG) {
            composable<Route.RendererDebug> { entry ->
                RendererDebugScreen(onBack = { navController.popFrom(entry) })
            }
        }
    }
}
