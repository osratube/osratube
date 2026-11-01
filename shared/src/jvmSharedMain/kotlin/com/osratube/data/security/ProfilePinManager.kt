package com.osratube.data.security

import com.osratube.core.storage.KeyValueStore
import com.osratube.data.entity.ChildProfile

class ProfilePinManager(private val store: KeyValueStore) {

    companion object {
        private const val MAX_ATTEMPTS = 5
        private const val LOCKOUT_MS = 30_000L
        private const val KEY_ATTEMPTS = "profile_pin_attempts_"
        private const val KEY_LOCKOUT = "profile_pin_lockout_"
    }

    fun isLockedOut(profileId: String): Boolean {
        return System.currentTimeMillis() < store.getLong(KEY_LOCKOUT + profileId, 0L)
    }

    fun verify(profile: ChildProfile, pin: String): Boolean {
        val now = System.currentTimeMillis()
        val lockoutUntil = store.getLong(KEY_LOCKOUT + profile.id, 0L)
        if (now < lockoutUntil) {
            return false
        }

        if (ProfilePinHasher.verify(pin, profile.pinSalt, profile.pinHash)) {
            store.putInt(KEY_ATTEMPTS + profile.id, 0)
            store.putLong(KEY_LOCKOUT + profile.id, 0L)
            return true
        }

        val attempts = store.getInt(KEY_ATTEMPTS + profile.id, 0) + 1
        if (attempts >= MAX_ATTEMPTS) {
            store.putLong(KEY_LOCKOUT + profile.id, now + LOCKOUT_MS)
            store.putInt(KEY_ATTEMPTS + profile.id, 0)
        } else {
            store.putInt(KEY_ATTEMPTS + profile.id, attempts)
        }
        return false
    }
}
