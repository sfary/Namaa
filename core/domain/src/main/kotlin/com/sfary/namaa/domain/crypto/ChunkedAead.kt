package com.sfary.namaa.domain.crypto

import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Raised when encrypted data is corrupted, truncated, reordered or the key is wrong. */
class IntegrityException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * Streaming authenticated encryption (AES-256-GCM over fixed-size chunks), so files of any size
 * are processed in constant memory.
 *
 * Layout: noncePrefix(7) ‖ chunk₀ ‖ chunk₁ ‖ … ‖ chunkₙ (last)
 * Each chunk = GCM(key, nonce = noncePrefix ‖ counter(4, big-endian) ‖ lastFlag(1), aad) of up to
 * [CHUNK_SIZE] plaintext bytes, followed by its 16-byte tag. Every chunk except the last carries
 * exactly [CHUNK_SIZE] bytes of plaintext.
 *
 * - Bit flips → tag failure; reordering/duplication → counter in the nonce;
 * - Truncation at a chunk boundary → the new last chunk was sealed with lastFlag=0 → tag failure;
 * - Appended data after the real last chunk → rejected;
 * - Header tampering → bound through [aad].
 */
object ChunkedAead {
    const val CHUNK_SIZE = 64 * 1024
    const val TAG_BYTES = 16
    const val PREFIX_BYTES = 7
    private const val ENCRYPTED_CHUNK = CHUNK_SIZE + TAG_BYTES

    fun encrypt(input: InputStream, output: OutputStream, key: SecretKey, aad: ByteArray, random: SecureRandom = SecureRandom()) {
        val prefix = ByteArray(PREFIX_BYTES).also(random::nextBytes)
        output.write(prefix)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        var current = readFully(input, CHUNK_SIZE)
        var counter = 0
        while (true) {
            // Look ahead to know whether the current chunk is the last one.
            val next = if (current.size == CHUNK_SIZE) readFully(input, CHUNK_SIZE) else ByteArray(0)
            val last = current.size < CHUNK_SIZE || next.isEmpty()
            cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(TAG_BYTES * 8, nonce(prefix, counter, last)))
            cipher.updateAAD(aad)
            output.write(cipher.doFinal(current))
            if (last) break
            current = next
            counter = Math.addExact(counter, 1)
        }
        output.flush()
    }

    fun decrypt(input: InputStream, output: OutputStream, key: SecretKey, aad: ByteArray) {
        val prefix = readFully(input, PREFIX_BYTES)
        if (prefix.size != PREFIX_BYTES) throw IntegrityException("Encrypted data is truncated")
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        var current = readFully(input, ENCRYPTED_CHUNK)
        var counter = 0
        while (true) {
            if (current.size < TAG_BYTES) throw IntegrityException("Encrypted data is truncated")
            val next = if (current.size == ENCRYPTED_CHUNK) readFully(input, ENCRYPTED_CHUNK) else ByteArray(0)
            val last = next.isEmpty()
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_BYTES * 8, nonce(prefix, counter, last)))
            cipher.updateAAD(aad)
            val plain = try {
                cipher.doFinal(current)
            } catch (e: AEADBadTagException) {
                throw IntegrityException("Encrypted data failed authentication (corrupted, truncated or wrong key)", e)
            }
            if (!last && plain.size != CHUNK_SIZE) throw IntegrityException("Unexpected chunk size")
            output.write(plain)
            if (last) break
            current = next
            counter = Math.addExact(counter, 1)
        }
        output.flush()
    }

    fun encryptBytes(plain: ByteArray, key: SecretKey, aad: ByteArray): ByteArray =
        ByteArrayOutputStream().also { encrypt(plain.inputStream(), it, key, aad) }.toByteArray()

    fun decryptBytes(data: ByteArray, key: SecretKey, aad: ByteArray): ByteArray =
        ByteArrayOutputStream().also { decrypt(data.inputStream(), it, key, aad) }.toByteArray()

    private fun nonce(prefix: ByteArray, counter: Int, last: Boolean): ByteArray = ByteArray(12).also {
        System.arraycopy(prefix, 0, it, 0, PREFIX_BYTES)
        it[7] = (counter ushr 24).toByte(); it[8] = (counter ushr 16).toByte()
        it[9] = (counter ushr 8).toByte(); it[10] = counter.toByte()
        it[11] = if (last) 1 else 0
    }

    /** Reads up to [n] bytes, fewer only at end of stream. */
    fun readFully(input: InputStream, n: Int): ByteArray {
        val buf = ByteArray(n)
        var off = 0
        while (off < n) {
            val r = input.read(buf, off, n - off)
            if (r < 0) break
            off += r
        }
        return if (off == n) buf else buf.copyOf(off)
    }

    fun readExactly(input: InputStream, n: Int): ByteArray {
        val b = readFully(input, n)
        if (b.size != n) throw EOFException("Expected $n bytes, got ${b.size}")
        return b
    }
}

object Hashing {
    fun sha256Hex(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256").digest(bytes).toHex()

    fun sha256Hex(input: InputStream): String {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(64 * 1024)
        while (true) {
            val r = input.read(buf)
            if (r < 0) break
            md.update(buf, 0, r)
        }
        return md.digest().toHex()
    }

    fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}

/** An OutputStream that hashes everything written through it. */
class HashingOutputStream(private val out: OutputStream) : OutputStream() {
    private val md = MessageDigest.getInstance("SHA-256")
    var count = 0L
        private set
    override fun write(b: Int) { md.update(b.toByte()); out.write(b); count++ }
    override fun write(b: ByteArray, off: Int, len: Int) { md.update(b, off, len); out.write(b, off, len); count += len }
    override fun flush() = out.flush()
    override fun close() = out.close()
    fun hex(): String = with(Hashing) { md.digest().toHex() }
}
