package dev.tiago.tankoreader.render.comic

import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

/**
 * Folders for the pages unpacked from solid archives (7z and some RAR), one per open document. Each is deleted when its
 * document closes; a process killed while reading leaves its own behind, recognized here by the
 * session in the name.
 */
internal class UnpackCache(private val root: File) {
    private val session = UUID.randomUUID().toString()
    private val count = AtomicInteger()

    fun newDirectory() = File(root, "$session-${count.incrementAndGet()}")

    /** Deletes what other sessions left. Safe while documents of this one are open. */
    fun deleteLeftovers() {
        root.listFiles()?.filterNot { it.name.startsWith(session) }?.forEach { it.deleteRecursively() }
    }
}
