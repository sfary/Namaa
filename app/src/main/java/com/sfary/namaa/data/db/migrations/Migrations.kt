package com.sfary.namaa.data.db.migrations

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * v1 → v2: recurring items get a fixed anchor date, so that "monthly on the 31st" stays on the
 * last day of short months and returns to the 31st afterwards instead of drifting to the 28th.
 * Existing rows are anchored at their current due date.
 */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE scheduled_transactions ADD COLUMN anchorDate INTEGER")
        db.execSQL("UPDATE scheduled_transactions SET anchorDate = nextDueDate")
        db.execSQL("ALTER TABLE tasks ADD COLUMN repeatAnchor INTEGER")
        db.execSQL("UPDATE tasks SET repeatAnchor = dueDate WHERE repeatFreq != 'NONE'")
    }
}

val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2)
