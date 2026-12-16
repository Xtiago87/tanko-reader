package dev.tiago.tankoreader.ui.debug

import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

/*
 * Extension point for debug-only screens (issue #14, item 4). This file exists in the debug source
 * set; src/release has a no-op twin with the same signatures, so the debug classes and their
 * strings never reach the release APK.
 */

/** Phase 3 rendering-engine debug reader. */
@Serializable
internal data object RendererDebugRoute

/** Route of the hidden entry (long press on the library overline); null when there is none. */
fun rendererDebugRoute(): Any? = RendererDebugRoute

/** Adds the debug destinations to the app graph. [onBack] pops the given entry. */
fun NavGraphBuilder.debugDestinations(onBack: (NavBackStackEntry) -> Unit) {
    composable<RendererDebugRoute> { entry ->
        RendererDebugScreen(onBack = { onBack(entry) })
    }
}
