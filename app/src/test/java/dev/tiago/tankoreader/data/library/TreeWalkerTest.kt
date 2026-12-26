package dev.tiago.tankoreader.data.library

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class TreeWalkerTest {

    private fun dir(id: String) = ScanEntry(id, id.substringAfterLast('/'), ScanEntry.MIME_TYPE_DIR, 0, 1)
    private fun pdf(id: String) = ScanEntry(id, id.substringAfterLast('/'), FolderClassifier.PDF_MIME, 10, 1)

    private class FakeSource(
        private val children: Map<String, List<ScanEntry>>,
        private val failOn: String? = null,
    ) : DocumentTreeSource {
        val listed = mutableListOf<String>()
        override fun treeRoot(treeUri: String) = ScanEntry("HQ", "HQ", ScanEntry.MIME_TYPE_DIR, 0, 1)
        override fun listChildren(treeUri: String, parentDocumentId: String): List<ScanEntry> {
            listed += parentDocumentId
            if (parentDocumentId == failOn) throw TreeUnreadableException("gone")
            return children[parentDocumentId].orEmpty()
        }
    }

    private val tree = mapOf(
        "HQ" to listOf(dir("HQ/Capitã Aurora"), dir("HQ/.thumbnails"), pdf("HQ/oneshot.pdf")),
        "HQ/Capitã Aurora" to listOf(dir("HQ/Capitã Aurora/Arco 1")),
        "HQ/Capitã Aurora/Arco 1" to listOf(pdf("HQ/Capitã Aurora/Arco 1/vol 1.pdf")),
    )

    @Test
    fun `walks every level with one listing per folder and skips hidden folders`() = runTest {
        val source = FakeSource(tree)

        val root = TreeWalker(source).walk("tree")

        assertEquals(listOf("HQ", "HQ/Capitã Aurora", "HQ/Capitã Aurora/Arco 1"), source.listed)
        assertEquals(listOf("oneshot.pdf"), root.files.map { it.name })
        assertEquals("vol 1.pdf", root.folders.single().folders.single().files.single().name)
    }

    /** A folder that ends loading after [answers] tries; never when null. */
    private class LoadingSource(private val source: FakeSource, private val answers: Int?, private val loading: Boolean = true) : DocumentTreeSource by source {
        var tries = 0
        override fun listChildren(treeUri: String, parentDocumentId: String): List<ScanEntry> {
            val all = source.listChildren(treeUri, parentDocumentId)
            if (parentDocumentId != "HQ" || (answers != null && ++tries > answers)) return all
            throw ListingIncompleteException(all.take(1), loading)
        }
    }

    @Test
    fun `a folder that is loading is asked again until it has everything`() = runTest {
        val walker = TreeWalker(LoadingSource(FakeSource(tree), answers = 3))

        assertEquals(listOf("oneshot.pdf"), walker.walk("tree").files.map { it.name })
        assertTrue(walker.isComplete)
    }

    @Test
    fun `a folder that never ends loading, or failed, gives what it has and says so`() = runTest {
        for (loading in listOf(true, false)) {
            val start = testScheduler.currentTime
            val walker = TreeWalker(LoadingSource(FakeSource(tree), answers = null, loading))

            val root = walker.walk("tree")

            assertEquals(emptyList<ScanEntry>(), root.files)
            assertEquals(listOf("Capitã Aurora"), root.folders.map { it.name })
            assertFalse(walker.isComplete)
            assertEquals(if (loading) TreeWalker.LOADING_WAIT_MS else 0, testScheduler.currentTime - start)
        }
    }

    @Test
    fun `a failing listing aborts the whole walk`() = runTest {
        val result = runCatching { TreeWalker(FakeSource(tree, failOn = "HQ/Capitã Aurora")).walk("tree") }

        assertTrue(result.exceptionOrNull() is TreeUnreadableException)
    }
}
