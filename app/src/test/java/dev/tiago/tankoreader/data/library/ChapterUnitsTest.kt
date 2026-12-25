package dev.tiago.tankoreader.data.library

import dev.tiago.tankoreader.domain.model.ChapterUnit
import org.junit.Assert.assertEquals
import org.junit.Test

class ChapterUnitsTest {

    @Test
    fun `the title drops the extension of every supported format`() {
        for (extension in listOf("pdf", "cbz", "cb7", "cbt", "cbr", "CBZ")) {
            assertEquals("Cap 10.5", ChapterUnits.title("Cap 10.5.$extension"))
        }
    }

    @Test
    fun `an unknown or lone extension stays in the title`() {
        assertEquals("Cap 10.5", ChapterUnits.title("Cap 10.5"))
        assertEquals(".cbz", ChapterUnits.title(".cbz"))
    }

    @Test
    fun `comics named vol are volumes`() {
        assertEquals(ChapterUnit.VOLUME, ChapterUnits.detect(listOf("Vol 1.cbz", "vol 2.cb7")))
    }
}
