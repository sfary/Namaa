package com.sfary.namaa.data.db.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.RawQuery
import androidx.sqlite.db.SimpleSQLiteQuery
import androidx.sqlite.db.SupportSQLiteQuery

/** Database-wide queries used by storage information, backup summaries and diagnostics. */
@Dao
interface MetaDao {
    @RawQuery
    suspend fun rawLong(query: SupportSQLiteQuery): Long

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun categoryCount(): Int

    suspend fun count(table: String): Long {
        require(table in COUNTED_TABLES) { "Unknown table $table" }
        return rawLong(SimpleSQLiteQuery("SELECT COUNT(*) FROM `$table`"))
    }

    suspend fun counts(): Map<String, Long> = COUNTED_TABLES.associateWith { count(it) }

    companion object {
        /** User-data tables shown in storage information and backup manifests. */
        val COUNTED_TABLES = listOf(
            "notes", "folders", "tags", "attachments", "accounts", "categories", "transactions",
            "scheduled_transactions", "budgets", "debts", "debt_payments", "goals", "milestones", "tasks",
            "habits", "habit_logs", "events", "reminders", "projects", "project_risks", "documents",
            "assets", "maintenance_records", "reviews",
        )
    }
}
