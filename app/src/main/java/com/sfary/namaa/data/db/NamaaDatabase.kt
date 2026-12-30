package com.sfary.namaa.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import com.sfary.namaa.data.db.dao.ActivityDao
import com.sfary.namaa.data.db.dao.AdhkarDao
import com.sfary.namaa.data.db.dao.SubscriptionDao
import com.sfary.namaa.data.db.dao.MedicationDao
import com.sfary.namaa.data.db.dao.FamilyDao
import com.sfary.namaa.data.db.dao.HouseholdDao
import com.sfary.namaa.data.db.dao.AttachmentDao
import com.sfary.namaa.data.db.dao.CalendarDao
import com.sfary.namaa.data.db.dao.FinanceDao
import com.sfary.namaa.data.db.dao.LinkDao
import com.sfary.namaa.data.db.dao.MetaDao
import com.sfary.namaa.data.db.dao.NoteDao
import com.sfary.namaa.data.db.dao.PlanningDao
import com.sfary.namaa.data.db.dao.RelationsDao
import com.sfary.namaa.data.db.dao.VaultDao
import com.sfary.namaa.data.db.dao.ReportsDao
import com.sfary.namaa.data.db.dao.LinkSearchDao
import com.sfary.namaa.data.db.entity.AccountEntity
import com.sfary.namaa.data.db.entity.ActivityEntity
import com.sfary.namaa.data.db.entity.AdhkarProgressEntity
import com.sfary.namaa.data.db.entity.DhikrCountEntity
import com.sfary.namaa.data.db.entity.DhikrCounterEntity
import com.sfary.namaa.data.db.entity.DhikrEntity
import com.sfary.namaa.data.db.entity.DhikrGoalEntity
import com.sfary.namaa.data.db.entity.SubscriptionEntity
import com.sfary.namaa.data.db.entity.MedicationEntity
import com.sfary.namaa.data.db.entity.MedicationDoseEntity
import com.sfary.namaa.data.db.entity.FamilyMemberEntity
import com.sfary.namaa.data.db.entity.OccasionEntity
import com.sfary.namaa.data.db.entity.GiftIdeaEntity
import com.sfary.namaa.data.db.entity.ShoppingListEntity
import com.sfary.namaa.data.db.entity.ShoppingItemEntity
import com.sfary.namaa.data.db.entity.ChoreEntity
import com.sfary.namaa.data.db.entity.ChoreLogEntity
import com.sfary.namaa.data.db.entity.SubscriptionRenewalEntity
import com.sfary.namaa.data.db.entity.AssetEntity
import com.sfary.namaa.data.db.entity.AttachmentEntity
import com.sfary.namaa.data.db.entity.BudgetEntity
import com.sfary.namaa.data.db.entity.CategoryEntity
import com.sfary.namaa.data.db.entity.DebtEntity
import com.sfary.namaa.data.db.entity.DebtPaymentEntity
import com.sfary.namaa.data.db.entity.DocumentEntity
import com.sfary.namaa.data.db.entity.EventEntity
import com.sfary.namaa.data.db.entity.FolderEntity
import com.sfary.namaa.data.db.entity.GoalEntity
import com.sfary.namaa.data.db.entity.HabitEntity
import com.sfary.namaa.data.db.entity.HabitLogEntity
import com.sfary.namaa.data.db.entity.LinkEntity
import com.sfary.namaa.data.db.entity.MaintenanceRecordEntity
import com.sfary.namaa.data.db.entity.MilestoneEntity
import com.sfary.namaa.data.db.entity.NoteEntity
import com.sfary.namaa.data.db.entity.NoteFtsEntity
import com.sfary.namaa.data.db.entity.NoteTagEntity
import com.sfary.namaa.data.db.entity.ProjectEntity
import com.sfary.namaa.data.db.entity.ProjectRiskEntity
import com.sfary.namaa.data.db.entity.ReminderEntity
import com.sfary.namaa.data.db.entity.ReviewEntity
import com.sfary.namaa.data.db.entity.ScheduledAlarmEntity
import com.sfary.namaa.data.db.entity.ScheduledTransactionEntity
import com.sfary.namaa.data.db.entity.SnoozeEntity
import com.sfary.namaa.data.db.entity.TagEntity
import com.sfary.namaa.data.db.entity.TaskEntity
import com.sfary.namaa.data.db.entity.TransactionEntity

@Database(
    version = NamaaDatabase.SCHEMA_VERSION,
    exportSchema = true,
    entities = [
        FolderEntity::class, NoteEntity::class, NoteFtsEntity::class, TagEntity::class, NoteTagEntity::class,
        AttachmentEntity::class, LinkEntity::class, ActivityEntity::class,
        AccountEntity::class, CategoryEntity::class, TransactionEntity::class, ScheduledTransactionEntity::class,
        BudgetEntity::class, DebtEntity::class, DebtPaymentEntity::class,
        GoalEntity::class, MilestoneEntity::class, TaskEntity::class, HabitEntity::class, HabitLogEntity::class,
        EventEntity::class, ReminderEntity::class, SnoozeEntity::class, ScheduledAlarmEntity::class,
        ProjectEntity::class, ProjectRiskEntity::class, DocumentEntity::class, AssetEntity::class,
        MaintenanceRecordEntity::class, ReviewEntity::class,
        // v3: adhkar
        DhikrEntity::class, DhikrCountEntity::class, DhikrGoalEntity::class, DhikrCounterEntity::class, AdhkarProgressEntity::class,
        // v4: subscriptions
        SubscriptionEntity::class, SubscriptionRenewalEntity::class,
        // v5: medications (reminders and home stock)
        MedicationEntity::class, MedicationDoseEntity::class,
        // v6: family and occasions
        FamilyMemberEntity::class, OccasionEntity::class, GiftIdeaEntity::class,
        // v7: home and shopping
        ShoppingListEntity::class, ShoppingItemEntity::class, ChoreEntity::class, ChoreLogEntity::class,
    ],
)
@TypeConverters(Converters::class)
abstract class NamaaDatabase : RoomDatabase() {
    abstract fun metaDao(): MetaDao
    abstract fun noteDao(): NoteDao
    abstract fun attachmentDao(): AttachmentDao
    abstract fun linkDao(): LinkDao
    abstract fun activityDao(): ActivityDao
    abstract fun financeDao(): FinanceDao
    abstract fun relationsDao(): RelationsDao
    abstract fun planningDao(): PlanningDao
    abstract fun linkSearchDao(): LinkSearchDao
    abstract fun calendarDao(): CalendarDao
    abstract fun vaultDao(): VaultDao
    abstract fun reportsDao(): ReportsDao
    abstract fun adhkarDao(): AdhkarDao
    abstract fun subscriptionDao(): SubscriptionDao
    abstract fun medicationDao(): MedicationDao
    abstract fun familyDao(): FamilyDao
    abstract fun householdDao(): HouseholdDao

    companion object {
        const val SCHEMA_VERSION = 7
        const val FILE_NAME = "namaa.db"

        /** All migrations, in order. Destructive fallback is never enabled. */
        val MIGRATIONS = com.sfary.namaa.data.db.migrations.ALL_MIGRATIONS

        fun build(context: Context, openHelperFactory: SupportSQLiteOpenHelper.Factory?, name: String? = FILE_NAME): NamaaDatabase {
            val builder = if (name == null) {
                Room.inMemoryDatabaseBuilder(context, NamaaDatabase::class.java)
            } else {
                Room.databaseBuilder(context, NamaaDatabase::class.java, name)
            }
            if (openHelperFactory != null) builder.openHelperFactory(openHelperFactory)
            return builder
                .addMigrations(*MIGRATIONS)
                .addCallback(SeedCallback)
                .setJournalMode(JournalMode.WRITE_AHEAD_LOGGING)
                .build()
        }
    }

    /** Seeds the default (localizable) categories and the built-in dhikrs when the database file is first created. */
    object SeedCallback : RoomDatabase.Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            DefaultData.categories.forEachIndexed { index, c ->
                db.execSQL(
                    "INSERT INTO categories (systemKey, name, kind, costType, iconKey, color, isArchived, sortOrder) VALUES (?, NULL, ?, ?, ?, NULL, 0, ?)",
                    arrayOf<Any?>(c.key, c.kind.name, c.costType?.name, c.iconKey, index),
                )
            }
            com.sfary.namaa.data.repo.AdhkarRepository.seedBuiltIns(db)
        }
    }
}
