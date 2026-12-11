package com.imagevault.app.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinHasherTest {

    private val fastIterations = 1_000

    @Test
    fun acceptsFourToEightDigits() {
        assertTrue(PinHasher.isValidPin("1234"))
        assertTrue(PinHasher.isValidPin("12345678"))
        assertTrue(PinHasher.isValidPin("0000"))
    }

    @Test
    fun rejectsTooShortOrTooLong() {
        assertFalse(PinHasher.isValidPin(""))
        assertFalse(PinHasher.isValidPin("123"))
        assertFalse(PinHasher.isValidPin("123456789"))
    }

    @Test
    fun rejectsNonNumeric() {
        assertFalse(PinHasher.isValidPin("12a4"))
        assertFalse(PinHasher.isValidPin("12 34"))
        assertFalse(PinHasher.isValidPin("12-34"))
        assertFalse(PinHasher.isValidPin("١٢٣٤")) // non-ASCII digits are not accepted
    }

    @Test
    fun saltIsRandomAndCorrectLength() {
        val a = PinHasher.generateSalt()
        val b = PinHasher.generateSalt()
        assertEquals(PinHasher.SALT_BYTES, a.size)
        assertEquals(PinHasher.SALT_BYTES, b.size)
        assertFalse(a.contentEquals(b))
    }

    @Test
    fun matchesKnownPbkdf2HmacSha256Vector() {
        // Published PBKDF2-HMAC-SHA256 test vector: P="password", S="salt", c=1, dkLen=32.
        val expected = hex("120fb6cffcf8b32c43e7225256c4f837a86548c92ccc35480805987cb70be17b")
        assertArrayEquals(expected, PinHasher.hash("password", "salt".toByteArray(), 1))
    }

    @Test
    fun hashIsDeterministicForSameInputs() {
        val salt = PinHasher.generateSalt()
        val first = PinHasher.hash("4821", salt, fastIterations)
        val second = PinHasher.hash("4821", salt, fastIterations)
        assertEquals(PinHasher.HASH_BITS / 8, first.size)
        assertArrayEquals(first, second)
    }

    @Test
    fun differentSaltsGiveDifferentHashes() {
        val h1 = PinHasher.hash("4821", PinHasher.generateSalt(), fastIterations)
        val h2 = PinHasher.hash("4821", PinHasher.generateSalt(), fastIterations)
        assertFalse(h1.contentEquals(h2))
    }

    @Test
    fun hashDoesNotContainRawPin() {
        val hash = PinHasher.hash("4821", PinHasher.generateSalt(), fastIterations)
        assertNotEquals("4821", String(hash, Charsets.ISO_8859_1))
    }

    @Test
    fun verifyAcceptsCorrectAndRejectsWrongPin() {
        val salt = PinHasher.generateSalt()
        val stored = PinHasher.hash("4821", salt, fastIterations)
        assertTrue(PinHasher.verify("4821", salt, stored, fastIterations))
        assertFalse(PinHasher.verify("4822", salt, stored, fastIterations))
        assertFalse(PinHasher.verify("482", salt, stored, fastIterations))
    }

    @Test
    fun verifyFailsWhenIterationCountDiffers() {
        val salt = PinHasher.generateSalt()
        val stored = PinHasher.hash("4821", salt, fastIterations)
        assertFalse(PinHasher.verify("4821", salt, stored, fastIterations + 1))
    }

    private fun hex(s: String): ByteArray =
        ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }
}
