package com.sfary.namaa

import android.util.Log
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sfary.namaa.data.db.NamaaDatabase
import com.sfary.namaa.data.repo.NoteQuery
import com.sfary.namaa.domain.time.Periods
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import kotlin.system.measureTimeMillis

/**
 * AT-020 on the emulator with SQLCipher: a separate encrypted database (the user's data is not
 * touched) filled with 20,000 transactions and 5,000 notes; everyday queries must stay fast.
 */
@RunWith(AndroidJUnit4::class)
class LargeDatasetOnDeviceTest {
    @Test fun encryptedDatabaseStaysResponsive() = runBlocking {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        System.loadLibrary("sqlcipher")
        val name = "perf-test.db"
        ctx.deleteDatabase(name)
        val db = NamaaDatabase.build(ctx, SupportOpenHelperFactory(ByteArray(32) { it.toByte() }), name)
        try {
            val today = LocalDate.now()
            val sql = db.openHelper.writableDatabase
            val seed = measureTimeMillis {
                sql.beginTransaction()
                try {
                    for (i in 1..5) sql.execSQL("INSERT INTO accounts (name, type, currency, openingBalanceMinor, includeInNetWorth, isArchived, sortOrder, createdAt, updatedAt) VALUES ('A$i', 'BANK', 'USD', 100000, 1, 0, 0, 0, 0)")
                    val st = sql.compileStatement("INSERT INTO transactions (type, amountMinor, currency, accountId, date, description, paymentMethod, createdAt, updatedAt) VALUES (?, ?, 'USD', ?, ?, ?, 'CASH', 0, 0)")
                    for (i in 0 until 20_000) {
                        st.clearBindings(); st.bindString(1, if (i % 10 == 0) "INCOME" else "EXPENSE"); st.bindLong(2, 100L + i % 5000)
                        st.bindLong(3, (i % 5 + 1).toLong()); st.bindLong(4, today.minusDays((i % 730).toLong()).toEpochDay()); st.bindString(5, "Item $i"); st.executeInsert()
                    }
                    val nt = sql.compileStatement("INSERT INTO notes (title, body, kind, isPinned, isArchived, createdAt, updatedAt) VALUES (?, ?, 'NOTE', 0, 0, ?, ?)")
                    for (i in 0 until 5_000) { nt.clearBindings(); nt.bindString(1, "Note $i"); nt.bindString(2, "keyword alpha${i % 50}"); nt.bindLong(3, i.toLong()); nt.bindLong(4, i.toLong()); nt.executeInsert() }
                    sql.setTransactionSuccessful()
                } finally { sql.endTransaction() }
            }
            val dao = db.financeDao()
            val t = linkedMapOf<String, Long>()
            t["balances"] = measureTimeMillis { assertEquals(5, dao.accounts().size) }
            t["monthTotals"] = measureTimeMillis { dao.totals(Periods.month(today).start, Periods.month(today).end) }
            t["yearTotals"] = measureTimeMillis { dao.totals(Periods.year(today).start, Periods.year(today).end) }
            t["transactionPage"] = measureTimeMillis { assertEquals(5000, dao.observeTransactions(limit = 5000).first().size) }
            t["noteSearch"] = measureTimeMillis {
                assertEquals(100, db.noteDao().observeList(false, false, null, false, null, null, "\"alpha7*\"").first().size)
            }
            Log.i("NamaaPerf", "seed=${seed}ms " + t.entries.joinToString { "${it.key}=${it.value}ms" })
            t.forEach { (k, ms) -> assertTrue("$k took $ms ms", ms < 3_000) }
        } finally {
            db.close(); ctx.deleteDatabase(name)
        }
    }
}
