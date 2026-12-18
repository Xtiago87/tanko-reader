package dev.tiago.tankoreader.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tiago.tankoreader.data.reader.ReaderStore
import dev.tiago.tankoreader.data.reader.RoomReaderRepository
import dev.tiago.tankoreader.data.reader.RoomReaderStore
import dev.tiago.tankoreader.domain.repository.ReaderRepository

/**
 * Owner: #14. The reader's last progress write after it closes runs on [ApplicationScope],
 * provided by LibraryModule (#12).
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class ReaderModule {
    @Binds abstract fun bindReaderRepository(impl: RoomReaderRepository): ReaderRepository

    @Binds abstract fun bindReaderStore(impl: RoomReaderStore): ReaderStore
}
