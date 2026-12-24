package dev.tiago.tankoreader.testing

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tiago.tankoreader.data.db.TankoDatabase
import dev.tiago.tankoreader.data.prefs.UserPreferencesRepository
import dev.tiago.tankoreader.domain.repository.CoverRepository
import dev.tiago.tankoreader.domain.repository.LibraryScanner
import dev.tiago.tankoreader.domain.repository.ReaderRepository
import dev.tiago.tankoreader.domain.repository.ReadingSettingsRepository

/** The running app's own objects, for the instrumented tests that open the real [dev.tiago.tankoreader.MainActivity]. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface TestEntryPoint {
    fun database(): TankoDatabase
    fun preferences(): UserPreferencesRepository
    fun scanner(): LibraryScanner
    fun covers(): CoverRepository
    fun reader(): ReaderRepository
    fun readingSettings(): ReadingSettingsRepository
}
