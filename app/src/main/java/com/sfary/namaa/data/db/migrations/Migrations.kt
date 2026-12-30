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

/** v2 → v3: adhkar (tasbeeh counter, daily counts, goals, morning and evening progress) and the built-in dhikrs. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        listOf(
            "CREATE TABLE IF NOT EXISTS `dhikrs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `builtInKey` TEXT, `text` TEXT, `isArchived` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_dhikrs_builtInKey` ON `dhikrs` (`builtInKey`)",
            "CREATE TABLE IF NOT EXISTS `dhikr_counts` (`dhikrId` INTEGER NOT NULL, `date` INTEGER NOT NULL, `count` INTEGER NOT NULL, PRIMARY KEY(`dhikrId`, `date`), FOREIGN KEY(`dhikrId`) REFERENCES `dhikrs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_dhikr_counts_date` ON `dhikr_counts` (`date`)",
            "CREATE TABLE IF NOT EXISTS `dhikr_goals` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `dhikrId` INTEGER NOT NULL, `period` TEXT NOT NULL, `target` INTEGER NOT NULL, `reminderMinutes` INTEGER, `createdAt` INTEGER NOT NULL, FOREIGN KEY(`dhikrId`) REFERENCES `dhikrs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_dhikr_goals_dhikrId` ON `dhikr_goals` (`dhikrId`)",
            "CREATE TABLE IF NOT EXISTS `dhikr_counter` (`id` INTEGER NOT NULL, `dhikrId` INTEGER, `target` INTEGER NOT NULL, `count` INTEGER NOT NULL, `continued` INTEGER NOT NULL, PRIMARY KEY(`id`), FOREIGN KEY(`dhikrId`) REFERENCES `dhikrs`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
            "CREATE INDEX IF NOT EXISTS `index_dhikr_counter_dhikrId` ON `dhikr_counter` (`dhikrId`)",
            "CREATE TABLE IF NOT EXISTS `adhkar_progress` (`date` INTEGER NOT NULL, `session` TEXT NOT NULL, `itemKey` TEXT NOT NULL, `count` INTEGER NOT NULL, PRIMARY KEY(`date`, `session`, `itemKey`))",
        ).forEach(db::execSQL)
        com.sfary.namaa.data.repo.AdhkarRepository.seedBuiltIns(db)
    }
}

val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3)
