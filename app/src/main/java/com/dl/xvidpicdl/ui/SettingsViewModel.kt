package com.dl.xvidpicdl.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dl.xvidpicdl.data.CookiePlatform
import com.dl.xvidpicdl.data.SettingsDataStore
import com.dl.xvidpicdl.util.YoutubeDLInitializer
import com.yausername.youtubedl_android.YoutubeDL
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class YtDlpUiState(
    val version: String? = null,
    val isUpdating: Boolean = false,
    val statusMessage: String? = null
)

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsDataStore = SettingsDataStore(application)

    private val _ytDlpState = MutableStateFlow(YtDlpUiState())
    val ytDlpState: StateFlow<YtDlpUiState> = _ytDlpState.asStateFlow()

    init {
        refreshYtDlpVersion()
    }

    fun cookiesFileName(platform: CookiePlatform): Flow<String?> =
        settingsDataStore.cookiesFileName(platform)

    fun onCookiesFileSelected(platform: CookiePlatform, uri: Uri) {
        val context = getApplication<Application>()

        try {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (e: SecurityException) {
            android.util.Log.w("SettingsViewModel", "Could not persist URI permission: ${e.message}")
        }

        val fileName = getFileName(uri) ?: "cookies.txt"

        viewModelScope.launch {
            settingsDataStore.setCookiesFile(platform, uri.toString(), fileName)
        }
    }

    fun clearCookiesFile(platform: CookiePlatform) {
        viewModelScope.launch {
            settingsDataStore.clearCookiesFile(platform)
        }
    }

    fun refreshYtDlpVersion() {
        viewModelScope.launch {
            val version = YoutubeDLInitializer.getVersion(getApplication())
            _ytDlpState.update { it.copy(version = version) }
        }
    }

    fun updateYtDlp() {
        if (_ytDlpState.value.isUpdating) return
        viewModelScope.launch {
            _ytDlpState.update { it.copy(isUpdating = true, statusMessage = null) }
            try {
                val context = getApplication<Application>()
                val status = YoutubeDLInitializer.updateYtDlp(context)
                val newVersion = YoutubeDLInitializer.getVersion(context)
                val message = when (status) {
                    YoutubeDL.UpdateStatus.DONE ->
                        if (newVersion != null) "yt-dlp mis à jour ($newVersion)" else "yt-dlp mis à jour"
                    YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE ->
                        "yt-dlp est déjà à jour"
                    null ->
                        "Impossible d'initialiser yt-dlp"
                }
                _ytDlpState.update {
                    it.copy(version = newVersion ?: it.version, isUpdating = false, statusMessage = message)
                }
            } catch (e: Exception) {
                android.util.Log.e("SettingsViewModel", "Erreur mise à jour yt-dlp: ${e.message}", e)
                _ytDlpState.update {
                    it.copy(isUpdating = false, statusMessage = "Échec de mise à jour : ${e.message}")
                }
            }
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
