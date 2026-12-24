package dev.tiago.tankoreader.data.db

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.RoomDatabase
import dev.tiago.tankoreader.data.db.dao.DocumentDao
import dev.tiago.tankoreader.data.db.dao.FolderDao
import dev.tiago.tankoreader.data.db.dao.LibraryRootDao
import dev.tiago.tankoreader.data.db.dao.ReadingProgressDao
import dev.tiago.tankoreader.data.db.dao.SeriesSettingsDao
import dev.tiago.tankoreader.data.db.entity.Document
import dev.tiago.tankoreader.data.db.entity.Folder
import dev.tiago.tankoreader.data.db.entity.LibraryRoot
import dev.tiago.tankoreader.data.db.entity.ReadingProgress
import dev.tiago.tankoreader.data.db.entity.SeriesSettings

// Enums are stored by name (Room's built-in enum support).
// Schema changes during Phase 4 belong to the scanner task (#12) only, to avoid migration conflicts.
@Database(
    entities = [
        LibraryRoot::class,
        Folder::class,
        Document::class,
        ReadingProgress::class,
        SeriesSettings::class,
    ],
    version = 3,
    exportSchema = true,
    autoMigrations = [
        // v2 (Phase 4 contracts): document.added_at ("NOVO" badge), folder.added_at and
        // library_root.series_sort (series sort menu, saved per section).
        AutoMigration(from = 1, to = 2),
        // v3 (#66): document.fingerprint and fingerprint_failed, to recognize a renamed file.
        AutoMigration(from = 2, to = 3),
    ],
)
abstract class TankoDatabase : RoomDatabase() {
    abstract fun libraryRootDao(): LibraryRootDao
    abstract fun folderDao(): FolderDao
    abstract fun documentDao(): DocumentDao
    abstract fun readingProgressDao(): ReadingProgressDao
    abstract fun seriesSettingsDao(): SeriesSettingsDao

    companion object {
        const val NAME = "tanko.db"
    }
}
