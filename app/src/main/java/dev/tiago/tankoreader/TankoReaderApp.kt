package dev.tiago.tankoreader

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import dev.tiago.tankoreader.di.ApplicationScope
import dev.tiago.tankoreader.render.comic.ComicPageRenderer
import dev.tiago.tankoreader.render.pdf.PdfCheckProvider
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
        // The process that checks PDFs on Android 8 must not delete the pages the app is reading.
        if (PdfCheckProvider.isCheckProcess) return
        scope.launch(Dispatchers.IO) { comics.deleteLeftovers() }
    }
}
