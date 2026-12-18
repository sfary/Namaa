package com.sfary.namaa.domain.crypto

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.security.SecureRandom
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Streaming writer for the [ChunkedAead] format: data written here is sealed chunk by chunk, so
 * producers (e.g. a ZipOutputStream) can stream gigabytes in constant memory. One full chunk is
 * held back until more data (or close) shows whether it is the last.
 */
class AeadOutputStream(private val out: OutputStream, private val key: SecretKey, private val aad: ByteArray, random: SecureRandom = SecureRandom()) : OutputStream() {
    private val prefix = ByteArray(ChunkedAead.PREFIX_BYTES).also(random::nextBytes)
    private val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    private var buffer = ByteArray(ChunkedAead.CHUNK_SIZE)
    private var filled = 0
    private var pendingFull: ByteArray? = null
    private var counter = 0
    private var closed = false

    init { out.write(prefix) }

    override fun write(b: Int) = write(byteArrayOf(b.toByte()), 0, 1)

    override fun write(b: ByteArray, off: Int, len: Int) {
        check(!closed) { "stream closed" }
        var o = off; var remaining = len
        while (remaining > 0) {
            if (filled == buffer.size) {
                pendingFull?.let { seal(it, last = false) }
                pendingFull = buffer
                buffer = ByteArray(ChunkedAead.CHUNK_SIZE)
                filled = 0
            }
            val n = minOf(remaining, buffer.size - filled)
            System.arraycopy(b, o, buffer, filled, n)
            filled += n; o += n; remaining -= n
        }
    }

    private fun seal(plain: ByteArray, last: Boolean) {
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(ChunkedAead.TAG_BYTES * 8, nonce(counter, last)))
        cipher.updateAAD(aad)
        out.write(cipher.doFinal(plain))
        counter = Math.addExact(counter, 1)
    }

    private fun nonce(c: Int, last: Boolean) = ByteArray(12).also {
        System.arraycopy(prefix, 0, it, 0, ChunkedAead.PREFIX_BYTES)
        it[7] = (c ushr 24).toByte(); it[8] = (c ushr 16).toByte(); it[9] = (c ushr 8).toByte(); it[10] = c.toByte()
        it[11] = if (last) 1 else 0
    }

    override fun flush() = out.flush()

    override fun close() {
        if (closed) return
        closed = true
        val pending = pendingFull
        if (filled == 0 && pending != null) seal(pending, last = true)
        else {
            pending?.let { seal(it, last = false) }
            seal(buffer.copyOf(filled), last = true)
        }
        out.flush()
        out.close()
    }
}

/** Streaming reader for the [ChunkedAead] format; throws [IntegrityException] on any tampering. */
class AeadInputStream(private val input: InputStream, private val key: SecretKey, private val aad: ByteArray) : InputStream() {
    private val prefix = ChunkedAead.readFully(input, ChunkedAead.PREFIX_BYTES).also { if (it.size != ChunkedAead.PREFIX_BYTES) throw IntegrityException("Encrypted data is truncated") }
    private val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    private val encSize = ChunkedAead.CHUNK_SIZE + ChunkedAead.TAG_BYTES
    private var nextEnc: ByteArray = ChunkedAead.readFully(input, encSize)
    private var plain = ByteArray(0)
    private var pos = 0
    private var counter = 0
    private var done = false

    private fun fill(): Boolean {
        while (pos >= plain.size) {
            if (done) return false
            val current = nextEnc
            if (current.size < ChunkedAead.TAG_BYTES) throw IntegrityException("Encrypted data is truncated")
            nextEnc = if (current.size == encSize) ChunkedAead.readFully(input, encSize) else ByteArray(0)
            val last = nextEnc.isEmpty()
            val nonce = ByteArray(12).also {
                System.arraycopy(prefix, 0, it, 0, ChunkedAead.PREFIX_BYTES)
                it[7] = (counter ushr 24).toByte(); it[8] = (counter ushr 16).toByte(); it[9] = (counter ushr 8).toByte(); it[10] = counter.toByte()
                it[11] = if (last) 1 else 0
            }
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(ChunkedAead.TAG_BYTES * 8, nonce))
            cipher.updateAAD(aad)
            plain = try { cipher.doFinal(current) } catch (e: AEADBadTagException) { throw IntegrityException("Encrypted data failed authentication", e) }
            if (!last && plain.size != ChunkedAead.CHUNK_SIZE) throw IntegrityException("Unexpected chunk size")
            pos = 0
            counter++
            done = last
        }
        return true
    }

    override fun read(): Int = if (fill()) plain[pos++].toInt() and 0xFF else -1

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        if (len == 0) return 0
        if (!fill()) return -1
        val n = minOf(len, plain.size - pos)
        System.arraycopy(plain, pos, b, off, n)
        pos += n
        return n
    }

    override fun close() = input.close()

    companion object {
        fun readAll(input: InputStream): ByteArray = ByteArrayOutputStream().also { input.copyTo(it) }.toByteArray()
    }
}
