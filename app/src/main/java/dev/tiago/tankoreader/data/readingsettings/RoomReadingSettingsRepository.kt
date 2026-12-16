package dev.tiago.tankoreader.data.readingsettings

import dev.tiago.tankoreader.data.db.dao.FolderDao
import dev.tiago.tankoreader.data.db.dao.LibraryRootDao
import dev.tiago.tankoreader.data.db.dao.SeriesSettingsDao
import dev.tiago.tankoreader.domain.model.FitMode
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.ReadingMode
import dev.tiago.tankoreader.domain.model.ReadingSettings
import dev.tiago.tankoreader.domain.model.SeriesReadingSettings
import dev.tiago.tankoreader.domain.repository.ReadingSettingsRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Reading settings over Room: per-series overrides in `series_settings` (keyed by the series URI,
 * so they survive removing and re-adding the root) and the section default in
 * `library_root.default_direction`. Mode and fit have no section default: PAGED and PAGE.
 *
 * Writes store an override only when it differs from the section default; picking the default
 * clears it, so the series keeps following the section and "Restaurar" only shows real changes.
 */
@Singleton
class RoomReadingSettingsRepository @Inject constructor(
    private val folderDao: FolderDao,
    private val rootDao: LibraryRootDao,
    private val seriesSettingsDao: SeriesSettingsDao,
) : ReadingSettingsRepository {

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeSeriesSettings(seriesFolderId: Long): Flow<SeriesReadingSettings?> =
        folderDao.observeById(seriesFolderId)
            // Rescans upsert the folder row (lastModified...); only the URI and root matter here.
            .distinctUntilChanged { old, new -> old?.documentUri == new?.documentUri && old?.rootId == new?.rootId }
            .flatMapLatest { folder ->
                if (folder == null) {
                    flowOf(null)
                } else {
                    combine(
                        rootDao.observeById(folder.rootId),
                        seriesSettingsDao.observe(folder.documentUri),
                    ) { root, overrides ->
                        root?.let {
                            SeriesReadingSettings(
                                seriesFolderId = seriesFolderId,
                                sectionName = it.displayName,
                                sectionDefault = ReadingSettings(direction = it.defaultDirection),
                                directionOverride = overrides?.direction,
                                modeOverride = overrides?.readingMode,
                                fitOverride = overrides?.fitMode,
                            )
                        }
                    }
                }
            }
            .distinctUntilChanged()

    override suspend fun setDirection(seriesFolderId: Long, direction: ReadingDirection?) {
        val target = target(seriesFolderId) ?: return
        seriesSettingsDao.setDirection(target.uri, direction.takeUnless { it == target.default.direction })
    }

    override suspend fun setMode(seriesFolderId: Long, mode: ReadingMode?) {
        val target = target(seriesFolderId) ?: return
        seriesSettingsDao.setMode(target.uri, mode.takeUnless { it == target.default.mode })
    }

    override suspend fun setFit(seriesFolderId: Long, fit: FitMode?) {
        val target = target(seriesFolderId) ?: return
        seriesSettingsDao.setFit(target.uri, fit.takeUnless { it == target.default.fit })
    }

    override suspend fun resetSeries(seriesFolderId: Long) {
        val folder = folderDao.getById(seriesFolderId) ?: return
        seriesSettingsDao.delete(folder.documentUri)
    }

    override suspend fun setSectionDirection(rootId: Long, direction: ReadingDirection) {
        rootDao.updateDefaultDirection(rootId, direction)
    }

    private class Target(val uri: String, val default: ReadingSettings)

    /** Series URI and its section default; null if the series or its root is gone. */
    private suspend fun target(seriesFolderId: Long): Target? {
        val folder = folderDao.getById(seriesFolderId) ?: return null
        val root = rootDao.observeById(folder.rootId).first() ?: return null
        return Target(folder.documentUri, ReadingSettings(direction = root.defaultDirection))
    }
}
