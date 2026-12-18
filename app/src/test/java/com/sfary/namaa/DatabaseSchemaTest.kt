package com.sfary.namaa

import android.database.sqlite.SQLiteConstraintException
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sfary.namaa.data.db.DefaultData
import com.sfary.namaa.data.db.NamaaDatabase
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class DatabaseSchemaTest {
    private lateinit var db: NamaaDatabase

    @Before fun setUp() {
        db = NamaaDatabase.build(ApplicationProvider.getApplicationContext(), openHelperFactory = null, name = null)
    }

    @After fun tearDown() = db.close()

    @Test fun defaultCategoriesSeededOnCreate() = runTest {
        assertEquals(DefaultData.categories.size, db.metaDao().categoryCount())
        assertEquals(14, DefaultData.categories.size)
    }

    @Test fun allUserTablesExistAndAreEmpty() = runTest {
        val counts = db.metaDao().counts()
        counts.forEach { (table, n) -> if (table != "categories") assertEquals("table $table", 0L, n) }
    }

    @Test fun foreignKeysAreEnforced() {
        val sql = db.openHelper.writableDatabase
        assertThrows(SQLiteConstraintException::class.java) {
            sql.execSQL(
                "INSERT INTO transactions (type, amountMinor, currency, accountId, date, description, paymentMethod, createdAt, updatedAt) " +
                    "VALUES ('EXPENSE', 100, 'USD', 999, 20000, '', 'CASH', 0, 0)",
            )
        }
    }

    @Test fun noRealColumnsHoldMoney() {
        // NFR-04: money must never be stored as floating point.
        val sql = db.openHelper.readableDatabase
        val tables = mutableListOf<String>()
        sql.query("SELECT name FROM sqlite_master WHERE type='table' AND name NOT LIKE 'sqlite_%' AND name NOT LIKE '%fts%' AND name != 'room_master_table'").use {
            while (it.moveToNext()) tables += it.getString(0)
        }
        assertTrue(tables.size >= 29)
        tables.forEach { t ->
            sql.query("PRAGMA table_info(`$t`)").use { c ->
                while (c.moveToNext()) {
                    val type = c.getString(c.getColumnIndexOrThrow("type")).uppercase()
                    assertTrue("$t.${c.getString(1)} is $type", type != "REAL" && type != "FLOAT" && type != "DOUBLE")
                }
            }
        }
    }

    @Test fun exportedSchemaExistsForCurrentVersion() {
        val schema = File("schemas/com.sfary.namaa.data.db.NamaaDatabase/${NamaaDatabase.SCHEMA_VERSION}.json")
        assertTrue("Room schema JSON must be exported: ${schema.absolutePath}", schema.exists())
    }
}
