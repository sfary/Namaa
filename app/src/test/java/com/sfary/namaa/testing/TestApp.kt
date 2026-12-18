package com.sfary.namaa.testing

import android.content.Context
import com.sfary.namaa.AppContainer
import com.sfary.namaa.NamaaApp
import com.sfary.namaa.data.db.NamaaDatabase
import com.sfary.namaa.security.SecretWrapper
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Software stand-in for the Android Keystore (not available on the JVM). */
class FakeSecretWrapper : SecretWrapper {
    private val keys = mutableMapOf<String, SecretKey>()
    override fun key(alias: String): SecretKey = keys.getOrPut(alias) { KeyGenerator.getInstance("AES").apply { init(256) }.generateKey() }
    override fun wrap(alias: String, plaintext: ByteArray): ByteArray {
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key(alias), GCMParameterSpec(128, iv)) }
        return iv + c.doFinal(plaintext)
    }
    override fun unwrap(alias: String, blob: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key(alias), GCMParameterSpec(128, blob, 0, 12)) }
        return c.doFinal(blob, 12, blob.size - 12)
    }
}

class TestAppContainer(context: Context) : AppContainer(context) {
    /**
     * The production DataStore is a process-wide singleton; Robolectric runs many tests (each with a
     * fresh app and sandbox) in one JVM, so each test container gets its own settings file.
     */
    override val settingsRepository: com.sfary.namaa.data.settings.SettingsRepository by lazy {
        com.sfary.namaa.data.settings.SettingsRepository(
            androidx.datastore.preferences.core.PreferenceDataStoreFactory.create(
                scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO + kotlinx.coroutines.SupervisorJob()),
            ) { java.io.File(context.filesDir, "settings-${System.nanoTime()}.preferences_pb") },
        )
    }
    override val secretWrapper: SecretWrapper = FakeSecretWrapper()
    override fun openDatabase(): NamaaDatabase = NamaaDatabase.build(context, openHelperFactory = null, name = NamaaDatabase.FILE_NAME)
    override val databaseExporter: com.sfary.namaa.backup.DatabaseExporter = com.sfary.namaa.backup.PlainExporter()
    /** Fast key derivation in JVM tests; production uses BackupContainer.DEFAULT_ITERATIONS. */
    override val backupManager by lazy { com.sfary.namaa.backup.BackupManager(context, this, databaseExporter, iterations = 10_000) }
}

/** Use with @Config(application = TestNamaaApp::class). */
class TestNamaaApp : NamaaApp() {
    override fun createContainer(): AppContainer = TestAppContainer(this)
    override val startReminders: Boolean = false
    val testContainer get() = container
}
