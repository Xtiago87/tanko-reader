package dev.tiago.tankoreader.data.reader

import dev.tiago.tankoreader.data.db.dao.DocumentDao
import dev.tiago.tankoreader.data.db.dao.FolderDao
import dev.tiago.tankoreader.data.db.dao.LibraryRootDao
import dev.tiago.tankoreader.data.db.dao.ReadingProgressDao
import dev.tiago.tankoreader.data.db.entity.Document
import dev.tiago.tankoreader.data.db.entity.Folder
import dev.tiago.tankoreader.data.db.entity.LibraryRoot
import dev.tiago.tankoreader.data.db.entity.ReadingProgress
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * The few Room reads and writes the reader needs. A narrow seam over the DAOs, so the reader's
 * rules are unit-tested with a fake without depending on every DAO method.
 */
interface ReaderStore {
    suspend fun document(id: Long): Document?
    fun observeDocumentExists(id: Long): Flow<Boolean>
    suspend fun folder(id: Long): Folder?
    suspend fun root(id: Long): LibraryRoot?

    /** Documents of a series folder (folder row of Document.folderId, "Avulsos" included), any order. */
    suspend fun documentsOf(folderId: Long): List<Document>
    suspend fun progress(documentUri: String): ReadingProgress?
    suspend fun saveProgress(progress: ReadingProgress)
    suspend fun setPageCount(documentId: Long, pageCount: Int)
}

class RoomReaderStore @Inject constructor(
    private val documentDao: DocumentDao,
    private val folderDao: FolderDao,
    private val rootDao: LibraryRootDao,
    private val progressDao: ReadingProgressDao,
) : ReaderStore {
    override suspend fun document(id: Long): Document? = documentDao.getById(id)
    override fun observeDocumentExists(id: Long): Flow<Boolean> = documentDao.observeExists(id)
    override suspend fun folder(id: Long): Folder? = folderDao.getById(id)
    override suspend fun root(id: Long): LibraryRoot? = rootDao.getById(id)
    override suspend fun documentsOf(folderId: Long): List<Document> = documentDao.getByFolder(folderId)
    override suspend fun progress(documentUri: String): ReadingProgress? = progressDao.get(documentUri)
    override suspend fun saveProgress(progress: ReadingProgress) = progressDao.upsert(progress)
    override suspend fun setPageCount(documentId: Long, pageCount: Int) = documentDao.setPageCount(documentId, pageCount)
}
