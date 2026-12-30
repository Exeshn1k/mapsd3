package com.sputnik.maps

import android.content.Context

/**
 * Tiny persistence boundary. Android uses SharedPreferences; previews and unit tests use the
 * in-memory implementation, and a future iOS port can back the same interface with UserDefaults.
 */
interface PreferencesStore {
    fun getString(key: String, defaultValue: String): String
    fun getBoolean(key: String, defaultValue: Boolean): Boolean
    fun getInt(key: String, defaultValue: Int): Int
    fun getStringSet(key: String, defaultValue: Set<String>): Set<String>
    fun putString(key: String, value: String)
    fun putBoolean(key: String, value: Boolean)
    fun putInt(key: String, value: Int)
    fun putStringSet(key: String, value: Set<String>)
}

class SharedPreferencesStore(context: Context) : PreferencesStore {
    private val prefs = context.getSharedPreferences("sputnik_prefs", Context.MODE_PRIVATE)

    override fun getString(key: String, defaultValue: String): String =
        prefs.getString(key, defaultValue) ?: defaultValue

    override fun getBoolean(key: String, defaultValue: Boolean): Boolean =
        prefs.getBoolean(key, defaultValue)

    override fun getInt(key: String, defaultValue: Int): Int = prefs.getInt(key, defaultValue)

    override fun getStringSet(key: String, defaultValue: Set<String>): Set<String> =
        prefs.getStringSet(key, defaultValue) ?: defaultValue

    override fun putString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }

    override fun putBoolean(key: String, value: Boolean) {
        prefs.edit().putBoolean(key, value).apply()
    }

    override fun putInt(key: String, value: Int) {
        prefs.edit().putInt(key, value).apply()
    }

    override fun putStringSet(key: String, value: Set<String>) {
        prefs.edit().putStringSet(key, value).apply()
    }
}

class InMemoryPreferencesStore : PreferencesStore {
    private val strings = mutableMapOf<String, String>()
    private val booleans = mutableMapOf<String, Boolean>()
    private val ints = mutableMapOf<String, Int>()
    private val sets = mutableMapOf<String, Set<String>>()

    override fun getString(key: String, defaultValue: String): String = strings[key] ?: defaultValue
    override fun getBoolean(key: String, defaultValue: Boolean): Boolean = booleans[key] ?: defaultValue
    override fun getInt(key: String, defaultValue: Int): Int = ints[key] ?: defaultValue
    override fun getStringSet(key: String, defaultValue: Set<String>): Set<String> = sets[key] ?: defaultValue
    override fun putString(key: String, value: String) { strings[key] = value }
    override fun putBoolean(key: String, value: Boolean) { booleans[key] = value }
    override fun putInt(key: String, value: Int) { ints[key] = value }
    override fun putStringSet(key: String, value: Set<String>) { sets[key] = value }
}
