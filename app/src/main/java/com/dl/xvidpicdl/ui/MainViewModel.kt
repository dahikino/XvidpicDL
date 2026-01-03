package com.dl.xvidpicdl.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dl.xvidpicdl.data.repository.MediaRepository
import com.dl.xvidpicdl.domain.model.DownloadStatus
import com.dl.xvidpicdl.domain.model.MediaItem
import com.dl.xvidpicdl.util.DownloadManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MainUiState(
    val url: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val mediaItems: List<MediaItem> = emptyList(),
    val downloadedCount: Int = 0,
    val showSuccess: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val mediaRepository = MediaRepository()
    private val downloadManager = DownloadManager(application)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    fun updateUrl(url: String) {
        _uiState.update { it.copy(url = url, error = null) }
    }

    fun clearUrl() {
        _uiState.update { it.copy(url = "", error = null, mediaItems = emptyList()) }
    }

    fun extractAndDownload() {
        val url = _uiState.value.url.trim()

        if (url.isBlank()) {
            _uiState.update { it.copy(error = "Veuillez entrer une URL") }
            return
        }

        if (!isValidTwitterUrl(url)) {
            _uiState.update { it.copy(error = "URL Twitter/X invalide") }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, mediaItems = emptyList()) }

            val result = mediaRepository.extractMediaInfo(url)

            result.fold(
                onSuccess = { mediaItems ->
                    _uiState.update { it.copy(mediaItems = mediaItems, isLoading = false) }
                    downloadAllMedia(mediaItems)
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            error = "Erreur: ${error.message}"
                        )
                    }
                }
            )
        }
    }

    private fun downloadAllMedia(mediaItems: List<MediaItem>) {
        mediaItems.forEach { mediaItem ->
            viewModelScope.launch {
                downloadManager.downloadMedia(mediaItem).collect { updatedItem ->
                    _uiState.update { state ->
                        val updatedList = state.mediaItems.map {
                            if (it.id == updatedItem.id) updatedItem else it
                        }
                        val completedCount = updatedList.count { it.status == DownloadStatus.COMPLETED }
                        val allDone = updatedList.all {
                            it.status == DownloadStatus.COMPLETED || it.status == DownloadStatus.FAILED
                        }
                        state.copy(
                            mediaItems = updatedList,
                            downloadedCount = completedCount,
                            showSuccess = allDone && completedCount > 0
                        )
                    }
                }
            }
        }
    }

    fun dismissSuccess() {
        _uiState.update { it.copy(showSuccess = false) }
    }

    fun dismissError() {
        _uiState.update { it.copy(error = null) }
    }

    private fun isValidTwitterUrl(url: String): Boolean {
        val twitterPatterns = listOf(
            "twitter.com",
            "x.com",
            "mobile.twitter.com",
            "mobile.x.com"
        )
        return twitterPatterns.any { url.contains(it, ignoreCase = true) }
    }
}
