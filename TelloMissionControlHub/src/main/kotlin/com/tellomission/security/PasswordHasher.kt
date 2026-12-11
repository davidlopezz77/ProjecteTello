package com.tellomission.security

import java.security.MessageDigest
import java.security.SecureRandom

object PasswordHasher {

    private val secureRandom = SecureRandom()

    fun generateSalt(): ByteArray {
        val salt = ByteArray(16)
        secureRandom.nextBytes(salt)
        return salt
    }

    fun hashPassword(password: String, salt: ByteArray): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")

        digest.update(salt)

        return digest.digest(password.toByteArray(Charsets.UTF_8))
    }

    fun verifyPassword(
        password: String,
        salt: ByteArray,
        expectedHash: ByteArray
    ): Boolean {
        val calculatedHash = hashPassword(password, salt)

        return MessageDigest.isEqual(calculatedHash, expectedHash)
    }
}