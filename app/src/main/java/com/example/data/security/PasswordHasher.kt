package com.example.data.security

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Las contraseñas nunca se guardan tal cual: se guarda un hash SHA-256 con "sal" aleatoria
 * y varias rondas. Para verificar se recalcula el hash con la misma sal y se compara.
 */
object PasswordHasher {
    private const val ITERATIONS = 10_000

    fun newSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.toHex()
    }

    fun hash(password: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        var result = (salt + password).toByteArray(Charsets.UTF_8)
        repeat(ITERATIONS) {
            digest.reset()
            result = digest.digest(result)
        }
        return result.toHex()
    }

    fun verify(password: String, salt: String, expectedHash: String): Boolean =
        MessageDigest.isEqual(
            hash(password, salt).toByteArray(Charsets.UTF_8),
            expectedHash.toByteArray(Charsets.UTF_8)
        )

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
}
