package dev.tiago.tankoreader.data.library

import dev.tiago.tankoreader.data.db.entity.Document

/** A file whose fingerprint the plan needs. */
data class FileToRead(val documentUri: String, val sizeBytes: Long)

/** A file found by the scan, at [uri]. */
data class FoundFile(val uri: String, val entry: ScanEntry)

/**
 * Recognizes files of **one folder** that changed name between two scans (issue #66). A SAF URI
 * usually contains the file's path, so a rename looks like one file removed and another added.
 *
 * Two files are the same when size and fingerprint are equal; there is no guess by name, date or
 * size alone. Identical copies that cannot be told apart are paired in natural order (decided by
 * Tiago for issue #66).
 *
 * A name can also be reused (Cap 01 -> Cap 02 while Cap 02 -> Cap 03): a file whose size or date
 * changed gives up its row only when its new content is proven to be another file of the folder.
 * Otherwise it was just edited or replaced and keeps its progress, as always.
 */
class RenameMatcher(private val found: List<FoundFile>, existing: List<Document>) {

    private data class Content(val sizeBytes: Long, val fingerprint: String)

    private val existingByUri = existing.associateBy { it.documentUri }
    private val removed: List<Document>
    private val added = found.filter { it.uri !in existingByUri }

    /** Same URI, different size or date. */
    private val changed = found.filter { file -> existingByUri[file.uri]?.let { !it.isSameVersion(file.entry) } == true }

    init {
        val foundUris = found.mapTo(HashSet()) { it.uri }
        removed = existing.filter { it.documentUri !in foundUris }
    }

    /**
     * Files whose size matches one that lost its name. Empty in an ordinary scan, and also when
     * files were only added or only removed.
     */
    fun filesToRead(): List<FileToRead> {
        val sizes = (removed + changed.map { existingByUri.getValue(it.uri) })
            .filter { it.content() != null }
            .mapTo(HashSet()) { it.sizeBytes }
        return (added + changed).filter { it.entry.sizeBytes in sizes }.map { FileToRead(it.uri, it.entry.sizeBytes) }
    }

    /** The row each found file continues, by URI; files missing from the map are new. */
    fun match(fingerprints: Map<String, String?>): Map<String, Document> {
        fun FoundFile.content() = fingerprints[uri]?.takeIf { entry.sizeBytes > 0 }?.let { Content(entry.sizeBytes, it) }

        // Start from every changed file that is not its own old content, and drop those whose new
        // content belongs to no file that lost its name, until nothing changes.
        var displaced = changed.filter { it.content() != null && it.content() != existingByUri.getValue(it.uri).content() }
        while (true) {
            val lost = (removed + displaced.map { existingByUri.getValue(it.uri) }).mapNotNullTo(HashSet()) { it.content() }
            val next = displaced.filter { it.content() in lost }
            if (next.size == displaced.size) break
            displaced = next
        }

        val displacedUris = displaced.mapTo(HashSet()) { it.uri }
        val result = HashMap<String, Document>()
        for (file in found) {
            if (file.uri !in displacedUris) existingByUri[file.uri]?.let { result[file.uri] = it }
        }
        val vacant = (removed + displaced.map { existingByUri.getValue(it.uri) })
            .filter { it.content() != null }
            // By name on both sides, never by the stored sort_key: an older version may have written it
            // with another order, and the copies would swap their progress.
            .sortedWith(compareBy(NaturalOrder.comparator) { it.name })
            .groupByTo(HashMap()) { it.content()!! }
            .mapValues { ArrayDeque(it.value) }
        val claimed = HashSet<Long>()
        val unmatched = mutableListOf<FoundFile>()
        (added + displaced)
            .sortedWith(compareBy(NaturalOrder.comparator) { it.entry.name })
            .forEach { file ->
                val row = file.content()?.let { vacant[it]?.removeFirstOrNull() }
                if (row == null) {
                    unmatched += file
                } else {
                    result[file.uri] = row
                    claimed += row.id
                }
            }
        // More copies than rows: a file left over keeps the row of its own name if nobody took it.
        for (file in unmatched) {
            existingByUri[file.uri]?.takeIf { it.id !in claimed }?.let { result[file.uri] = it }
        }
        return result
    }

    private fun Document.content() = fingerprint?.takeIf { sizeBytes > 0 }?.let { Content(sizeBytes, it) }
}

/** Same size and date as in the last scan: the content is assumed to be the same and is not read again. */
internal fun Document.isSameVersion(entry: ScanEntry): Boolean =
    sizeBytes == entry.sizeBytes && lastModified == entry.lastModified
