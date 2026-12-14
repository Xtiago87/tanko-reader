package dev.tiago.tankoreader.data.db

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
@Database(
    entities = [
        LibraryRoot::class,
        Folder::class,
        Document::class,
        ReadingProgress::class,
        SeriesSettings::class,
    ],
    version = 1,
    exportSchema = true,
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
