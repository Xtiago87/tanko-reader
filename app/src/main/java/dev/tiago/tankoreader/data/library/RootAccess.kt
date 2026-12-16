package dev.tiago.tankoreader.data.library

import android.content.Context
import android.content.Intent
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.tiago.tankoreader.data.db.entity.LibraryRoot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Whether each root can still be read: its persisted SAF permission exists and its last scan did
 * not fail (folder moved/deleted, SD card removed). Feeds `LibrarySection.accessible` and
 * `LibraryRootFolder.accessible`.
 */
@Singleton
class RootAccess @Inject constructor(
    @param:ApplicationContext private val context: Context,
) {
    private val _unreadable = MutableStateFlow<Set<Long>>(emptySet())

    /** Roots whose last scan could not read the tree. */
    val unreadable: StateFlow<Set<Long>> = _unreadable.asStateFlow()

    fun markUnreadable(rootId: Long) = _unreadable.update { it + rootId }

    fun markReadable(rootId: Long) = _unreadable.update { it - rootId }

    /** Tree URIs with a persisted read permission. One binder call; call off the main thread. */
    fun permittedTrees(): Set<String> =
        context.contentResolver.persistedUriPermissions.filter { it.isReadPermission }.map { it.uri.toString() }.toSet()

    fun isAccessible(root: LibraryRoot, permitted: Set<String>, unreadable: Set<Long>): Boolean =
        root.treeUri in permitted && root.id !in unreadable

    /** Throws [SecurityException] when the provider does not grant a persistable permission. */
    fun takePermission(treeUri: Uri) =
        context.contentResolver.takePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)

    fun releasePermission(treeUri: Uri) {
        try {
            context.contentResolver.releasePersistableUriPermission(treeUri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
            // Already gone: nothing to release.
        }
    }
}
