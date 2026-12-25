package dev.tiago.tankoreader.data.library

import android.net.Uri
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tiago.tankoreader.data.db.TankoDatabase
import dev.tiago.tankoreader.data.db.entity.Document
import dev.tiago.tankoreader.data.db.entity.Folder
import dev.tiago.tankoreader.data.db.entity.FolderKind
import dev.tiago.tankoreader.data.db.entity.LibraryRoot
import dev.tiago.tankoreader.render.PageRenderer
import dev.tiago.tankoreader.render.RenderedDocument
import dev.tiago.tankoreader.render.comic.ArchiveFormat
import dev.tiago.tankoreader.render.comic.ComicPageRenderer
import dev.tiago.tankoreader.render.comic.DiskReserve
import dev.tiago.tankoreader.testing.Fixtures
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class DiskCoverRepositoryTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val folder = File(context.cacheDir, "cover-test")
    private lateinit var db: TankoDatabase

    @Before
    fun setUp() {
        folder.deleteRecursively()
        folder.mkdirs()
        db = Room.inMemoryDatabaseBuilder(context, TankoDatabase::class.java).build()
    }

    @After
    fun tearDown() {
        db.close()
        folder.deleteRecursively()
    }

    /** The other failures are kept until the app restarts, because the file itself is broken. */
    @Test
    fun aCoverThatDidNotFitOnTheDeviceIsMadeLater() = runBlocking {
        var free = 0L
        val comics = ComicPageRenderer(context, DiskReserve(minFreeBytes = 1_000) { free })
        val renderer = object : PageRenderer {
            override suspend fun open(uri: Uri): RenderedDocument = comics.open(uri, ArchiveFormat.SEVEN_Z)
        }
        val covers = DiskCoverRepository(context, db.documentDao(), renderer)
        val series = seriesOf(Fixtures.copy("Quadrinhos/Maré de Papel/Cap 02.cb7", File(folder, "Cap 02.cb7")))

        assertNull(covers.cover(series, 360))
        free = Long.MAX_VALUE
        assertNotNull(covers.cover(series, 360))
    }

    private suspend fun seriesOf(file: File): Long {
        val root = db.libraryRootDao().insert(LibraryRoot(treeUri = "content://teste", displayName = "Teste", position = 0))
        val series = db.folderDao().upsert(
            Folder(rootId = root, parentId = null, documentUri = "content://teste/serie", name = "Série", kind = FolderKind.SERIES, sortKey = "serie", lastModified = 0),
        )
        db.documentDao().upsert(
            Document(
                // Never the same key as another run: covers stay in the cache of the app.
                folderId = series, documentUri = Uri.fromFile(file).toString(), name = file.name, mimeType = "", sortKey = file.name,
                sizeBytes = file.length(), lastModified = System.nanoTime(),
            ),
        )
        return series
    }
}
