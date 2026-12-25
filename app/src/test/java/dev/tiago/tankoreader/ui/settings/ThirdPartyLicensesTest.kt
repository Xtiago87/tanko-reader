package dev.tiago.tankoreader.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class ThirdPartyLicensesTest {

    @Test
    fun `lines broken for a wide page are joined, paragraphs are kept`() {
        val text = "   Apache License\n   Version 2.0\n\n   1. Definitions.\n\n      \"License\" shall mean\n      the terms.\n\n\n"
        assertEquals("Apache License Version 2.0\n\n1. Definitions.\n\n\"License\" shall mean the terms.", reflowLicense(text))
    }

    @Test
    fun `every library packaged by the comic formats is credited, with its license text`() {
        assertEquals(
            listOf("Apache Commons Compress", "Apache Commons Codec", "Apache Commons IO", "Apache Commons Lang", "XZ for Java"),
            THIRD_PARTY_LICENSES.flatMap { it.libraries }.map { it.name },
        )
        for (license in THIRD_PARTY_LICENSES) {
            assertTrue(license.asset, File("src/main/assets/${license.asset}").readText().length > 500)
        }
    }

    /** Apache-2.0 §4(d): the notice each library ships goes with the app. Read from the jars themselves. */
    @Test
    fun `the notice of every Apache library is in the app`() {
        val apache = THIRD_PARTY_LICENSES.single { it.name.startsWith("Apache") }
        val notices = javaClass.classLoader!!.getResources("META-INF/NOTICE.txt").toList()
            .map { it.readText().trim() }.filter { it.startsWith("Apache Commons") }
        assertEquals(apache.libraries.map { it.name }.sorted(), notices.map { it.lines().first() }.sorted())
        for (notice in notices) {
            val (title, attribution) = reflowLicense(notice).split("\n\n")
            val library = apache.libraries.single { title.startsWith(it.name) }
            assertEquals("${library.name} ${library.copyright}", title)
            assertEquals(attribution, apache.notice)
        }
    }
}
