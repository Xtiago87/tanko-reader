package dev.tiago.tankoreader.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.tiago.tankoreader.render.FormatPageRenderer
import dev.tiago.tankoreader.render.PageRenderer

@Module
@InstallIn(SingletonComponent::class)
abstract class RenderModule {

    /** Picks the engine of each file by its content. Swap an engine there. */
    @Binds
    abstract fun bindPageRenderer(impl: FormatPageRenderer): PageRenderer
}
