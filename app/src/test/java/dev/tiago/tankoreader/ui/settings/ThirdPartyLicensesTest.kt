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
}
