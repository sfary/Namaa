package com.sfary.namaa.domain.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * PIN storage: PBKDF2-HMAC-SHA256 with a random 16-byte salt. Stored as
 * `pbkdf2-sha256$<iterations>$<salt b64>$<hash b64>`; the PIN itself is never stored.
 */
object PinHasher {
    const val DEFAULT_ITERATIONS = 120_000
    private const val PREFIX = "pbkdf2-sha256"

    fun isValidPin(pin: String) = pin.length in 4..8 && pin.all { it in '0'..'9' }

    fun hash(pin: String, iterations: Int = DEFAULT_ITERATIONS, random: SecureRandom = SecureRandom()): String {
        require(isValidPin(pin)) { "PIN must be 4-8 digits" }
        val salt = ByteArray(16).also(random::nextBytes)
        val b64 = Base64.getEncoder()
        return "$PREFIX$$iterations$${b64.encodeToString(salt)}$${b64.encodeToString(derive(pin, salt, iterations))}"
    }

    fun verify(pin: String, stored: String): Boolean {
        val parts = stored.split('$')
        if (parts.size != 4 || parts[0] != PREFIX) return false
        val iterations = parts[1].toIntOrNull() ?: return false
        val dec = Base64.getDecoder()
        val salt = runCatching { dec.decode(parts[2]) }.getOrNull() ?: return false
        val expected = runCatching { dec.decode(parts[3]) }.getOrNull() ?: return false
        return MessageDigest.isEqual(derive(pin, salt, iterations), expected) // constant time
    }

    private fun derive(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, 256)
        return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded } finally { spec.clearPassword() }
    }
}

/** Escalating delay after repeated wrong PINs: 5 failures → 30 s, then doubling, capped at 30 min. */
object LockoutPolicy {
    const val FREE_ATTEMPTS = 5
    fun delayMillis(failures: Int): Long {
        if (failures < FREE_ATTEMPTS) return 0
        val steps = (failures - FREE_ATTEMPTS).coerceAtMost(6)
        return (30_000L shl steps).coerceAtMost(30 * 60_000L)
    }
}
