package dev.tiago.tankoreader.data.library

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/**
 * [DocumentTreeSource] over the Storage Access Framework. AGENTS.md §4: one
 * `buildChildDocumentsUriUsingTree` + `ContentResolver.query` per folder, asking only for the
 * columns the scanner uses (never `DocumentFile.listFiles()` / `getName()`, which issue one query
 * per file and per attribute).
 */
class SafDocumentTreeSource @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : DocumentTreeSource {

    override fun treeRoot(treeUri: String): ScanEntry {
        val tree = treeUri.toUri()
        val rootId = try {
            DocumentsContract.getTreeDocumentId(tree)
        } catch (e: IllegalArgumentException) {
            throw TreeUnreadableException("Not a document tree: $treeUri", e)
        }
        return query(DocumentsContract.buildDocumentUriUsingTree(tree, rootId)).firstOrNull()
            ?: throw TreeUnreadableException("Tree root not found: $treeUri")
    }

    override fun document(documentUri: String): ScanEntry =
        query(documentUri.toUri()).firstOrNull() ?: throw TreeUnreadableException("Document not found: $documentUri")

    override fun listChildren(treeUri: String, parentDocumentId: String): List<ScanEntry> =
        query(DocumentsContract.buildChildDocumentsUriUsingTree(treeUri.toUri(), parentDocumentId)) { cursor ->
            val entries = read(cursor)
            // A cloud provider answers with what it has so far, or with what it kept when it is offline.
            val extras = cursor.extras ?: Bundle.EMPTY
            if (extras.getBoolean(DocumentsContract.EXTRA_LOADING) || extras.getString(DocumentsContract.EXTRA_ERROR) != null) {
                throw ListingIncompleteException(entries)
            }
            entries
        }

    private fun query(uri: Uri, read: (Cursor) -> List<ScanEntry> = ::read): List<ScanEntry> {
        val cursor = try {
            context.contentResolver.query(uri, PROJECTION, null, null, null)
        } catch (e: SecurityException) {
            throw TreeUnreadableException("Permission lost for $uri", e)
        } catch (e: IllegalArgumentException) {
            throw TreeUnreadableException("Document not found: $uri", e)
        } catch (e: IllegalStateException) {
            throw TreeUnreadableException("Provider failed for $uri", e)
        } ?: throw TreeUnreadableException("Provider returned no cursor for $uri")
        return cursor.use(read)
    }

    private fun read(cursor: Cursor): List<ScanEntry> {
        val entries = ArrayList<ScanEntry>(cursor.count.coerceAtLeast(0))
        while (cursor.moveToNext()) {
            val id = cursor.getString(COLUMN_ID) ?: continue
            entries += ScanEntry(
                documentId = id,
                name = cursor.getString(COLUMN_NAME) ?: id,
                mimeType = cursor.getString(COLUMN_MIME) ?: "",
                sizeBytes = if (cursor.isNull(COLUMN_SIZE)) 0 else cursor.getLong(COLUMN_SIZE),
                lastModified = if (cursor.isNull(COLUMN_MODIFIED)) 0 else cursor.getLong(COLUMN_MODIFIED),
            )
        }
        return entries
    }

    private companion object {
        val PROJECTION = arrayOf(
            Document.COLUMN_DOCUMENT_ID,
            Document.COLUMN_DISPLAY_NAME,
            Document.COLUMN_MIME_TYPE,
            Document.COLUMN_SIZE,
            Document.COLUMN_LAST_MODIFIED,
        )
        const val COLUMN_ID = 0
        const val COLUMN_NAME = 1
        const val COLUMN_MIME = 2
        const val COLUMN_SIZE = 3
        const val COLUMN_MODIFIED = 4
    }
}
