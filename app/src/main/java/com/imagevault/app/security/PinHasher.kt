package com.imagevault.app.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * PIN rules and PBKDF2-HMAC-SHA256 hashing. Pure JVM code so it can be unit tested.
 *
 * The PIN is an app-level access gate only. It does NOT encrypt the stored images.
 */
object PinHasher {
    const val ALGORITHM = "PBKDF2WithHmacSHA256"
    const val MIN_PIN_LENGTH = 4
    const val MAX_PIN_LENGTH = 8
    const val SALT_BYTES = 16
    const val HASH_BITS = 256

    /** Default work factor. Revisit after measuring on the lowest-end supported device. */
    const val DEFAULT_ITERATIONS = 210_000

    private val secureRandom = SecureRandom()

    /** True for 4–8 characters, all ASCII digits 0-9. */
    fun isValidPin(pin: String): Boolean =
        pin.length in MIN_PIN_LENGTH..MAX_PIN_LENGTH && pin.all { it in '0'..'9' }

    fun generateSalt(): ByteArray = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }

    fun hash(pin: String, salt: ByteArray, iterations: Int = DEFAULT_ITERATIONS): ByteArray {
        require(iterations > 0) { "iterations must be positive" }
        val chars = pin.toCharArray()
        val spec = PBEKeySpec(chars, salt, iterations, HASH_BITS)
        try {
            return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
            chars.fill('\u0000')
        }
    }

    /** Constant-time comparison of the derived hash against the stored one. */
    fun verify(
        pin: String,
        salt: ByteArray,
        expectedHash: ByteArray,
        iterations: Int = DEFAULT_ITERATIONS
    ): Boolean = MessageDigest.isEqual(hash(pin, salt, iterations), expectedHash)
}
