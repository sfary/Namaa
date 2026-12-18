package com.sfary.namaa

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import com.sfary.namaa.core.TimeProvider
import com.sfary.namaa.data.db.NamaaDatabase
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

    protected val keystore by lazy { KeystoreCipher() }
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

    fun databaseFile(): File = context.getDatabasePath(NamaaDatabase.FILE_NAME)
}
