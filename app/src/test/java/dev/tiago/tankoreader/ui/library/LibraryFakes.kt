package dev.tiago.tankoreader.ui.library

import android.net.Uri
import dev.tiago.tankoreader.domain.model.AddRootResult
import dev.tiago.tankoreader.domain.model.ChapterUnit
import dev.tiago.tankoreader.domain.model.ContinueReading
import dev.tiago.tankoreader.domain.model.FitMode
import dev.tiago.tankoreader.domain.model.GroupDetail
import dev.tiago.tankoreader.domain.model.LibraryItem
import dev.tiago.tankoreader.domain.model.LibraryRootFolder
import dev.tiago.tankoreader.domain.model.LibrarySection
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.ReadingMode
import dev.tiago.tankoreader.domain.model.ResumePoint
import dev.tiago.tankoreader.domain.model.ScanState
import dev.tiago.tankoreader.domain.model.SectionContent
import dev.tiago.tankoreader.domain.model.SeriesDetail
import dev.tiago.tankoreader.domain.model.SeriesReadingSettings
import dev.tiago.tankoreader.domain.model.SeriesSort
import dev.tiago.tankoreader.domain.model.SeriesStatus
import dev.tiago.tankoreader.domain.model.SeriesSummary
import dev.tiago.tankoreader.domain.repository.LibraryRepository
import dev.tiago.tankoreader.domain.repository.LibraryRootsRepository
import dev.tiago.tankoreader.domain.repository.LibraryScanner
import dev.tiago.tankoreader.domain.repository.ReadingSettingsRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

/** In-memory fakes of the Phase 4 contracts for the ViewModel tests. */
class FakeLibraryRepository : LibraryRepository {
    val sections = MutableStateFlow<List<LibrarySection>>(emptyList())
    val contents = MutableStateFlow<Map<Long, SectionContent>>(emptyMap())
    val groups = MutableStateFlow<Map<Long, GroupDetail>>(emptyMap())
    val series = MutableStateFlow<Map<Long, SeriesDetail>>(emptyMap())
    /** Time the database takes to answer a new subscription. */
    var latencyMs = 0L
    val savedSorts = mutableListOf<Pair<Long, SeriesSort>>()

    override fun observeSections(): Flow<List<LibrarySection>> = sections
    override fun observeSection(rootId: Long): Flow<SectionContent?> = contents.map { it[rootId] }.late()
    override fun observeGroup(folderId: Long): Flow<GroupDetail?> = groups.map { it[folderId] }.late()
    override fun observeSeries(folderId: Long): Flow<SeriesDetail?> = series.map { it[folderId] }.late()
    private fun <T> Flow<T>.late(): Flow<T> = onStart { if (latencyMs > 0) delay(latencyMs) }
    override suspend fun setSeriesSort(rootId: Long, sort: SeriesSort) {
        savedSorts += rootId to sort
    }
}

class FakeLibraryScanner : LibraryScanner {
    val scanState = MutableStateFlow<ScanState>(ScanState.Idle)
    val requests = mutableListOf<Long?>()
    override val state: StateFlow<ScanState> = scanState
    override fun observeLastScanAt(): Flow<Long?> = MutableStateFlow(null)
    override fun requestScan(rootId: Long?) {
        requests += rootId
    }
    override suspend fun awaitPendingScan() = false
    override fun onAppBackground() = Unit
    override fun onAppForeground() = Unit
}

class FakeRootsRepository : LibraryRootsRepository {
    val roots = MutableStateFlow<List<LibraryRootFolder>>(emptyList())
    val removed = mutableListOf<Long>()
    val reorders = mutableListOf<List<Long>>()

    /** When false, reorderRoots is recorded but the flow keeps the old order (slow save). */
    var applyReorder = true
    var addResult: AddRootResult = AddRootResult.Failed

    override fun observeRoots(): Flow<List<LibraryRootFolder>> = roots
    override suspend fun addRoot(treeUri: Uri): AddRootResult = addResult
    override suspend fun removeRoot(rootId: Long) {
        removed += rootId
        roots.value = roots.value.filterNot { it.rootId == rootId }
    }
    override suspend fun reorderRoots(orderedRootIds: List<Long>) {
        reorders += orderedRootIds
        if (applyReorder) {
            val byId = roots.value.associateBy { it.rootId }
            roots.value = orderedRootIds.mapNotNull(byId::get)
        }
    }
}

class FakeReadingSettingsRepository : ReadingSettingsRepository {
    val settings = MutableStateFlow<Map<Long, SeriesReadingSettings>>(emptyMap())
    val sectionDirections = mutableListOf<Pair<Long, ReadingDirection>>()

    override fun observeSeriesSettings(seriesFolderId: Long): Flow<SeriesReadingSettings?> =
        settings.map { it[seriesFolderId] }
    override suspend fun setDirection(seriesFolderId: Long, direction: ReadingDirection?) = Unit
    override suspend fun setMode(seriesFolderId: Long, mode: ReadingMode?) = Unit
    override suspend fun setFit(seriesFolderId: Long, fit: FitMode?) = Unit
    override suspend fun resetSeries(seriesFolderId: Long) = Unit
    override suspend fun setSectionDirection(rootId: Long, direction: ReadingDirection) {
        sectionDirections += rootId to direction
    }
}

/** Small builders. */
object Samples {
    fun section(id: Long, name: String = "S$id", accessible: Boolean = true) =
        LibrarySection(id, name, 3, ReadingDirection.LTR, accessible)

    fun summary(id: Long, name: String = "Series $id", read: Int = 0, total: Int = 10) = SeriesSummary(
        folderId = id,
        name = name,
        chapterCount = total,
        readCount = read,
        fraction = read.toFloat() / total,
        status = if (read == 0) SeriesStatus.NOT_STARTED else SeriesStatus.READING,
        unit = ChapterUnit.CHAPTER,
        isNew = false,
        resume = ResumePoint(id * 100, "Cap 1", 0, null, 0f),
    )

    fun content(section: LibrarySection, continueIds: List<Long> = emptyList(), seriesIds: List<Long> = emptyList()) =
        SectionContent(
            section = section,
            continueReading = continueIds.map { ContinueReading(summary(it), summary(it).resume!!, it) },
            items = seriesIds.map { LibraryItem.Series(summary(it)) },
        )

    fun root(id: Long, direction: ReadingDirection = ReadingDirection.LTR) =
        LibraryRootFolder(id, "Root $id", "Armazenamento interno › Root $id", 2, direction, true)
}
