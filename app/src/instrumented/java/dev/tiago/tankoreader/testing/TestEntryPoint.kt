package dev.tiago.tankoreader.testing

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tiago.tankoreader.data.db.TankoDatabase
import dev.tiago.tankoreader.data.prefs.UserPreferencesRepository
import dev.tiago.tankoreader.domain.repository.LibraryScanner

/** The running app's own objects, for the instrumented tests that open the real [dev.tiago.tankoreader.MainActivity]. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface TestEntryPoint {
    fun database(): TankoDatabase
    fun preferences(): UserPreferencesRepository
    fun scanner(): LibraryScanner
}
