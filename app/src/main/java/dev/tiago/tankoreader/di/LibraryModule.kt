package dev.tiago.tankoreader.di

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tiago.tankoreader.data.library.DiskCoverRepository
import dev.tiago.tankoreader.data.library.DocumentFingerprinter
import dev.tiago.tankoreader.data.library.DocumentTreeSource
import dev.tiago.tankoreader.data.library.RoomLibraryRepository
import dev.tiago.tankoreader.data.library.RoomLibraryRootsRepository
import dev.tiago.tankoreader.data.library.RoomLibraryScanner
import dev.tiago.tankoreader.data.library.SafDocumentFingerprinter
import dev.tiago.tankoreader.data.library.SafDocumentTreeSource
import dev.tiago.tankoreader.domain.repository.CoverRepository
import dev.tiago.tankoreader.domain.repository.LibraryRepository
import dev.tiago.tankoreader.domain.repository.LibraryRootsRepository
import dev.tiago.tankoreader.domain.repository.LibraryScanner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Qualifier
import javax.inject.Singleton

/** Scope that lives as long as the process: background scans survive leaving a screen. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class ApplicationScope

/** Owner: #12. */
@Module
@InstallIn(SingletonComponent::class)
abstract class LibraryModule {
    @Binds abstract fun bindLibraryRepository(impl: RoomLibraryRepository): LibraryRepository

    @Binds abstract fun bindLibraryRootsRepository(impl: RoomLibraryRootsRepository): LibraryRootsRepository

    @Binds abstract fun bindLibraryScanner(impl: RoomLibraryScanner): LibraryScanner

    @Binds abstract fun bindCoverRepository(impl: DiskCoverRepository): CoverRepository

    @Binds abstract fun bindDocumentTreeSource(impl: SafDocumentTreeSource): DocumentTreeSource

    @Binds abstract fun bindDocumentFingerprinter(impl: SafDocumentFingerprinter): DocumentFingerprinter

    companion object {
        @Provides
        @Singleton
        @ApplicationScope
        fun provideApplicationScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    }
}
