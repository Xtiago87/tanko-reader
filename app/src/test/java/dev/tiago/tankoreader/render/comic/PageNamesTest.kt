package dev.tiago.tankoreader.render.comic

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PageNamesTest {

    private fun sorted(vararg names: String) = names.sortedWith(PageNames.comparator)

    @Test
    fun `images are pages, whatever the case or folder`() {
        for (name in listOf("1.jpg", "1.JPEG", "a/b/2.png", "3.webp", "4.gif", "5.bmp", "./6.jpg", "a\\7.jpg", "../8.jpg")) {
            assertTrue(name, PageNames.isPage(name))
        }
    }

    @Test
    fun `system files, metadata and folders are not pages`() {
        val junk = listOf(
            "ComicInfo.xml", "Thumbs.db", ".DS_Store", "__MACOSX/1.jpg", "a/__MACOSX/._1.jpg", "._1.jpg", ".thumbs/1.jpg",
            "leia.txt", "jpg", ".jpg", "1.jpg/", "",
        )
        for (name in junk) assertFalse(name, PageNames.isPage(name))
    }

    @Test
    fun `pages are in natural order`() {
        assertEquals(listOf("1.jpg", "2.png", "10.jpg", "10.5.jpg", "11.jpg"), sorted("11.jpg", "10.5.jpg", "10.jpg", "2.png", "1.jpg"))
    }

    @Test
    fun `folders are read one after the other`() {
        assertEquals(
            listOf("Cap 2/1.jpg", "Cap 2/12.jpg", "Cap 10/1.jpg", "Cap 10/2.jpg"),
            sorted("Cap 10/2.jpg", "Cap 2/12.jpg", "Cap 10/1.jpg", "Cap 2/1.jpg"),
        )
    }

    /** The chapter order of issue #59 is not for pages: a saved page number must keep pointing at the same image. */
    @Test
    fun `pages keep their own order for suffixes and decimals`() {
        assertEquals(
            listOf("10.jpg", "10.5.jpg", "10_extra.jpg", "10a.jpg", "11.jpg"),
            sorted("11.jpg", "10a.jpg", "10_extra.jpg", "10.5.jpg", "10.jpg"),
        )
        assertEquals(
            listOf("Cap 10/1.jpg", "Cap 10.5/1.jpg", "Cap 10_extra/1.jpg", "Cap 10a/1.jpg", "Cap 11/1.jpg"),
            sorted("Cap 11/1.jpg", "Cap 10a/1.jpg", "Cap 10_extra/1.jpg", "Cap 10.5/1.jpg", "Cap 10/1.jpg"),
        )
    }
}
