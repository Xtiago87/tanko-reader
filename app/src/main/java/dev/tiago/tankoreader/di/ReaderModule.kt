package dev.tiago.tankoreader.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tiago.tankoreader.data.placeholder.PlaceholderReaderRepository
import dev.tiago.tankoreader.domain.repository.ReaderRepository

/** Owner: #14. */
@Module
@InstallIn(SingletonComponent::class)
abstract class ReaderModule {
    @Binds abstract fun bindReaderRepository(impl: PlaceholderReaderRepository): ReaderRepository
}
