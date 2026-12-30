package com.sfary.namaa

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.attachments.AttachmentStore
import com.sfary.namaa.data.db.NamaaDatabase
import com.sfary.namaa.data.repo.AttachmentRepository
import com.sfary.namaa.data.repo.FinanceRepository
import com.sfary.namaa.reminders.BudgetAlerts
import kotlinx.coroutines.launch
import com.sfary.namaa.data.repo.LinkRepository
import com.sfary.namaa.data.repo.NotesRepository
import com.sfary.namaa.security.SecretWrapper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import com.sfary.namaa.data.settings.SettingsRepository
import com.sfary.namaa.security.DatabaseKeyProvider
import com.sfary.namaa.security.KeystoreCipher
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import java.io.File

val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/**
 * Hand-written dependency container. Everything is created lazily so that, for example, the
 * encrypted database is only opened when a screen first needs it.
 */
open class AppContainer(val context: Context) {
    val time = TimeProvider()

    open val settingsRepository: SettingsRepository by lazy { SettingsRepository(context.settingsDataStore) }

    /** Scope for work that must finish even when a screen closes (e.g. the final autosave). */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    protected open val secretWrapper: SecretWrapper by lazy { KeystoreCipher() }
    protected val keystore get() = secretWrapper
    val databaseKeyProvider by lazy { DatabaseKeyProvider(File(context.noBackupFilesDir, "keys"), keystore) }

    @Volatile private var db: NamaaDatabase? = null

    val database: NamaaDatabase
        get() = db ?: synchronized(this) { db ?: openDatabase().also { db = it } }

    /** Opens the SQLCipher-encrypted database. Overridden in JVM tests with an in-memory database. */
    protected open fun openDatabase(): NamaaDatabase {
        System.loadLibrary("sqlcipher")
        val factory = SupportOpenHelperFactory(databaseKeyProvider.passphrase())
        return NamaaDatabase.build(context, factory)
    }

    /** Closes the database (used before restoring a backup). The next access reopens it. */
    fun closeDatabase() = synchronized(this) {
        db?.close()
        db = null
    }

    private val dbProvider: () -> NamaaDatabase = { database }

    val attachmentStore by lazy { AttachmentStore(File(context.filesDir, "attachments"), secretWrapper) }
    val attachmentRepository by lazy { AttachmentRepository(context, dbProvider, attachmentStore, time) }
    val linkRepository by lazy { LinkRepository(dbProvider, time) }
    val notesRepository by lazy { NotesRepository(dbProvider, attachmentRepository, linkRepository, time) }
    val financeRepository: FinanceRepository by lazy { FinanceRepository(dbProvider, attachmentRepository, linkRepository, time, onChanged = ::onDataChanged) }
    val planningRepository by lazy { com.sfary.namaa.data.repo.PlanningRepository(dbProvider, linkRepository, attachmentRepository, time, onChanged = ::onDataChanged) }
    val calendarRepository by lazy { com.sfary.namaa.data.repo.CalendarRepository(dbProvider, linkRepository, time, onChanged = ::onDataChanged) }
    val vaultRepository by lazy { com.sfary.namaa.data.repo.VaultRepository(dbProvider, financeRepository, attachmentRepository, linkRepository, time, onChanged = ::onDataChanged) }
    val reportsRepository by lazy { com.sfary.namaa.data.repo.ReportsRepository(dbProvider, time) }
    val adhkarRepository by lazy { com.sfary.namaa.data.repo.AdhkarRepository(dbProvider, time, onChanged = ::onDataChanged) }
    val householdRepository by lazy { com.sfary.namaa.data.repo.HouseholdRepository(dbProvider, financeRepository, time, onChanged = ::onDataChanged) }
    val familyRepository by lazy { com.sfary.namaa.data.repo.FamilyRepository(dbProvider, linkRepository, time, onChanged = ::onDataChanged) }
    val medicationRepository by lazy { com.sfary.namaa.data.repo.MedicationRepository(dbProvider, time, onChanged = ::onDataChanged) }
    val subscriptionRepository by lazy { com.sfary.namaa.data.repo.SubscriptionRepository(dbProvider, financeRepository, time, onChanged = ::onDataChanged) }
    protected open val databaseExporter: com.sfary.namaa.backup.DatabaseExporter by lazy { com.sfary.namaa.backup.SqlCipherExporter { databaseKeyProvider.passphrase() } }
    open val backupManager by lazy { com.sfary.namaa.backup.BackupManager(context, this, databaseExporter) }
    val exporter by lazy { com.sfary.namaa.backup.DataExporter(context, dbProvider) }
    val appLock by lazy { com.sfary.namaa.security.AppLock(settingsRepository, time) }
    val alarmScheduler by lazy { com.sfary.namaa.reminders.AlarmScheduler(context, dbProvider) }
    val reminderSync by lazy {
        com.sfary.namaa.reminders.ReminderSync(com.sfary.namaa.reminders.ReminderPlanner(context, dbProvider), alarmScheduler, settingsRepository, time, appScope)
    }
    val budgetAlerts by lazy { BudgetAlerts(context, financeRepository, settingsRepository) }

    fun relationOptions() = com.sfary.namaa.data.db.dao.RelationOptions(database.relationsDao())

    /** Called after writes that can affect alerts and reminders. */
    open fun onDataChanged() {
        reminderSync.request()
        appScope.launch { runCatching { budgetAlerts.check(time.today()) } }
    }

    fun databaseFile(): File = context.getDatabasePath(NamaaDatabase.FILE_NAME)
}
