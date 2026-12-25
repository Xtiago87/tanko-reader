package dev.tiago.tankoreader.data.library

import dev.tiago.tankoreader.data.db.entity.FolderKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderClassifierTest {

    private val classifier = FolderClassifier(looseSeriesName = "Avulsos")

    private fun pdf(name: String, mime: String = FolderClassifier.PDF_MIME) =
        ScanEntry(documentId = "doc:$name", name = name, mimeType = mime, sizeBytes = 1, lastModified = 1)

    private fun folder(name: String, vararg children: Any) = ScannedFolder(
        documentId = "dir:$name",
        name = name,
        lastModified = 1,
        folders = children.filterIsInstance<ScannedFolder>(),
        files = children.filterIsInstance<ScanEntry>(),
    )

    @Test
    fun `folder with pdfs is a series in natural order`() {
        val result = classifier.classify(folder("Lâmina do Vento", pdf("cap 10.pdf"), pdf("cap 2.pdf"), pdf("Cap 1.PDF")))!!

        assertEquals(FolderKind.SERIES, result.kind)
        assertEquals(listOf("Cap 1.PDF", "cap 2.pdf", "cap 10.pdf"), result.documents.map { it.name })
        assertTrue(result.children.isEmpty())
    }

    @Test
    fun `folder with subfolders is a group, at any depth`() {
        // HQ/Capitã Aurora/Arco 1/vol 1.pdf (3 levels)
        val root = folder(
            "HQ",
            folder("Capitã Aurora", folder("Arco 10", pdf("vol 1.pdf")), folder("Arco 2", pdf("vol 1.pdf"))),
            folder("Trilogia", folder("Parte 1", folder("Livro A", pdf("a.pdf")))),
        )

        val top = classifier.classifyRoot(root)

        assertEquals(listOf("Capitã Aurora", "Trilogia"), top.map { it.name })
        val capitaAurora = top[0]
        assertEquals(FolderKind.GROUP, capitaAurora.kind)
        assertEquals(listOf("Arco 2", "Arco 10"), capitaAurora.children.map { it.name })
        assertTrue(capitaAurora.children.all { it.kind == FolderKind.SERIES })
        val livro = top[1].children.single().children.single()
        assertEquals(FolderKind.GROUP, top[1].children.single().kind)
        assertEquals(FolderKind.SERIES, livro.kind)
        assertEquals("Livro A", livro.name)
    }

    @Test
    fun `folders without any pdf are left out`() {
        val root = folder("Mangá", folder("Vazia"), folder("Só imagens", pdf("capa.jpg", "image/jpeg")), folder("Lâmina do Vento", pdf("1.pdf")))

        assertEquals(listOf("Lâmina do Vento"), classifier.classifyRoot(root).map { it.name })
        assertNull(classifier.classify(folder("Grupo vazio", folder("Vazia"))))
    }

    @Test
    fun `folder whose subfolders are all empty is a series`() {
        val result = classifier.classify(folder("Lâmina do Vento", folder(".thumbnails"), folder("Vazia"), pdf("1.pdf")))!!

        assertEquals(FolderKind.SERIES, result.kind)
        assertEquals(FolderKey("dir:Lâmina do Vento"), result.key)
    }

    @Test
    fun `hidden entries and unsupported files are ignored`() {
        val result = classifier.classify(
            folder("Lâmina do Vento", pdf(".escondido.pdf"), pdf("notas.txt", "text/plain"), pdf("cap 1.pdf"), folder(".cache", pdf("x.pdf"))),
        )!!

        assertEquals(FolderKind.SERIES, result.kind)
        assertEquals(listOf("cap 1.pdf"), result.documents.map { it.name })
    }

    @Test
    fun `pdf is detected by mime type or by extension`() {
        val result = classifier.classify(
            folder("S", pdf("sem extensao", FolderClassifier.PDF_MIME), pdf("cap.pdf", "application/octet-stream")),
        )!!

        assertEquals(2, result.documents.size)
    }

    // Comics (#72): SAF providers rarely know these formats, so the extension decides.

    private fun comic(name: String) = pdf(name, mime = "application/octet-stream")

    @Test
    fun `comic archives are chapters, whatever the case of the extension`() {
        val result = classifier.classify(folder("S", comic("Cap 3.CBT"), comic("Cap 1.cbz"), comic("cap 2.Cb7"), comic("cap 4.CbR")))!!

        assertEquals(FolderKind.SERIES, result.kind)
        assertEquals(listOf("Cap 1.cbz", "cap 2.Cb7", "Cap 3.CBT", "cap 4.CbR"), result.documents.map { it.name })
    }

    @Test
    fun `comics and pdfs share one series in natural order`() {
        val result = classifier.classify(folder("S", comic("Cap 10.cbz"), pdf("Cap 2.pdf"), comic("Cap 1.cb7"), comic("Cap 10.5.cbt")))!!

        assertEquals(listOf("Cap 1.cb7", "Cap 2.pdf", "Cap 10.cbz", "Cap 10.5.cbt"), result.documents.map { it.name })
    }

    @Test
    fun `loose comics next to subfolders go to Avulsos`() {
        val result = classifier.classify(folder("HQ", comic("Especial.cbz"), folder("Arco 1", comic("Vol 1.cbt"))))!!

        assertEquals(listOf("Arco 1", "Avulsos"), result.children.map { it.name })
    }

    @Test
    fun `other archives and hidden files are not chapters`() {
        assertNull(classifier.classify(folder("S", comic("fontes.zip"), comic("x.7z"), comic("x.rar"), comic("x.tar"), comic("._Cap 1.cbz"), comic("cbz"))))
    }

    // Decision 7 (docs/fase-4-contratos.md)

    @Test
    fun `mixed folder is a group with an Avulsos series last`() {
        val capitaAurora = folder("Capitã Aurora", pdf("Especial.pdf"), folder("Arco 1", pdf("vol 1.pdf")), folder("Arco 3", pdf("vol 1.pdf")))

        val result = classifier.classify(capitaAurora)!!

        assertEquals(FolderKind.GROUP, result.kind)
        assertEquals(listOf("Arco 1", "Arco 3", "Avulsos"), result.children.map { it.name })
        val avulsos = result.children.last()
        assertEquals(FolderKind.SERIES, avulsos.kind)
        assertEquals(FolderKey("dir:Capitã Aurora", loose = true), avulsos.key)
        assertEquals(listOf("Especial.pdf"), avulsos.documents.map { it.name })
    }

    @Test
    fun `root with only pdfs is a series named after the root`() {
        val top = classifier.classifyRoot(folder("Lâmina do Vento", pdf("cap 2.pdf"), pdf("cap 1.pdf")))

        val series = top.single()
        assertEquals("Lâmina do Vento", series.name)
        assertEquals(FolderKind.SERIES, series.kind)
        assertEquals(FolderKey("dir:Lâmina do Vento"), series.key)
        assertEquals(listOf("cap 1.pdf", "cap 2.pdf"), series.documents.map { it.name })
    }

    @Test
    fun `root with subfolders and loose pdfs gets Avulsos at the end of the section`() {
        val top = classifier.classifyRoot(folder("Mangá", pdf("oneshot.pdf"), folder("Zeta", pdf("1.pdf")), folder("Lâmina do Vento", pdf("1.pdf"))))

        assertEquals(listOf("Lâmina do Vento", "Zeta", "Avulsos"), top.map { it.name })
        assertEquals(FolderKey("dir:Mangá", loose = true), top.last().key)
    }

    @Test
    fun `empty root has no items`() {
        assertTrue(classifier.classifyRoot(folder("Mangá", folder("Vazia"))).isEmpty())
    }
}
