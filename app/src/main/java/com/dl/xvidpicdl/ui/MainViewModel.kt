package com.dl.xvidpicdl.ui

import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dl.xvidpicdl.data.CookiePlatform
import com.dl.xvidpicdl.data.SettingsDataStore
import com.dl.xvidpicdl.data.repository.MediaRepository
import com.dl.xvidpicdl.data.repository.SavedXPostRepository
import com.dl.xvidpicdl.domain.model.DownloadStatus
import com.dl.xvidpicdl.domain.model.MediaItem
import com.dl.xvidpicdl.util.DownloadManager
import com.dl.xvidpicdl.util.YouTubeDownloadManager
import com.dl.xvidpicdl.util.PlatformDetector
import com.dl.xvidpicdl.util.DownloadRouting
import com.dl.xvidpicdl.util.SavedXPost
import com.dl.xvidpicdl.util.SavedXPostSharePlanner
import com.dl.xvidpicdl.util.UrlResolver
import com.dl.xvidpicdl.util.XPostTextPolicy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class MainUiState(
    val url: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val mediaItems: List<MediaItem> = emptyList(),
    val downloadedCount: Int = 0,
    val showSuccess: Boolean = false,
    val detectedPlatform: PlatformDetector.Platform = PlatformDetector.Platform.UNKNOWN,
    val savedXPosts: List<SavedXPost> = emptyList(),
    val isSavedPostsLoading: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private companion object {
        const val TWITTER_PACKAGE = "com.twitter.android"
    }

    private val mediaRepository = MediaRepository(application)
    private val downloadManager = DownloadManager(application)
    private val youTubeDownloadManager = YouTubeDownloadManager(application)
    private val settingsDataStore = SettingsDataStore(application)
    private val savedXPostRepository = SavedXPostRepository(application)

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    fun updateUrl(url: String) {
        android.util.Log.d("MainViewModel", "📋 Raw input: [$url]")
        val cleanUrl = PlatformDetector.extractUrlFromText(url)
        android.util.Log.d("MainViewModel", "🔗 Extracted URL: [$cleanUrl]")
        val platform = PlatformDetector.detectPlatform(cleanUrl)
        android.util.Log.d("MainViewModel", "📱 Platform: $platform")
        _uiState.update { it.copy(url = cleanUrl, error = null, detectedPlatform = platform) }
    }

    fun clearUrl() {
        _uiState.update {
            it.copy(
                url = "",
                error = null,
                mediaItems = emptyList(),
                detectedPlatform = PlatformDetector.Platform.UNKNOWN
            )
        }
    }

    fun extractAndDownload() {
        val url = _uiState.value.url.trim()

        if (url.isBlank()) {
            _uiState.update { it.copy(error = "Veuillez entrer une URL") }
            return
        }

        if (!PlatformDetector.isValidUrl(url)) {
            val platform = PlatformDetector.detectPlatform(url)
            val message = if (platform == PlatformDetector.Platform.UNKNOWN) {
                "URL invalide. Supporté: Twitter/X, TikTok, YouTube, Facebook, Instagram"
            } else {
                "Format d'URL ${platform.displayName} invalide"
            }
            _uiState.update { it.copy(error = message) }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, error = null, mediaItems = emptyList()) }

            // Resolve short/share URLs first so we detect the true destination platform and cookies
            val resolvedUrl = UrlResolver.resolve(url)
            val platform = PlatformDetector.detectPlatform(resolvedUrl)
            if (platform == PlatformDetector.Platform.UNKNOWN) {
                _uiState.update {
                    it.copy(
                        isLoading = false,
                        error = "Ce lien raccourci ne mène pas vers une plateforme supportée"
                    )
                }
                return@launch
            }
            _uiState.update { it.copy(detectedPlatform = platform) }

            val cookiePlatform = when (platform) {
                PlatformDetector.Platform.YOUTUBE -> CookiePlatform.YOUTUBE
                PlatformDetector.Platform.TWITTER -> CookiePlatform.TWITTER
                PlatformDetector.Platform.FACEBOOK -> CookiePlatform.FACEBOOK
                PlatformDetector.Platform.INSTAGRAM -> CookiePlatform.INSTAGRAM
                PlatformDetector.Platform.TIKTOK -> CookiePlatform.TIKTOK
                PlatformDetector.Platform.UNKNOWN -> null
            }
            val cookiesFilePath = cookiePlatform?.let { getCookiesFilePath(it) }

            val result = mediaRepository.extractMediaInfo(resolvedUrl, cookiesFilePath)

            result.fold(
                onSuccess = { mediaItems ->
                    _uiState.update { it.copy(mediaItems = mediaItems, isLoading = false) }
                    downloadAllMedia(mediaItems, platform, cookiesFilePath)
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

    private suspend fun getCookiesFilePath(platform: CookiePlatform): String? {
        val cookiesUri = settingsDataStore.cookiesFileUri(platform).first()
        if (cookiesUri == null) {
            android.util.Log.d("MainViewModel", "🍪 No cookies configured for ${platform.label}")
            return null
        }

        return try {
            val uri = Uri.parse(cookiesUri)
            android.util.Log.d("MainViewModel", "🍪 Cookies URI for ${platform.label}: $uri")
            val context = getApplication<Application>()

            val cookiesDir = File(context.cacheDir, "cookies")
            if (!cookiesDir.exists()) {
                cookiesDir.mkdirs()
            }
            val cookiesFile = File(cookiesDir, "cookies_${platform.name.lowercase()}.txt")

            val inputStream = context.contentResolver.openInputStream(uri)
            if (inputStream == null) {
                android.util.Log.e("MainViewModel", "🍪 openInputStream returned null for $uri")
                return null
            }
            inputStream.use { input ->
                cookiesFile.outputStream().use { output ->
                    val bytes = input.copyTo(output)
                    android.util.Log.d("MainViewModel", "🍪 Copied $bytes bytes to ${cookiesFile.absolutePath}")
                }
            }

            cookiesFile.absolutePath
        } catch (e: Exception) {
            android.util.Log.e("MainViewModel", "🍪 Erreur lecture cookies ${platform.label}: ${e.message}", e)
            null
        }
    }

    private fun downloadAllMedia(
        mediaItems: List<MediaItem>,
        platform: PlatformDetector.Platform = _uiState.value.detectedPlatform,
        cookiesFilePath: String? = null
    ) {
        val isMultiItem = mediaItems.size > 1

        mediaItems.forEach { mediaItem ->
            viewModelScope.launch {
                val useYtDlp = DownloadRouting.shouldUseYtDlp(
                    platform = platform,
                    mediaType = mediaItem.type,
                    hasCookies = cookiesFilePath != null,
                    downloadUrl = mediaItem.downloadUrl
                )

                val downloadFlow = if (useYtDlp) {
                    youTubeDownloadManager.downloadMedia(mediaItem, cookiesFilePath, isMultiItem = isMultiItem)
                } else {
                    downloadManager.downloadMedia(mediaItem)
                }

                downloadFlow.collect { updatedItem ->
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

    fun loadSavedXPosts() {
        viewModelScope.launch {
            _uiState.update { it.copy(isSavedPostsLoading = true, error = null) }
            try {
                val posts = savedXPostRepository.loadSavedPosts()
                _uiState.update { it.copy(savedXPosts = posts, isSavedPostsLoading = false) }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isSavedPostsLoading = false,
                        error = "Impossible de charger les posts X sauvegardés: ${e.message}"
                    )
                }
            }
        }
    }

    fun repostSavedXPost(post: SavedXPost) {
        shareSavedXPost(post, post.text)
    }

    fun repostShortSavedXPost(post: SavedXPost) {
        shareSavedXPost(post, XPostTextPolicy.shortShareText(post.text))
    }

    private fun shareSavedXPost(post: SavedXPost, text: String) {
        try {
            val context = getApplication<Application>()

            // Try to open the X composer directly ("create a post"). X declares no
            // ACTION_SEND_MULTIPLE + video/* share filter, so a multi-video post whose plan is
            // SEND_MULTIPLE video/* previously threw ActivityNotFoundException on the single launch
            // attempt and silently dropped to the generic share sheet. Try concrete candidates
            // (richest first) and launch the first the X app accepts — a multi-video post degrades to
            // a single-video ACTION_SEND, which X handles.
            //
            // We launch by explicit package rather than querying PackageManager on purpose: launching
            // an explicit package is not subject to Android 11+ package-visibility filtering, so this
            // works without a <queries> manifest entry (matching the previously working single launch).
            for (attempt in SavedXPostSharePlanner.xComposeAttempts(post.media)) {
                val intent = buildSendIntent(attempt.action, attempt.mimeType, text, attempt.media)
                    .setPackage(TWITTER_PACKAGE)
                try {
                    context.startActivity(intent)
                    return
                } catch (_: ActivityNotFoundException) {
                    // X can't handle this action+type (or isn't installed) — try the next candidate.
                }
            }

            // X is not installed → generic Android share sheet.
            val sharePlan = SavedXPostSharePlanner.plan(post.media)
            val baseIntent = buildSendIntent(sharePlan.action, sharePlan.mimeType, text, post.media)
            context.startActivity(
                Intent.createChooser(baseIntent, "Reposter sur X").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        } catch (e: Exception) {
            _uiState.update { it.copy(error = "Impossible de préparer le repost: ${e.message}") }
        }
    }

    private fun buildSendIntent(
        action: String,
        mimeType: String,
        text: String,
        media: List<com.dl.xvidpicdl.util.SavedXPostMedia>
    ): Intent {
        val mediaUris = ArrayList(media.map { Uri.parse(it.uri) })
        return Intent(action).apply {
            type = mimeType
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)

            when {
                mediaUris.size == 1 -> putExtra(Intent.EXTRA_STREAM, mediaUris.first())
                mediaUris.size > 1 -> putParcelableArrayListExtra(Intent.EXTRA_STREAM, mediaUris)
            }
        }
    }

    fun openMediaFile(mediaItem: MediaItem) {
        if (mediaItem.fileUri == null) {
            _uiState.update { it.copy(error = "Fichier non disponible") }
            return
        }

        try {
            val uri = Uri.parse(mediaItem.fileUri)
            val mimeType = when (mediaItem.type) {
                com.dl.xvidpicdl.domain.model.MediaType.VIDEO -> "video/*"
                com.dl.xvidpicdl.domain.model.MediaType.GIF -> "image/gif"
                com.dl.xvidpicdl.domain.model.MediaType.IMAGE -> "image/*"
            }

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
            }

            getApplication<Application>().startActivity(intent)
        } catch (e: Exception) {
            _uiState.update { it.copy(error = "Impossible d'ouvrir le fichier: ${e.message}") }
        }
    }

}
