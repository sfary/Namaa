package com.sfary.namaa.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Wraps small secrets (such as the database passphrase) with a non-exportable Android Keystore key. */
interface SecretWrapper {
    fun wrap(alias: String, plaintext: ByteArray): ByteArray
    fun unwrap(alias: String, blob: ByteArray): ByteArray
    fun key(alias: String): SecretKey
}

class KeystoreCipher : SecretWrapper {
    private val keyStore: KeyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }

    @Synchronized
    override fun key(alias: String): SecretKey {
        (keyStore.getEntry(alias, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                // Not bound to user authentication: the app lock is enforced by Namaa itself, and binding
                // would make data unreadable after lock-screen changes on some devices.
                .build(),
        )
        return generator.generateKey()
    }

    /** Output: 12-byte IV followed by ciphertext+tag. */
    override fun wrap(alias: String, plaintext: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key(alias))
        val iv = cipher.iv
        require(iv.size == IV_SIZE)
        return iv + cipher.doFinal(plaintext)
    }

    override fun unwrap(alias: String, blob: ByteArray): ByteArray {
        require(blob.size > IV_SIZE) { "Wrapped secret too short" }
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(alias), GCMParameterSpec(128, blob, 0, IV_SIZE))
        return cipher.doFinal(blob, IV_SIZE, blob.size - IV_SIZE)
    }

    companion object {
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_SIZE = 12
        const val ALIAS_DB = "namaa_db_key_wrap"
        const val ALIAS_FILES = "namaa_attachment_key"
    }
}
