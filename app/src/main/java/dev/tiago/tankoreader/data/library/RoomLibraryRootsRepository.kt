package dev.tiago.tankoreader.data.library

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.net.Uri
import android.provider.DocumentsContract
import android.util.Log
import androidx.core.net.toUri
import androidx.room.withTransaction
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.tiago.tankoreader.R
import dev.tiago.tankoreader.data.db.TankoDatabase
import dev.tiago.tankoreader.data.db.dao.FolderDao
import dev.tiago.tankoreader.data.db.dao.LibraryRootDao
import dev.tiago.tankoreader.data.db.entity.LibraryRoot
import dev.tiago.tankoreader.domain.model.AddRootResult
import dev.tiago.tankoreader.domain.model.LibraryRootFolder
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.repository.LibraryRootsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import javax.inject.Inject

/**
 * Root folders (AGENTS.md §4.1 and §4.1b). Removing a root deletes only its index rows (folders and
 * documents cascade); reading progress and per-series settings are keyed by URI without a foreign
 * key, so they come back when the same tree is added again.
 */
class RoomLibraryRootsRepository @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val db: TankoDatabase,
    private val rootDao: LibraryRootDao,
    private val folderDao: FolderDao,
    private val source: DocumentTreeSource,
    private val access: RootAccess,
    private val scanner: RoomLibraryScanner,
) : LibraryRootsRepository {

    private val pathLabel = StoragePathLabel(
        internalStorage = context.getString(R.string.scanner_storage_internal),
        sdCard = context.getString(R.string.scanner_storage_sd_card),
    )

    override fun observeRoots(): Flow<List<LibraryRootFolder>> =
        combine(rootDao.observeAll(), folderDao.observeSeriesCountByRoot(), access.unreadable) { roots, counts, unreadable ->
            val seriesByRoot = counts.associate { it.rootId to it.seriesCount }
            val permitted = access.permittedTrees()
            roots.map { root ->
                LibraryRootFolder(
                    rootId = root.id,
                    name = root.displayName,
                    pathLabel = pathLabelOf(root),
                    seriesCount = seriesByRoot[root.id] ?: 0,
                    defaultDirection = root.defaultDirection,
                    accessible = access.isAccessible(root, permitted, unreadable),
                )
            }
        }.flowOn(Dispatchers.IO)

    override suspend fun addRoot(treeUri: Uri): AddRootResult = withContext(Dispatchers.IO) {
        val key = treeUri.toString()
        rootDao.getByTreeUri(key)?.let { existing ->
            // Picking it again renews a lost permission (e.g. the card was removed and put back).
            runCatching { access.takePermission(treeUri) }
            access.markReadable(existing.id)
            scanner.requestScan(existing.id)
            return@withContext AddRootResult.AlreadyAdded(existing.id)
        }
        try {
            access.takePermission(treeUri)
        } catch (e: SecurityException) {
            Log.w(TAG, "Persistable permission refused for $treeUri", e)
            return@withContext AddRootResult.Failed
        }
        val name = try {
            source.treeRoot(key).name
        } catch (e: TreeUnreadableException) {
            Log.w(TAG, "Picked tree is not readable: $treeUri", e)
            access.releasePermission(treeUri)
            return@withContext AddRootResult.Failed
        }
        val rootId = try {
            db.withTransaction {
                rootDao.insert(
                    LibraryRoot(
                        treeUri = key,
                        displayName = name,
                        position = (rootDao.maxPosition() ?: -1) + 1,
                        defaultDirection = ReadingDirection.LTR,
                    ),
                )
            }
        } catch (_: SQLiteConstraintException) {
            // Added twice at the same time: the other call won.
            return@withContext rootDao.getByTreeUri(key)?.let { AddRootResult.AlreadyAdded(it.id) } ?: AddRootResult.Failed
        }
        access.markReadable(rootId)
        scanner.requestScan(rootId)
        AddRootResult.Added(rootId)
    }

    override suspend fun removeRoot(rootId: Long) = withContext(Dispatchers.IO) {
        val root = rootDao.getById(rootId) ?: return@withContext
        rootDao.delete(root)
        access.releasePermission(root.treeUri.toUri())
        access.markReadable(rootId)
    }

    override suspend fun reorderRoots(orderedRootIds: List<Long>) = withContext(Dispatchers.IO) {
        db.withTransaction {
            orderedRootIds.forEachIndexed { position, id -> rootDao.updatePosition(id, position) }
        }
    }

    private fun pathLabelOf(root: LibraryRoot): String {
        val uri = root.treeUri.toUri()
        val treeDocumentId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
        return pathLabel.build(uri.authority, treeDocumentId, root.displayName)
    }

    private companion object {
        const val TAG = "LibraryRoots"
    }
}
