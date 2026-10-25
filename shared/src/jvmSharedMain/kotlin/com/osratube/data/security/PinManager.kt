package com.osratube.data.security

import com.osratube.core.storage.KeyValueStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

class PinManager(
    private val store: KeyValueStore,
    createDefaultPin: Boolean = true
) {

    companion object {
        private const val KEY_SALT = "pin_salt"
        private const val KEY_HASH = "pin_hash"
        private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
        private const val KEY_LOCKOUT_UNTIL = "lockout_until"
        const val DEFAULT_PIN = "0000"
    }

    fun isPinSet(): Boolean {
        return store.contains(KEY_HASH) && store.contains(KEY_SALT)
    }

    init {
        if (createDefaultPin && !isPinSet()) {
            setPin(DEFAULT_PIN)
        }
    }

    fun isDefaultPin(): Boolean {
        val salt = store.getString(KEY_SALT) ?: return false
        val storedHash = store.getString(KEY_HASH) ?: return false
        return hashPin(DEFAULT_PIN, salt) == storedHash
    }

    fun setPin(pin: String) {
        val random = SecureRandom()
        val saltBytes = ByteArray(16)
        random.nextBytes(saltBytes)
        val saltBase64 = Base64.getEncoder().encodeToString(saltBytes)

        val hash = hashPin(pin, saltBase64)
        store.putString(KEY_SALT, saltBase64)
        store.putString(KEY_HASH, hash)
        store.putInt(KEY_FAILED_ATTEMPTS, 0)
        store.putLong(KEY_LOCKOUT_UNTIL, 0)
    }

    fun verifyPin(pin: String): Boolean {
        val currentTime = System.currentTimeMillis()
        val lockoutUntil = store.getLong(KEY_LOCKOUT_UNTIL, 0)

        if (currentTime < lockoutUntil) {
            return false
        }

        val salt = store.getString(KEY_SALT) ?: return false
        val storedHash = store.getString(KEY_HASH) ?: return false

        val inputHash = hashPin(pin, salt)
        if (inputHash == storedHash) {
            store.putInt(KEY_FAILED_ATTEMPTS, 0)
            return true
        } else {
            val attempts = store.getInt(KEY_FAILED_ATTEMPTS, 0) + 1
            store.putInt(KEY_FAILED_ATTEMPTS, attempts)
            if (attempts >= 5) {
                store.putLong(KEY_LOCKOUT_UNTIL, currentTime + 30_000)
                store.putInt(KEY_FAILED_ATTEMPTS, 0)
            }
            return false
        }
    }

    fun isLockedOut(): Boolean {
        return System.currentTimeMillis() < store.getLong(KEY_LOCKOUT_UNTIL, 0)
    }

    private fun hashPin(pin: String, saltBase64: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(Base64.getDecoder().decode(saltBase64))
        val digest = md.digest(pin.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(digest)
    }
}
