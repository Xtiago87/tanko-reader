package dev.tiago.tankoreader.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tiago.tankoreader.render.PageRenderer
import dev.tiago.tankoreader.render.pdf.SystemPdfPageRenderer

@Module
@InstallIn(SingletonComponent::class)
abstract class RenderModule {

    /** Phase 3 candidate engine: the platform PdfRenderer. Swap here to change the engine. */
    @Binds
    abstract fun bindPageRenderer(impl: SystemPdfPageRenderer): PageRenderer
}
