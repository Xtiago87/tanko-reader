package dev.tiago.tankoreader.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.tiago.tankoreader.data.db.TankoDatabase
import dev.tiago.tankoreader.data.db.dao.DocumentDao
import dev.tiago.tankoreader.data.db.dao.FolderDao
import dev.tiago.tankoreader.data.db.dao.LibraryRootDao
import dev.tiago.tankoreader.data.db.dao.ReadingProgressDao
import dev.tiago.tankoreader.data.db.dao.SeriesSettingsDao
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): TankoDatabase =
        Room.databaseBuilder(context, TankoDatabase::class.java, TankoDatabase.NAME).build()

    @Provides
    fun provideLibraryRootDao(db: TankoDatabase): LibraryRootDao = db.libraryRootDao()

    @Provides
    fun provideFolderDao(db: TankoDatabase): FolderDao = db.folderDao()

    @Provides
    fun provideDocumentDao(db: TankoDatabase): DocumentDao = db.documentDao()

    @Provides
    fun provideReadingProgressDao(db: TankoDatabase): ReadingProgressDao = db.readingProgressDao()

    @Provides
    fun provideSeriesSettingsDao(db: TankoDatabase): SeriesSettingsDao = db.seriesSettingsDao()

    @Provides
    @Singleton
    fun providePreferencesDataStore(@ApplicationContext context: Context): DataStore<Preferences> =
        PreferenceDataStoreFactory.create { context.preferencesDataStoreFile("user_prefs") }
}
