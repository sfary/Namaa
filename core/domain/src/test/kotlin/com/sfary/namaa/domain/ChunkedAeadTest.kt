package com.sfary.namaa.domain

import com.sfary.namaa.domain.crypto.ChunkedAead
import com.sfary.namaa.domain.crypto.Hashing
import com.sfary.namaa.domain.crypto.IntegrityException
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.util.Random
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

class ChunkedAeadTest {
    private val key: SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    private val aad = "header".toByteArray()
    private fun data(n: Int) = ByteArray(n).also { Random(n.toLong()).nextBytes(it) }

    @Test fun roundTripsAllSizesIncludingChunkBoundaries() {
        val c = ChunkedAead.CHUNK_SIZE
        for (n in listOf(0, 1, 100, c - 1, c, c + 1, 2 * c, 3 * c + 17)) {
            val plain = data(n)
            val enc = ChunkedAead.encryptBytes(plain, key, aad)
            val expectedChunks = if (n == 0) 1 else (n + c - 1) / c
            assertEquals("size $n", 7 + n + 16 * expectedChunks, enc.size)
            assertArrayEquals("size $n", plain, ChunkedAead.decryptBytes(enc, key, aad))
        }
    }

    @Test fun ciphertextDiffersFromPlaintextAndBetweenRuns() {
        val plain = "secret note about money".repeat(10).toByteArray()
        val a = ChunkedAead.encryptBytes(plain, key, aad)
        val b = ChunkedAead.encryptBytes(plain, key, aad)
        assertNotEquals(Hashing.sha256Hex(a), Hashing.sha256Hex(b))
        assertEquals(-1, String(a, Charsets.ISO_8859_1).indexOf("secret"))
    }

    @Test fun detectsBitFlipAnywhere() {
        val enc = ChunkedAead.encryptBytes(data(150_000), key, aad)
        for (pos in listOf(0, 7, 1000, 65_543 + 7, enc.size - 1)) {
            val bad = enc.copyOf().also { it[pos] = (it[pos].toInt() xor 0x01).toByte() }
            assertThrows("flip at $pos", IntegrityException::class.java) { ChunkedAead.decryptBytes(bad, key, aad) }
        }
    }

    @Test fun detectsTruncationAtChunkBoundaryAndMidChunk() {
        val c = ChunkedAead.CHUNK_SIZE
        val enc = ChunkedAead.encryptBytes(data(3 * c), key, aad)
        val atBoundary = enc.copyOf(7 + 2 * (c + 16))
        assertThrows(IntegrityException::class.java) { ChunkedAead.decryptBytes(atBoundary, key, aad) }
        assertThrows(IntegrityException::class.java) { ChunkedAead.decryptBytes(enc.copyOf(enc.size - 5), key, aad) }
        assertThrows(IntegrityException::class.java) { ChunkedAead.decryptBytes(enc.copyOf(3), key, aad) }
    }

    @Test fun detectsReorderedChunksAndAppendedData() {
        val c = ChunkedAead.CHUNK_SIZE
        val enc = ChunkedAead.encryptBytes(data(3 * c), key, aad)
        val e = c + 16
        val swapped = enc.copyOf().also {
            System.arraycopy(enc, 7 + e, it, 7, e); System.arraycopy(enc, 7, it, 7 + e, e)
        }
        assertThrows(IntegrityException::class.java) { ChunkedAead.decryptBytes(swapped, key, aad) }
        assertThrows(IntegrityException::class.java) { ChunkedAead.decryptBytes(enc + ByteArray(20), key, aad) }
    }

    @Test fun rejectsWrongKeyAndWrongAad() {
        val enc = ChunkedAead.encryptBytes(data(500), key, aad)
        val other = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        assertThrows(IntegrityException::class.java) { ChunkedAead.decryptBytes(enc, other, aad) }
        assertThrows(IntegrityException::class.java) { ChunkedAead.decryptBytes(enc, key, "other".toByteArray()) }
    }

    @Test fun sha256KnownVector() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", Hashing.sha256Hex("abc".toByteArray()))
    }
}
