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

class SettingsDataStore(private val context: Context) {

    companion object {
        private val COOKIES_FILE_URI = stringPreferencesKey("cookies_file_uri")
        private val COOKIES_FILE_NAME = stringPreferencesKey("cookies_file_name")
    }

    val cookiesFileUri: Flow<String?> = context.dataStore.data.map { preferences ->
        preferences[COOKIES_FILE_URI]
    }

    val cookiesFileName: Flow<String?> = context.dataStore.data.map { preferences ->
        preferences[COOKIES_FILE_NAME]
    }

    suspend fun setCookiesFile(uri: String?, fileName: String?) {
        context.dataStore.edit { preferences ->
            if (uri != null && fileName != null) {
                preferences[COOKIES_FILE_URI] = uri
                preferences[COOKIES_FILE_NAME] = fileName
            } else {
                preferences.remove(COOKIES_FILE_URI)
                preferences.remove(COOKIES_FILE_NAME)
            }
        }
    }

    suspend fun clearCookiesFile() {
        context.dataStore.edit { preferences ->
            preferences.remove(COOKIES_FILE_URI)
            preferences.remove(COOKIES_FILE_NAME)
        }
    }
}
