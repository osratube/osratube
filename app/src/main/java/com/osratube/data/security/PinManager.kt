package com.osratube.data.security

import android.content.Context
import android.content.SharedPreferences
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

class PinManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("osratube_security", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_SALT = "pin_salt"
        private const val KEY_HASH = "pin_hash"
        private const val KEY_FAILED_ATTEMPTS = "failed_attempts"
        private const val KEY_LOCKOUT_UNTIL = "lockout_until"
        const val DEFAULT_PIN = "0000"
    }

    init {
        if (!isPinSet()) {
            setPin(DEFAULT_PIN)
        }
    }

    fun isPinSet(): Boolean {
        return prefs.contains(KEY_HASH) && prefs.contains(KEY_SALT)
    }

    fun setPin(pin: String) {
        val random = SecureRandom()
        val saltBytes = ByteArray(16)
        random.nextBytes(saltBytes)
        val saltBase64 = Base64.getEncoder().encodeToString(saltBytes)

        val hash = hashPin(pin, saltBase64)
        prefs.edit()
            .putString(KEY_SALT, saltBase64)
            .putString(KEY_HASH, hash)
            .putInt(KEY_FAILED_ATTEMPTS, 0)
            .putLong(KEY_LOCKOUT_UNTIL, 0)
            .apply()
    }

    fun verifyPin(pin: String): Boolean {
        val currentTime = System.currentTimeMillis()
        val lockoutUntil = prefs.getLong(KEY_LOCKOUT_UNTIL, 0)

        if (currentTime < lockoutUntil) {
            return false
        }

        val salt = prefs.getString(KEY_SALT, null) ?: return false
        val storedHash = prefs.getString(KEY_HASH, null) ?: return false

        val inputHash = hashPin(pin, salt)
        if (inputHash == storedHash) {
            prefs.edit().putInt(KEY_FAILED_ATTEMPTS, 0).apply()
            return true
        } else {
            val attempts = prefs.getInt(KEY_FAILED_ATTEMPTS, 0) + 1
            val editor = prefs.edit().putInt(KEY_FAILED_ATTEMPTS, attempts)
            if (attempts >= 5) {
                editor.putLong(KEY_LOCKOUT_UNTIL, currentTime + 30_000)
                editor.putInt(KEY_FAILED_ATTEMPTS, 0)
            }
            editor.apply()
            return false
        }
    }

    fun isLockedOut(): Boolean {
        return System.currentTimeMillis() < prefs.getLong(KEY_LOCKOUT_UNTIL, 0)
    }

    private fun hashPin(pin: String, saltBase64: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(Base64.getDecoder().decode(saltBase64))
        val digest = md.digest(pin.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(digest)
    }
}
