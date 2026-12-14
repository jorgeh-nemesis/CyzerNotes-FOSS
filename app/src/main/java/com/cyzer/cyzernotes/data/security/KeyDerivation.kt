package com.cyzer.cyzernotes.data.security

import java.security.SecureRandom
import java.util.Arrays
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object KeyDerivation {
    private const val ITERATIONS = 120_000
    private const val KEY_LENGTH = 256
    private val secureRandom = SecureRandom()

    fun deriveKey(secret: CharArray, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(secret, salt, ITERATIONS, KEY_LENGTH)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val key = factory.generateSecret(spec).encoded
        spec.clearPassword()
        return key
    }

    fun generateSalt(size: Int = 16): ByteArray {
        val salt = ByteArray(size)
        secureRandom.nextBytes(salt)
        return salt
    }

    fun zeroOut(array: ByteArray) {
        Arrays.fill(array, 0.toByte())
    }

    fun zeroOut(array: CharArray) {
        Arrays.fill(array, '\u0000')
    }
}
