package dev.tiago.tankoreader.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tiago.tankoreader.render.PageRenderer
import dev.tiago.tankoreader.render.PdfiumPageRenderer

/** The rendering engine behind [PageRenderer]; swap the binding to change engines. */
@Module
@InstallIn(SingletonComponent::class)
abstract class RenderModule {
    @Binds
    abstract fun bindPageRenderer(impl: PdfiumPageRenderer): PageRenderer
}
