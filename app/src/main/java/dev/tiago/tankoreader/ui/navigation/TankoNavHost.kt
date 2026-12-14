package dev.tiago.tankoreader.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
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
            OnboardingRoute(
                onFinished = {
                    navController.navigate(Route.Library) {
                        popUpTo<Route.Onboarding> { inclusive = true }
                    }
                },
            )
        }
        composable<Route.Library> {
            LibraryScreen(
                onOpenGroup = { navController.navigate(Route.Group(SAMPLE_GROUP_ID)) },
                onOpenSeries = { navController.navigate(Route.Series(SAMPLE_SERIES_ID)) },
                onOpenSettings = { navController.navigate(Route.Settings) },
            )
        }
        composable<Route.Group> { entry ->
            val route = entry.toRoute<Route.Group>()
            GroupScreen(
                folderId = route.folderId,
                onOpenSeries = { navController.navigate(Route.Series(SAMPLE_SERIES_ID)) },
                onBack = navController::popBackStack,
            )
        }
        composable<Route.Series> { entry ->
            val route = entry.toRoute<Route.Series>()
            SeriesScreen(
                folderId = route.folderId,
                onOpenChapter = { navController.navigate(Route.Reader(SAMPLE_DOCUMENT_ID)) },
                onBack = navController::popBackStack,
            )
        }
        composable<Route.Reader> { entry ->
            val route = entry.toRoute<Route.Reader>()
            ReaderScreen(documentId = route.documentId, onBack = navController::popBackStack)
        }
        composable<Route.Settings> {
            SettingsRoute(
                onOpenLibraryFolders = { navController.navigate(Route.LibraryFolders) },
                onBack = navController::popBackStack,
            )
        }
        composable<Route.LibraryFolders> {
            LibraryFoldersScreen(onBack = navController::popBackStack)
        }
    }
}
