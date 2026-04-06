package com.dl.xvidpicdl.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

enum class CookiePlatform(val label: String, val icon: String) {
    YOUTUBE("YouTube", "▶"),
    TWITTER("X / Twitter", "𝕏"),
    FACEBOOK("Facebook", "📘"),
    INSTAGRAM("Instagram", "📷"),
    TIKTOK("TikTok", "🎵");

    val uriKey get() = stringPreferencesKey("cookies_${name.lowercase()}_uri")
    val nameKey get() = stringPreferencesKey("cookies_${name.lowercase()}_name")
}

class SettingsDataStore(private val context: Context) {

    companion object {
        // Legacy keys for migration
        private val LEGACY_COOKIES_FILE_URI = stringPreferencesKey("cookies_file_uri")
        private val LEGACY_COOKIES_FILE_NAME = stringPreferencesKey("cookies_file_name")
    }

    fun cookiesFileUri(platform: CookiePlatform): Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[platform.uriKey] ?: if (platform == CookiePlatform.YOUTUBE) prefs[LEGACY_COOKIES_FILE_URI] else null
    }

    fun cookiesFileName(platform: CookiePlatform): Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[platform.nameKey] ?: if (platform == CookiePlatform.YOUTUBE) prefs[LEGACY_COOKIES_FILE_NAME] else null
    }

    // Convenience: kept for MainViewModel to get the right cookies per detected platform
    val cookiesFileUri: Flow<String?> = cookiesFileUri(CookiePlatform.YOUTUBE)
    val cookiesFileName: Flow<String?> = cookiesFileName(CookiePlatform.YOUTUBE)

    suspend fun setCookiesFile(platform: CookiePlatform, uri: String?, fileName: String?) {
        context.dataStore.edit { preferences ->
            if (uri != null && fileName != null) {
                preferences[platform.uriKey] = uri
                preferences[platform.nameKey] = fileName
            } else {
                preferences.remove(platform.uriKey)
                preferences.remove(platform.nameKey)
            }
        }
    }

    suspend fun clearCookiesFile(platform: CookiePlatform) {
        context.dataStore.edit { preferences ->
            preferences.remove(platform.uriKey)
            preferences.remove(platform.nameKey)
        }
    }

    // Legacy compat
    suspend fun setCookiesFile(uri: String?, fileName: String?) {
        setCookiesFile(CookiePlatform.YOUTUBE, uri, fileName)
    }

    suspend fun clearCookiesFile() {
        clearCookiesFile(CookiePlatform.YOUTUBE)
    }
}
