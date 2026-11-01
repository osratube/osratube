package com.osratube.core.storage

import java.io.File
import java.util.Properties

class PropertiesKeyValueStore(private val file: File) : KeyValueStore {

    private val properties = Properties().apply {
        if (file.exists()) {
            file.inputStream().use(::load)
        }
    }

    override fun getString(key: String, defaultValue: String?): String? =
        properties.getProperty(key, defaultValue)

    override fun putString(key: String, value: String?) {
        if (value == null) {
            properties.remove(key)
        } else {
            properties.setProperty(key, value)
        }
        save()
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
        properties.remove(key)
        save()
    }

    override fun contains(key: String): Boolean = properties.containsKey(key)

    private fun save() {
        file.parentFile?.mkdirs()
        file.outputStream().use { output ->
            properties.store(output, "OsraTube desktop settings")
        }
    }
}
