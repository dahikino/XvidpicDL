package com.dl.xvidpicdl.util

import android.content.Context
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Extracteur multi-plateformes basé sur yt-dlp (YouTube, Facebook, Instagram, TikTok/X fallback)
 */
class YouTubeExtractor(private val context: Context) {

    companion object {
        const val MIN_HEIGHT = 1080
    }

    /**
     * Extrait les informations du média via yt-dlp.
     * @param cookiesFilePath Optional path to cookies.txt file for authenticated requests
     * @param platformName Nom lisible de la plateforme pour les logs et messages d'erreur
     */
    suspend fun extractMediaInfo(
        videoUrl: String,
        cookiesFilePath: String? = null,
        platformName: String = "YouTube"
    ): YouTubeResult = withContext(Dispatchers.IO) {
        try {
            YoutubeDLInitializer.initialize(context)

            android.util.Log.d("YouTubeExtractor", "Extraction $platformName: $videoUrl")
            if (cookiesFilePath != null) {
                android.util.Log.d("YouTubeExtractor", "Utilisation cookies: $cookiesFilePath")
            }

            val request = YoutubeDLRequest(videoUrl).apply {
                addOption("--dump-single-json")
                addOption("--no-playlist")
                addOption("--no-warnings")
                addOption("--no-check-certificates")
                cookiesFilePath?.let { addOption("--cookies", it) }
            }

            val response = YoutubeDL.getInstance().execute(request)
            val jsonOutput = response.out

            YtDlpOutputParser.parse(jsonOutput, videoUrl)
        } catch (e: Exception) {
            android.util.Log.e("YouTubeExtractor", "Erreur extraction $platformName: ${e.message}", e)
            YouTubeResult.Error(
                YtDlpOutputParser.formatError(
                    platformName = platformName,
                    rawMessage = e.message,
                    hasCookies = cookiesFilePath != null
                )
            )
        }
    }
}

sealed class YouTubeResult {
    data class Success(val media: YouTubeMedia) : YouTubeResult()
    data class SuccessMultiple(val mediaList: List<YouTubeMedia>) : YouTubeResult()
    data class Error(val message: String) : YouTubeResult()
}

data class YouTubeMedia(
    val url: String,
    val title: String,
    val uploader: String,
    val thumbnail: String?,
    val duration: Long,
    val height: Int,
    val qualityLabel: String,
    val ext: String = "mp4",
    val directUrl: String? = null,
    val uploaderId: String? = null,
    val description: String? = null
) {
    val isImage: Boolean get() = ext in listOf("jpg", "jpeg", "png", "webp", "gif")
}
