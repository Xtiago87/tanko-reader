package dev.tiago.tankoreader.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tiago.tankoreader.data.placeholder.PlaceholderReadingSettingsRepository
import dev.tiago.tankoreader.domain.repository.ReadingSettingsRepository

/** Owner: #15. */
@Module
@InstallIn(SingletonComponent::class)
abstract class ReadingSettingsModule {
    @Binds abstract fun bindReadingSettingsRepository(impl: PlaceholderReadingSettingsRepository): ReadingSettingsRepository
}
