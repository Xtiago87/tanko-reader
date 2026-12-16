package dev.tiago.tankoreader.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tiago.tankoreader.data.placeholder.PlaceholderCoverRepository
import dev.tiago.tankoreader.data.placeholder.PlaceholderLibraryRepository
import dev.tiago.tankoreader.data.placeholder.PlaceholderLibraryRootsRepository
import dev.tiago.tankoreader.data.placeholder.PlaceholderLibraryScanner
import dev.tiago.tankoreader.domain.repository.CoverRepository
import dev.tiago.tankoreader.domain.repository.LibraryRepository
import dev.tiago.tankoreader.domain.repository.LibraryRootsRepository
import dev.tiago.tankoreader.domain.repository.LibraryScanner

/** Owner: #12. Swap the placeholders for the real implementations (scoped @Singleton where they hold state). */
@Module
@InstallIn(SingletonComponent::class)
abstract class LibraryModule {
    @Binds abstract fun bindLibraryRepository(impl: PlaceholderLibraryRepository): LibraryRepository

    @Binds abstract fun bindLibraryRootsRepository(impl: PlaceholderLibraryRootsRepository): LibraryRootsRepository

    @Binds abstract fun bindLibraryScanner(impl: PlaceholderLibraryScanner): LibraryScanner

    @Binds abstract fun bindCoverRepository(impl: PlaceholderCoverRepository): CoverRepository
}
