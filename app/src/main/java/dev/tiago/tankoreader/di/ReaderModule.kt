package dev.tiago.tankoreader.di

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tiago.tankoreader.data.reader.ReaderStore
import dev.tiago.tankoreader.data.reader.RoomReaderRepository
import dev.tiago.tankoreader.data.reader.RoomReaderStore
import dev.tiago.tankoreader.domain.repository.ReaderRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import javax.inject.Singleton

/** Scope that outlives screens: the reader's last progress write runs here after it closes. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

/** Owner: #14. */
@Module
@InstallIn(SingletonComponent::class)
abstract class ReaderModule {
    @Binds abstract fun bindReaderRepository(impl: RoomReaderRepository): ReaderRepository

    @Binds abstract fun bindReaderStore(impl: RoomReaderStore): ReaderStore

    companion object {
        @Provides
        @Singleton
        @ApplicationScope
        fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
