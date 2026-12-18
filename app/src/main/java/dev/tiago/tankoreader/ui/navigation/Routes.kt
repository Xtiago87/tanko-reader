package dev.tiago.tankoreader.ui.navigation

import kotlinx.serialization.Serializable

/** Type-safe navigation destinations. IDs refer to Room rows (LibraryRoot / Folder / Document). */
sealed interface Route {
    @Serializable data object Onboarding : Route

    /** [rootId]: section to show (rail item tapped outside the library); null = last/first section. */
    @Serializable data class Library(val rootId: Long? = null) : Route
    @Serializable data class Group(val folderId: Long) : Route
    @Serializable data class Series(val folderId: Long) : Route
    @Serializable data class Reader(val documentId: Long) : Route
    @Serializable data object Settings : Route
    @Serializable data object LibraryFolders : Route

    // The Phase 3 renderer debug route lives in the debug source set (ui/debug/DebugDestinations.kt).
}
