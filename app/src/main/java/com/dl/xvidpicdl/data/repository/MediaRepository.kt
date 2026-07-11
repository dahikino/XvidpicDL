package com.dl.xvidpicdl.data.repository

import android.content.Context
import com.dl.xvidpicdl.data.api.NetworkModule
import com.dl.xvidpicdl.domain.model.MediaItem
import com.dl.xvidpicdl.domain.model.MediaType
import com.dl.xvidpicdl.util.YouTubeExtractor
import com.dl.xvidpicdl.util.YouTubeMedia
import com.dl.xvidpicdl.util.YouTubeResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Repository pour extraire les médias de Twitter, TikTok, YouTube, Facebook et Instagram
 * Utilise FxTwitter et TikWM APIs directement, yt-dlp pour YouTube/Facebook/Instagram
 */
class MediaRepository(private val context: Context) {

    private val fxTwitterApi = NetworkModule.fxTwitterApi
    private val tikWmApi = NetworkModule.tikWmApi
    private val youTubeExtractor = YouTubeExtractor(context)

    suspend fun extractMediaInfo(url: String, cookiesFilePath: String? = null): Result<List<MediaItem>> = withContext(Dispatchers.IO) {
        try {
            android.util.Log.d("MediaRepository", "🔗 Extraction de: $url")

            val platform = detectPlatform(url)
            android.util.Log.d("MediaRepository", "📱 Plateforme détectée: $platform")

            val mediaItems = when (platform) {
                "twitter" -> extractFromTwitter(url, cookiesFilePath)
                "tiktok" -> extractFromTikTok(url, cookiesFilePath)
                "youtube" -> extractFromYouTube(url, cookiesFilePath)
                "facebook" -> extractViaYtDlp(url, "Facebook", cookiesFilePath)
                "instagram" -> extractViaYtDlp(url, "Instagram", cookiesFilePath)
                else -> {
                    android.util.Log.e("MediaRepository", "❌ Plateforme non supportée: $platform")
                    return@withContext Result.failure(Exception("Plateforme non supportée"))
                }
            }

            if (mediaItems.isEmpty()) {
                android.util.Log.w("MediaRepository", "⚠️ Aucun média trouvé")
                return@withContext Result.failure(Exception("Aucun média trouvé"))
            }

            android.util.Log.d("MediaRepository", "✅ ${mediaItems.size} média(s) trouvé(s)")
            Result.success(mediaItems)

        } catch (e: Exception) {
            android.util.Log.e("MediaRepository", "❌ Erreur: ${e.message}", e)
            Result.failure(Exception("Erreur d'extraction: ${e.message}"))
        }
    }

    private suspend fun extractFromTwitter(url: String, cookiesFilePath: String? = null): List<MediaItem> {
        // Extraire username et tweetId de l'URL
        // Format: https://twitter.com/username/status/tweetId ou https://x.com/i/status/tweetId
        val regex = Regex("""(?:twitter\.com|x\.com)/(?:([^/]+)/)?(?:i/)?status/(\d+)""")
        val match = regex.find(url) ?: throw Exception("URL Twitter invalide")

        val groups = match.groupValues
        // Ignorer "i" qui n'est pas un vrai username
        val username = if (groups.size > 2 && groups[1].isNotEmpty() && groups[1] != "i") groups[1] else null
        val tweetId = groups[2]

        android.util.Log.d("MediaRepository", "🐦 Twitter - username: $username, tweetId: $tweetId")

        val response = try {
            if (username != null) {
                fxTwitterApi.getTweetWithUsername(username, tweetId)
            } else {
                fxTwitterApi.getTweet(tweetId)
            }
        } catch (e: retrofit2.HttpException) {
            val errorBody = e.response()?.errorBody()?.string() ?: ""
            val isPrivate = errorBody.contains("PRIVATE_TWEET") || e.code() == 401
            if (isPrivate || e.code() == 404) {
                android.util.Log.d("MediaRepository", "🔒 FxTwitter failed (${e.code()}), trying yt-dlp fallback...")
                return extractTwitterViaYtDlp(url, cookiesFilePath, isPrivate = isPrivate)
            }
            throw Exception("Erreur Twitter (${e.code()}): ${e.message()}")
        }

        if (response.code != 200 || response.tweet == null) {
            throw Exception("Erreur FxTwitter: ${response.message}")
        }

        val tweet = response.tweet
        val mediaItems = mutableListOf<MediaItem>()

        // Extraire les médias du tweet principal
        tweet.media?.all?.forEach { media ->
            val mediaUrl = media.url ?: return@forEach
            val mediaType = when (media.type?.lowercase()) {
                "video" -> MediaType.VIDEO
                "gif" -> MediaType.GIF
                else -> MediaType.IMAGE
            }

            mediaItems.add(
                MediaItem(
                    id = UUID.randomUUID().toString(),
                    url = tweet.url ?: url,
                    downloadUrl = mediaUrl,
                    thumbnailUrl = if (mediaType == MediaType.VIDEO) media.url else null,
                    type = mediaType,
                    filename = generateFilename(tweet.text, mediaType.name.lowercase()),
                    resolution = "Unknown",
                    qualityLabel = "",
                    tweetText = tweet.text,
                    tweetAuthor = tweet.author?.name,
                    tweetAuthorHandle = tweet.author?.screen_name
                )
            )
        }

        // Extraire les médias du tweet cité (quote)
        tweet.quote?.media?.all?.forEach { media ->
            val mediaUrl = media.url ?: return@forEach
            val mediaType = when (media.type?.lowercase()) {
                "video" -> MediaType.VIDEO
                "gif" -> MediaType.GIF
                else -> MediaType.IMAGE
            }

            mediaItems.add(
                MediaItem(
                    id = UUID.randomUUID().toString(),
                    url = tweet.quote.url ?: url,
                    downloadUrl = mediaUrl,
                    thumbnailUrl = if (mediaType == MediaType.VIDEO) media.url else null,
                    type = mediaType,
                    filename = generateFilename(tweet.quote.text, mediaType.name.lowercase()),
                    resolution = "Unknown",
                    qualityLabel = "",
                    tweetText = tweet.quote.text,
                    tweetAuthor = tweet.quote.author?.name,
                    tweetAuthorHandle = tweet.quote.author?.screen_name
                )
            )
        }

        return mediaItems
    }

    private suspend fun extractTwitterViaYtDlp(
        url: String,
        cookiesFilePath: String?,
        isPrivate: Boolean
    ): List<MediaItem> {
        if (cookiesFilePath == null) {
            // FxTwitter 404 means the tweet is deleted / non-existent / unavailable — cookies can't
            // recover it, so only suggest configuring cookies for genuinely private (401 /
            // PRIVATE_TWEET) tweets.
            throw Exception(
                if (isPrivate) {
                    "Tweet privé ou protégé. Configurez un fichier cookies X/Twitter dans les paramètres pour y accéder."
                } else {
                    "Tweet introuvable : supprimé, inexistant ou indisponible."
                }
            )
        }

        android.util.Log.d("MediaRepository", "🔄 Twitter fallback via yt-dlp avec cookies")
        val result = youTubeExtractor.extractMediaInfo(url, cookiesFilePath)

        return when (result) {
            is YouTubeResult.Success -> listOf(ytDlpMediaToItem(result.media, url))
            is YouTubeResult.SuccessMultiple -> result.mediaList.map { ytDlpMediaToItem(it, url) }
            is YouTubeResult.Error -> throw Exception(
                if (isPrivate) {
                    "Tweet privé — échec yt-dlp : ${result.message}"
                } else {
                    "Tweet introuvable ou indisponible — échec yt-dlp : ${result.message}"
                }
            )
        }
    }

    private suspend fun extractFromTikTok(url: String, cookiesFilePath: String? = null): List<MediaItem> {
        android.util.Log.d("MediaRepository", "🎵 TikTok - extraction")

        try {
            val response = tikWmApi.getVideo(url)

            if (response.code != 0 || response.data == null) {
                throw Exception("Erreur TikWM: ${response.msg}")
            }

            val data = response.data
            val videoUrl = data.play ?: data.wmplay ?: throw Exception("Aucune URL vidéo trouvée")

            return listOf(
                MediaItem(
                    id = UUID.randomUUID().toString(),
                    url = url,
                    downloadUrl = videoUrl,
                    thumbnailUrl = data.cover,
                    type = MediaType.VIDEO,
                    filename = generateFilename(data.title, "video"),
                resolution = "Unknown",
                qualityLabel = ""
            )
        )
        } catch (e: Exception) {
            android.util.Log.d("MediaRepository", "🔒 TikWM failed, trying yt-dlp fallback: ${e.message}")
            return extractViaYtDlp(url, "TikTok", cookiesFilePath)
        }
    }

    private suspend fun extractFromYouTube(url: String, cookiesFilePath: String? = null): List<MediaItem> {
        android.util.Log.d("MediaRepository", "🎬 YouTube - extraction haute qualité")

        val result = youTubeExtractor.extractMediaInfo(url, cookiesFilePath)

        return when (result) {
            is YouTubeResult.Success -> listOf(ytDlpMediaToItem(result.media, url))
            is YouTubeResult.SuccessMultiple -> result.mediaList.map { ytDlpMediaToItem(it, url) }
            is YouTubeResult.Error -> {
                throw Exception(result.message)
            }
        }
    }

    private suspend fun extractViaYtDlp(url: String, platformName: String, cookiesFilePath: String? = null): List<MediaItem> {
        android.util.Log.d("MediaRepository", "📥 $platformName - extraction via yt-dlp")

        val result = youTubeExtractor.extractMediaInfo(url, cookiesFilePath)

        return when (result) {
            is YouTubeResult.Success -> listOf(ytDlpMediaToItem(result.media, url))
            is YouTubeResult.SuccessMultiple -> result.mediaList.map { ytDlpMediaToItem(it, url) }
            is YouTubeResult.Error -> throw Exception(result.message)
        }
    }

    private fun ytDlpMediaToItem(media: YouTubeMedia, url: String): MediaItem {
        val mediaType = if (media.isImage) MediaType.IMAGE else MediaType.VIDEO
        val resolutionLabel = when {
            media.isImage -> "Image"
            media.height > 0 -> "${media.height}p"
            else -> "Unknown"
        }
        val ext = if (media.isImage) media.ext else "mp4"
        val isTwitter = url.contains("twitter.com", ignoreCase = true) || url.contains("x.com", ignoreCase = true)

        return MediaItem(
            id = UUID.randomUUID().toString(),
            url = url,
            downloadUrl = media.directUrl ?: media.url,
            thumbnailUrl = media.thumbnail,
            type = mediaType,
            filename = generateFilename(media.title, mediaType.name.lowercase(), resolutionLabel),
            resolution = resolutionLabel,
            qualityLabel = media.qualityLabel,
            tweetText = if (isTwitter) media.description ?: media.title else null,
            tweetAuthor = if (isTwitter) media.uploader.takeIf { it.isNotBlank() } else null,
            tweetAuthorHandle = if (isTwitter) media.uploaderId?.takeIf { it.isNotBlank() } else null
        )
    }

    private fun detectPlatform(url: String): String {
        return when {
            url.contains("twitter.com", ignoreCase = true) || url.contains("x.com", ignoreCase = true) -> "twitter"
            url.contains("tiktok.com", ignoreCase = true) -> "tiktok"
            url.contains("youtube.com", ignoreCase = true) || url.contains("youtu.be", ignoreCase = true) -> "youtube"
            url.contains("facebook.com", ignoreCase = true) || url.contains("fb.watch", ignoreCase = true) || url.contains("fb.com", ignoreCase = true) -> "facebook"
            url.contains("instagram.com", ignoreCase = true) || url.contains("instagr.am", ignoreCase = true) -> "instagram"
            else -> "unknown"
        }
    }

    private fun generateFilename(title: String?, type: String, resolution: String? = null): String {
        val cleanTitle = title
            ?.replace(Regex("[^a-zA-Z0-9\\s-]"), "")
            ?.take(50)
            ?.trim()
            ?.replace(Regex("\\s+"), "_")
            ?: "media"

        val timestamp = System.currentTimeMillis()
        val ext = when (type) {
            "video" -> "mp4"
            "gif" -> "gif"
            else -> "jpg"
        }

        val resolutionPart = resolution?.let { "_$it" } ?: ""
        return "${cleanTitle}${resolutionPart}_$timestamp.$ext"
    }
}
