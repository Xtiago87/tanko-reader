package dev.tiago.tankoreader.data.readingsettings

import dev.tiago.tankoreader.data.db.dao.FolderDao
import dev.tiago.tankoreader.data.db.dao.LibraryRootDao
import dev.tiago.tankoreader.data.db.dao.RootSeriesCount
import dev.tiago.tankoreader.data.db.dao.SeriesSettingsDao
import dev.tiago.tankoreader.data.db.dao.SettingsInSection
import dev.tiago.tankoreader.data.db.entity.Folder
import dev.tiago.tankoreader.data.db.entity.FolderKind
import dev.tiago.tankoreader.data.db.entity.LibraryRoot
import dev.tiago.tankoreader.data.db.entity.SeriesSettings
import dev.tiago.tankoreader.domain.model.FitMode
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.ReadingMode
import dev.tiago.tankoreader.domain.model.ReadingSettings
import dev.tiago.tankoreader.domain.model.SeriesSort
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomReadingSettingsRepositoryTest {

    private val roots = FakeLibraryRootDao()
    private val folders = FakeFolderDao()
    private val settings = FakeSeriesSettingsDao(folders, roots)
    private val repository = RoomReadingSettingsRepository(folders, roots, settings)

    private fun addSeries(direction: ReadingDirection = ReadingDirection.RTL) {
        roots.put(LibraryRoot(id = 1, treeUri = "tree:manga", displayName = "Mangá", position = 0, defaultDirection = direction))
        folders.put(
            Folder(
                id = 10, rootId = 1, parentId = null, documentUri = "doc:lamina", name = "Lâmina do Vento",
                kind = FolderKind.SERIES, sortKey = "lamina do vento", lastModified = 0,
            ),
        )
    }

    @Test
    fun `missing series is null`() = runTest {
        assertNull(repository.observeSeriesSettings(10).first())
    }

    @Test
    fun `series without overrides follows the section default`() = runTest {
        addSeries(ReadingDirection.RTL)

        val result = repository.observeSeriesSettings(10).first()!!

        assertEquals("Mangá", result.sectionName)
        assertEquals(ReadingSettings(direction = ReadingDirection.RTL), result.sectionDefault)
        assertEquals(ReadingSettings(direction = ReadingDirection.RTL), result.effective)
        assertFalse(result.hasOverrides)
    }

    @Test
    fun `overrides are stored by series uri, one column at a time`() = runTest {
        addSeries(ReadingDirection.RTL)

        repository.setDirection(10, ReadingDirection.LTR)
        repository.setFit(10, FitMode.WIDTH)
        repository.setMode(10, ReadingMode.VERTICAL)

        assertEquals(
            SeriesSettings("doc:lamina", ReadingDirection.LTR, ReadingMode.VERTICAL, FitMode.WIDTH),
            settings.rows["doc:lamina"],
        )
        val effective = repository.observeSeriesSettings(10).first()!!.effective
        assertEquals(ReadingSettings(ReadingDirection.LTR, ReadingMode.VERTICAL, FitMode.WIDTH), effective)
    }

    @Test
    fun `picking the section default clears the override`() = runTest {
        addSeries(ReadingDirection.RTL)
        repository.setDirection(10, ReadingDirection.LTR)
        repository.setFit(10, FitMode.HEIGHT)

        repository.setDirection(10, ReadingDirection.RTL)
        repository.setFit(10, FitMode.PAGE)

        val result = repository.observeSeriesSettings(10).first()!!
        assertNull(result.directionOverride)
        assertNull(result.fitOverride)
        assertFalse(result.hasOverrides)
    }

    @Test
    fun `section default change reaches series without override`() = runTest {
        addSeries(ReadingDirection.LTR)

        repository.setSectionDirection(1, ReadingDirection.RTL)

        assertEquals(ReadingDirection.RTL, repository.observeSeriesSettings(10).first()!!.effective.direction)
    }

    @Test
    fun `restore clears every override`() = runTest {
        addSeries(ReadingDirection.RTL)
        repository.setDirection(10, ReadingDirection.LTR)
        repository.setMode(10, ReadingMode.VERTICAL)

        repository.resetSeries(10)

        assertTrue(settings.rows.isEmpty())
        assertEquals(ReadingSettings(direction = ReadingDirection.RTL), repository.observeSeriesSettings(10).first()!!.effective)
    }

    @Test
    fun `writes to a missing series do nothing`() = runTest {
        repository.setDirection(99, ReadingDirection.RTL)
        repository.resetSeries(99)

        assertTrue(settings.rows.isEmpty())
    }
}

private class FakeLibraryRootDao : LibraryRootDao {
    val rows = MutableStateFlow<Map<Long, LibraryRoot>>(emptyMap())

    fun put(root: LibraryRoot) {
        rows.value = rows.value + (root.id to root)
    }

    override fun observeAll(): Flow<List<LibraryRoot>> = rows.map { it.values.sortedBy(LibraryRoot::position) }
    override fun observeLastScanAt(): Flow<Long?> = rows.map { r -> r.values.mapNotNull { it.lastScanAt }.maxOrNull() }
    override suspend fun insert(root: LibraryRoot): Long = root.id.also { put(root) }
    override suspend fun update(root: LibraryRoot) = put(root)
    override suspend fun delete(root: LibraryRoot) {
        rows.value = rows.value - root.id
    }
    override suspend fun getAll(): List<LibraryRoot> = rows.value.values.sortedBy(LibraryRoot::position)
    override suspend fun getById(id: Long): LibraryRoot? = rows.value[id]
    override fun observeById(id: Long): Flow<LibraryRoot?> = rows.map { it[id] }
    override suspend fun getByTreeUri(treeUri: String): LibraryRoot? = rows.value.values.firstOrNull { it.treeUri == treeUri }
    override suspend fun maxPosition(): Int? = rows.value.values.maxOfOrNull(LibraryRoot::position)
    override suspend fun updatePosition(id: Long, position: Int) {
        rows.value[id]?.let { put(it.copy(position = position)) }
    }
    override suspend fun markScanned(id: Long, displayName: String, scannedAt: Long) {
        rows.value[id]?.let { put(it.copy(displayName = displayName, lastScanAt = scannedAt)) }
    }
    override suspend fun updateSeriesSort(id: Long, sort: SeriesSort) {
        rows.value[id]?.let { put(it.copy(seriesSort = sort)) }
    }
    override suspend fun updateDefaultDirection(id: Long, direction: ReadingDirection) {
        rows.value[id]?.let { put(it.copy(defaultDirection = direction)) }
    }
}

private class FakeFolderDao : FolderDao {
    val rows = MutableStateFlow<Map<Long, Folder>>(emptyMap())

    fun put(folder: Folder) {
        rows.value = rows.value + (folder.id to folder)
    }

    override fun observeTopLevel(rootId: Long): Flow<List<Folder>> =
        rows.map { r -> r.values.filter { it.rootId == rootId && it.parentId == null } }
    override fun observeChildren(parentId: Long): Flow<List<Folder>> =
        rows.map { r -> r.values.filter { it.parentId == parentId } }
    override suspend fun getById(id: Long): Folder? = rows.value[id]
    override fun observeSeriesCount(): Flow<Int> = rows.map { r -> r.values.count { it.kind == FolderKind.SERIES } }
    override suspend fun upsert(folder: Folder): Long = folder.id.also { put(folder) }
    override suspend fun getByRoot(rootId: Long): List<Folder> = rows.value.values.filter { it.rootId == rootId }
    override fun observeByRoot(rootId: Long): Flow<List<Folder>> = rows.map { r -> r.values.filter { it.rootId == rootId } }
    override fun observeById(id: Long): Flow<Folder?> = rows.map { it[id] }
    override fun observeSeriesCountByRoot(): Flow<List<RootSeriesCount>> = rows.map { r ->
        r.values.filter { it.kind == FolderKind.SERIES }.groupingBy { it.rootId }.eachCount()
            .map { (rootId, count) -> RootSeriesCount(rootId, count) }
    }
    override suspend fun deleteByIds(ids: List<Long>) {
        rows.value = rows.value - ids.toSet()
    }
    override suspend fun releaseUris(ids: List<Long>) = ids.forEach { id -> rows.value[id]?.let { put(it.copy(documentUri = "moving:$id")) } }
}

private class FakeSeriesSettingsDao(private val folders: FakeFolderDao, private val roots: FakeLibraryRootDao) : SeriesSettingsDao {
    private val state = MutableStateFlow<Map<String, SeriesSettings>>(emptyMap())
    val rows: Map<String, SeriesSettings> get() = state.value

    private fun edit(uri: String, block: (SeriesSettings) -> SeriesSettings) {
        state.value[uri]?.let { state.value = state.value + (uri to block(it)) }
    }

    override fun observe(seriesUri: String): Flow<SeriesSettings?> = state.map { it[seriesUri] }
    override suspend fun upsert(settings: SeriesSettings) {
        state.value = state.value + (settings.seriesUri to settings)
    }
    override suspend fun insertEmpty(seriesUri: String) {
        if (seriesUri !in state.value) state.value = state.value + (seriesUri to SeriesSettings(seriesUri))
    }
    override suspend fun updateDirection(seriesUri: String, direction: ReadingDirection?) = edit(seriesUri) { it.copy(direction = direction) }
    override suspend fun updateMode(seriesUri: String, mode: ReadingMode?) = edit(seriesUri) { it.copy(readingMode = mode) }
    override suspend fun updateFit(seriesUri: String, fit: FitMode?) = edit(seriesUri) { it.copy(fitMode = fit) }
    override suspend fun delete(seriesUri: String) {
        state.value = state.value - seriesUri
    }
    override fun observeByFolder(folderId: Long): Flow<SettingsInSection?> = combine(folders.rows, roots.rows, state) { folders, roots, settings ->
        val folder = folders[folderId] ?: return@combine null
        val root = roots[folder.rootId] ?: return@combine null
        val own = settings[folder.documentUri]
        SettingsInSection(root.displayName, root.defaultDirection, own?.direction, own?.readingMode, own?.fitMode)
    }
    override suspend fun getBySeriesUris(seriesUris: List<String>): List<SeriesSettings> = seriesUris.mapNotNull { state.value[it] }
    override suspend fun deleteBySeriesUris(seriesUris: List<String>) {
        state.value = state.value - seriesUris.toSet()
    }
}
