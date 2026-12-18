package com.cyzer.cyzernotes.data.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class KeyDerivationTest {

    @Test
    fun deriveKeyIsDeterministicForSameSecretAndSalt() {
        val salt = ByteArray(16) { it.toByte() }
        val first = KeyDerivation.deriveKey("1234".toCharArray(), salt)
        val second = KeyDerivation.deriveKey("1234".toCharArray(), salt)
        assertArrayEquals(first, second)
        assertEquals(32, first.size)
    }

    @Test
    fun deriveKeyChangesWithSaltAndSecret() {
        val saltA = ByteArray(16) { 1 }
        val saltB = ByteArray(16) { 2 }
        val base = KeyDerivation.deriveKey("1234".toCharArray(), saltA)
        val otherSalt = KeyDerivation.deriveKey("1234".toCharArray(), saltB)
        val otherSecret = KeyDerivation.deriveKey("5678".toCharArray(), saltA)
        assertFalse(base.contentEquals(otherSalt))
        assertFalse(base.contentEquals(otherSecret))
    }

    @Test
    fun generateSaltProducesRequestedLengthAndFreshValues() {
        val first = KeyDerivation.generateSalt()
        val second = KeyDerivation.generateSalt(12)
        assertEquals(16, first.size)
        assertEquals(12, second.size)
        assertFalse(first.contentEquals(KeyDerivation.generateSalt()))
    }

    @Test
    fun zeroOutClearsArrays() {
        val bytes = byteArrayOf(1, 2, 3)
        val chars = "1234".toCharArray()
        KeyDerivation.zeroOut(bytes)
        KeyDerivation.zeroOut(chars)
        assertArrayEquals(byteArrayOf(0, 0, 0), bytes)
        assertArrayEquals(charArrayOf('\u0000', '\u0000', '\u0000', '\u0000'), chars)
    }
}
