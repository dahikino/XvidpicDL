package com.dl.xvidpicdl.util

import android.content.Context
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Extracteur YouTube spécialisé pour les vidéos haute qualité (1080p minimum)
 * Utilise yt-dlp avec des options optimisées pour YouTube
 */
class YouTubeExtractor(private val context: Context) {

    companion object {
        const val MIN_HEIGHT = 1080
    }

    /**
     * Extrait les informations de la vidéo YouTube
     * Retourne l'URL originale pour téléchargement via yt-dlp
     * @param cookiesFilePath Optional path to cookies.txt file for authenticated requests
     */
    suspend fun extractMediaInfo(videoUrl: String, cookiesFilePath: String? = null): YouTubeResult = withContext(Dispatchers.IO) {
        try {
            YoutubeDLInitializer.initialize(context)

            android.util.Log.d("YouTubeExtractor", "Extraction YouTube: $videoUrl")
            if (cookiesFilePath != null) {
                android.util.Log.d("YouTubeExtractor", "Utilisation cookies: $cookiesFilePath")
            }

            val request = YoutubeDLRequest(videoUrl).apply {
                addOption("--dump-json")
                addOption("--no-playlist")
                addOption("--no-warnings")
                addOption("--no-check-certificates")
                // Add cookies file if provided
                cookiesFilePath?.let { addOption("--cookies", it) }
            }

            val response = YoutubeDL.getInstance().execute(request)
            val jsonOutput = response.out

            parseYouTubeOutput(jsonOutput, videoUrl)
        } catch (e: Exception) {
            android.util.Log.e("YouTubeExtractor", "Erreur extraction: ${e.message}", e)
            YouTubeResult.Error("Erreur YouTube: ${e.message ?: "Extraction échouée"}")
        }
    }

    private fun parseYouTubeOutput(jsonOutput: String, originalUrl: String): YouTubeResult {
        return try {
            val json = JSONObject(jsonOutput)

            // Handle playlist-type responses (Instagram carousels, Facebook albums)
            val type = json.optString("_type", "")
            if (type == "playlist") {
                val entries = json.optJSONArray("entries")
                if (entries != null && entries.length() > 0) {
                    val items = mutableListOf<YouTubeMedia>()
                    for (i in 0 until entries.length()) {
                        val entry = entries.getJSONObject(i)
                        items.add(parseSingleEntry(entry, originalUrl))
                    }
                    return YouTubeResult.SuccessMultiple(items)
                }
            }

            YouTubeResult.Success(parseSingleEntry(json, originalUrl))
        } catch (e: Exception) {
            android.util.Log.e("YouTubeExtractor", "Erreur parsing: ${e.message}", e)
            YouTubeResult.Error("Erreur de parsing: ${e.message}")
        }
    }

    private fun parseSingleEntry(json: JSONObject, originalUrl: String): YouTubeMedia {
        val title = json.optString("title", "Media")
        val uploader = json.optString("uploader", json.optString("channel", ""))
        val uploaderId = json.optString("uploader_id").takeIf { it.isNotEmpty() }
            ?: json.optString("channel_id").takeIf { it.isNotEmpty() }
        val description = json.optString("description").takeIf { it.isNotBlank() }
        val thumbnail = json.optString("thumbnail").takeIf { it.isNotEmpty() }
        val duration = json.optLong("duration", 0)
        val ext = json.optString("ext", "mp4")
        val directUrl = json.optString("url").takeIf { it.isNotEmpty() }

        val formatsArray = json.optJSONArray("formats")
        val bestHeight = findBestHeight(formatsArray)

        val qualityLabel = when {
            ext in listOf("jpg", "jpeg", "png", "webp") -> "Image"
            bestHeight >= 2160 -> "4K"
            bestHeight >= 1440 -> "2K"
            bestHeight >= 1080 -> "1080p"
            bestHeight >= 720 -> "720p"
            bestHeight >= 480 -> "480p"
            bestHeight > 0 -> "${bestHeight}p"
            else -> ""
        }

        android.util.Log.d("YouTubeExtractor", "Media: ext=$ext, quality=$qualityLabel")

        return YouTubeMedia(
            url = originalUrl,
            title = title,
            uploader = uploader,
            uploaderId = uploaderId,
            description = description,
            thumbnail = thumbnail,
            duration = duration,
            height = bestHeight,
            qualityLabel = qualityLabel,
            ext = ext,
            directUrl = directUrl
        )
    }

    private fun findBestHeight(formatsArray: JSONArray?): Int {
        if (formatsArray == null) return 0

        var bestHeight = 0
        for (i in 0 until formatsArray.length()) {
            val format = formatsArray.getJSONObject(i)
            val vcodec = format.optString("vcodec", "none")
            val height = format.optInt("height", 0)

            if (vcodec != "none" && height > bestHeight) {
                bestHeight = height
            }
        }
        return bestHeight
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
