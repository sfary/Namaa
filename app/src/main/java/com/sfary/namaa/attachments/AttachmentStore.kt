package com.sfary.namaa.attachments

import com.sfary.namaa.domain.crypto.ChunkedAead
import com.sfary.namaa.domain.crypto.HashingOutputStream
import com.sfary.namaa.security.KeystoreCipher
import com.sfary.namaa.security.SecretWrapper
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.File
import java.io.FilterInputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.spec.SecretKeySpec

/**
 * Encrypted file store for attachments (envelope encryption):
 * each file has its own random AES-256 data key, wrapped by a non-exportable Keystore key.
 *
 * File layout: "NMAF" ‖ version(1) ‖ wrappedKeyLength(2) ‖ wrappedKey ‖ ChunkedAead stream (AAD = header).
 */
class AttachmentStore(private val dir: File, private val wrapper: SecretWrapper, private val random: SecureRandom = SecureRandom()) {

    data class Stored(val storedName: String, val sizeBytes: Long, val sha256: String)

    init { dir.mkdirs() }

    fun file(storedName: String): File {
        require(storedName.matches(Regex("[A-Za-z0-9-]+\\.bin"))) { "Bad stored name" }
        return File(dir, storedName)
    }

    /** Encrypts [input] into a new file. The plaintext SHA-256 and size are returned for integrity checks. */
    fun write(input: InputStream): Stored = writeAs(UUID.randomUUID().toString() + ".bin", input)

    /** Encrypts [input] under a given stored name (used when restoring a backup). */
    fun writeAs(name: String, input: InputStream): Stored {
        val target = file(name)
        val tmp = File(dir, "$name.tmp")
        val dataKey = ByteArray(32).also(random::nextBytes)
        val hashing = HashingInputStream(input)
        try {
            tmp.outputStream().buffered().use { out ->
                val header = header(wrapper.wrap(KeystoreCipher.ALIAS_FILES, dataKey))
                out.write(header)
                ChunkedAead.encrypt(hashing, out, SecretKeySpec(dataKey, "AES"), header, random)
            }
            check(tmp.renameTo(target)) { "Could not store attachment" }
        } finally {
            dataKey.fill(0)
            tmp.delete()
        }
        return Stored(name, hashing.count, hashing.hex())
    }

    /** Decrypts a stored file into [out]; throws IntegrityException if it was tampered with. */
    fun read(storedName: String, out: OutputStream) {
        file(storedName).inputStream().buffered().use { input ->
            val din = DataInputStream(input)
            val magic = ByteArray(4).also { din.readFully(it) }
            require(magic.contentEquals(MAGIC)) { "Not a Namaa attachment" }
            val version = din.readUnsignedByte()
            require(version == VERSION) { "Unsupported attachment version $version" }
            val len = din.readUnsignedShort()
            val wrapped = ByteArray(len).also { din.readFully(it) }
            val dataKey = wrapper.unwrap(KeystoreCipher.ALIAS_FILES, wrapped)
            try {
                ChunkedAead.decrypt(din, out, SecretKeySpec(dataKey, "AES"), header(wrapped))
            } finally {
                dataKey.fill(0)
            }
        }
    }

    fun readBytes(storedName: String): ByteArray = ByteArrayOutputStream().also { read(storedName, it) }.toByteArray()

    /** Decrypts to [target] and verifies the plaintext hash. */
    fun decryptTo(storedName: String, target: File, expectedSha256: String?) {
        target.parentFile?.mkdirs()
        val hashing = target.outputStream().buffered().let { HashingOutputStream(it) }
        hashing.use { read(storedName, it) }
        if (expectedSha256 != null && hashing.hex() != expectedSha256) {
            target.delete()
            throw com.sfary.namaa.domain.crypto.IntegrityException("Attachment content does not match its checksum")
        }
    }

    fun delete(storedName: String) { file(storedName).delete() }

    fun storedNames(): List<String> = dir.listFiles { f -> f.name.endsWith(".bin") }?.map { it.name }.orEmpty()

    fun bytesOnDisk(): Long = dir.listFiles()?.sumOf { it.length() } ?: 0L

    private fun header(wrapped: ByteArray): ByteArray =
        MAGIC + byteArrayOf(VERSION.toByte(), (wrapped.size ushr 8).toByte(), wrapped.size.toByte()) + wrapped

    companion object {
        val MAGIC = "NMAF".toByteArray(Charsets.US_ASCII)
        const val VERSION = 1
    }
}

class HashingInputStream(input: InputStream) : FilterInputStream(input) {
    private val md = MessageDigest.getInstance("SHA-256")
    var count = 0L
        private set

    override fun read(): Int = super.read().also { if (it >= 0) { md.update(it.toByte()); count++ } }
    override fun read(b: ByteArray, off: Int, len: Int): Int =
        super.read(b, off, len).also { if (it > 0) { md.update(b, off, it); count += it } }

    fun hex(): String = md.digest().joinToString("") { "%02x".format(it) }
}
