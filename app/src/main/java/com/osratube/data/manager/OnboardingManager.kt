package com.osratube.data.manager

import com.osratube.core.storage.KeyValueStore

class OnboardingManager(private val store: KeyValueStore) {

    companion object {
        private const val KEY_COMPLETED = "onboarding_completed"
    }

    fun isCompleted(): Boolean {
        return store.getBoolean(KEY_COMPLETED, false)
    }

    fun setCompleted(completed: Boolean) {
        store.putBoolean(KEY_COMPLETED, completed)
    }
}
