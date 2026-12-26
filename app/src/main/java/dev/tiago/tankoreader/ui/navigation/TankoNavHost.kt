package dev.tiago.tankoreader.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import dev.tiago.tankoreader.ui.debug.debugDestinations
import dev.tiago.tankoreader.ui.debug.rendererDebugRoute
import dev.tiago.tankoreader.ui.folders.LibraryFoldersScreen
import dev.tiago.tankoreader.ui.group.GroupScreen
import dev.tiago.tankoreader.ui.library.LibraryLayout
import dev.tiago.tankoreader.ui.library.LibraryScreen
import dev.tiago.tankoreader.ui.library.libraryLayout
import dev.tiago.tankoreader.ui.onboarding.OnboardingRoute
import dev.tiago.tankoreader.ui.reader.ReaderScreen
import dev.tiago.tankoreader.ui.series.SeriesScreen
import dev.tiago.tankoreader.ui.settings.SettingsRoute

/**
 * Navigates only while [entry] is the resumed destination. A second tap during the transition
 * (entry no longer resumed) is ignored, so double taps never stack the same screen twice.
 */
private fun NavController.navigateFrom(entry: NavBackStackEntry, route: Route) {
    if (entry.lifecycle.currentState == Lifecycle.State.RESUMED) navigate(route)
}

/**
 * "Pular para cap. N": works as soon as the button appears, while the screen is still coming in (the
 * entry is not resumed yet, #97). Once it navigates [entry] is no longer the current one, so another
 * tap on the same screen is ignored; one on the next screen, in the same place, by [taps].
 */
private fun NavController.skipToChapterFrom(entry: NavBackStackEntry, documentId: Long, taps: DoubleTaps) {
    if (currentBackStackEntry?.id == entry.id && !taps.inSecondTap) replaceReader(documentId)
}

/** Another chapter in place of the open one, so Back returns to the series. */
private fun NavController.replaceReader(documentId: Long) = navigate(Route.Reader(documentId)) {
    popUpTo<Route.Reader> { inclusive = true }
}

/** Shows section [rootId] of the library, reusing the library entry already in the back stack. */
private fun NavController.openSectionFrom(entry: NavBackStackEntry, rootId: Long) {
    if (entry.lifecycle.currentState != Lifecycle.State.RESUMED) return
    navigate(Route.Library(rootId)) {
        popUpTo<Route.Library> { inclusive = true }
        launchSingleTop = true
    }
}

/** Back only from the resumed destination, so a double tap on "Voltar" pops just one screen. */
private fun NavController.popFrom(entry: NavBackStackEntry) {
    if (entry.lifecycle.currentState == Lifecycle.State.RESUMED) popBackStack()
}

/**
 * 13b: on expanded windows "Pastas da biblioteca" is the detail pane of Settings, not a screen of
 * its own. Leaves [entry] for Settings: back to it when it is in the back stack, else in its place.
 */
private fun NavController.showFoldersInSettings(entry: NavBackStackEntry) {
    if (currentBackStackEntry?.id != entry.id) return
    if (!popBackStack<Route.Settings>(inclusive = false)) {
        navigate(Route.Settings) {
            popUpTo<Route.LibraryFolders> { inclusive = true }
            launchSingleTop = true
        }
    }
}

@Composable
fun TankoNavHost(
    startDestination: Route,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    val taps = remember { DoubleTaps() }
    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier.watch(taps),
    ) {
        composable<Route.Onboarding> {
            // OnboardingViewModel already guarantees a single call; navigate unconditionally so the
            // jump is never dropped if the save finishes while the entry is not yet resumed.
            OnboardingRoute(
                onFinished = {
                    navController.navigate(Route.Library()) {
                        popUpTo<Route.Onboarding> { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }
        // Phase 4 contract: these callbacks are final. Screens read their own arguments
        // (Route.Library.rootId, folderId, documentId) from SavedStateHandle in their ViewModels.
        composable<Route.Library> { entry ->
            LibraryScreen(
                onOpenGroup = { id -> navController.navigateFrom(entry, Route.Group(id)) },
                onOpenSeries = { id -> navController.navigateFrom(entry, Route.Series(id)) },
                onOpenChapter = { id -> navController.navigateFrom(entry, Route.Reader(id)) },
                onOpenSettings = { navController.navigateFrom(entry, Route.Settings) },
                onOpenLibraryFolders = { navController.navigateFrom(entry, Route.LibraryFolders) },
                // Debug builds only: the route comes from the debug source set (null in release).
                onOpenRendererDebug = rendererDebugRoute()?.let { route ->
                    {
                        if (entry.lifecycle.currentState == Lifecycle.State.RESUMED) navController.navigate(route)
                    }
                },
            )
        }
        composable<Route.Group> { entry ->
            val route = entry.toRoute<Route.Group>()
            GroupScreen(
                folderId = route.folderId,
                onOpenGroup = { id -> navController.navigateFrom(entry, Route.Group(id)) },
                onOpenSeries = { id -> navController.navigateFrom(entry, Route.Series(id)) },
                onBack = { navController.popFrom(entry) },
                onOpenSection = { id -> navController.openSectionFrom(entry, id) },
                onOpenSettings = { navController.navigateFrom(entry, Route.Settings) },
            )
        }
        composable<Route.Series> { entry ->
            val route = entry.toRoute<Route.Series>()
            SeriesScreen(
                folderId = route.folderId,
                onOpenChapter = { id -> navController.navigateFrom(entry, Route.Reader(id)) },
                onBack = { navController.popFrom(entry) },
                onOpenSection = { id -> navController.openSectionFrom(entry, id) },
                onOpenSettings = { navController.navigateFrom(entry, Route.Settings) },
            )
        }
        composable<Route.Reader> { entry ->
            val route = entry.toRoute<Route.Reader>()
            ReaderScreen(
                documentId = route.documentId,
                onOpenChapter = { id ->
                    if (entry.lifecycle.currentState == Lifecycle.State.RESUMED) navController.replaceReader(id)
                },
                onSkipToChapter = { id -> navController.skipToChapterFrom(entry, id, taps) },
                onBack = { navController.popFrom(entry) },
            )
        }
        composable<Route.Settings> { entry ->
            SettingsRoute(
                onOpenLibraryFolders = { navController.navigateFrom(entry, Route.LibraryFolders) },
                onOpenSection = { id -> navController.openSectionFrom(entry, id) },
                onBack = { navController.popFrom(entry) },
            )
        }
        composable<Route.LibraryFolders> { entry ->
            // Opened on a narrower window (12a/13a) and then widened, e.g. a tablet turned to
            // landscape: switch to the 13b layout (#15).
            if (libraryLayout() == LibraryLayout.EXPANDED) {
                LaunchedEffect(entry.id) { navController.showFoldersInSettings(entry) }
            }
            LibraryFoldersScreen(
                onBack = { navController.popFrom(entry) },
                // "Ajustes" in the rail goes back to Settings.
                onOpenSettings = { navController.popFrom(entry) },
                onOpenSection = { id -> navController.openSectionFrom(entry, id) },
            )
        }
        // Debug-only screens (src/debug); a no-op in release builds.
        debugDestinations(onBack = { entry -> navController.popFrom(entry) })
    }
}
