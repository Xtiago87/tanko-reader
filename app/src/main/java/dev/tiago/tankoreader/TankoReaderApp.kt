package dev.tiago.tankoreader

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import dev.tiago.tankoreader.di.ApplicationScope
import dev.tiago.tankoreader.render.comic.ComicPageRenderer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class TankoReaderApp : Application() {

    @Inject lateinit var comics: ComicPageRenderer

    @Inject @ApplicationScope lateinit var scope: CoroutineScope

    override fun onCreate() {
        super.onCreate()
        scope.launch(Dispatchers.IO) { comics.deleteLeftovers() }
    }
}
