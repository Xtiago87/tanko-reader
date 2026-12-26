package dev.tiago.tankoreader.data.library

import dev.tiago.tankoreader.data.db.entity.Document
import dev.tiago.tankoreader.data.db.entity.Folder
import dev.tiago.tankoreader.data.db.entity.FolderKind
import dev.tiago.tankoreader.data.db.entity.LibraryRoot
import dev.tiago.tankoreader.data.db.entity.ReadingProgress
import dev.tiago.tankoreader.domain.model.Breadcrumb
import dev.tiago.tankoreader.domain.model.Chapter
import dev.tiago.tankoreader.domain.model.ChapterUnit
import dev.tiago.tankoreader.domain.model.ContinueReading
import dev.tiago.tankoreader.domain.model.GroupDetail
import dev.tiago.tankoreader.domain.model.GroupSummary
import dev.tiago.tankoreader.domain.model.LibraryItem
import dev.tiago.tankoreader.domain.model.LibrarySection
import dev.tiago.tankoreader.domain.model.SectionContent
import dev.tiago.tankoreader.domain.model.SeriesDetail
import dev.tiago.tankoreader.domain.model.SeriesSort
import dev.tiago.tankoreader.domain.model.SeriesStatus
import dev.tiago.tankoreader.domain.model.SeriesSummary
import dev.tiago.tankoreader.domain.progress.ChapterProgressInput
import dev.tiago.tankoreader.domain.progress.ProgressRecord
import dev.tiago.tankoreader.domain.progress.SeriesProgress

/** Everything Room has about one root, read together so the library is built from one consistent state. */
data class RootSnapshot(
    val root: LibraryRoot,
    val accessible: Boolean,
    val folders: List<Folder>,
    val documents: List<Document>,
    /** Progress of the documents of this root (keyed by document URI). */
    val progress: List<ReadingProgress>,
)

/** "Cap" × "Vol" (decision 4): VOLUME when most file names start with "vol", case and accent insensitive. */
object ChapterUnits {
    fun detect(fileNames: List<String>): ChapterUnit {
        val volumes = fileNames.count { NaturalOrder.normalize(it).startsWith("vol") }
        return if (fileNames.isNotEmpty() && volumes * 2 > fileNames.size) ChapterUnit.VOLUME else ChapterUnit.CHAPTER
    }

    /** "Cap 47.pdf" -> "Cap 47". Only the supported extension is removed ("Cap 10.5" stays). */
    fun title(fileName: String): String = DocumentFormats.withoutExtension(fileName)
}

/**
 * Builds the domain models of the library from a [RootSnapshot]. Pure and synchronous: the
 * repository runs it off the main thread every time Room emits. Progress rules come from
 * [SeriesProgress]; this class only adds what is specific to the library (decisions 3, 4 and 6).
 */
class LibraryIndex(private val snapshot: RootSnapshot) {

    private val root = snapshot.root
    private val foldersById = snapshot.folders.associateBy { it.id }

    private val childrenByParent: Map<Long?, List<Folder>> =
        snapshot.folders.groupBy { it.parentId }.mapValues { (_, list) -> list.sortedWith(naturalFolderOrder) }

    private val documentsByFolder: Map<Long, List<Document>> =
        snapshot.documents.groupBy { it.folderId }
            .mapValues { (_, list) -> list.sortedWith(compareBy<Document> { it.sortKey }.thenBy { it.name }) }

    private val progressByUri = snapshot.progress.associateBy { it.documentUri }

    private val seriesCache = HashMap<Long, SeriesInfo>()
    private val groupCache = HashMap<Long, GroupInfo>()

    val section: LibrarySection
        get() = LibrarySection(
            rootId = root.id,
            name = root.displayName,
            seriesCount = snapshot.folders.count { it.kind == FolderKind.SERIES },
            defaultDirection = root.defaultDirection,
            accessible = snapshot.accessible,
            seriesSort = root.seriesSort,
        )

    fun sectionContent(): SectionContent = SectionContent(
        section = section,
        continueReading = continueReading(),
        items = sortTopLevel(childrenByParent[null].orEmpty(), root.seriesSort).map(::item),
    )

    fun group(folderId: Long): GroupDetail? {
        val folder = foldersById[folderId]?.takeIf { it.kind == FolderKind.GROUP } ?: return null
        return GroupDetail(
            summary = groupInfo(folder).summary,
            rootId = root.id,
            breadcrumbs = breadcrumbs(folder),
            children = childrenByParent[folder.id].orEmpty().map(::item),
            direction = root.defaultDirection,
        )
    }

    fun series(folderId: Long): SeriesDetail? {
        val folder = foldersById[folderId]?.takeIf { it.kind == FolderKind.SERIES } ?: return null
        val chapters = documentsByFolder[folder.id].orEmpty().map { doc ->
            val progress = progressByUri[doc.documentUri]
            Chapter(
                documentId = doc.id,
                title = ChapterUnits.title(doc.name),
                fileName = doc.name,
                pageCount = doc.pageCount ?: progress?.pageCount,
                sizeBytes = doc.sizeBytes,
                state = SeriesProgress.chapterState(progress?.toRecord()),
            )
        }
        val pageCounts = chapters.map { it.pageCount }
        return SeriesDetail(
            summary = seriesInfo(folder).summary,
            rootId = root.id,
            sectionName = root.displayName,
            breadcrumbs = breadcrumbs(folder),
            totalPages = if (pageCounts.any { it == null }) null else pageCounts.sumOf { it ?: 0 },
            chapters = chapters,
        )
    }

    /** Series being read anywhere in the root, most recently read first. */
    fun continueReading(): List<ContinueReading> =
        snapshot.folders
            .filter { it.kind == FolderKind.SERIES }
            .map(::seriesInfo)
            .mapNotNull { info ->
                val resume = info.summary.resume ?: return@mapNotNull null
                val lastReadAt = info.lastReadAt ?: return@mapNotNull null
                ContinueReading(series = info.summary, resume = resume, lastReadAt = lastReadAt)
            }
            .sortedByDescending { it.lastReadAt }

    private fun item(folder: Folder): LibraryItem = when (folder.kind) {
        FolderKind.SERIES -> LibraryItem.Series(seriesInfo(folder).summary)
        FolderKind.GROUP -> LibraryItem.Group(groupInfo(folder).summary)
    }

    /** Decision 6, with "Avulsos" always last (decision 7). */
    private fun sortTopLevel(folders: List<Folder>, sort: SeriesSort): List<Folder> {
        val looseLast = compareBy<Folder> { LooseSeries.isLoose(it.documentUri) }
        val order = when (sort) {
            SeriesSort.NAME -> naturalFolderOrder
            SeriesSort.RECENTLY_READ -> looseLast
                .thenBy { lastReadAt(it) == null }
                .thenByDescending { lastReadAt(it) ?: 0L }
                .then(naturalFolderOrder)
            SeriesSort.RECENTLY_ADDED -> looseLast.thenByDescending { it.addedAt }.then(naturalFolderOrder)
        }
        return folders.sortedWith(order)
    }

    private fun lastReadAt(folder: Folder): Long? = when (folder.kind) {
        FolderKind.SERIES -> seriesInfo(folder).lastReadAt
        FolderKind.GROUP -> groupInfo(folder).lastReadAt
    }

    private fun breadcrumbs(folder: Folder): List<Breadcrumb> {
        val chain = generateSequence(folder) { it.parentId?.let(foldersById::get) }.toList().asReversed()
        return listOf(Breadcrumb(folderId = null, name = root.displayName)) +
            chain.map { Breadcrumb(folderId = it.id, name = it.name) }
    }

    private fun seriesInfo(folder: Folder): SeriesInfo = seriesCache.getOrPut(folder.id) {
        val documents = documentsByFolder[folder.id].orEmpty()
        val result = SeriesProgress.compute(
            documents.map { doc ->
                ChapterProgressInput(
                    documentId = doc.id,
                    title = ChapterUnits.title(doc.name),
                    pageCount = doc.pageCount,
                    progress = progressByUri[doc.documentUri]?.toRecord(),
                )
            },
        )
        val lastReadAt = result.lastReadAt
        // Decision 3: a file found by a rescan after the last read; never read = any such file.
        val isNew = documents.any { it.addedAt > 0 && (lastReadAt == null || it.addedAt > lastReadAt) }
        SeriesInfo(
            summary = SeriesSummary(
                folderId = folder.id,
                name = folder.name,
                chapterCount = result.chapterCount,
                readCount = result.readCount,
                fraction = result.fraction,
                status = result.status,
                unit = ChapterUnits.detect(documents.map { it.name }),
                isNew = isNew,
                resume = result.resume,
                isLoose = LooseSeries.isLoose(folder.documentUri),
            ),
            lastReadAt = lastReadAt,
            fileNames = documents.map { it.name },
        )
    }

    private fun groupInfo(folder: Folder): GroupInfo = groupCache.getOrPut(folder.id) {
        val children = childrenByParent[folder.id].orEmpty()
        val seriesFolders = descendantSeries(folder)
        val series = seriesFolders.map(::seriesInfo)
        val chapterCount = series.sumOf { it.summary.chapterCount }
        // "N arcos · M volumes" leaves out loose PDFs ("Avulsos" is not a subfolder); progress keeps them.
        val arcCount = children.count { !LooseSeries.isLoose(it.documentUri) }
        val arcDocumentCount = seriesFolders.zip(series)
            .filterNot { (seriesFolder, _) -> LooseSeries.isLoose(seriesFolder.documentUri) }
            .sumOf { (_, info) -> info.summary.chapterCount }
        val readCount = series.sumOf { it.summary.readCount }
        val status = when {
            series.isNotEmpty() && series.all { it.summary.status == SeriesStatus.COMPLETED } -> SeriesStatus.COMPLETED
            series.any { it.summary.status != SeriesStatus.NOT_STARTED } -> SeriesStatus.READING
            else -> SeriesStatus.NOT_STARTED
        }
        GroupInfo(
            summary = GroupSummary(
                folderId = folder.id,
                name = folder.name,
                childCount = arcCount,
                documentCount = arcDocumentCount,
                coverSeriesIds = children.mapNotNull { firstSeries(it)?.id }.distinct().take(MAX_STACKED_COVERS),
                readCount = readCount,
                // Each series' bar weighted by its chapters (decision 10): 100% only when all are finished.
                fraction = if (chapterCount == 0) 0f else series.sumOf { (it.summary.fraction * it.summary.chapterCount).toDouble() }.toFloat() / chapterCount,
                status = status,
                unit = ChapterUnits.detect(series.flatMap { it.fileNames }),
            ),
            lastReadAt = series.mapNotNull { it.lastReadAt }.maxOrNull(),
        )
    }

    /** Series under [folder] at any depth, in display order. */
    private fun descendantSeries(folder: Folder): List<Folder> =
        childrenByParent[folder.id].orEmpty().flatMap { child ->
            if (child.kind == FolderKind.SERIES) listOf(child) else descendantSeries(child)
        }

    private fun firstSeries(folder: Folder): Folder? =
        if (folder.kind == FolderKind.SERIES) folder else descendantSeries(folder).firstOrNull()

    private class SeriesInfo(val summary: SeriesSummary, val lastReadAt: Long?, val fileNames: List<String>)

    private class GroupInfo(val summary: GroupSummary, val lastReadAt: Long?)

    companion object {
        private const val MAX_STACKED_COVERS = 3

        /** Natural order, "Avulsos" last (decision 7). */
        val naturalFolderOrder: Comparator<Folder> =
            compareBy<Folder> { LooseSeries.isLoose(it.documentUri) }.thenBy { it.sortKey }.thenBy { it.name }

        private fun ReadingProgress.toRecord() = ProgressRecord(page = page, pageCount = pageCount, updatedAt = updatedAt)
    }
}
