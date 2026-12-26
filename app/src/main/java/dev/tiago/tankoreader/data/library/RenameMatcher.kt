package dev.tiago.tankoreader.data.library

import dev.tiago.tankoreader.data.db.entity.Document
import dev.tiago.tankoreader.data.db.entity.Folder
import dev.tiago.tankoreader.data.db.entity.FolderKind

/** A file whose fingerprint the plan needs. */
data class FileToRead(val documentUri: String, val sizeBytes: Long)

/** A file found by the scan, at [uri]. */
data class FoundFile(val uri: String, val entry: ScanEntry)

/** A series found by the scan of the root [rootId], in the folder [uri]. */
data class FoundSeries(val rootId: Long, val uri: String, val files: List<FoundFile>)

/** What the library already had of the files and series a scan found, by their URI now. */
data class Continuations(
    /** The row each found file continues; files missing from the map are new. */
    val documents: Map<String, Document>,
    /** The row each series found in **another** folder continues. */
    val movedSeries: Map<String, Folder>,
)

/**
 * Recognizes files and series that changed name or place between two scans (issues #66 and #83). A
 * SAF URI usually contains the path, so a rename looks like one file removed and another added.
 *
 * Two files are the same when size and fingerprint are equal; there is no guess by name, date or
 * size alone. Everything here compares files that lost their place with files that have no row yet,
 * so a copy never takes anything from an original that is still there. The roots given together
 * count as one library from the start, or a copy in one root would hide the original moved to
 * another. In this order:
 *
 * 1. **Series moved to another folder** (findMovedSeries): its files follow it.
 * 2. **Same folder.** Identical copies that cannot be told apart are paired in natural order
 *    (decided by Tiago for issue #66).
 * 3. **One file moved to another folder**, only when its content is in one single place.
 *
 * Whatever is in doubt starts over: progress lost is better than progress given to the wrong file.
 * That includes a move inside two roots of which one contains the other: it shows up twice.
 *
 * A name can also be reused (Cap 01 -> Cap 02 while Cap 02 -> Cap 03): a file whose size or date
 * changed gives up its row only when its new content is proven to be another file that lost its
 * place. Otherwise it was just edited or replaced and keeps its progress, as always.
 */
class RenameMatcher(private val found: List<FoundSeries>, existingFolders: List<Folder>, private val existing: List<Document>) {

    private data class Content(val sizeBytes: Long, val fingerprint: String)

    /** A found file and the series it is in. */
    private class Placed(val series: FoundSeries, val file: FoundFile) {
        val uri get() = file.uri
    }

    /** A row that lost its place: the series it was in, and the folder where its URI is or was. */
    private class Vacant(val document: Document, val folder: Folder, val placeUri: String, val content: Content)

    private val files = found.flatMap { series -> series.files.map { Placed(series, it) } }
    private val existingByUri = existing.associateBy { it.documentUri }
    private val foldersById = existingFolders.associateBy { it.id }
    private val sizeOfSeries = existing.groupingBy { it.folderId }.eachCount()
    private val seriesNow = found.groupBy { LooseSeries.physicalUri(it.uri) }
    private val seriesBefore = existingFolders.filter { it.kind == FolderKind.SERIES }.groupBy { LooseSeries.physicalUri(it.documentUri) }
    private val removed: List<Document>
    private val added = files.filter { it.uri !in existingByUri }

    /** Same URI, different size or date. */
    private val changed = files.filter { placed -> existingByUri[placed.uri]?.let { !it.isSameVersion(placed.file.entry) } == true }

    init {
        val foundUris = files.mapTo(HashSet()) { it.uri }
        removed = existing.filter { it.documentUri !in foundUris }
    }

    /**
     * Files whose size matches one that lost its place. Empty in an ordinary scan, and also when
     * files were only added or only removed.
     */
    fun filesToRead(): List<FileToRead> {
        val sizes = (removed + changed.map { existingByUri.getValue(it.uri) })
            .filter { it.content() != null }
            .mapTo(HashSet()) { it.sizeBytes }
        return (added + changed).filter { it.file.entry.sizeBytes in sizes }.map { FileToRead(it.uri, it.file.entry.sizeBytes) }
    }

    fun match(fingerprints: Map<String, String?>): Continuations = Matching(fingerprints).run()

    private inner class Matching(private val fingerprints: Map<String, String?>) {
        private val documents = HashMap<String, Document>()
        private val movedSeries = HashMap<String, Folder>()
        private val movedIds = HashSet<Long>()

        /** Files without a row and rows without a file; both shrink as they are paired. */
        private val open = LinkedHashSet<Placed>()
        private val vacant = LinkedHashSet<Vacant>()

        fun run(): Continuations {
            val displaced = displaced()
            for (placed in files) {
                if (placed !in displaced) existingByUri[placed.uri]?.let { documents[placed.uri] = it }
            }
            open += added + displaced
            for (document in removed) addVacant(document, placeUri = null)
            // Some providers keep the URI of a file moved to another folder: it belongs where it is now.
            for (placed in displaced) addVacant(existingByUri.getValue(placed.uri), placed.series.uri)
            if (vacant.isNotEmpty() && open.isNotEmpty()) {
                movedSeries += findMovedSeries().entries.associate { (folder, series) -> series.uri to folder }
                movedSeries.values.mapTo(movedIds) { it.id }
                releaseFilesOfMovedSeries()
                val everyVacant = vacant.toList()
                followMovedSeries()
                pairInTheSameFolder()
                pairSingleFiles(everyVacant)
            }
            // A file left over keeps the row of its own name if nobody took it and its series did not leave.
            val claimed = documents.values.mapTo(HashSet()) { it.id }
            for (placed in open) {
                existingByUri[placed.uri]?.takeIf { it.id !in claimed && it.folderId !in movedIds }?.let { documents[placed.uri] = it }
            }
            return Continuations(documents, movedSeries)
        }

        private fun addVacant(document: Document, placeUri: String?) {
            val folder = foldersById.getValue(document.folderId)
            document.content()?.let { vacant += Vacant(document, folder, placeUri ?: folder.documentUri, it) }
        }

        /**
         * Starts from every changed file that is not its own old content, and drops those whose new
         * content belongs to no file that lost its place, until nothing changes.
         */
        private fun displaced(): Set<Placed> {
            var displaced = changed.filter { it.content() != null && it.content() != existingByUri.getValue(it.uri).content() }
            while (true) {
                val lost = (removed + displaced.map { existingByUri.getValue(it.uri) }).mapNotNullTo(HashSet()) { it.content() }
                val next = displaced.filter { it.content() in lost }
                if (next.size == displaced.size) return displaced.toSet()
                displaced = next
            }
        }

        /**
         * The folder another series took over may have files with the name and the content of the ones
         * that left (the same credits in every arc): their row goes with its series.
         */
        private fun releaseFilesOfMovedSeries() {
            for (placed in files) {
                val row = documents[placed.uri]?.takeIf { it.folderId in movedIds } ?: continue
                if (movedSeries[placed.series.uri]?.id == row.folderId) continue
                documents -= placed.uri
                open += placed
                addVacant(row, placeUri = null)
            }
        }

        private fun followMovedSeries() {
            val rows = vacant.groupBy { it.folder.id }
            val places = open.groupBy { it.series.uri }
            for ((uri, folder) in movedSeries) pair(rows[folder.id].orEmpty(), places[uri].orEmpty())
        }

        /**
         * A series and the "Avulsos" of the same folder count as one. A content that also showed up in
         * a folder that did not lose it is left out: the file may have gone there, and this be a copy.
         */
        private fun pairInTheSameFolder() {
            fun key(content: Content?, uri: String) = content to LooseSeries.physicalUri(uri)
            val lost = vacant.groupingBy { key(it.content, it.placeUri) }.eachCount()
            val arrivals = open.groupingBy { key(it.content(), it.series.uri) }.eachCount()
                .filter { (key, count) -> count > (lost[key] ?: 0) }.keys
                .groupBy({ it.first }, { it.second })

            val openByFolder = open.filter { it.series.uri !in movedSeries }.groupBy { LooseSeries.physicalUri(it.series.uri) }
            vacant.filter { it.folder.id !in movedIds }
                .groupBy { LooseSeries.physicalUri(it.placeUri) }
                .forEach { (uri, rows) ->
                    pair(rows.filter { row -> arrivals[row.content].orEmpty().all { it == uri } }, openByFolder[uri].orEmpty())
                }
        }

        /**
         * Pairs equal contents in natural order. By name on both sides, never by the stored sort_key:
         * an older version may have written it with another order, and the copies would swap their progress.
         */
        private fun pair(rows: List<Vacant>, places: List<Placed>) {
            val rowsByContent = rows.sortedWith(compareBy(NaturalOrder.comparator) { it.document.name })
                .groupByTo(HashMap()) { it.content }
                .mapValues { ArrayDeque(it.value) }
            places.sortedWith(compareBy(NaturalOrder.comparator) { it.file.entry.name })
                .forEach { place -> place.content()?.let { rowsByContent[it]?.removeFirstOrNull() }?.let { keep(it, place) } }
        }

        private fun keep(row: Vacant, place: Placed) {
            documents[place.uri] = row.document
            vacant -= row
            open -= place
        }

        /**
         * A series went to another folder when most of its files are there and make up most of that
         * folder, no other pair of folders in any root says the same, its old folder is no longer its
         * place and the new one was nobody's. A place may pass from one moved series to another
         * (Arco 1 -> Arco 2 while Arco 2 -> Arco 3). Every file counts, also one that seems to have
         * stayed because the next series has the same one.
         */
        private fun findMovedSeries(): Map<Folder, FoundSeries> {
            val losing = vacant.mapTo(HashSet()) { it.folder.id }
            val gaining = open.associate { it.series.uri to it.series }
            val filesByContent = files.filter { it.series.uri in gaining }.groupBy { it.content() }
            // How many files each old folder (id) and each new one (URI) have in common.
            val shared = HashMap<Pair<Long, String>, Int>()
            existing.filter { it.folderId in losing && it.content() != null }.groupBy { it.content() to it.folderId }.forEach { (key, copies) ->
                val (content, folderId) = key
                filesByContent[content].orEmpty().groupBy { it.series.uri }.forEach { (uri, there) ->
                    shared.merge(folderId to uri, minOf(copies.size, there.size), Int::plus)
                }
            }
            val candidates = shared.filter { (pair, count) ->
                val (folderId, uri) = pair
                LooseSeries.physicalUri(foldersById.getValue(folderId).documentUri) != LooseSeries.physicalUri(uri) &&
                    count * 2 > sizeOfSeries.getValue(folderId) && count * 2 > gaining.getValue(uri).files.size
            }.keys
            val possible = withFreePlaces(candidates)
            val byFolder = possible.groupingBy { it.first }.eachCount()
            val byUri = possible.groupingBy { it.second }.eachCount()
            return withFreePlaces(possible.filter { byFolder[it.first] == 1 && byUri[it.second] == 1 })
                .associate { foldersById.getValue(it.first) to gaining.getValue(it.second) }
        }

        /** Drops the moves (old folder id to new URI) from or to the place of a series that did not move, until nothing changes. */
        private fun withFreePlaces(candidates: Collection<Pair<Long, String>>): Collection<Pair<Long, String>> {
            var moves = candidates
            while (true) {
                val left = moves.mapTo(HashSet()) { it.first }
                val arrived = moves.mapTo(HashSet()) { it.second }
                val next = moves.filter { (folderId, uri) ->
                    seriesNow[LooseSeries.physicalUri(foldersById.getValue(folderId).documentUri)].orEmpty().all { it.uri in arrived } &&
                        seriesBefore[LooseSeries.physicalUri(uri)].orEmpty().all { it.id in left }
                }
                if (next.size == moves.size) return moves
                moves = next
            }
        }

        /**
         * One row lost and one file with its content, in all the roots: with a second one, the file
         * could be a copy of that one. Nor can a file of the same size and unknown content be ruled out.
         */
        private fun pairSingleFiles(everyVacant: List<Vacant>) {
            val lost = everyVacant.groupBy { it.content }
            val now = files.groupBy { it.content() }
            val unknownSizes = now[null].orEmpty().mapTo(HashSet()) { it.file.entry.sizeBytes }
            removed.filter { it.content() == null }.mapTo(unknownSizes) { it.sizeBytes }
            for ((content, rows) in lost) {
                val row = rows.singleOrNull()?.takeIf { it in vacant } ?: continue
                val place = now[content]?.singleOrNull()?.takeIf { it in open } ?: continue
                if (content.sizeBytes !in unknownSizes) keep(row, place)
            }
        }

        /** Read now, or known from before when the file did not change; null when nobody can tell. */
        private fun Placed.content(): Content? =
            fingerprints[uri]?.takeIf { file.entry.sizeBytes > 0 }?.let { Content(file.entry.sizeBytes, it) }
                ?: existingByUri[uri]?.takeIf { it.isSameVersion(file.entry) }?.content()
    }

    private fun Document.content() = fingerprint?.takeIf { sizeBytes > 0 }?.let { Content(sizeBytes, it) }
}

/** Same size and date as in the last scan: the content is assumed to be the same and is not read again. */
internal fun Document.isSameVersion(entry: ScanEntry): Boolean =
    sizeBytes == entry.sizeBytes && lastModified == entry.lastModified
