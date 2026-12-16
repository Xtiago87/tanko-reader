package dev.tiago.tankoreader.data.library

import dev.tiago.tankoreader.data.db.dao.DocumentDao
import dev.tiago.tankoreader.data.db.dao.FolderDao
import dev.tiago.tankoreader.data.db.dao.LibraryRootDao
import dev.tiago.tankoreader.data.db.dao.ReadingProgressDao
import dev.tiago.tankoreader.domain.model.GroupDetail
import dev.tiago.tankoreader.domain.model.LibrarySection
import dev.tiago.tankoreader.domain.model.SectionContent
import dev.tiago.tankoreader.domain.model.SeriesDetail
import dev.tiago.tankoreader.domain.model.SeriesSort
import dev.tiago.tankoreader.domain.repository.LibraryRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import javax.inject.Inject

/**
 * Library read side, straight from the Room cache (the library opens instantly, AGENTS.md §4).
 * Each flow reads one root at a time and rebuilds its models with [LibraryIndex] off the main
 * thread whenever Room or the root's accessibility changes.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RoomLibraryRepository @Inject constructor(
    private val rootDao: LibraryRootDao,
    private val folderDao: FolderDao,
    private val documentDao: DocumentDao,
    private val progressDao: ReadingProgressDao,
    private val access: RootAccess,
    private val scanner: RoomLibraryScanner,
) : LibraryRepository {

    override fun observeSections(): Flow<List<LibrarySection>> =
        combine(rootDao.observeAll(), folderDao.observeSeriesCountByRoot(), access.unreadable) { roots, counts, unreadable ->
            val seriesByRoot = counts.associate { it.rootId to it.seriesCount }
            val permitted = access.permittedTrees()
            roots.map { root ->
                LibrarySection(
                    rootId = root.id,
                    name = root.displayName,
                    seriesCount = seriesByRoot[root.id] ?: 0,
                    defaultDirection = root.defaultDirection,
                    accessible = access.isAccessible(root, permitted, unreadable),
                    seriesSort = root.seriesSort,
                )
            }
        }
            // The library is the first screen: opening it starts the background rescan.
            .onStart { scanner.requestStartupScan() }
            .flowOn(Dispatchers.IO)

    override fun observeSection(rootId: Long): Flow<SectionContent?> =
        observeSnapshot(rootId).map { snapshot -> snapshot?.let { LibraryIndex(it).sectionContent() } }
            .flowOn(Dispatchers.Default)

    override fun observeGroup(folderId: Long): Flow<GroupDetail?> =
        observeFolderRoot(folderId).map { snapshot -> snapshot?.let { LibraryIndex(it).group(folderId) } }
            .flowOn(Dispatchers.Default)

    override fun observeSeries(folderId: Long): Flow<SeriesDetail?> =
        observeFolderRoot(folderId).map { snapshot -> snapshot?.let { LibraryIndex(it).series(folderId) } }
            .flowOn(Dispatchers.Default)

    override suspend fun setSeriesSort(rootId: Long, sort: SeriesSort) = rootDao.updateSeriesSort(rootId, sort)

    /** Snapshot of the root that holds [folderId]; null once the folder is gone. */
    private fun observeFolderRoot(folderId: Long): Flow<RootSnapshot?> =
        folderDao.observeById(folderId)
            .map { it?.rootId }
            .distinctUntilChanged()
            .flatMapLatest { rootId -> if (rootId == null) flowOf(null) else observeSnapshot(rootId) }

    private fun observeSnapshot(rootId: Long): Flow<RootSnapshot?> =
        combine(
            rootDao.observeById(rootId),
            folderDao.observeByRoot(rootId),
            documentDao.observeByRoot(rootId),
            progressDao.observeByRoot(rootId),
            access.unreadable,
        ) { root, folders, documents, progress, unreadable ->
            root?.let {
                RootSnapshot(
                    root = it,
                    accessible = access.isAccessible(it, access.permittedTrees(), unreadable),
                    folders = folders,
                    documents = documents,
                    progress = progress,
                )
            }
        }.flowOn(Dispatchers.IO)
}
