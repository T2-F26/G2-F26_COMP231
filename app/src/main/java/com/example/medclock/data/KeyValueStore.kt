package com.example.medclock.data

import android.content.Context

/**
 * Minimal local-storage abstraction so repositories can be unit tested on the JVM
 * while the app persists to SharedPreferences.
 */
interface KeyValueStore {
    fun getString(key: String): String?
    fun putString(key: String, value: String)
}

/** Production store: data stays on the device and survives closing/reopening the app. */
class SharedPreferencesStore(
    context: Context,
    name: String = "medclock_store"
) : KeyValueStore {
    private val prefs = context.applicationContext
        .getSharedPreferences(name, Context.MODE_PRIVATE)

    override fun getString(key: String): String? = prefs.getString(key, null)

    override fun putString(key: String, value: String) {
        prefs.edit().putString(key, value).apply()
    }
}
