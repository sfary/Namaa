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

/** v3 → v4: subscriptions and their renewal history. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        listOf(
            "CREATE TABLE IF NOT EXISTS `subscriptions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `amountMinor` INTEGER NOT NULL, `currency` TEXT NOT NULL, `cycle` TEXT NOT NULL, `anchorDate` INTEGER NOT NULL, `nextRenewal` INTEGER NOT NULL, `accountId` INTEGER, `categoryId` INTEGER, `trialEndsOn` INTEGER, `remindDaysBefore` INTEGER NOT NULL, `status` TEXT NOT NULL, `notes` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, FOREIGN KEY(`accountId`) REFERENCES `accounts`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL , FOREIGN KEY(`categoryId`) REFERENCES `categories`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
            "CREATE INDEX IF NOT EXISTS `index_subscriptions_accountId` ON `subscriptions` (`accountId`)",
            "CREATE INDEX IF NOT EXISTS `index_subscriptions_categoryId` ON `subscriptions` (`categoryId`)",
            "CREATE INDEX IF NOT EXISTS `index_subscriptions_nextRenewal` ON `subscriptions` (`nextRenewal`)",
            "CREATE TABLE IF NOT EXISTS `subscription_renewals` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `subscriptionId` INTEGER NOT NULL, `date` INTEGER NOT NULL, `amountMinor` INTEGER NOT NULL, `currency` TEXT NOT NULL, `transactionId` INTEGER, `createdAt` INTEGER NOT NULL, FOREIGN KEY(`subscriptionId`) REFERENCES `subscriptions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`transactionId`) REFERENCES `transactions`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
            "CREATE INDEX IF NOT EXISTS `index_subscription_renewals_subscriptionId` ON `subscription_renewals` (`subscriptionId`)",
            "CREATE INDEX IF NOT EXISTS `index_subscription_renewals_transactionId` ON `subscription_renewals` (`transactionId`)",
        ).forEach(db::execSQL)
    }
}

/** v4 → v5: medications (dose times, home stock) and the record of taken or skipped doses. */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        listOf(
            "CREATE TABLE IF NOT EXISTS `medications` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `dose` TEXT NOT NULL, `unitsPerDose` INTEGER NOT NULL, `timesOfDay` TEXT NOT NULL, `daysMask` INTEGER NOT NULL, `startDate` INTEGER NOT NULL, `endDate` INTEGER, `forWhom` TEXT NOT NULL, `stockUnits` INTEGER, `unitLabel` TEXT NOT NULL, `lowStockDays` INTEGER NOT NULL, `notes` TEXT NOT NULL, `isActive` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)",
            "CREATE INDEX IF NOT EXISTS `index_medications_isActive` ON `medications` (`isActive`)",
            "CREATE TABLE IF NOT EXISTS `medication_doses` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `medicationId` INTEGER NOT NULL, `scheduledAt` TEXT NOT NULL, `status` TEXT NOT NULL, `actedAt` INTEGER NOT NULL, FOREIGN KEY(`medicationId`) REFERENCES `medications`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_medication_doses_medicationId_scheduledAt` ON `medication_doses` (`medicationId`, `scheduledAt`)",
        ).forEach(db::execSQL)
    }
}

/** v5 → v6: family members, occasions and gift ideas. */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        listOf(
            "CREATE TABLE IF NOT EXISTS `family_members` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `relation` TEXT NOT NULL, `birthDate` INTEGER, `notes` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `occasions` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `type` TEXT NOT NULL, `date` INTEGER NOT NULL, `yearly` INTEGER NOT NULL, `memberId` INTEGER, `remindDaysBefore` INTEGER NOT NULL, `budgetMinor` INTEGER, `currency` TEXT, `notes` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, FOREIGN KEY(`memberId`) REFERENCES `family_members`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
            "CREATE INDEX IF NOT EXISTS `index_occasions_memberId` ON `occasions` (`memberId`)",
            "CREATE TABLE IF NOT EXISTS `gift_ideas` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `memberId` INTEGER, `occasionId` INTEGER, `title` TEXT NOT NULL, `priceMinor` INTEGER, `currency` TEXT, `isBought` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, FOREIGN KEY(`memberId`) REFERENCES `family_members`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`occasionId`) REFERENCES `occasions`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_gift_ideas_memberId` ON `gift_ideas` (`memberId`)",
            "CREATE INDEX IF NOT EXISTS `index_gift_ideas_occasionId` ON `gift_ideas` (`occasionId`)",
        ).forEach(db::execSQL)
    }
}

/** v6 → v7: shopping lists and items, household chores and their log. */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        listOf(
            "CREATE TABLE IF NOT EXISTS `shopping_lists` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL)",
            "CREATE TABLE IF NOT EXISTS `shopping_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `listId` INTEGER NOT NULL, `name` TEXT NOT NULL, `quantity` TEXT NOT NULL, `priceMinor` INTEGER, `currency` TEXT, `isChecked` INTEGER NOT NULL, `isFavorite` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, FOREIGN KEY(`listId`) REFERENCES `shopping_lists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_shopping_items_listId` ON `shopping_items` (`listId`)",
            "CREATE TABLE IF NOT EXISTS `chores` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `title` TEXT NOT NULL, `freq` TEXT NOT NULL, `interval` INTEGER NOT NULL, `anchorDate` INTEGER NOT NULL, `nextDue` INTEGER NOT NULL, `assignees` TEXT NOT NULL, `rotationIndex` INTEGER NOT NULL, `remindMinutes` INTEGER, `notes` TEXT NOT NULL, `isActive` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)",
            "CREATE INDEX IF NOT EXISTS `index_chores_nextDue` ON `chores` (`nextDue`)",
            "CREATE TABLE IF NOT EXISTS `chore_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `choreId` INTEGER NOT NULL, `doneOn` INTEGER NOT NULL, `memberId` INTEGER, `createdAt` INTEGER NOT NULL, FOREIGN KEY(`choreId`) REFERENCES `chores`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`memberId`) REFERENCES `family_members`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL )",
            "CREATE INDEX IF NOT EXISTS `index_chore_logs_choreId` ON `chore_logs` (`choreId`)",
            "CREATE INDEX IF NOT EXISTS `index_chore_logs_memberId` ON `chore_logs` (`memberId`)",
        ).forEach(db::execSQL)
    }
}

val ALL_MIGRATIONS = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
