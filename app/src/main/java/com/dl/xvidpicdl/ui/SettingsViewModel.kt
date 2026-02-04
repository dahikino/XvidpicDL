package com.dl.xvidpicdl.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dl.xvidpicdl.data.SettingsDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsDataStore = SettingsDataStore(application)

    val cookiesFileUri: Flow<String?> = settingsDataStore.cookiesFileUri
    val cookiesFileName: Flow<String?> = settingsDataStore.cookiesFileName

    fun onCookiesFileSelected(uri: Uri) {
        val context = getApplication<Application>()

        // Take persistent permission to access the file across app restarts
        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (e: SecurityException) {
            android.util.Log.w("SettingsViewModel", "Could not persist URI permission: ${e.message}")
        }

        // Get the file name
        val fileName = getFileName(uri) ?: "cookies.txt"

        viewModelScope.launch {
            settingsDataStore.setCookiesFile(uri.toString(), fileName)
        }
    }

    fun clearCookiesFile() {
        viewModelScope.launch {
            settingsDataStore.clearCookiesFile()
        }
    }

    private fun getFileName(uri: Uri): String? {
        val context = getApplication<Application>()
        return context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex != -1) {
                    cursor.getString(nameIndex)
                } else {
                    null
                }
            } else {
                null
            }
        }
    }
}
