package dev.tiago.tankoreader.ui.library

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap
import dev.tiago.tankoreader.domain.model.Breadcrumb
import dev.tiago.tankoreader.domain.model.Chapter
import dev.tiago.tankoreader.domain.model.ChapterState
import dev.tiago.tankoreader.domain.model.ChapterUnit
import dev.tiago.tankoreader.domain.model.ContinueReading
import dev.tiago.tankoreader.domain.model.FitMode
import dev.tiago.tankoreader.domain.model.GroupDetail
import dev.tiago.tankoreader.domain.model.GroupSummary
import dev.tiago.tankoreader.domain.model.LibraryItem
import dev.tiago.tankoreader.domain.model.LibraryRootFolder
import dev.tiago.tankoreader.domain.model.LibrarySection
import dev.tiago.tankoreader.domain.model.ReadingDirection
import dev.tiago.tankoreader.domain.model.ReadingSettings
import dev.tiago.tankoreader.domain.model.ResumePoint
import dev.tiago.tankoreader.domain.model.SectionContent
import dev.tiago.tankoreader.domain.model.SeriesDetail
import dev.tiago.tankoreader.domain.model.SeriesReadingSettings
import dev.tiago.tankoreader.domain.model.SeriesStatus
import dev.tiago.tankoreader.domain.model.SeriesSummary

/**
 * Sample library for the @Preview functions, mirroring the mockups (Lâmina do Vento, Hanami, Capitã Aurora...).
 * Never used by the running app.
 */
internal object LibrarySampleData {

    const val MANGA_ID = 1L
    const val HQ_ID = 2L
    const val LAMINA_DO_VENTO_ID = 101L
    const val HANAMI_ID = 102L
    const val CAPITA_AURORA_ID = 201L

    val manga = LibrarySection(MANGA_ID, "Mangá", 10, ReadingDirection.RTL, accessible = true)
    val hq = LibrarySection(HQ_ID, "HQ", 6, ReadingDirection.LTR, accessible = true)
    val sections = listOf(manga, hq)

    private fun series(
        id: Long,
        name: String,
        read: Int,
        total: Int,
        unit: ChapterUnit = ChapterUnit.CHAPTER,
        isNew: Boolean = false,
        resume: ResumePoint? = null,
    ): SeriesSummary {
        val status = when {
            read == total && total > 0 && resume == null -> SeriesStatus.COMPLETED
            read > 0 -> SeriesStatus.READING
            else -> SeriesStatus.NOT_STARTED
        }
        return SeriesSummary(
            folderId = id,
            name = name,
            chapterCount = total,
            readCount = read,
            fraction = if (total == 0) 0f else read.toFloat() / total,
            status = status,
            unit = unit,
            isNew = isNew,
            resume = resume ?: if (status == SeriesStatus.COMPLETED) null else ResumePoint(id * 10, "Cap 01", 0, null, 0f),
        )
    }

    private fun resume(documentId: Long, title: String, page: Int, count: Int) =
        ResumePoint(documentId, title, page - 1, count, page.toFloat() / count)

    val laminaDoVento = series(LAMINA_DO_VENTO_ID, "Lâmina do Vento", 47, 52, resume = resume(1047, "Cap 47", 12, 38))
    val hanami = series(HANAMI_ID, "Hanami", 3, 8, ChapterUnit.VOLUME, resume = resume(1203, "Vol 3", 88, 144))
    val oni = series(103, "Oni no Mori", 9, 41, resume = resume(1309, "Cap 9", 4, 40))
    val nuvem = series(104, "Nuvem de Papel", 72, 72)
    val laminaAzul = series(105, "Lâmina Azul", 0, 24, isNew = true)
    val sora = series(106, "Sora", 0, 12)
    val fumaca = series(107, "Fumaça", 0, 16)
    val mare = series(108, "Maré Vermelha", 11, 20, resume = resume(1411, "Cap 11", 3, 30))
    val kobe = series(109, "Ondas de Kōbe", 1, 12, resume = resume(1501, "Cap 01", 9, 30))
    val yoru = series(110, "Yoru", 30, 30)

    val mangaContent = SectionContent(
        section = manga,
        continueReading = listOf(
            ContinueReading(laminaDoVento, laminaDoVento.resume!!, 3),
            ContinueReading(hanami, hanami.resume!!, 2),
            ContinueReading(oni, oni.resume!!, 1),
        ),
        items = listOf(fumaca, hanami, laminaAzul, laminaDoVento, mare, nuvem, kobe, oni, sora, yoru).map(LibraryItem::Series),
    )

    // HQ: a group (Capitã Aurora, with "Avulsos" last, decision 7) and loose series.
    private val arc1 = series(211, "Arco 1 — Cidade Alta", 6, 6, ChapterUnit.VOLUME)
    val arc2 = series(
        212, "Arco 2 — Tempestade de Vidro", 4, 7, ChapterUnit.VOLUME,
        resume = resume(2124, "vol 4", 17, 30),
    )
    private val arc3 = series(213, "Arco 3 — Sinos de Ferro", 0, 5, ChapterUnit.VOLUME)
    private val arc4 = series(214, "Arco 4 — Tribunal Noturno", 0, 6, ChapterUnit.VOLUME)
    private val avulsos = series(215, "Avulsos", 0, 2, ChapterUnit.VOLUME).copy(isLoose = true)

    val capitaAurora = GroupSummary(
        folderId = CAPITA_AURORA_ID,
        name = "Capitã Aurora",
        childCount = 5,
        documentCount = 26,
        coverSeriesIds = listOf(212, 213, 214),
        readCount = 10,
        fraction = 10f / 26,
        status = SeriesStatus.READING,
        unit = ChapterUnit.VOLUME,
    )

    val capitaAuroraDetail = GroupDetail(
        summary = capitaAurora,
        rootId = hq.rootId,
        breadcrumbs = listOf(Breadcrumb(null, "HQ"), Breadcrumb(CAPITA_AURORA_ID, "Capitã Aurora")),
        children = listOf(arc1, arc2, arc3, arc4, avulsos).map(LibraryItem::Series),
        direction = ReadingDirection.LTR,
    )

    val hqContent = SectionContent(
        section = hq,
        continueReading = listOf(ContinueReading(arc2, arc2.resume!!, 1)),
        items = listOf(
            LibraryItem.Group(capitaAurora),
            LibraryItem.Series(series(221, "Cinza", 2, 6, ChapterUnit.VOLUME, resume = resume(2212, "Vol 2", 5, 60))),
            LibraryItem.Series(series(222, "Farol Noturno", 0, 4, ChapterUnit.VOLUME, isNew = true)),
        ),
    )

    /** Section whose root is a folder of PDFs only: a single series with the folder name (decision 7). */
    val singleSeriesSection = LibrarySection(3, "Lâmina do Vento", 1, ReadingDirection.RTL, accessible = true)
    val singleSeriesContent = SectionContent(
        section = singleSeriesSection,
        continueReading = emptyList(),
        items = listOf(LibraryItem.Series(series(301, "Lâmina do Vento", 0, 52, isNew = false))),
    )

    val emptyContent = SectionContent(manga.copy(seriesCount = 0), emptyList(), emptyList())

    val laminaDoVentoDetail = SeriesDetail(
        summary = laminaDoVento,
        rootId = manga.rootId,
        sectionName = "Mangá",
        breadcrumbs = listOf(Breadcrumb(null, "Mangá"), Breadcrumb(LAMINA_DO_VENTO_ID, "Lâmina do Vento")),
        totalPages = 1986,
        chapters = (1..52).map { n ->
            val pages = listOf(38, 36, 40, 34, 38, 42, 36)[n % 7]
            Chapter(
                documentId = 1000L + n,
                title = "Cap %02d".format(n),
                fileName = "cap %02d.pdf".format(n),
                pageCount = pages,
                sizeBytes = 18_000_000,
                state = when {
                    n < 47 -> ChapterState.Read
                    n == 47 -> ChapterState.Reading(page = 11, pageCount = 38)
                    else -> ChapterState.Unread
                },
            )
        },
    )

    val laminaDoVentoSettings = SeriesReadingSettings(
        seriesFolderId = LAMINA_DO_VENTO_ID,
        sectionName = "Mangá",
        sectionDefault = ReadingSettings(direction = ReadingDirection.RTL),
        fitOverride = FitMode.PAGE,
    )

    /** Arc 2 of Capitã Aurora, the series in the detail pane of the HQ section (02b). */
    val arc2Detail = SeriesDetail(
        summary = arc2,
        rootId = hq.rootId,
        sectionName = "HQ",
        breadcrumbs = listOf(
            Breadcrumb(null, "HQ"),
            Breadcrumb(CAPITA_AURORA_ID, "Capitã Aurora"),
            Breadcrumb(arc2.folderId, arc2.name),
        ),
        totalPages = 7 * 30,
        chapters = (1..7).map { n ->
            Chapter(
                documentId = 2120L + n,
                title = "vol $n",
                fileName = "vol $n.pdf",
                pageCount = 30,
                sizeBytes = 60_000_000,
                state = when {
                    n < 4 -> ChapterState.Read
                    n == 4 -> ChapterState.Reading(page = 16, pageCount = 30)
                    else -> ChapterState.Unread
                },
            )
        },
    )

    val arc2Settings = SeriesReadingSettings(
        seriesFolderId = arc2.folderId,
        sectionName = "HQ",
        sectionDefault = ReadingSettings(direction = ReadingDirection.LTR),
    )

    val roots = listOf(
        LibraryRootFolder(MANGA_ID, "Mangá", "Armazenamento interno › Livros › Mangá", 10, ReadingDirection.RTL, true),
        LibraryRootFolder(HQ_ID, "HQ", "Cartão SD › Quadrinhos › HQ", 6, ReadingDirection.LTR, true),
    )

    /** Abstract gradient covers, one palette per id (like the mockups' placeholders). */
    val covers = CoverLoader { id, width -> sampleCover(id, width) }

    private val palettes = listOf(
        intArrayOf(0xFF0E3B3A.toInt(), 0xFF061615.toInt(), 0xFFFF8A3D.toInt()),
        intArrayOf(0xFFFBEFF2.toInt(), 0xFFEAD3DB.toInt(), 0xFFE98AA8.toInt()),
        intArrayOf(0xFF13200F.toInt(), 0xFF0B1409.toInt(), 0xFFE9D9B5.toInt()),
        intArrayOf(0xFFF07A1A.toInt(), 0xFFE36A0C.toInt(), 0xFF1B1B1B.toInt()),
        intArrayOf(0xFF1A2F6B.toInt(), 0xFF070B1C.toInt(), 0xFFE8F1FF.toInt()),
        intArrayOf(0xFF4BA3E6.toInt(), 0xFFB8E0F7.toInt(), 0xFFFFFFFF.toInt()),
        intArrayOf(0xFF5A5A5A.toInt(), 0xFF1C1C1C.toInt(), 0xFF8C8C8C.toInt()),
        intArrayOf(0xFFB3161B.toInt(), 0xFF8E0F14.toInt(), 0xFFF2D16B.toInt()),
        intArrayOf(0xFF0F4C81.toInt(), 0xFF1565A8.toInt(), 0xFFF4E3C1.toInt()),
        intArrayOf(0xFF10102A.toInt(), 0xFF2B1B4F.toInt(), 0xFFF5F1D8.toInt()),
        intArrayOf(0xFF2A0207.toInt(), 0xFF0B0002.toInt(), 0xFFC8102E.toInt()),
    )

    private fun sampleCover(id: Long, width: Int): ImageBitmap {
        val w = width.coerceIn(32, 400)
        val h = w * 3 / 2
        val (top, bottom, spot) = palettes[(id % palettes.size).toInt()].let { Triple(it[0], it[1], it[2]) }
        val bitmap = createBitmap(w, h)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, w * 0.3f, h.toFloat(), top, bottom, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        paint.shader = RadialGradient(w * 0.68f, h * 0.32f, w * 0.22f, spot, spot and 0x00FFFFFF, Shader.TileMode.CLAMP)
        canvas.drawCircle(w * 0.68f, h * 0.32f, w * 0.22f, paint)
        return bitmap.asImageBitmap()
    }
}
