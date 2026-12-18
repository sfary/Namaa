package com.sfary.namaa.perf

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.sfary.namaa.AppContainer
import com.sfary.namaa.data.repo.NoteQuery
import com.sfary.namaa.data.repo.TaskView
import com.sfary.namaa.domain.time.Periods
import com.sfary.namaa.testing.TestNamaaApp
import com.sfary.namaa.ui.home.dashboardFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.time.LocalDate
import kotlin.system.measureTimeMillis

/** Inserts a large realistic dataset directly with SQL (shared by the JVM and on-device AT-020 tests). */
object LargeDataset {
    const val TRANSACTIONS = 20_000
    const val NOTES = 5_000
    const val TASKS = 2_000

    fun seed(c: AppContainer, today: LocalDate) {
        val db = c.database.openHelper.writableDatabase
        db.beginTransaction()
        try {
            for (i in 1..5) db.execSQL("INSERT INTO accounts (name, type, currency, openingBalanceMinor, includeInNetWorth, isArchived, sortOrder, createdAt, updatedAt) VALUES (?, 'BANK', 'USD', 100000, 1, 0, 0, 0, 0)", arrayOf("Account $i"))
            val stmt = db.compileStatement("INSERT INTO transactions (type, amountMinor, currency, accountId, toAccountId, toAmountMinor, categoryId, date, description, paymentMethod, createdAt, updatedAt) VALUES (?, ?, 'USD', ?, ?, ?, ?, ?, ?, 'CASH', 0, 0)")
            for (i in 0 until TRANSACTIONS) {
                val type = when (i % 10) { 0 -> "INCOME"; 9 -> "TRANSFER"; else -> "EXPENSE" }
                stmt.clearBindings()
                stmt.bindString(1, type); stmt.bindLong(2, 100L + i % 5000); stmt.bindLong(3, (i % 5 + 1).toLong())
                if (type == "TRANSFER") { stmt.bindLong(4, ((i + 1) % 5 + 1).toLong()); stmt.bindLong(5, 100L + i % 5000) } else { stmt.bindNull(4); stmt.bindNull(5) }
                if (type == "EXPENSE") stmt.bindLong(6, (6 + i % 10).toLong()) else stmt.bindNull(6)
                stmt.bindLong(7, today.minusDays((i % 730).toLong()).toEpochDay()); stmt.bindString(8, "Purchase $i")
                stmt.executeInsert()
            }
            val note = db.compileStatement("INSERT INTO notes (title, body, kind, isPinned, isArchived, createdAt, updatedAt) VALUES (?, ?, 'NOTE', 0, 0, ?, ?)")
            for (i in 0 until NOTES) {
                note.clearBindings()
                note.bindString(1, "Note $i about topic ${i % 97}"); note.bindString(2, "Body text number $i with keyword alpha${i % 50} ملاحظة")
                note.bindLong(3, i.toLong()); note.bindLong(4, i.toLong()); note.executeInsert()
            }
            val task = db.compileStatement("INSERT INTO tasks (title, notes, priority, isDone, dueDate, repeatFreq, repeatInterval, repeatWeekdays, postponeCount, sortOrder, createdAt, updatedAt) VALUES (?, '', 'MEDIUM', ?, ?, 'NONE', 1, 0, 0, ?, 0, 0)")
            for (i in 0 until TASKS) {
                task.clearBindings()
                task.bindString(1, "Task $i"); task.bindLong(2, (i % 3 == 0).compareTo(false).toLong()); task.bindLong(3, today.plusDays((i % 60 - 30).toLong()).toEpochDay()); task.bindLong(4, i.toLong())
                task.executeInsert()
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
    }

    /** Runs the heaviest everyday queries and returns their timings in ms. */
    fun measure(c: AppContainer, today: LocalDate): Map<String, Long> = runBlocking {
        val t = linkedMapOf<String, Long>()
        t["balances"] = measureTimeMillis { assertEquals(5, c.financeRepository.accounts().size) }
        t["monthTotals"] = measureTimeMillis { c.financeRepository.totals(Periods.month(today)) }
        t["yearTotals"] = measureTimeMillis { c.financeRepository.totals(Periods.year(today)) }
        t["monthList"] = measureTimeMillis { assertTrue(c.financeRepository.observeTransactions(range = Periods.month(today)).first().isNotEmpty()) }
        t["allTransactions"] = measureTimeMillis { assertEquals(5000, c.financeRepository.observeTransactions(limit = 5000).first().size) }
        t["noteSearch"] = measureTimeMillis { assertEquals(100, c.notesRepository.observeList(NoteQuery(search = "alpha7")).first().size) }
        t["noteSearchArabic"] = measureTimeMillis { assertTrue(c.notesRepository.observeList(NoteQuery(search = "ملاح")).first().size >= 2000) }
        t["notesList"] = measureTimeMillis { assertEquals(2000, c.notesRepository.observeList(NoteQuery()).first().size) }
        t["tasksToday"] = measureTimeMillis { c.planningRepository.observeTasks(TaskView.TODAY, today).first() }
        t["dashboard"] = measureTimeMillis { dashboardFlow(c, today).first() }
        t
    }
}

/** AT-020 on the JVM: 20,000 transactions, 5,000 notes, 2,000 tasks stay responsive. */
@RunWith(AndroidJUnit4::class)
@Config(application = TestNamaaApp::class)
class LargeDatasetTest {
    @Test fun everydayQueriesStayFast() {
        val c = ApplicationProvider.getApplicationContext<TestNamaaApp>().testContainer
        val today = LocalDate.now()
        val seedMs = measureTimeMillis { LargeDataset.seed(c, today) }
        val timings = LargeDataset.measure(c, today)
        println("AT-020 seed=${seedMs}ms " + timings.entries.joinToString { "${it.key}=${it.value}ms" })
        timings.forEach { (name, ms) -> assertTrue("$name took $ms ms", ms < 3_000) }
    }
}
