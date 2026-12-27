package dev.tiago.tankoreader.testing

import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.DocumentsProvider
import android.webkit.MimeTypeMap
import java.io.File
import java.io.FileNotFoundException
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

/**
 * Documents provider for the instrumented tests, over a private folder of the test app. Like
 * Android's own ExternalStorageProvider, a document id is the file's path, so renaming a file gives
 * it another URI. The app reads its own provider, so no folder picker or permission is needed.
 */
class FolderDocumentsProvider : DocumentsProvider() {

    override fun onCreate(): Boolean = true

    override fun queryRoots(projection: Array<out String>?): Cursor = MatrixCursor(projection ?: emptyArray())

    override fun queryDocument(documentId: String, projection: Array<out String>?): Cursor {
        if (offline) throw FileNotFoundException("Storage removed")
        return MatrixCursor(projection ?: COLUMNS).also { add(it, existing(documentId)) }
    }

    override fun queryChildDocuments(parentDocumentId: String, projection: Array<out String>?, sortOrder: String?): Cursor =
        MatrixCursor(projection ?: COLUMNS).also { cursor ->
            onList?.invoke()
            val partial = partial[parentDocumentId]
            existing(parentDocumentId).listFiles().orEmpty().filter { partial == null || it.name !in partial.missing }.forEach { add(cursor, it) }
            partial?.let { cursor.extras = it.extras }
        }

    /** Asked before any document of a tree is opened. Like Android's own provider, it fails when the file is gone (#104). */
    override fun isChildDocument(parentDocumentId: String, documentId: String): Boolean = try {
        existing(documentId)
        documentId.startsWith("$parentDocumentId/")
    } catch (e: FileNotFoundException) {
        throw IllegalArgumentException("Failed to determine if $documentId is child of $parentDocumentId: $e")
    }

    override fun openDocument(documentId: String, mode: String, signal: CancellationSignal?): ParcelFileDescriptor {
        opened += documentId
        onOpen?.invoke(documentId.substringAfterLast('/'))
        return ParcelFileDescriptor.open(existing(documentId), ParcelFileDescriptor.MODE_READ_ONLY)
    }

    private fun existing(documentId: String): File =
        fileOf(documentId).takeIf { it.exists() } ?: throw FileNotFoundException(documentId)

    private fun fileOf(documentId: String) = File(folder(context!!), documentId.removePrefix(ID_PREFIX))

    private fun add(cursor: MatrixCursor, file: File) {
        val row = cursor.newRow()
        row.add(Document.COLUMN_DOCUMENT_ID, ID_PREFIX + file.relativeTo(folder(context!!)).path)
        row.add(Document.COLUMN_DISPLAY_NAME, file.name)
        row.add(Document.COLUMN_MIME_TYPE, mimeType(file))
        row.add(Document.COLUMN_SIZE, file.length())
        row.add(Document.COLUMN_LAST_MODIFIED, file.lastModified())
    }

    private fun mimeType(file: File): String = when {
        file.isDirectory -> Document.MIME_TYPE_DIR
        else -> MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "application/octet-stream"
    }

    companion object {
        private const val ID_PREFIX = "test:"
        private val COLUMNS = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_SIZE,
            Document.COLUMN_LAST_MODIFIED,
        )

        /** Ids of the documents whose content was opened, in order: what a scan costs in reads. */
        val opened: MutableList<String> = Collections.synchronizedList(mutableListOf())

        /** Called with the file name before a file is opened; throws to refuse it. */
        @Volatile var onOpen: ((name: String) -> Unit)? = null

        /** Called before a folder is listed, which only a scan does; may wait, to hold the scan, or throw. */
        @Volatile var onList: (() -> Unit)? = null

        /** Folders cannot be found, as when the SD card is removed. */
        @Volatile var offline = false

        /** A folder answered without the children in [missing], and with [extras] saying so. */
        class Partial(val missing: Set<String>, val extras: Bundle)

        /** By folder id. */
        val partial = ConcurrentHashMap<String, Partial>()

        fun reset() {
            partial.clear()
            opened.clear()
            onOpen = null
            onList = null
            offline = false
        }

        /** The folder on disk the provider serves. */
        fun folder(context: Context) = File(context.filesDir, "test-documents")

        /** Tree URI of [name], a folder directly under [folder], as the folder picker would return. */
        fun treeUri(context: Context, name: String): Uri =
            DocumentsContract.buildTreeDocumentUri("${context.packageName}.testdocuments", ID_PREFIX + name)
    }
}
