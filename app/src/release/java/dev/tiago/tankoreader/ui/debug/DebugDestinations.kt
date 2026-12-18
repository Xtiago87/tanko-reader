package dev.tiago.tankoreader.ui.debug

import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder

/*
 * Release twin of src/debug/.../DebugDestinations.kt (issue #14, item 4): no debug screens, no
 * hidden entry. Keep the signatures in sync with the debug version.
 */

/** No debug entry in release builds. */
fun rendererDebugRoute(): Any? = null

/** No debug destinations in release builds. */
@Suppress("UnusedReceiverParameter", "UNUSED_PARAMETER")
fun NavGraphBuilder.debugDestinations(onBack: (NavBackStackEntry) -> Unit) = Unit
