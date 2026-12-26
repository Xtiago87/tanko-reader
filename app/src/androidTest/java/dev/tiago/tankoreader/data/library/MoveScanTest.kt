package dev.tiago.tankoreader.data.library

import android.database.sqlite.SQLiteDiskIOException
import android.os.Bundle
import android.provider.DocumentsContract
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tiago.tankoreader.data.db.TankoDatabase
import dev.tiago.tankoreader.data.db.dao.ReadingProgressDao
import dev.tiago.tankoreader.data.db.entity.Folder
import dev.tiago.tankoreader.data.db.entity.LibraryRoot
import dev.tiago.tankoreader.data.db.entity.ReadingProgress
import dev.tiago.tankoreader.data.reader.RoomReaderRepository
import dev.tiago.tankoreader.data.reader.RoomReaderStore
import dev.tiago.tankoreader.data.readingsettings.RoomReadingSettingsRepository
import dev.tiago.tankoreader.domain.model.ChapterState
import dev.tiago.tankoreader.domain.model.FitMode
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.ReadingMode
import dev.tiago.tankoreader.domain.model.ReadingSettings
import dev.tiago.tankoreader.domain.model.ScanState
import dev.tiago.tankoreader.domain.model.SeriesDetail
import dev.tiago.tankoreader.render.comic.DiskReserve
import dev.tiago.tankoreader.render.pdf.SystemPdfPageRenderer
import dev.tiago.tankoreader.testing.Fixtures
import dev.tiago.tankoreader.testing.FolderDocumentsProvider
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Issue #83 end to end: folders and files renamed, moved and copied on disk, over the real scanner,
 * Room (on a file, so a restart can be simulated), SAF queries and repositories.
 *
 * Library: root "Mangá" with the series Lâmina do Vento (PDF) and Maré de Papel (CBZ, CB7, CBT and
 * PDF); root "HQ" with the group Capitã Aurora (Arco 1 and one loose file).
 */
@RunWith(AndroidJUnit4::class)
class MoveScanTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val disk = FolderDocumentsProvider.folder(context)
    private val manga = File(disk, "Mangá")
    private val hq = File(disk, "HQ")

    private lateinit var scope: CoroutineScope
    private lateinit var db: TankoDatabase
    private lateinit var scanner: RoomLibraryScanner
    private lateinit var access: RootAccess
    private lateinit var library: RoomLibraryRepository
    private lateinit var reader: RoomReaderRepository
    private lateinit var settings: RoomReadingSettingsRepository

    /** Tree or folder ids (as "test:Mangá") whose listing fails. */
    private val unreadable = CopyOnWriteArrayList<String>()

    /** How many more pages of progress the scanner may write before the database fails; null: any. */
    @Volatile private var progressWritesLeft: Int? = null

    private inner class FailingProgressDao(private val dao: ReadingProgressDao) : ReadingProgressDao by dao {
        override suspend fun upsert(progress: ReadingProgress) {
            progressWritesLeft?.let { left ->
                if (left == 0) throw SQLiteDiskIOException("disk I/O error")
                progressWritesLeft = left - 1
            }
            dao.upsert(progress)
        }
    }

    private inner class FailingSource(private val source: DocumentTreeSource) : DocumentTreeSource by source {
        override fun listChildren(treeUri: String, parentDocumentId: String): List<ScanEntry> {
            if (parentDocumentId in unreadable) throw TreeUnreadableException("Not readable: $parentDocumentId")
            return source.listChildren(treeUri, parentDocumentId)
        }
    }

    @Before
    fun setUp() {
        disk.deleteRecursively()
        context.deleteDatabase(DB)
        FolderDocumentsProvider.reset()
        Fixtures.copy("Mangá", manga)
        Fixtures.copy("Quadrinhos/Maré de Papel", File(manga, "Maré de Papel"))
        Fixtures.copy("HQ", hq)
        openApp()
        runBlocking {
            addRoot("Mangá")
            addRoot("HQ")
            scan()
        }
    }

    @After
    fun tearDown() {
        closeApp()
        context.deleteDatabase(DB)
        disk.deleteRecursively()
        FolderDocumentsProvider.reset()
    }

    private fun openApp() {
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        db = Room.databaseBuilder(context, TankoDatabase::class.java, DB).build()
        access = RootAccess(context)
        scanner = RoomLibraryScanner(
            context, scope, db, db.libraryRootDao(), db.folderDao(), db.documentDao(), FailingProgressDao(db.readingProgressDao()),
            FailingSource(SafDocumentTreeSource(context)), access, SafDocumentFingerprinter(context),
            DiskCoverRepository(context, db.documentDao(), SystemPdfPageRenderer(context), DiskReserve()),
        )
        library = RoomLibraryRepository(db.libraryRootDao(), db.folderDao(), db.documentDao(), db.readingProgressDao(), access, scanner)
        reader = RoomReaderRepository(RoomReaderStore(db, db.documentDao(), db.folderDao(), db.libraryRootDao(), db.readingProgressDao()))
        settings = RoomReadingSettingsRepository(db.folderDao(), db.libraryRootDao(), db.seriesSettingsDao())
    }

    /** Nothing may still be using the database when it closes. */
    private fun closeApp() {
        runBlocking { scope.coroutineContext.job.cancelAndJoin() }
        db.close()
    }

    // 1. Folders renamed or moved

    @Test
    fun renamedSeriesKeepsProgressContinueReadingAndSettings() = runBlocking<Unit> {
        read("Maré de Papel", "Cap 01.cbz", page = PAGES - 1)
        read("Maré de Papel", "Cap 02.cb7", page = 1)
        read("Maré de Papel", "Cap 04.pdf", page = 2)
        read("Maré de Papel", "Cap 03.CBT", page = 3)
        customize("Maré de Papel")
        val before = detail("Maré de Papel")

        move(File(manga, "Maré de Papel"), File(manga, "Maré"))
        scan()

        val after = detail("Maré")
        assertEquals(before.chapters, after.chapters)
        assertEquals(before.summary.copy(name = "Maré"), after.summary)
        assertEquals(CUSTOM, settingsOf("Maré"))
        assertEquals("Maré", library.observeSection(rootId("Mangá")).first()!!.continueReading.first().series.name)
        assertNothingLeftBehind()
    }

    @Test
    fun renamedGroupKeepsEverySeriesInside() = runBlocking<Unit> {
        read("Arco 1", "Vol 2.pdf", page = 3)
        read(LOOSE, "Especial.pdf", page = 1)
        customize("Arco 1")
        customize(LOOSE)
        val before = listOf(detail("Arco 1"), detail(LOOSE))

        move(File(hq, "Capitã Aurora"), File(hq, "Aurora"))
        scan()

        val after = listOf(detail("Arco 1"), detail(LOOSE))
        assertEquals(before.map { it.chapters }, after.map { it.chapters })
        assertEquals(before.map { it.summary }, after.map { it.summary })
        assertEquals(listOf("HQ", "Aurora", "Arco 1"), after.first().breadcrumbs.map { it.name })
        assertEquals(listOf(CUSTOM, CUSTOM), listOf(settingsOf("Arco 1"), settingsOf(LOOSE)))
        assertNothingLeftBehind()
    }

    @Test
    fun seriesMovedIntoAGroupKeepsEverything() = runBlocking<Unit> {
        read("Lâmina do Vento", "Cap 02.pdf", page = 3)
        customize("Lâmina do Vento")
        val before = detail("Lâmina do Vento")

        move(File(manga, "Lâmina do Vento"), File(manga, "Coleção/Lâmina do Vento"))
        scan()

        assertEquals(before.chapters, detail("Lâmina do Vento").chapters)
        assertEquals(before.summary, detail("Lâmina do Vento").summary)
        assertEquals(CUSTOM, settingsOf("Lâmina do Vento"))
        assertNothingLeftBehind()
    }

    @Test
    fun folderAndFilesRenamedTogetherKeepEverything() = runBlocking<Unit> {
        read("Lâmina do Vento", "Cap 01.pdf", page = PAGES - 1)
        read("Lâmina do Vento", "Cap 02.pdf", page = 3)
        customize("Lâmina do Vento")

        move(File(manga, "Lâmina do Vento"), File(manga, "Vento"))
        for (n in 1..3) move(File(manga, "Vento/Cap 0$n.pdf"), File(manga, "Vento/Volume $n.pdf"))
        scan()

        assertEquals(
            mapOf("Volume 1.pdf" to ChapterState.Read, "Volume 2.pdf" to ChapterState.Reading(3, PAGES), "Volume 3.pdf" to ChapterState.Unread),
            states("Vento"),
        )
        assertEquals("Volume 2", detail("Vento").summary.resume!!.chapterTitle)
        assertEquals(CUSTOM, settingsOf("Vento"))
        assertNothingLeftBehind()
    }

    /** Each new name but the last was another folder's, with files of the same names. */
    @Test
    fun renumberedFoldersKeepTheirOwnProgressAndSettings() = runBlocking<Unit> {
        val group = File(hq, "Capitã Aurora")
        File(group, "Arco 2").mkdirs()
        for (n in 1..3) move(File(manga, "Lâmina do Vento/Cap 0$n.pdf"), File(group, "Arco 2/Vol $n.pdf"))
        scan()
        read("Arco 1", "Vol 1.pdf", page = 1)
        read("Arco 2", "Vol 1.pdf", page = 4)
        customize("Arco 2")

        move(File(group, "Arco 2"), File(group, "Arco 3"))
        move(File(group, "Arco 1"), File(group, "Arco 2"))
        scan()

        assertEquals(ChapterState.Reading(1, PAGES), states("Arco 2")["Vol 1.pdf"])
        assertEquals(ChapterState.Reading(4, PAGES), states("Arco 3")["Vol 1.pdf"])
        assertEquals(ReadingSettings(), settingsOf("Arco 2"))
        assertEquals(CUSTOM, settingsOf("Arco 3"))
        assertNothingLeftBehind()
    }

    /** The settings of a series deleted before stay under its folder's URI, and are not of the one that takes it. */
    @Test
    fun aSeriesThatTakesTheNameOfADeletedOneKeepsItsOwnSettings() = runBlocking<Unit> {
        customize("Maré de Papel")
        assertTrue(File(manga, "Maré de Papel").deleteRecursively())
        scan()

        move(File(manga, "Lâmina do Vento"), File(manga, "Maré de Papel"))
        scan()

        assertEquals(ReadingSettings(), settingsOf("Maré de Papel"))
    }

    /** The same file in both, at the same name: its place does not say whose it is, the rest of the folder does. */
    @Test
    fun aFileSharedByRenumberedFoldersFollowsEachOne() = runBlocking<Unit> {
        val group = File(hq, "Capitã Aurora")
        for (n in 1..3) move(File(manga, "Lâmina do Vento/Cap 0$n.pdf"), File(group, "Arco 2/Vol $n.pdf"))
        for (arc in 1..2) Fixtures.copy("HQ/Capitã Aurora/Especial.pdf", File(group, "Arco $arc/Shared.pdf")).setLastModified(1_000_000_000_000)
        scan()
        read("Arco 1", "Shared.pdf", page = 1)
        read("Arco 2", "Shared.pdf", page = 4)

        move(File(group, "Arco 2"), File(group, "Arco 3"))
        move(File(group, "Arco 1"), File(group, "Arco 2"))
        scan()

        assertEquals(ChapterState.Reading(1, PAGES), states("Arco 2")["Shared.pdf"])
        assertEquals(ChapterState.Reading(4, PAGES), states("Arco 3")["Shared.pdf"])
        assertNothingLeftBehind()
    }

    /** Codex, PR #107: a copy of the chapter that stays is in another series. */
    @Test
    fun aChapterThatStaysWhileTheOthersLeaveKeepsEverything() = runBlocking<Unit> {
        val series = File(manga, "Lâmina do Vento")
        File(series, "Cap 01.pdf").copyTo(File(hq, "Outros/Extra.pdf"))
        scan()
        read("Lâmina do Vento", "Cap 01.pdf", page = 3)
        customize("Lâmina do Vento")

        for (n in 2..3) move(File(series, "Cap 0$n.pdf"), File(manga, "Maré de Papel/Vol $n.pdf"))
        scan()

        assertEquals(ChapterState.Reading(3, PAGES) to CUSTOM, states("Lâmina do Vento")["Cap 01.pdf"] to settingsOf("Lâmina do Vento"))
        assertNothingLeftBehind()
    }

    // A name that something else took

    /** Codex, PR #107: a new first arc, and the others one number up. */
    @Test
    fun aNewArcBeforeTheOthersLeavesEachOneItsOwn() = runBlocking<Unit> {
        val group = File(hq, "Capitã Aurora")
        for (n in 1..3) move(File(manga, "Lâmina do Vento/Cap 0$n.pdf"), File(group, "Arco 2/Vol $n.pdf"))
        scan()
        read("Arco 1", "Vol 1.pdf", page = 1)
        read("Arco 2", "Vol 1.pdf", page = 4)
        customize("Arco 2")

        move(File(group, "Arco 2"), File(group, "Arco 3"))
        move(File(group, "Arco 1"), File(group, "Arco 2"))
        Fixtures.copy("HQ/Capitã Aurora/Especial.pdf", File(group, "Arco 1/Vol 1.pdf"))
        scan()

        val arcs = listOf("Arco 1", "Arco 2", "Arco 3")
        assertEquals(
            listOf(ChapterState.Unread, ChapterState.Reading(1, PAGES), ChapterState.Reading(4, PAGES)) to listOf(ReadingSettings(), ReadingSettings(), CUSTOM),
            arcs.map { states(it)["Vol 1.pdf"] } to arcs.map { settingsOf(it) },
        )
        assertNothingLeftBehind()
    }

    @Test
    fun aNewChapterBeforeTheOthersLeavesEachOneItsOwn() = runBlocking<Unit> {
        val series = File(manga, "Lâmina do Vento")
        read("Lâmina do Vento", "Cap 01.pdf", page = 1)
        read("Lâmina do Vento", "Cap 02.pdf", page = 4)

        move(File(series, "Cap 03.pdf"), File(series, "Cap 04.pdf"))
        move(File(series, "Cap 02.pdf"), File(series, "Cap 03.pdf"))
        move(File(series, "Cap 01.pdf"), File(series, "Cap 02.pdf"))
        Fixtures.copy("HQ/Capitã Aurora/Especial.pdf", File(series, "Cap 01.pdf"))
        scan()

        assertEquals(
            listOf(ChapterState.Unread, ChapterState.Reading(1, PAGES), ChapterState.Reading(4, PAGES)),
            (1..3).map { states("Lâmina do Vento")["Cap 0$it.pdf"] },
        )
        assertNothingLeftBehind()
    }

    @Test
    fun aFileMovedAwayTakesItsProgressFromTheOneInItsPlace() = runBlocking<Unit> {
        val file = File(manga, "Lâmina do Vento/Cap 02.pdf")
        read("Lâmina do Vento", "Cap 02.pdf", page = 3)
        customize("Lâmina do Vento")

        move(file, File(manga, "Maré de Papel/Extra.pdf"))
        Fixtures.copy("HQ/Capitã Aurora/Especial.pdf", file)
        scan()

        assertEquals(
            listOf(ChapterState.Unread, ChapterState.Reading(3, PAGES)),
            listOf(states("Lâmina do Vento")["Cap 02.pdf"], states("Maré de Papel")["Extra.pdf"]),
        )
        assertEquals(listOf(CUSTOM, ReadingSettings()), listOf(settingsOf("Lâmina do Vento"), settingsOf("Maré de Papel")))
        assertNothingLeftBehind()
    }

    /** Codex, PR #107: the copy is of another series, which stays. */
    @Test
    fun aCopyInTheOldPlaceOfARenamedSeriesTakesNothing() = runBlocking<Unit> {
        read("Lâmina do Vento", "Cap 02.pdf", page = 3)
        customize("Lâmina do Vento")

        move(File(manga, "Lâmina do Vento"), File(manga, "Movida"))
        File(hq, "Capitã Aurora/Arco 1").copyRecursively(File(manga, "Lâmina do Vento"))
        scan()

        assertEquals(ChapterState.Reading(3, PAGES), states("Movida")["Cap 02.pdf"])
        assertTrue(states("Lâmina do Vento").values.all { it == ChapterState.Unread })
        assertEquals("Movida, Lâmina", listOf(CUSTOM, ReadingSettings()), listOf(settingsOf("Movida"), settingsOf("Lâmina do Vento")))
        assertNothingLeftBehind()
    }

    @Test
    fun aSeriesWithEveryFileReplacedByANewVersionIsTheSame() = runBlocking<Unit> {
        customize("Lâmina do Vento")
        val id = folder("Lâmina do Vento").id
        File(manga, "Lâmina do Vento").listFiles()!!.forEach { Fixtures.copy("HQ/Capitã Aurora/Especial.pdf", it) }
        scan()

        assertEquals(id, folder("Lâmina do Vento").id)
        assertEquals(CUSTOM, settingsOf("Lâmina do Vento"))
    }

    /** Codex, PR #107: the same file was in both, and what is there now may be any of the two. */
    @Test
    fun aFileThatMayComeFromTwoSeriesStartsOver() = runBlocking<Unit> {
        val a = File(manga, "A")
        val b = File(manga, "B")
        Fixtures.copy("HQ/Capitã Aurora/Especial.pdf", File(a, "Um.pdf"))
        Fixtures.copy("HQ/Capitã Aurora/Especial.pdf", File(b, "Dois.pdf"))
        for (n in 1..2) Fixtures.copy("Mangá/Lâmina do Vento/Cap 0$n.pdf", File(b, "Cap 0$n.pdf"))
        scan()
        read("A", "Um.pdf", page = 1)
        read("B", "Dois.pdf", page = 4)
        customize("B")

        assertTrue(b.deleteRecursively())
        move(a, b)
        scan()

        assertEquals(ChapterState.Unread to ReadingSettings(), states("B")["Um.pdf"] to settingsOf("B"))
    }

    /** The same with a file at the same name, and with a copy of the series that left staying in another root. */
    @Test
    fun aFileSharedByRenumberedFoldersStartsOverWhenOneOfThemHasACopy() = runBlocking<Unit> {
        val group = File(hq, "Capitã Aurora")
        for (n in 1..3) Fixtures.copy("Mangá/Lâmina do Vento/Cap 0$n.pdf", File(group, "Arco 2/Vol $n.pdf"))
        for (arc in 1..2) Fixtures.copy("HQ/Capitã Aurora/Especial.pdf", File(group, "Arco $arc/Shared.pdf")).setLastModified(1_000_000_000_000)
        scan()
        read("Arco 1", "Shared.pdf", page = 1)
        read("Arco 2", "Shared.pdf", page = 4)
        customize("Arco 2")

        move(File(group, "Arco 2"), File(group, "Arco 3"))
        move(File(group, "Arco 1"), File(group, "Arco 2"))
        scan()

        assertEquals(
            listOf(ChapterState.Unread, ChapterState.Unread) to listOf(ReadingSettings(), ReadingSettings()),
            listOf("Arco 2", "Arco 3").let { arcs -> arcs.map { states(it)["Shared.pdf"] } to arcs.map { settingsOf(it) } },
        )
    }

    // 2. One file to another series

    @Test
    fun fileMovedToAnotherSeriesTakesOnlyItsProgress() = runBlocking<Unit> {
        read("Lâmina do Vento", "Cap 02.pdf", page = 3)
        read("Maré de Papel", "Cap 01.cbz", page = 1)
        customize("Lâmina do Vento")
        settings.setFit(folder("Maré de Papel").id, FitMode.HEIGHT)

        move(File(manga, "Lâmina do Vento/Cap 02.pdf"), File(manga, "Maré de Papel/Extra.pdf"))
        move(File(manga, "Maré de Papel/Cap 01.cbz"), File(manga, "Lâmina do Vento/Cap 01.cbz"))
        scan()

        assertEquals(ChapterState.Reading(3, PAGES), states("Maré de Papel")["Extra.pdf"])
        assertEquals(ChapterState.Reading(1, PAGES), states("Lâmina do Vento")["Cap 01.cbz"])
        assertEquals("Extra", detail("Maré de Papel").summary.resume!!.chapterTitle)
        assertFalse(detail("Maré de Papel").summary.isNew)
        assertEquals(ReadingSettings(fit = FitMode.HEIGHT), settingsOf("Maré de Papel"))
        assertEquals(CUSTOM, settingsOf("Lâmina do Vento"))
        assertNothingLeftBehind()
    }

    // 3. Copies and identical content

    @Test
    fun copiedSeriesStartsOverAndTheOriginalKeepsEverything() = runBlocking<Unit> {
        read("Lâmina do Vento", "Cap 02.pdf", page = 3)
        customize("Lâmina do Vento")
        val before = detail("Lâmina do Vento")

        File(manga, "Lâmina do Vento").copyRecursively(File(manga, "Cópia"))
        scan()

        assertEquals(before, detail("Lâmina do Vento"))
        assertEquals(CUSTOM, settingsOf("Lâmina do Vento"))
        assertTrue(states("Cópia").values.all { it == ChapterState.Unread })
        assertEquals(ReadingSettings(), settingsOf("Cópia"))
        assertEquals(1, progress().size)
    }

    /** What shows up may as well be another copy of the one that stays, with the first one deleted. */
    @Test
    fun seriesRenamedWhileItsCopyStaysStartsOver() = runBlocking<Unit> {
        File(manga, "Lâmina do Vento").copyRecursively(File(manga, "Cópia"))
        scan()
        read("Lâmina do Vento", "Cap 02.pdf", page = 3)
        read("Cópia", "Cap 02.pdf", page = 1)
        customize("Lâmina do Vento")

        move(File(manga, "Lâmina do Vento"), File(manga, "Vento"))
        scan()

        assertEquals(ChapterState.Unread, states("Vento")["Cap 02.pdf"])
        assertEquals(ChapterState.Reading(1, PAGES), states("Cópia")["Cap 02.pdf"])
        assertEquals(listOf(ReadingSettings(), ReadingSettings()), listOf(settingsOf("Vento"), settingsOf("Cópia")))
    }

    /** Codex, PR #107: two identical series, one in each root, and the same file renamed in both. */
    @Test
    fun identicalSeriesThatStayKeepTheirOwnProgressWhenAFileIsRenamed() = runBlocking<Unit> {
        File(manga, "Lâmina do Vento").copyRecursively(File(hq, "Cópia"))
        scan()
        read("Lâmina do Vento", "Cap 02.pdf", page = 3)
        read("Cópia", "Cap 02.pdf", page = 1)
        customize("Lâmina do Vento")

        move(File(manga, "Lâmina do Vento/Cap 01.pdf"), File(manga, "Lâmina do Vento/Um.pdf"))
        move(File(hq, "Cópia/Cap 01.pdf"), File(hq, "Cópia/Um.pdf"))
        scan()

        assertEquals(ChapterState.Reading(3, PAGES), states("Lâmina do Vento")["Cap 02.pdf"])
        assertEquals(ChapterState.Reading(1, PAGES), states("Cópia")["Cap 02.pdf"])
        assertEquals(listOf(CUSTOM, ReadingSettings()), listOf(settingsOf("Lâmina do Vento"), settingsOf("Cópia")))
    }

    /** Codex, PR #107: the chapters went into a series that was there, and a copy is in a new folder. */
    @Test
    fun aCopyTakesNothingWhenTheOriginalWentIntoAnotherSeries() = runBlocking<Unit> {
        val series = File(manga, "Lâmina do Vento")
        read("Lâmina do Vento", "Cap 02.pdf", page = 3)
        customize("Lâmina do Vento")
        series.copyRecursively(File(manga, "Backup"))
        series.listFiles()!!.forEach { move(it, File(hq, "Capitã Aurora/Arco 1/${it.name}")) }
        series.delete()
        scan()

        assertTrue((states("Backup").values + states("Arco 1").values).all { it == ChapterState.Unread })
        assertEquals(ReadingSettings(), settingsOf("Backup"))
        assertEquals(0, progress().size)
    }

    /** The files of one series took the place of all those of another, but part of them went elsewhere. */
    @Test
    fun aFolderLeftWithFilesOfAnotherSeriesOnlyStartsOver() = runBlocking<Unit> {
        customize("Maré de Papel")
        read("Lâmina do Vento", "Cap 02.pdf", page = 3)
        val target = File(manga, "Maré de Papel")
        target.listFiles()!!.forEach { assertTrue(it.deleteRecursively()) }
        move(File(manga, "Lâmina do Vento/Cap 02.pdf"), File(target, "Cap 02.pdf"))
        scan()

        assertEquals(ChapterState.Reading(3, PAGES), states("Maré de Papel")["Cap 02.pdf"])
        assertEquals(ReadingSettings(), settingsOf("Maré de Papel"))
        assertNothingLeftBehind()
    }

    /** Nothing tells which one is which: neither gets the progress of the other. */
    @Test
    fun identicalSeriesRenamedTogetherStartOver() = runBlocking<Unit> {
        File(manga, "Lâmina do Vento").copyRecursively(File(manga, "Cópia"))
        scan()
        read("Lâmina do Vento", "Cap 02.pdf", page = 3)
        customize("Lâmina do Vento")

        move(File(manga, "Lâmina do Vento"), File(manga, "A"))
        move(File(manga, "Cópia"), File(manga, "B"))
        scan()

        assertTrue((states("A").values + states("B").values).all { it == ChapterState.Unread })
        assertEquals(listOf(ReadingSettings(), ReadingSettings()), listOf(settingsOf("A"), settingsOf("B")))
        assertEquals(0, progress().size)
    }

    // 4. Between two roots of the library

    @Test
    fun seriesMovedToARootScannedLaterKeepsEverything() = assertMovesBetweenRoots(manga, "Maré de Papel", hq, "Cap 03.CBT")

    @Test
    fun seriesMovedToARootScannedBeforeKeepsEverything() = assertMovesBetweenRoots(File(hq, "Capitã Aurora"), "Arco 1", manga, "Vol 2.pdf")

    private fun assertMovesBetweenRoots(from: File, series: String, to: File, file: String) = runBlocking<Unit> {
        read(series, file, page = 3)
        customize(series)
        val before = detail(series)

        move(File(from, series), File(to, series))
        scan()

        assertEquals(before.chapters, detail(series).chapters)
        assertEquals(before.summary, detail(series).summary)
        assertEquals(rootId(to.name), detail(series).rootId)
        assertEquals(CUSTOM, settingsOf(series))
        assertNothingLeftBehind()
    }

    @Test
    fun fileMovedToAnotherRootKeepsItsProgress() = runBlocking<Unit> {
        read("Lâmina do Vento", "Cap 02.pdf", page = 3)
        move(File(manga, "Lâmina do Vento/Cap 02.pdf"), File(hq, "Capitã Aurora/Arco 1/Vol 4.pdf"))
        scan()

        assertEquals(ChapterState.Reading(3, PAGES), states("Arco 1")["Vol 4.pdf"])
        assertEquals(ReadingSettings(), settingsOf("Arco 1"))
        assertNothingLeftBehind()
    }

    /** The old root has nothing left to show. */
    @Test
    fun theLastSeriesOfARootKeepsEverythingInAnother() = runBlocking<Unit> {
        assertTrue(File(manga, "Maré de Papel").deleteRecursively())
        scan()
        assertMovesBetweenRoots(manga, "Lâmina do Vento", hq, "Cap 02.pdf")
    }

    @Test
    fun theLastFileOfARootKeepsItsProgressInAnother() = runBlocking<Unit> {
        assertTrue(File(manga, "Maré de Papel").deleteRecursively())
        for (n in listOf(1, 3)) assertTrue(File(manga, "Lâmina do Vento/Cap 0$n.pdf").delete())
        scan()
        read("Lâmina do Vento", "Cap 02.pdf", page = 3)
        move(File(manga, "Lâmina do Vento/Cap 02.pdf"), File(hq, "Capitã Aurora/Arco 1/Vol 4.pdf"))
        scan()

        assertEquals(ChapterState.Reading(3, PAGES), states("Arco 1")["Vol 4.pdf"])
    }

    /** Two places could be the series now, so none is, wherever the copy and the original went. */
    @Test
    fun seriesCopiedAndMovedAtOnceStartsOverInBothPlaces() = assertCopyAndMoveStartOver("Lâmina do Vento") { root, name -> File(root, name) }

    @Test
    fun fileCopiedAndMovedAtOnceStartsOverInBothPlaces() = assertCopyAndMoveStartOver("Lâmina do Vento/Cap 02.pdf") { root, name ->
        root.walk().first { it.isDirectory && it.name in setOf("Maré de Papel", "Arco 1", "Outra") }.resolve("$name.pdf")
    }

    private fun assertCopyAndMoveStartOver(original: String, place: (root: File, name: String) -> File) = runBlocking<Unit> {
        val webtoon = File(disk, "Webtoon")
        Fixtures.copy("Quadrinhos/Farol de Sal/Cap 01.cbr", File(webtoon, "Outra/Cap 01.cbr"))
        addRoot("Webtoon")
        scan()
        for ((copyTo, moveTo) in listOf(manga to hq, hq to manga, hq to webtoon, webtoon to hq)) {
            read("Lâmina do Vento", "Cap 02.pdf", page = 3)
            val from = File(manga, original)
            val copy = place(copyTo, "Cópia")
            val moved = place(moveTo, "Movida")
            from.copyRecursively(copy)
            move(from, moved)
            scan()
            assertEquals("copied to ${copyTo.name}, moved to ${moveTo.name}", emptyList<Any>(), progress())

            // As before, for the next pair.
            move(moved, from)
            assertTrue(copy.deleteRecursively())
            scan()
        }
    }

    /** The added root is only the one the screens show as being read: the series that went there comes from another. */
    @Test
    fun seriesMovedToARootJustAddedKeepsEverything() = runBlocking<Unit> {
        read("Lâmina do Vento", "Cap 02.pdf", page = 3)
        customize("Lâmina do Vento")
        val before = detail("Lâmina do Vento")
        move(File(manga, "Lâmina do Vento"), File(disk, "Nova/Lâmina do Vento"))

        val added = addRoot("Nova")
        scan(added)

        assertEquals(before.chapters, detail("Lâmina do Vento").chapters)
        assertEquals(added, detail("Lâmina do Vento").rootId)
        assertEquals(CUSTOM, settingsOf("Lâmina do Vento"))
        assertFalse(detail("Lâmina do Vento").summary.isNew)
    }

    // Folders that cannot be read, failures and restarts

    /** What the provider left out is not gone: nothing goes to the copy, and the root is not marked as lost. */
    @Test
    fun aFolderStillLoadingOrWithAnErrorLosesNothing() = runBlocking<Unit> {
        read("Lâmina do Vento", "Cap 02.pdf", page = 3)
        customize("Lâmina do Vento")
        val before = detail("Lâmina do Vento")
        File(manga, "Lâmina do Vento").copyRecursively(File(hq, "Cópia"))

        val incomplete = listOf(
            "test:Mangá" to setOf("Lâmina do Vento"),
            "test:Mangá/Lâmina do Vento" to setOf("Cap 02.pdf"),
        )
        for ((folder, missing) in incomplete) {
            for (extras in listOf(LOADING, ERROR)) {
                FolderDocumentsProvider.partial[folder] = FolderDocumentsProvider.Companion.Partial(missing, extras)
                scan()
                assertEquals("$folder $extras", before, detail("Lâmina do Vento"))
                assertEquals(CUSTOM, settingsOf("Lâmina do Vento"))
                assertTrue(states("Cópia").values.all { it == ChapterState.Unread })
                assertEquals(emptySet<Long>(), access.unreadable.value)
            }
            FolderDocumentsProvider.partial.clear()
        }
    }

    /** The real new place may be what the provider left out, so the copy that is there gets nothing. */
    @Test
    fun aCopyTakesNothingWhileARootIsNotListedWhole() = runBlocking<Unit> {
        for ((n, extras) in listOf(LOADING, ERROR).withIndex()) {
            val series = listOf("Lâmina do Vento", "Maré de Papel")[n]
            read(series, detail(series).chapters.first().fileName, page = 1)
            customize(series)
            File(manga, series).copyRecursively(File(manga, "Cópia $n"))
            move(File(manga, series), File(hq, "Movida $n"))
            FolderDocumentsProvider.partial["test:HQ"] = FolderDocumentsProvider.Companion.Partial(setOf("Movida $n"), extras)
            scan()

            assertTrue(states("Cópia $n").values.all { it == ChapterState.Unread })
            assertEquals(ReadingSettings(), settingsOf("Cópia $n"))
            FolderDocumentsProvider.partial.clear()
            scan()
        }
    }

    /** A root that opens but whose folders could not all be listed is one that was not listed whole. */
    @Test
    fun aCopyTakesNothingWhileAFolderOfAnotherRootFails() = runBlocking<Unit> {
        read("Lâmina do Vento", "Cap 02.pdf", page = 3)
        File(manga, "Lâmina do Vento").copyRecursively(File(manga, "Cópia"))
        move(File(manga, "Lâmina do Vento"), File(hq, "Vento"))
        unreadable += "test:HQ/Vento"
        scan()

        assertTrue(states("Cópia").values.all { it == ChapterState.Unread })
    }

    /** Issue #66 needs no other folder. */
    @Test
    fun aFileRenamedInItsFolderGoesOnWhileAnotherRootIsNotListedWhole() = runBlocking<Unit> {
        read("Lâmina do Vento", "Cap 02.pdf", page = 3)
        move(File(manga, "Lâmina do Vento/Cap 02.pdf"), File(manga, "Lâmina do Vento/Dois.pdf"))
        FolderDocumentsProvider.partial["test:HQ"] = FolderDocumentsProvider.Companion.Partial(emptySet(), LOADING)
        scan()

        assertEquals(ChapterState.Reading(3, PAGES), states("Lâmina do Vento")["Dois.pdf"])
    }

    /** A provider that never stops saying it is loading still shows what it has. */
    @Test
    fun aNewRootThatNeverEndsLoadingShowsWhatItHas() = runBlocking<Unit> {
        Fixtures.copy("Mangá/Lâmina do Vento", File(disk, "Nuvem/A"))
        Fixtures.copy("Mangá/Lâmina do Vento", File(disk, "Nuvem/B"))
        FolderDocumentsProvider.partial["test:Nuvem"] = FolderDocumentsProvider.Companion.Partial(setOf("B"), LOADING)
        val added = addRoot("Nuvem")
        scan(added)
        assertEquals(listOf("A"), db.folderDao().getByRoot(added).map { it.name })

        FolderDocumentsProvider.partial["test:Nuvem"] = FolderDocumentsProvider.Companion.Partial(emptySet(), LOADING)
        scan()
        assertEquals(setOf("A", "B"), db.folderDao().getByRoot(added).map { it.name }.toSet())
        assertFalse("found while the first listing went on", detail("B").summary.isNew)
        assertEquals(emptySet<Long>(), access.unreadable.value)
    }

    /** The series did not leave the root that could not be read, whatever the other root shows. */
    @Test
    fun aRootThatCannotBeReadLosesNothingToAnother() = runBlocking<Unit> {
        read("Lâmina do Vento", "Cap 02.pdf", page = 3)
        customize("Lâmina do Vento")
        val before = detail("Lâmina do Vento")
        File(manga, "Lâmina do Vento").copyRecursively(File(hq, "Cópia"))

        for (folder in listOf("test:Mangá", "test:Mangá/Lâmina do Vento")) {
            unreadable += folder
            scan()
            assertEquals(folder, before, detail("Lâmina do Vento"))
            assertTrue(folder, states("Cópia").values.all { it == ChapterState.Unread })
            unreadable.clear()
        }

        scan()
        assertEquals(before, detail("Lâmina do Vento"))
        assertEquals(CUSTOM, settingsOf("Lâmina do Vento"))
    }

    @Test
    fun aFailureInTheMiddleChangesNothingAndTheNextScanFinishes() = runBlocking<Unit> {
        read("Lâmina do Vento", "Cap 01.pdf", page = 1)
        read("Lâmina do Vento", "Cap 02.pdf", page = 3)
        customize("Lâmina do Vento")
        val before = detail("Lâmina do Vento")
        val saved = progress()
        move(File(manga, "Lâmina do Vento"), File(hq, "Vento"))

        progressWritesLeft = 1
        scan()

        assertEquals("the scan did fail", 0, progressWritesLeft)
        assertEquals(before, detail("Lâmina do Vento"))
        assertEquals(CUSTOM, settingsOf("Lâmina do Vento"))
        assertEquals(saved, progress())

        progressWritesLeft = null
        scan()

        assertEquals(before.chapters, detail("Vento").chapters)
        assertEquals(CUSTOM, settingsOf("Vento"))
        assertNothingLeftBehind()
    }

    @Test
    fun theAppRestartedBeforeTheScanEndsFinishesOnTheNextOne() = runBlocking<Unit> {
        read("Lâmina do Vento", "Cap 02.pdf", page = 3)
        customize("Lâmina do Vento")
        val before = detail("Lâmina do Vento")
        move(File(manga, "Lâmina do Vento"), File(manga, "Vento"))

        val reading = CompletableDeferred<Unit>()
        FolderDocumentsProvider.onOpen = {
            reading.complete(Unit)
            Thread.sleep(200)
        }
        scanner.requestScan(null)
        withTimeout(10_000) { reading.await() }
        closeApp()
        FolderDocumentsProvider.onOpen = null
        openApp()
        assertEquals("nothing was written yet", before, detail("Lâmina do Vento"))

        scan()

        assertEquals(before.chapters, detail("Vento").chapters)
        assertEquals(CUSTOM, settingsOf("Vento"))
        assertNothingLeftBehind()
    }

    // The open chapter, deletions and cost

    @Test
    fun theOpenChapterGoesOnWhenItsSeriesIsRenamed() = runBlocking<Unit> {
        read("Lâmina do Vento", "Cap 02.pdf", page = 3)
        customize("Lâmina do Vento")
        val open = reader.loadDocument(chapterId("Lâmina do Vento", "Cap 02.pdf"))!!
        val inLibrary = CopyOnWriteArrayList<Boolean>()
        val shown = CopyOnWriteArrayList<ReadingSettings?>()
        val watching = scope.launch {
            launch { reader.observeInLibrary(open.documentId).toList(inLibrary) }
            launch { settings.observeSeriesSettings(open.seriesFolderId).collect { shown += it?.effective } }
        }
        waitUntil { inLibrary.isNotEmpty() && shown.isNotEmpty() }

        move(File(manga, "Lâmina do Vento"), File(hq, "Vento"))
        scanner.requestScan(null)
        waitUntil { db.folderDao().getByRoot(rootId("HQ")).any { it.name == "Vento" } }
        reader.saveProgress(open.documentId, 4, PAGES)
        delay(300) // what the scan wrote reaches the observers
        watching.cancelAndJoin()
        waitUntil { scope.coroutineContext.job.children.none() }

        assertEquals(setOf(true), inLibrary.toSet())
        assertEquals(setOf<ReadingSettings?>(CUSTOM), shown.toSet())
        assertEquals(4, reader.loadDocument(open.documentId)!!.startPage)
        assertEquals(ChapterState.Reading(4, PAGES), states("Vento")["Cap 02.pdf"])
        assertNothingLeftBehind()
    }

    /** The folder and its settings change in one transaction: whoever watches sees both or neither. */
    @Test
    fun theOpenChapterNeverSeesTheDefaultSettingsWhileItsFolderChanges() = runBlocking<Unit> {
        customize("Lâmina do Vento")
        val folder = folder("Lâmina do Vento")
        val shown = CopyOnWriteArrayList<ReadingSettings?>()
        val watching = scope.launch { settings.observeSeriesSettings(folder.id).collect { shown += it?.effective } }
        waitUntil { shown.isNotEmpty() }

        var uri = folder.documentUri
        repeat(200) { n ->
            val next = "${folder.documentUri}$n"
            db.withTransaction {
                db.folderDao().upsert(folder.copy(documentUri = next))
                val saved = db.seriesSettingsDao().getBySeriesUris(listOf(uri)).single()
                db.seriesSettingsDao().delete(uri)
                db.seriesSettingsDao().upsert(saved.copy(seriesUri = next))
            }
            uri = next
            delay(3)
        }
        delay(200)
        watching.cancelAndJoin()

        assertEquals(setOf<ReadingSettings?>(CUSTOM), shown.toSet())
    }

    @Test
    fun deletedSeriesLosesItsProgress() = runBlocking<Unit> {
        read("Lâmina do Vento", "Cap 02.pdf", page = 3)
        assertTrue(File(manga, "Lâmina do Vento").deleteRecursively())
        scan()

        assertEquals(0, progress().size)
        assertNothingLeftBehind()
    }

    @Test
    fun onlyMovedFilesAreReadAndOnlyOnce() = runBlocking<Unit> {
        FolderDocumentsProvider.opened.clear()
        scan()
        assertEquals(emptyList<String>(), FolderDocumentsProvider.opened.toList())

        move(File(manga, "Lâmina do Vento"), File(hq, "Vento"))
        scan()
        assertEquals(3, FolderDocumentsProvider.opened.size)

        scan()
        assertEquals(3, FolderDocumentsProvider.opened.size)
    }

    private suspend fun addRoot(name: String): Long = db.libraryRootDao().insert(
        LibraryRoot(
            treeUri = FolderDocumentsProvider.treeUri(context, name).toString(),
            displayName = name,
            position = (db.libraryRootDao().maxPosition() ?: -1) + 1,
        ),
    )

    private suspend fun scan(rootId: Long? = null) {
        scanner.requestScan(rootId)
        waitUntilQuiet()
    }

    /** The queue and the background pass that follows a scan are done. */
    private suspend fun waitUntilQuiet() {
        waitUntil { scanner.state.value == ScanState.Idle && scope.coroutineContext.job.children.none() }
    }

    private suspend fun waitUntil(condition: suspend () -> Boolean) = withTimeout(20_000) {
        while (!condition()) delay(10)
    }

    private fun move(from: File, to: File) {
        to.parentFile!!.mkdirs()
        assertTrue(from.renameTo(to))
    }

    private suspend fun rootId(name: String): Long = db.libraryRootDao().getAll().single { it.displayName == name }.id

    private suspend fun folders(): List<Folder> = db.libraryRootDao().getAll().flatMap { db.folderDao().getByRoot(it.id) }

    private suspend fun folder(name: String): Folder = folders().single { it.name == name }

    private suspend fun detail(series: String): SeriesDetail = library.observeSeries(folder(series).id).first()!!

    private suspend fun states(series: String): Map<String, ChapterState> = detail(series).chapters.associate { it.fileName to it.state }

    private suspend fun chapterId(series: String, file: String): Long = detail(series).chapters.single { it.fileName == file }.documentId

    private suspend fun read(series: String, file: String, page: Int) = reader.saveProgress(chapterId(series, file), page, PAGES)

    private suspend fun customize(series: String) {
        val id = folder(series).id
        settings.setDirection(id, CUSTOM.direction)
        settings.setMode(id, CUSTOM.mode)
        settings.setFit(id, CUSTOM.fit)
    }

    private suspend fun settingsOf(series: String): ReadingSettings = settings.observeSeriesSettings(folder(series).id).first()!!.effective

    private fun progress(): List<Pair<String, Int>> = query("SELECT document_uri, page FROM reading_progress ORDER BY document_uri") { it.getString(0) to it.getInt(1) }

    /** Every progress belongs to a file of the library and, except for a deleted series, so do the settings. */
    private suspend fun assertNothingLeftBehind() {
        val files = db.libraryRootDao().getAll().flatMap { db.documentDao().getByRoot(it.id) }
        assertEquals(emptyList<String>(), progress().map { it.first } - files.map { it.documentUri }.toSet())
        assertEquals(emptyList<String>(), query("SELECT series_uri FROM series_settings") { it.getString(0) } - folders().map { it.documentUri }.toSet())
        assertEquals(
            "progress points at the series of its file",
            0,
            query(
                "SELECT COUNT(*) FROM reading_progress p JOIN document d ON d.document_uri = p.document_uri " +
                    "JOIN folder f ON f.id = d.folder_id WHERE f.document_uri != p.series_uri",
            ) { it.getInt(0) }.single(),
        )
    }

    private fun <T> query(sql: String, row: (android.database.Cursor) -> T): List<T> =
        db.query(sql, null).use { cursor -> List(cursor.count) { cursor.moveToNext(); row(cursor) } }

    private companion object {
        const val DB = "move-scan-test.db"
        const val PAGES = 6
        const val LOOSE = "Avulsos"
        val LOADING = Bundle().apply { putBoolean(DocumentsContract.EXTRA_LOADING, true) }
        val ERROR = Bundle().apply { putString(DocumentsContract.EXTRA_ERROR, "No connection") }
        val CUSTOM = ReadingSettings(direction = ReadingDirection.RTL, mode = ReadingMode.VERTICAL, fit = FitMode.WIDTH)
    }
}
