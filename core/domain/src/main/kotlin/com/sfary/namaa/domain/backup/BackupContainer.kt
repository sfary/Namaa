package com.sfary.namaa.domain.backup

import com.sfary.namaa.domain.crypto.AeadInputStream
import com.sfary.namaa.domain.crypto.AeadOutputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import java.util.Properties
import javax.crypto.Mac
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

sealed class BackupException(message: String) : Exception(message) {
    class NotABackup : BackupException("This file is not a Namaa backup")
    class UnsupportedVersion(val version: Int) : BackupException("Backup format $version is newer than this app supports")
    class WrongPassword : BackupException("The password is not correct")
    class Corrupted(message: String) : BackupException(message)
}

/** Unencrypted header fields (no personal data): enough to show what a backup is before unlocking it. */
data class BackupHeader(val format: Int, val iterations: Int, val salt: ByteArray, val verifier: ByteArray, val createdAt: Long, val appVersion: String, val schemaVersion: Int)

/**
 * Namaa backup container (`.namaabak`):
 * ```
 * "NAMAABK1" | headerLength (int32 BE) | header (java.util.Properties, UTF-8) | AEAD stream
 * key = PBKDF2-HMAC-SHA256(password, salt, iterations, 512 bit) → encKey ‖ macKey
 * verifier = HMAC-SHA256(macKey, "NAMAA-BACKUP-VERIFY")   (wrong password ≠ corruption)
 * AEAD stream = ChunkedAead(encKey, aad = SHA-256(magic ‖ header))
 * ```
 */
object BackupContainer {
    const val FORMAT = 1
    const val DEFAULT_ITERATIONS = 210_000
    private val MAGIC = "NAMAABK1".toByteArray(StandardCharsets.US_ASCII)
    private val VERIFY = "NAMAA-BACKUP-VERIFY".toByteArray(StandardCharsets.US_ASCII)
    const val MIN_PASSWORD = 8

    private class Keys(val enc: ByteArray, val mac: ByteArray)

    private fun derive(password: CharArray, salt: ByteArray, iterations: Int): Keys {
        val spec = PBEKeySpec(password, salt, iterations, 512)
        try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            return Keys(bytes.copyOfRange(0, 32), bytes.copyOfRange(32, 64))
        } finally { spec.clearPassword() }
    }

    private fun hmac(key: ByteArray): ByteArray = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }.doFinal(VERIFY)

    private fun headerBytes(h: BackupHeader): ByteArray {
        val b64 = Base64.getEncoder()
        val p = sortedMapOf(
            "format" to h.format.toString(), "kdf" to "PBKDF2WithHmacSHA256", "iterations" to h.iterations.toString(),
            "salt" to b64.encodeToString(h.salt), "verifier" to b64.encodeToString(h.verifier), "createdAt" to h.createdAt.toString(),
            "appVersion" to h.appVersion, "schemaVersion" to h.schemaVersion.toString(), "cipher" to "AES-256-GCM-CHUNKED",
        )
        return p.entries.joinToString("\n") { "${it.key}=${it.value}" }.toByteArray(StandardCharsets.UTF_8)
    }

    private fun aad(header: ByteArray) = MessageDigest.getInstance("SHA-256").digest(MAGIC + header)

    /** Opens an encrypting stream: write the backup payload (a ZIP) into it and close it. */
    fun create(out: OutputStream, password: CharArray, createdAt: Long, appVersion: String, schemaVersion: Int,
               iterations: Int = DEFAULT_ITERATIONS, random: SecureRandom = SecureRandom()): OutputStream {
        val salt = ByteArray(16).also(random::nextBytes)
        val keys = derive(password, salt, iterations)
        val header = BackupHeader(FORMAT, iterations, salt, hmac(keys.mac), createdAt, appVersion, schemaVersion)
        val hb = headerBytes(header)
        val dout = DataOutputStream(out)
        dout.write(MAGIC); dout.writeInt(hb.size); dout.write(hb); dout.flush()
        return AeadOutputStream(out, SecretKeySpec(keys.enc, "AES"), aad(hb), random)
    }

    /** Reads only the header (no password needed). */
    fun readHeader(input: InputStream): Pair<BackupHeader, ByteArray> {
        val din = DataInputStream(input)
        val magic = ByteArray(MAGIC.size)
        try { din.readFully(magic) } catch (e: EOFException) { throw BackupException.NotABackup() }
        if (!magic.contentEquals(MAGIC)) throw BackupException.NotABackup()
        val len = try { din.readInt() } catch (e: EOFException) { throw BackupException.Corrupted("Header is truncated") }
        if (len <= 0 || len > 64 * 1024) throw BackupException.Corrupted("Header length is invalid")
        val hb = ByteArray(len)
        try { din.readFully(hb) } catch (e: EOFException) { throw BackupException.Corrupted("Header is truncated") }
        val p = Properties().apply { load(ByteArrayInputStream(hb).reader(StandardCharsets.UTF_8)) }
        val format = p.getProperty("format")?.toIntOrNull() ?: throw BackupException.Corrupted("Header is damaged")
        if (format > FORMAT) throw BackupException.UnsupportedVersion(format)
        val dec = Base64.getDecoder()
        return try {
            BackupHeader(format, p.getProperty("iterations").toInt(), dec.decode(p.getProperty("salt")), dec.decode(p.getProperty("verifier")),
                p.getProperty("createdAt").toLong(), p.getProperty("appVersion"), p.getProperty("schemaVersion").toInt()) to hb
        } catch (e: Exception) { throw BackupException.Corrupted("Header is damaged") }
    }

    /**
     * Verifies the password and returns a decrypting stream over the payload. The returned
     * stream throws IntegrityException while reading if the data was altered or truncated.
     */
    fun open(input: InputStream, password: CharArray): Pair<BackupHeader, InputStream> {
        val (header, hb) = readHeader(input)
        if (header.iterations < 10_000 || header.iterations > 10_000_000 || header.salt.size < 16) throw BackupException.Corrupted("Header is damaged")
        val keys = derive(password, header.salt, header.iterations)
        if (!MessageDigest.isEqual(hmac(keys.mac), header.verifier)) throw BackupException.WrongPassword()
        return header to AeadInputStream(input, SecretKeySpec(keys.enc, "AES"), aad(hb))
    }

    fun encryptBytes(payload: ByteArray, password: CharArray, iterations: Int = 10_000): ByteArray =
        ByteArrayOutputStream().also { bos -> create(bos, password, 0, "test", 1, iterations).use { it.write(payload) } }.toByteArray()
}

/** Password strength hint for backup passwords (0 = too short … 4 = strong). */
object PasswordStrength {
    fun score(p: String): Int {
        if (p.length < BackupContainer.MIN_PASSWORD) return 0
        var s = 1
        if (p.length >= 12) s++
        if (p.any { it.isDigit() } && p.any { it.isLetter() }) s++
        if (p.any { !it.isLetterOrDigit() } || (p.any { it.isUpperCase() } && p.any { it.isLowerCase() })) s++
        return s.coerceAtMost(4)
    }
}
