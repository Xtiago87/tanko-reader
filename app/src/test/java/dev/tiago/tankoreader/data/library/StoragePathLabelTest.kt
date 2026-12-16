package dev.tiago.tankoreader.data.library

import org.junit.Assert.assertEquals
import org.junit.Test

class StoragePathLabelTest {

    private val labels = StoragePathLabel(internalStorage = "Armazenamento interno", sdCard = "Cartão SD")
    private val authority = StoragePathLabel.EXTERNAL_STORAGE_AUTHORITY

    @Test
    fun `internal storage`() {
        assertEquals("Armazenamento interno › Livros › Mangá", labels.build(authority, "primary:Livros/Mangá", "Mangá"))
    }

    @Test
    fun `sd card`() {
        assertEquals("Cartão SD › Quadrinhos › HQ", labels.build(authority, "1A2B-3C4D:Quadrinhos/HQ", "HQ"))
    }

    @Test
    fun `storage root`() {
        assertEquals("Armazenamento interno", labels.build(authority, "primary:", "Armazenamento"))
    }

    @Test
    fun `other providers show the folder name`() {
        assertEquals("Mangá", labels.build("com.android.providers.downloads.documents", "raw:/storage/x/Mangá", "Mangá"))
        assertEquals("Mangá", labels.build(authority, "weird", "Mangá"))
        assertEquals("Mangá", labels.build(null, null, "Mangá"))
    }
}
