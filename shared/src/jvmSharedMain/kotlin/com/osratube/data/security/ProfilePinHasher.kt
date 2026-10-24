package com.osratube.data.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

object ProfilePinHasher {

    fun generateSalt(): String {
        val random = SecureRandom()
        val saltBytes = ByteArray(16)
        random.nextBytes(saltBytes)
        return Base64.getEncoder().encodeToString(saltBytes)
    }

    fun hash(pin: String, saltBase64: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(Base64.getDecoder().decode(saltBase64))
        val digest = md.digest(pin.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(digest)
    }

    fun verify(pin: String, saltBase64: String?, hashBase64: String?): Boolean {
        if (saltBase64.isNullOrBlank() || hashBase64.isNullOrBlank()) return false
        return hash(pin, saltBase64) == hashBase64
    }
}
