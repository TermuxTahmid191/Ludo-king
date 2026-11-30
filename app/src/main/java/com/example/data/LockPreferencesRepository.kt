package com.example.data

import android.content.Context
import android.content.SharedPreferences

interface LockPreferencesRepository {
    fun getSavedKey(): String
    fun getSavedHours(): Int
    fun getExpiryMs(): Long
    fun saveConfig(key: String, hours: Int)
    fun saveExpiryMs(expiryMs: Long)
    fun clearExpiry()
}

class SharedPreferencesLockRepository(context: Context) : LockPreferencesRepository {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun getSavedKey(): String {
        return prefs.getString(KEY_SAVED_KEY, DEFAULT_KEY)?.takeIf { it.isNotBlank() }
            ?: DEFAULT_KEY
    }

    override fun getSavedHours(): Int {
        val hours = prefs.getInt(KEY_SAVED_HOURS, DEFAULT_HOURS)
        return if (hours > 0) hours else DEFAULT_HOURS
    }

    override fun getExpiryMs(): Long {
        return prefs.getLong(KEY_EXPIRY_MS, 0L)
    }

    override fun saveConfig(key: String, hours: Int) {
        prefs.edit()
            .putString(KEY_SAVED_KEY, key.trim())
            .putInt(KEY_SAVED_HOURS, if (hours > 0) hours else DEFAULT_HOURS)
            .apply()
    }

    override fun saveExpiryMs(expiryMs: Long) {
        prefs.edit()
            .putLong(KEY_EXPIRY_MS, expiryMs)
            .apply()
    }

    override fun clearExpiry() {
        prefs.edit()
            .remove(KEY_EXPIRY_MS)
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "keygate_lock_prefs"
        private const val KEY_SAVED_KEY = "saved_key"
        private const val KEY_SAVED_HOURS = "saved_hours"
        private const val KEY_EXPIRY_MS = "expiry_ms"
        const val DEFAULT_KEY = "1234"
        const val DEFAULT_HOURS = 24
    }
}
