package com.osratube.data.manager

import android.content.Context
import android.content.SharedPreferences

class OnboardingManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("osratube_onboarding", Context.MODE_PRIVATE)

    companion object {
        private const val KEY_COMPLETED = "onboarding_completed"
    }

    fun isCompleted(): Boolean {
        return prefs.getBoolean(KEY_COMPLETED, false)
    }

    fun setCompleted(completed: Boolean) {
        prefs.edit().putBoolean(KEY_COMPLETED, completed).apply()
    }
}
