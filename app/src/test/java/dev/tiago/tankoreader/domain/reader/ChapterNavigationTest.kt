package dev.tiago.tankoreader.domain.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ChapterNavigationTest {

    @Test
    fun `neighbours are the previous and next items in order`() {
        val chapters = listOf("Cap 1", "Cap 2", "Cap 10")

        assertEquals("Cap 1" to "Cap 10", ChapterNavigation.neighbours(chapters) { it == "Cap 2" })
        assertEquals(null to "Cap 2", ChapterNavigation.neighbours(chapters) { it == "Cap 1" })
        assertEquals("Cap 2" to null, ChapterNavigation.neighbours(chapters) { it == "Cap 10" })
        assertEquals(null to null, ChapterNavigation.neighbours(chapters) { it == "Cap 99" })
        assertEquals(null to null, ChapterNavigation.neighbours(listOf("Único")) { it == "Único" })
    }

    @Test
    fun `chapter title drops the extension only`() {
        assertEquals("cap 47", ChapterNavigation.chapterTitle("cap 47.pdf"))
        assertEquals("vol 1.5", ChapterNavigation.chapterTitle("vol 1.5.PDF"))
        assertEquals("sem extensao", ChapterNavigation.chapterTitle("sem extensao"))
        assertEquals(".pdf", ChapterNavigation.chapterTitle(".pdf"))
    }

    @Test
    fun `short label follows the mockups`() {
        assertEquals("cap. 48", ChapterNavigation.shortLabel("Cap 48"))
        assertEquals("cap. 48", ChapterNavigation.shortLabel("cap 48"))
        assertEquals("cap. 48", ChapterNavigation.shortLabel("Capítulo 48"))
        assertEquals("cap. 7", ChapterNavigation.shortLabel("Ch. 7"))
        assertEquals("cap. 012", ChapterNavigation.shortLabel("cap012"))
        assertEquals("vol. 3", ChapterNavigation.shortLabel("Vol 3"))
        assertEquals("vol. 3", ChapterNavigation.shortLabel("Volume 3"))
        assertEquals("vol. 1 - O início", ChapterNavigation.shortLabel("vol. 1 - O início"))
        // Not a numbered chapter: the title as is.
        assertEquals("Capa", ChapterNavigation.shortLabel("Capa"))
        assertEquals("Epílogo", ChapterNavigation.shortLabel("Epílogo"))
        assertEquals("Volta ao mundo", ChapterNavigation.shortLabel("Volta ao mundo"))
    }

    @Test
    fun `next card is one extra pager item only when there is a next chapter`() {
        assertEquals(39, ChapterNavigation.pagerCount(pageCount = 38, hasNext = true))
        assertEquals(38, ChapterNavigation.pagerCount(pageCount = 38, hasNext = false))
        assertEquals(0, ChapterNavigation.pagerCount(pageCount = 0, hasNext = true))

        assertTrue(ChapterNavigation.isNextCard(index = 38, pageCount = 38, hasNext = true))
        assertFalse(ChapterNavigation.isNextCard(index = 37, pageCount = 38, hasNext = true))
        assertFalse(ChapterNavigation.isNextCard(index = 38, pageCount = 38, hasNext = false))
    }

    @Test
    fun `reaching the next card saves the last page, finishing the chapter`() {
        assertEquals(37, ChapterNavigation.progressPage(index = 38, pageCount = 38))
        assertEquals(12, ChapterNavigation.progressPage(index = 12, pageCount = 38))
        assertEquals(0, ChapterNavigation.progressPage(index = -1, pageCount = 38))
    }

    @Test
    fun `neighbours of an empty list are null`() {
        assertNull(ChapterNavigation.neighbours(emptyList<String>()) { true }.second)
    }
}
