package com.sfary.namaa.security

import java.io.File
import java.security.SecureRandom

/**
 * Provides the SQLCipher passphrase: 32 random bytes created on first use, stored only in
 * wrapped (Keystore-encrypted) form in the app's no-backup directory.
 */
class DatabaseKeyProvider(
    private val keyDir: File,
    private val wrapper: SecretWrapper,
    private val random: SecureRandom = SecureRandom(),
) {
    private val keyFile get() = File(keyDir, KEY_FILE)

    fun hasKey(): Boolean = keyFile.exists()

    @Synchronized
    fun passphrase(): ByteArray {
        val file = keyFile
        if (file.exists()) {
            return wrapper.unwrap(KeystoreCipher.ALIAS_DB, file.readBytes())
        }
        keyDir.mkdirs()
        val secret = ByteArray(32).also(random::nextBytes)
        val tmp = File(keyDir, "$KEY_FILE.tmp")
        tmp.writeBytes(wrapper.wrap(KeystoreCipher.ALIAS_DB, secret))
        check(tmp.renameTo(file)) { "Could not store database key" }
        return secret
    }

    /** Deletes the key (used only by "erase all data"); the database becomes unreadable. */
    fun destroy() {
        keyFile.delete()
    }

    companion object {
        const val KEY_FILE = "db.key"
    }
}
