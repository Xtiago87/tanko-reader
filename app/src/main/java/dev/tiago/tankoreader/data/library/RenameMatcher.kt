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
    /** Series whose folder now has only another one's files: what is there is a new series. */
    val replacedSeries: Set<Long>,
)

/**
 * Recognizes files and series that changed name or place between two scans (issues #66 and #83). A
 * SAF URI usually contains the path, so a rename looks like one file removed and another added.
 * The roots given together count as one library. The rules, in this order:
 *
 * 1. Two files are the same when size and fingerprint are equal, never by name, date or size alone,
 *    and only what lost its place is given to what has no row yet.
 * 2. A content goes on only when it has one place to come from and one to go to. When two folders
 *    got it, or two lost it, nothing tells which is which.
 * 3. **Series in another folder:** most of its files are there and make up most of that folder,
 *    counting only contents that were in one single series and are in one single folder, its own
 *    included. Its files follow it.
 * 4. **Same folder**, unless more of it left or came from others than stayed: identical copies are
 *    paired in natural order (decided by Tiago for issue #66).
 * 5. **One file in another folder:** its content was in one single file and is in one single file.
 *
 * Whatever is in doubt starts over: progress lost is better than progress given to the wrong file.
 * That includes a move inside two roots of which one contains the other: it shows up twice.
 *
 * A name can also be reused (a new Cap 01, and the old one is Cap 02 now). Before a file whose size or
 * date changed counts as edited, its old content is looked for: when it showed up elsewhere, or the new
 * one is of another file that lost its place, what has the name now inherits nothing from it.
 * Otherwise it was just edited or replaced and keeps its progress, as always.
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
    private val filesNow = found.associate { it.uri to it.files.size }
    private val rowsBySeries = existing.groupBy { it.folderId }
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

    /**
     * [sameFolderOnly]: some root was not listed whole. What is missing there may be the original of a
     * copy found here, so nothing goes from one folder to another in this scan.
     */
    fun match(fingerprints: Map<String, String?>, sameFolderOnly: Boolean = false): Continuations =
        Matching(fingerprints, sameFolderOnly).run()

    private inner class Matching(private val fingerprints: Map<String, String?>, private val sameFolderOnly: Boolean) {
        private val documents = HashMap<String, Document>()
        private var movedSeries = emptyMap<String, Folder>()

        /** Where each moved series is now, by its id. */
        private var newPlaces = emptyMap<Long, String>()

        /** Files without a row and rows without a file; both shrink as they are paired. */
        private val open = LinkedHashSet<Placed>()
        private val vacant = LinkedHashSet<Vacant>()

        private val filesByContent by lazy { files.groupBy { it.content() } }
        private val rowsByContent by lazy { existing.groupBy { it.content() } }

        /** Sizes of files whose content nobody knows: any content of that size may be there too. */
        private val unknownSizes by lazy {
            filesByContent[null].orEmpty().map { it.file.entry.sizeBytes }.toSet() + rowsByContent[null].orEmpty().map { it.sizeBytes }
        }

        private val shared by lazy { countShared() }

        fun run(): Continuations {
            val displaced = displaced()
            for (placed in files) {
                if (placed !in displaced) existingByUri[placed.uri]?.let { documents[placed.uri] = it }
            }
            open += added + displaced
            val arrived = open.mapNotNullTo(HashSet()) { it.content() }
            for (document in removed) addVacant(document, placeUri = null)
            // Some providers keep the URI of a file moved to another folder: it belongs where it is now.
            for (placed in displaced) addVacant(existingByUri.getValue(placed.uri), placed.series.uri)
            if (vacant.isEmpty() || open.isEmpty()) return Continuations(documents, movedSeries, emptySet())

            if (!sameFolderOnly) {
                movedSeries = findMovedSeries()
                newPlaces = movedSeries.entries.associate { (uri, folder) -> folder.id to uri }
            }
            releaseFilesInTakenFolders()
            pairInTheirSeries()
            if (!sameFolderOnly) pairSingleFiles()
            return Continuations(documents, movedSeries, replacedSeries(arrived))
        }

        private fun addVacant(document: Document, placeUri: String?) {
            val folder = foldersById.getValue(document.folderId)
            document.content()?.let { vacant += Vacant(document, folder, placeUri ?: folder.documentUri, it) }
        }

        /**
         * The files that took the place of another one. Starts from every changed file that is not its
         * own old content, and drops, until nothing changes, those that were just edited: the old
         * content did not show up elsewhere, nor is the new one of a file that lost its place.
         */
        private fun displaced(): Set<Placed> {
            var displaced = changed.filter { placed ->
                val old = existingByUri.getValue(placed.uri)
                if (placed.content() == null) placed.file.entry.sizeBytes != old.sizeBytes else placed.content() != old.content()
            }
            while (true) {
                val lost = (removed + displaced.map { existingByUri.getValue(it.uri) }).mapNotNullTo(HashSet()) { it.content() }
                val arrived = (added + displaced).mapNotNullTo(HashSet()) { it.content() }
                val next = displaced.filter { it.content() in lost || existingByUri.getValue(it.uri).content() in arrived }
                if (next.size == displaced.size) return displaced.toSet()
                displaced = next
            }
        }

        /**
         * The folder another series took over may have files with the name and the content of the ones
         * that left (the same credits in every arc): their row goes with its series, or nowhere when
         * nobody knows where that is. Only files that came from another series cast that doubt: a file
         * that stays never loses its row because others left, nor one that was only edited.
         */
        private fun releaseFilesInTakenFolders() {
            val taken = found.map { LooseSeries.physicalUri(it.uri) }.filterTo(HashSet()) { cameFromOthers(it) > stayed(it) && !hasHalfOfItsFiles(it) }
            for (placed in files) {
                val row = documents[placed.uri] ?: continue
                if (movedSeries[placed.series.uri]?.id == row.folderId) continue
                val isDoubtful = LooseSeries.physicalUri(placed.series.uri) in taken && placed.content() == row.content()
                if (row.folderId !in newPlaces && !isDoubtful) continue
                documents -= placed.uri
                open += placed
                addVacant(row, placeUri = null)
            }
        }

        /**
         * Each row looks for its file where its series is now: the new folder of one that moved, the
         * same one otherwise. A series and the "Avulsos" of the same folder count as one. A content
         * that another folder gained or lost is left out (rule 2).
         */
        private fun pairInTheirSeries() {
            fun place(row: Vacant) = newPlaces[row.folder.id] ?: LooseSeries.physicalUri(row.placeUri)
            fun place(placed: Placed) = placed.series.uri.takeIf { it in movedSeries } ?: LooseSeries.physicalUri(placed.series.uri)

            val lost = vacant.groupingBy { it.content to place(it) }.eachCount()
            val gained = open.groupingBy { it.content() to place(it) }.eachCount()
            val unbalanced = (lost.keys + gained.keys).filter { lost[it] != gained[it] }.groupBy({ it.first }, { it.second })
            val openByPlace = open.groupBy { place(it) }
            vacant.groupBy { place(it) }.forEach { (place, rows) ->
                val sameSeries = !mayBeAnotherSeries(place)
                val trusted = rows.filter { row ->
                    (sameSeries || row.folder.id in newPlaces) && unbalanced[row.content].orEmpty().all { it == place }
                }
                pair(trusted, openByPlace[place].orEmpty())
            }
        }

        /**
         * More of the folder is known to have left it, or to have come from others, than to have stayed.
         * A file that both series have would take the other's row.
         */
        private fun mayBeAnotherSeries(place: String): Boolean {
            val left = shared.filter { !it.isInItsOwnFolder && LooseSeries.physicalUri(it.folder.documentUri) == place }.sumOf { it.count }
            return maxOf(left, cameFromOthers(place)) > stayed(place)
        }

        private fun stayed(place: String) =
            shared.filter { it.isInItsOwnFolder && LooseSeries.physicalUri(it.uri) == place }.sumOf { it.count }

        private fun cameFromOthers(place: String) =
            shared.filter { !it.isInItsOwnFolder && LooseSeries.physicalUri(it.uri) == place }.sumOf { it.count }

        private fun hasHalfOfItsFiles(place: String): Boolean {
            val before = seriesBefore[place].orEmpty().flatMap { rowsBySeries[it.id].orEmpty() }.groupingBy { it.content() }.eachCount()
            val now = files.filter { LooseSeries.physicalUri(it.series.uri) == place }.groupingBy { it.content() }.eachCount()
            return before.entries.sumOf { (content, count) -> if (content == null) count else minOf(count, now[content] ?: 0) } * 2 >= before.values.sum()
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

        /** How much of a series is now in one folder: [count] files of contents that were and are nowhere else. */
        private inner class Shared(val folder: Folder, val uri: String, val count: Int) {
            val isMostOfTheSeries = count * 2 > rowsBySeries.getValue(folder.id).size
            val isMostOfTheFolder = count * 2 > filesNow.getValue(uri)
            val isInItsOwnFolder = LooseSeries.physicalUri(folder.documentUri) == LooseSeries.physicalUri(uri)
        }

        private fun countShared(): List<Shared> {
            val counts = HashMap<Pair<Long, String>, Int>()
            for ((content, rows) in rowsByContent) {
                if (content == null || content.sizeBytes in unknownSizes) continue
                val there = filesByContent[content].orEmpty()
                val from = rows.mapTo(HashSet()) { it.folderId }.singleOrNull() ?: continue
                val to = there.mapTo(HashSet()) { it.series.uri }.singleOrNull() ?: continue
                counts.merge(from to to, minOf(rows.size, there.size), Int::plus)
            }
            return counts.map { (pair, count) -> Shared(foldersById.getValue(pair.first), pair.second, count) }
        }

        /**
         * Rule 3, by the new URI; also, the series left nothing in the old folder, whatever else is there
         * now, and the new one was nobody's. A place may pass from one moved series to
         * another (Arco 1 -> Arco 2 while Arco 2 -> Arco 3). Most of a series is in one folder at most,
         * so there are no rivals.
         */
        private fun findMovedSeries(): Map<String, Folder> =
            withFreePlaces(
                shared.filter { !it.isInItsOwnFolder && it.isMostOfTheSeries && it.isMostOfTheFolder && !hasLeftSomething(it.folder) }
                    .map { it.folder.id to it.uri },
            ).associate { (folderId, uri) -> uri to foldersById.getValue(folderId) }

        /** Any file, while nothing new came to the folder; then, only one of a content that no other series had. */
        private fun hasLeftSomething(folder: Folder): Boolean {
            val place = LooseSeries.physicalUri(folder.documentUri)
            val there = files.filter { LooseSeries.physicalUri(it.series.uri) == place }
            return there.isNotEmpty() && there.none { it in open } || there.any { it.wasOnlyIn(folder) }
        }

        private fun Placed.wasOnlyIn(folder: Folder): Boolean =
            content()?.let { rowsByContent[it] }.orEmpty().let { rows -> rows.isNotEmpty() && rows.all { it.folderId == folder.id } }

        /** Drops the moves (old folder id to new URI) to the place of a series that did not move, until nothing changes. */
        private fun withFreePlaces(candidates: Collection<Pair<Long, String>>): Collection<Pair<Long, String>> {
            var moves = candidates
            while (true) {
                val left = moves.mapTo(HashSet()) { it.first }
                val next = moves.filter { (_, uri) -> seriesBefore[LooseSeries.physicalUri(uri)].orEmpty().all { it.id in left } }
                if (next.size == moves.size) return moves
                moves = next
            }
        }

        /** Rule 5. */
        private fun pairSingleFiles() {
            for (row in vacant.toList()) {
                val place = filesByContent[row.content]?.singleOrNull()?.takeIf { it in open } ?: continue
                if (rowsByContent.getValue(row.content).size == 1 && row.content.sizeBytes !in unknownSizes) keep(row, place)
            }
        }

        /**
         * The folder of a series that did not move, with none of its files, when some of them are
         * elsewhere or some that are here were in another one. What is there now is not that series.
         */
        private fun replacedSeries(arrived: Set<Content>): Set<Long> {
            val seriesByUri = foldersById.values.filter { it.id !in newPlaces }.associateBy { it.documentUri }
            return found.mapNotNullTo(HashSet()) { series ->
                val before = seriesByUri[series.uri]?.takeIf { it.id in rowsBySeries && series.uri !in movedSeries } ?: return@mapNotNullTo null
                val files = series.files.map { Placed(series, it) }
                val hasItsOwn = files.any { documents[it.uri]?.folderId == before.id || it.wasOnlyIn(before) }
                val hasOthers = files.any { placed -> placed.content()?.let { rowsByContent[it] }.orEmpty().any { it.folderId != before.id } }
                val isElsewhere = rowsBySeries.getValue(before.id).any { it.content() in arrived }
                before.id.takeIf { !hasItsOwn && (hasOthers || isElsewhere) }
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
