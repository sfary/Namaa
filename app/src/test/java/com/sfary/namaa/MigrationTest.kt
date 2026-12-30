package com.sfary.namaa

import androidx.room.testing.MigrationTestHelper
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.sfary.namaa.data.db.NamaaDatabase
import com.sfary.namaa.data.db.migrations.MIGRATION_1_2
import com.sfary.namaa.data.db.migrations.MIGRATION_2_3
import com.sfary.namaa.data.db.migrations.MIGRATION_3_4
import com.sfary.namaa.data.db.migrations.MIGRATION_4_5
import com.sfary.namaa.data.db.migrations.MIGRATION_5_6
import com.sfary.namaa.data.db.migrations.MIGRATION_6_7
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Every migration is validated against the exported schema of the next version. */
@RunWith(AndroidJUnit4::class)
class MigrationTest {
    @get:Rule val helper = MigrationTestHelper(InstrumentationRegistry.getInstrumentation(), NamaaDatabase::class.java)

    @Test fun migrate1To2AnchorsRecurringItems() {
        helper.createDatabase("mig-test", 1).use { db ->
            db.execSQL("INSERT INTO accounts (id, name, type, currency, openingBalanceMinor, includeInNetWorth, isArchived, sortOrder, createdAt, updatedAt) VALUES (1, 'Bank', 'BANK', 'USD', 0, 1, 0, 0, 0, 0)")
            db.execSQL("INSERT INTO scheduled_transactions (id, title, type, amountMinor, currency, accountId, frequency, interval, nextDueDate, isBill, isActive, createdAt, updatedAt) VALUES (1, 'Rent', 'EXPENSE', 100, 'USD', 1, 'MONTHLY', 1, 20484, 1, 1, 0, 0)")
            db.execSQL("INSERT INTO tasks (id, title, notes, priority, isDone, dueDate, repeatFreq, repeatInterval, repeatWeekdays, postponeCount, sortOrder, createdAt, updatedAt) VALUES (1, 'Pay', '', 'MEDIUM', 0, 20480, 'MONTHLY', 1, 0, 0, 0, 0, 0)")
            db.execSQL("INSERT INTO tasks (id, title, notes, priority, isDone, dueDate, repeatFreq, repeatInterval, repeatWeekdays, postponeCount, sortOrder, createdAt, updatedAt) VALUES (2, 'Once', '', 'MEDIUM', 0, 20480, 'NONE', 1, 0, 0, 0, 0, 0)")
        }
        val db = helper.runMigrationsAndValidate("mig-test", 2, true, MIGRATION_1_2)
        db.query("SELECT anchorDate FROM scheduled_transactions WHERE id = 1").use { it.moveToFirst(); assertEquals(20484L, it.getLong(0)) }
        db.query("SELECT repeatAnchor FROM tasks WHERE id = 1").use { it.moveToFirst(); assertEquals(20480L, it.getLong(0)) }
        db.query("SELECT repeatAnchor FROM tasks WHERE id = 2").use { it.moveToFirst(); assertEquals(true, it.isNull(0)) }
        db.close()
    }

    @Test fun migrate2To3AddsAdhkarAndSeedsBuiltInDhikrs() {
        helper.createDatabase("mig-test-3", 2).use { db ->
            db.execSQL("INSERT INTO accounts (id, name, type, currency, openingBalanceMinor, includeInNetWorth, isArchived, sortOrder, createdAt, updatedAt) VALUES (1, 'Bank', 'BANK', 'USD', 0, 1, 0, 0, 0, 0)")
        }
        val db = helper.runMigrationsAndValidate("mig-test-3", 3, true, MIGRATION_2_3)
        db.query("SELECT COUNT(*) FROM dhikrs WHERE builtInKey IS NOT NULL").use { it.moveToFirst(); assertEquals(com.sfary.namaa.adhkar.AdhkarContent.counter.size, it.getInt(0)) }
        db.query("SELECT COUNT(*) FROM accounts").use { it.moveToFirst(); assertEquals("existing data is kept", 1, it.getInt(0)) }
        db.close()
    }

    @Test fun migrate3To4AddsSubscriptions() {
        helper.createDatabase("mig-test-4", 3).use { db ->
            db.execSQL("INSERT INTO accounts (id, name, type, currency, openingBalanceMinor, includeInNetWorth, isArchived, sortOrder, createdAt, updatedAt) VALUES (1, 'Bank', 'BANK', 'USD', 0, 1, 0, 0, 0, 0)")
        }
        val db = helper.runMigrationsAndValidate("mig-test-4", 4, true, MIGRATION_3_4)
        db.execSQL("INSERT INTO subscriptions (name, amountMinor, currency, cycle, anchorDate, nextRenewal, accountId, remindDaysBefore, status, notes, createdAt, updatedAt) VALUES ('App', 100, 'USD', 'MONTHLY', 1, 1, 1, 3, 'ACTIVE', '', 0, 0)")
        db.query("SELECT COUNT(*) FROM subscriptions").use { it.moveToFirst(); assertEquals(1, it.getInt(0)) }
        db.close()
    }

    @Test fun migrate4To5AddsMedications() {
        helper.createDatabase("mig-test-5", 4).close()
        val db = helper.runMigrationsAndValidate("mig-test-5", 5, true, MIGRATION_4_5)
        db.execSQL("INSERT INTO medications (name, dose, unitsPerDose, timesOfDay, daysMask, startDate, forWhom, unitLabel, lowStockDays, notes, isActive, createdAt, updatedAt) VALUES ('D', '', 1, '480', 0, 1, '', '', 5, '', 1, 0, 0)")
        db.query("SELECT COUNT(*) FROM medications").use { it.moveToFirst(); assertEquals(1, it.getInt(0)) }
        db.close()
    }

    @Test fun migrate5To6AddsFamily() {
        helper.createDatabase("mig-test-6", 5).close()
        val db = helper.runMigrationsAndValidate("mig-test-6", 6, true, MIGRATION_5_6)
        db.execSQL("INSERT INTO family_members (name, relation, notes, createdAt, updatedAt) VALUES ('Sara', 'DAUGHTER', '', 0, 0)")
        db.execSQL("INSERT INTO occasions (title, type, date, yearly, memberId, remindDaysBefore, notes, createdAt, updatedAt) VALUES ('Eid', 'OCCASION', 1, 1, 1, 3, '', 0, 0)")
        db.query("SELECT COUNT(*) FROM occasions").use { it.moveToFirst(); assertEquals(1, it.getInt(0)) }
        db.close()
    }

    @Test fun migrate6To7AddsHomeAndShopping() {
        helper.createDatabase("mig-test-7", 6).close()
        val db = helper.runMigrationsAndValidate("mig-test-7", 7, true, MIGRATION_6_7)
        db.execSQL("INSERT INTO shopping_lists (name, sortOrder, createdAt) VALUES ('List', 0, 0)")
        db.execSQL("INSERT INTO shopping_items (listId, name, quantity, isChecked, isFavorite, sortOrder, createdAt) VALUES (1, 'Milk', '', 0, 0, 0, 0)")
        db.query("SELECT COUNT(*) FROM shopping_items").use { it.moveToFirst(); assertEquals(1, it.getInt(0)) }
        db.close()
    }

    @Test fun fullUpgradeFromTheFirstReleaseKeepsData() {
        helper.createDatabase("mig-test-all", 1).use { db ->
            db.execSQL("INSERT INTO accounts (id, name, type, currency, openingBalanceMinor, includeInNetWorth, isArchived, sortOrder, createdAt, updatedAt) VALUES (1, 'Bank', 'BANK', 'USD', 500, 1, 0, 0, 0, 0)")
        }
        val db = helper.runMigrationsAndValidate("mig-test-all", NamaaDatabase.SCHEMA_VERSION, true, *NamaaDatabase.MIGRATIONS)
        db.query("SELECT openingBalanceMinor FROM accounts WHERE id = 1").use { it.moveToFirst(); assertEquals(500L, it.getLong(0)) }
        db.query("SELECT COUNT(*) FROM dhikrs").use { it.moveToFirst(); assertEquals(com.sfary.namaa.adhkar.AdhkarContent.counter.size, it.getInt(0)) }
        db.close()
    }

    @Test fun allMigrationsAreRegistered() {
        assertEquals(NamaaDatabase.SCHEMA_VERSION - 1, NamaaDatabase.MIGRATIONS.size)
    }
}
