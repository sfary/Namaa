package com.sfary.namaa.domain

import com.sfary.namaa.domain.backup.BackupContainer
import com.sfary.namaa.domain.backup.BackupException
import com.sfary.namaa.domain.backup.PasswordStrength
import com.sfary.namaa.domain.crypto.AeadInputStream
import com.sfary.namaa.domain.crypto.AeadOutputStream
import com.sfary.namaa.domain.crypto.ChunkedAead
import com.sfary.namaa.domain.crypto.IntegrityException
import com.sfary.namaa.domain.export.Csv
import com.sfary.namaa.domain.security.LockoutPolicy
import com.sfary.namaa.domain.security.PinHasher
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Random
import javax.crypto.KeyGenerator

class SecurityAndBackupTest {
    private fun data(n: Int) = ByteArray(n).also { Random(n.toLong()).nextBytes(it) }

    @Test fun pinHashingIsSaltedAndVerifiable() {
        val a = PinHasher.hash("1234", iterations = 1_000)
        val b = PinHasher.hash("1234", iterations = 1_000)
        assertNotEquals(a, b) // random salt
        assertFalse(a.contains("1234"))
        assertTrue(PinHasher.verify("1234", a))
        assertFalse(PinHasher.verify("1235", a))
        assertFalse(PinHasher.verify("1234", "garbage"))
        assertFalse(PinHasher.isValidPin("12a4")); assertFalse(PinHasher.isValidPin("123")); assertTrue(PinHasher.isValidPin("12345678"))
    }

    @Test fun lockoutEscalates() {
        assertEquals(0, LockoutPolicy.delayMillis(4))
        assertEquals(30_000, LockoutPolicy.delayMillis(5))
        assertEquals(60_000, LockoutPolicy.delayMillis(6))
        assertEquals(30 * 60_000L, LockoutPolicy.delayMillis(50))
    }

    @Test fun streamingAeadIsCompatibleWithChunkedFormat() {
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val c = ChunkedAead.CHUNK_SIZE
        for (n in listOf(0, 1, c - 1, c, c + 1, 2 * c, 3 * c + 5)) {
            val plain = data(n)
            val bos = ByteArrayOutputStream()
            AeadOutputStream(bos, key, byteArrayOf(1, 2)).use { out ->
                // write in odd-sized pieces to exercise buffering
                var i = 0
                while (i < plain.size) { val k = minOf(777, plain.size - i); out.write(plain, i, k); i += k }
            }
            assertArrayEquals("size $n", plain, ChunkedAead.decryptBytes(bos.toByteArray(), key, byteArrayOf(1, 2)))
            assertArrayEquals("size $n", plain, AeadInputStream.readAll(AeadInputStream(ByteArrayInputStream(ChunkedAead.encryptBytes(plain, key, byteArrayOf(1, 2))), key, byteArrayOf(1, 2))))
        }
    }

    @Test fun backupRoundTripAndHeader() {
        val payload = data(200_000)
        val file = BackupContainer.encryptBytes(payload, "correct horse".toCharArray())
        val (header, stream) = BackupContainer.open(ByteArrayInputStream(file), "correct horse".toCharArray())
        assertEquals(BackupContainer.FORMAT, header.format)
        assertArrayEquals(payload, AeadInputStream.readAll(stream))
        assertEquals(1, BackupContainer.readHeader(ByteArrayInputStream(file)).first.schemaVersion)
    }

    @Test fun backupRejectsWrongPasswordCorruptionTruncationAndForeignFiles() {
        val payload = data(150_000)
        val file = BackupContainer.encryptBytes(payload, "correct horse".toCharArray())
        assertThrows(BackupException.WrongPassword::class.java) { BackupContainer.open(ByteArrayInputStream(file), "wrong pass".toCharArray()) }
        // Flip one bit in the encrypted body → detected while reading
        val bodyFlip = file.copyOf().also { it[it.size - 100] = (it[it.size - 100].toInt() xor 4).toByte() }
        assertThrows(IntegrityException::class.java) { AeadInputStream.readAll(BackupContainer.open(ByteArrayInputStream(bodyFlip), "correct horse".toCharArray()).second) }
        // Truncate → detected
        val truncated = file.copyOf(file.size - 70_000)
        assertThrows(IntegrityException::class.java) { AeadInputStream.readAll(BackupContainer.open(ByteArrayInputStream(truncated), "correct horse".toCharArray()).second) }
        // Tamper with the header (schema version) → authentication fails
        val text = String(file, Charsets.ISO_8859_1)
        val tampered = text.replace("schemaVersion=1", "schemaVersion=2").toByteArray(Charsets.ISO_8859_1)
        assertThrows(IntegrityException::class.java) { AeadInputStream.readAll(BackupContainer.open(ByteArrayInputStream(tampered), "correct horse".toCharArray()).second) }
        // Not a backup
        assertThrows(BackupException.NotABackup::class.java) { BackupContainer.open(ByteArrayInputStream("PK\u0003\u0004hello".toByteArray()), "x".toCharArray()) }
        assertThrows(BackupException.NotABackup::class.java) { BackupContainer.open(ByteArrayInputStream(ByteArray(3)), "x".toCharArray()) }
        // Newer format
        val future = text.replace("format=1", "format=9").toByteArray(Charsets.ISO_8859_1)
        assertThrows(BackupException.UnsupportedVersion::class.java) { BackupContainer.open(ByteArrayInputStream(future), "correct horse".toCharArray()) }
    }

    @Test fun passwordStrength() {
        assertEquals(0, PasswordStrength.score("short"))
        assertEquals(1, PasswordStrength.score("abcdefgh"))
        assertEquals(4, PasswordStrength.score("Namaa-2026-backup!"))
    }

    @Test fun csvQuotingArabicAndFormulaInjection() {
        assertEquals("a,\"b,c\",\"say \"\"hi\"\"\"", Csv.row(listOf("a", "b,c", "say \"hi\"")))
        assertEquals("مصروف", Csv.field("مصروف"))
        assertEquals("\"'=SUM(A1)\"", Csv.field("=SUM(A1)"))
        assertEquals("-12.50", Csv.field("-12.50")) // numbers are not altered
        val doc = Csv.document(listOf("x", "y"), listOf(listOf("1", null)))
        assertTrue(doc.startsWith("\uFEFFx,y\r\n1,\r\n"))
    }
}
