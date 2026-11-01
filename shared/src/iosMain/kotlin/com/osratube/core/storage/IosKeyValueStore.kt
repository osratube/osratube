package com.osratube.core.storage

import platform.Foundation.NSUserDefaults

class IosKeyValueStore(
    private val defaults: NSUserDefaults = NSUserDefaults.standardUserDefaults
) : KeyValueStore {

    override fun getString(key: String, defaultValue: String?): String? =
        defaults.stringForKey(key) ?: defaultValue

    override fun putString(key: String, value: String?) {
        if (value == null) {
            defaults.removeObjectForKey(key)
        } else {
            defaults.setObject(value, forKey = key)
        }
    }

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean =
        getString(key)?.toBooleanStrictOrNull() ?: defaultValue

    override fun putBoolean(key: String, value: Boolean) {
        putString(key, value.toString())
    }

    override fun getLong(key: String, defaultValue: Long): Long =
        getString(key)?.toLongOrNull() ?: defaultValue

    override fun putLong(key: String, value: Long) {
        putString(key, value.toString())
    }

    override fun getInt(key: String, defaultValue: Int): Int =
        getString(key)?.toIntOrNull() ?: defaultValue

    override fun putInt(key: String, value: Int) {
        putString(key, value.toString())
    }

    override fun remove(key: String) {
        defaults.removeObjectForKey(key)
    }

    override fun contains(key: String): Boolean =
        defaults.objectForKey(key) != null
}
