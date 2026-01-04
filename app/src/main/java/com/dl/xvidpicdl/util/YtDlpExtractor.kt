package com.dl.xvidpicdl.util

import android.content.Context
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

class YtDlpExtractor(private val context: Context) {

    /**
     * Extrait les informations du média depuis une URL Twitter/X, TikTok ou Instagram
     * Supporte : Vidéos, Images, GIFs
     * Extrait tous les médias d'un post (incluant les posts multi-images)
     */
    suspend fun extractMediaInfo(tweetUrl: String): YtDlpResult = withContext(Dispatchers.IO) {
        try {
            // S'assurer que YoutubeDL est initialisé avant de l'utiliser
            YoutubeDLInitializer.initialize(context)

            android.util.Log.d("YtDlpExtractor", "🔍 Extraction de: $tweetUrl")

            val request = YoutubeDLRequest(tweetUrl).apply {
                // Récupérer uniquement les métadonnées (pas de téléchargement encore)
                addOption("--dump-json")

                // Ne pas limiter aux playlists pour extraire toutes les images d'un tweet
                // addOption("--no-playlist")

                // Options de compatibilité
                addOption("--no-check-certificates")
                addOption("--no-warnings")
                addOption("--prefer-insecure")

                // Pour Twitter/X spécifiquement
                addOption("--extractor-args", "twitter:api=syndication")

                // Pour Instagram - essayer de récupérer tous les types de médias
                if (tweetUrl.contains("instagram.com") || tweetUrl.contains("instagr.am")) {
                    // Forcer l'extraction de tous les formats disponibles
                    addOption("--format", "best")
                    // Essayer de récupérer toutes les informations
                    addOption("--write-info-json")
                }
            }

            android.util.Log.d("YtDlpExtractor", "📡 Envoi de la requête à yt-dlp...")
            val response = YoutubeDL.getInstance().execute(request)
            val jsonOutput = response.out

            android.util.Log.d("YtDlpExtractor", "✅ Réponse reçue, parsing...")
            parseYtDlpOutput(jsonOutput)
        } catch (e: Exception) {
            android.util.Log.e("YtDlpExtractor", "❌ Erreur extraction: ${e.message}", e)
            YtDlpResult.Error("Erreur: ${e.message ?: "Extraction échouée"}")
        }
    }

    /**
     * Parse la sortie JSON de yt-dlp
     */
    private fun parseYtDlpOutput(jsonOutput: String): YtDlpResult {
        return try {
            val json = JSONObject(jsonOutput)

            // Informations de base
            val title = json.optString("title", "Sans titre")
            val uploader = json.optString("uploader", "")
            val thumbnail = json.optString("thumbnail", null)

            // URL du média
            val url = json.optString("url", null)
            val directUrl = json.optString("direct_url", url)

            // Informations format
            val ext = json.optString("ext", "mp4")
            val width = json.optInt("width", 0)
            val height = json.optInt("height", 0)
            val resolution = if (width > 0 && height > 0) "${width}x${height}" else "Unknown"

            // Type de média basé sur l'extension et les codecs
            val mediaType = when {
                json.optString("vcodec", "none") != "none" -> MediaType.VIDEO
                json.optString("acodec", "none") != "none" -> MediaType.VIDEO // Audio-only considéré comme vidéo
                ext in listOf("mp4", "webm", "mov", "avi", "mkv", "flv", "m4v") -> MediaType.VIDEO
                ext in listOf("gif") -> MediaType.GIF
                else -> MediaType.IMAGE
            }

            // Vérifier s'il y a plusieurs médias (playlist)
            val entries = json.optJSONArray("entries")
            if (entries != null && entries.length() > 0) {
                val mediaList = mutableListOf<YtDlpMedia>()
                for (i in 0 until entries.length()) {
                    val entry = entries.getJSONObject(i)
                    val entryExt = entry.optString("ext", "mp4")
                    val entryType = when {
                        entry.optString("vcodec", "none") != "none" -> MediaType.VIDEO
                        entry.optString("acodec", "none") != "none" -> MediaType.VIDEO
                        entryExt in listOf("mp4", "webm", "mov", "avi", "mkv", "flv", "m4v") -> MediaType.VIDEO
                        entryExt in listOf("gif") -> MediaType.GIF
                        else -> MediaType.IMAGE
                    }
                    mediaList.add(
                        YtDlpMedia(
                            url = entry.optString("url", ""),
                            title = entry.optString("title", "Media $i"),
                            thumbnail = entry.optString("thumbnail", null),
                            ext = entryExt,
                            width = entry.optInt("width", 0),
                            height = entry.optInt("height", 0),
                            type = entryType
                        )
                    )
                }
                YtDlpResult.MultipleMedia(mediaList)
            } else {
                // Un seul média
                YtDlpResult.SingleMedia(
                    YtDlpMedia(
                        url = directUrl ?: url ?: "",
                        title = title,
                        thumbnail = thumbnail,
                        ext = ext,
                        width = width,
                        height = height,
                        type = mediaType
                    )
                )
            }
        } catch (e: Exception) {
            YtDlpResult.Error("Erreur de parsing: ${e.message}")
        }
    }
}

/**
 * Résultat de l'extraction yt-dlp
 */
sealed class YtDlpResult {
    data class SingleMedia(val media: YtDlpMedia) : YtDlpResult()
    data class MultipleMedia(val mediaList: List<YtDlpMedia>) : YtDlpResult()
    data class Error(val message: String) : YtDlpResult()
}

/**
 * Informations sur un média extrait
 */
data class YtDlpMedia(
    val url: String,
    val title: String,
    val thumbnail: String?,
    val ext: String,
    val width: Int,
    val height: Int,
    val type: MediaType
) {
    val resolution: String
        get() = if (width > 0 && height > 0) "${width}x${height}" else "Unknown"

    val qualityLabel: String
        get() = when {
            height >= 2160 -> "4K"
            height >= 1440 -> "2K"
            height >= 1080 -> "1080p"
            height >= 720 -> "720p"
            height >= 480 -> "480p"
            height >= 360 -> "360p"
            else -> resolution
        }
}

enum class MediaType {
    VIDEO,
    IMAGE,
    GIF
}
