package dev.tiago.tankoreader.ui.navigation

import kotlinx.serialization.Serializable

/** Type-safe navigation destinations. IDs refer to Room rows (Folder / Document). */
sealed interface Route {
    @Serializable data object Onboarding : Route
    @Serializable data object Library : Route
    @Serializable data class Group(val folderId: Long) : Route
    @Serializable data class Series(val folderId: Long) : Route
    @Serializable data class Reader(val documentId: Long) : Route
    @Serializable data object Settings : Route
    @Serializable data object LibraryFolders : Route
    /** Hidden engine test screen (Phase 3), opened by a long press on "Séries" in the library. */
    @Serializable data object RenderDebug : Route
}
