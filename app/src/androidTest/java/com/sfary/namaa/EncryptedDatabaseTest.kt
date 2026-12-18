package com.sfary.namaa

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sfary.namaa.data.db.NamaaDatabase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** AT-004 persistence across close/reopen, AT-019 database file is encrypted on disk. */
@RunWith(AndroidJUnit4::class)
class EncryptedDatabaseTest {
    private val app get() = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as NamaaApp

    @Test fun dataSurvivesReopenAndFileIsEncrypted() = runBlocking {
        val container = app.container
        val marker = "persist-${System.nanoTime()}"
        container.database.openHelper.writableDatabase.execSQL(
            "INSERT INTO folders (name, color, createdAt) VALUES (?, NULL, ?)", arrayOf<Any>(marker, System.currentTimeMillis()),
        )
        container.closeDatabase()

        // Reopen through the normal path (same Keystore-wrapped passphrase).
        val count = container.database.openHelper.readableDatabase.query("SELECT COUNT(*) FROM folders WHERE name = ?", arrayOf(marker)).use {
            it.moveToFirst(); it.getInt(0)
        }
        assertEquals(1, count)
        assertTrue(container.database.metaDao().categoryCount() > 0)

        // Plain SQLite files start with "SQLite format 3\u0000"; SQLCipher files must not.
        val header = container.databaseFile().inputStream().use { s -> ByteArray(16).also { s.read(it) } }
        assertFalse("Database file must not be plaintext SQLite", String(header, Charsets.US_ASCII).startsWith("SQLite format 3"))
        assertTrue(container.databaseKeyProvider.hasKey())
        assertEquals(NamaaDatabase.FILE_NAME, container.databaseFile().name)
    }
}
