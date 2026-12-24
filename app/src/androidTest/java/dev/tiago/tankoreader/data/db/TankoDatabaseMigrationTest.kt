package dev.tiago.tankoreader.data.db

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.tiago.tankoreader.data.db.entity.ReadingProgress
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Opens databases written by older versions of the app (app/schemas) with the current one. */
@RunWith(AndroidJUnit4::class)
class TankoDatabaseMigrationTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @get:Rule val helper = MigrationTestHelper(instrumentation, TankoDatabase::class.java)

    @After
    fun deleteDatabase() {
        instrumentation.targetContext.deleteDatabase(NAME)
    }

    @Test
    fun version2KeepsLibraryAndProgressAndGainsAnEmptyFingerprint() {
        helper.createDatabase(NAME, 2).use { db ->
            insertLibrary(db::execSQL)
            db.execSQL("UPDATE document SET added_at = 700")
        }

        helper.runMigrationsAndValidate(NAME, 3, true).close()

        checkLibrary(addedAt = 700)
    }

    @Test
    fun version1ReachesTheCurrentVersion() {
        helper.createDatabase(NAME, 1).use { db -> insertLibrary(db::execSQL) }

        helper.runMigrationsAndValidate(NAME, 3, true).close()

        checkLibrary(addedAt = 0)
    }

    private fun insertLibrary(execSql: (String) -> Unit) {
        execSql("INSERT INTO library_root (id, tree_uri, display_name, position, default_direction, last_scan_at) VALUES (1, 'tree', 'Mangá', 0, 'RTL', 500)")
        execSql("INSERT INTO folder (id, root_id, parent_id, document_uri, name, kind, sort_key, last_modified) VALUES (2, 1, NULL, 'series', 'Lâmina', 'SERIES', 'lamina', 1)")
        execSql(
            "INSERT INTO document (id, folder_id, document_uri, name, mime_type, sort_key, size_bytes, last_modified, page_count) " +
                "VALUES (3, 2, 'file', 'Cap 01.pdf', 'application/pdf', 'cap 01', 10, 100, 6)",
        )
        execSql("INSERT INTO reading_progress (document_uri, series_uri, page, page_count, updated_at) VALUES ('file', 'series', 4, 6, 900)")
    }

    /** Reads through the real database class, as the app does after an update. */
    private fun checkLibrary(addedAt: Long) = runBlocking {
        val db = Room.databaseBuilder(instrumentation.targetContext, TankoDatabase::class.java, NAME).build()
        try {
            val document = db.documentDao().getByRoot(1).single()
            assertEquals("Cap 01.pdf", document.name)
            assertEquals(6, document.pageCount)
            assertEquals(addedAt, document.addedAt)
            assertNull(document.fingerprint)
            assertFalse(document.fingerprintFailed)
            assertEquals(ReadingProgress("file", "series", 4, 6, 900), db.readingProgressDao().get("file"))
        } finally {
            db.close()
        }
    }

    private companion object {
        const val NAME = "migration-test.db"
    }
}
