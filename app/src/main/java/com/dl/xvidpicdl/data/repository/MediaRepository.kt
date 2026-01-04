package com.dl.xvidpicdl.data.repository

import android.content.Context
import com.dl.xvidpicdl.domain.model.MediaItem
import com.dl.xvidpicdl.domain.model.MediaType
import com.dl.xvidpicdl.util.FxTwitterExtractor
import com.dl.xvidpicdl.util.YtDlpExtractor
import com.dl.xvidpicdl.util.YtDlpResult
import com.dl.xvidpicdl.util.PlatformDetector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

class MediaRepository(private val context: Context) {

    private val ytDlpExtractor = YtDlpExtractor(context)
    private val fxTwitterExtractor = FxTwitterExtractor(context)

    /**
     * Extrait les informations des médias depuis une URL Twitter/X, TikTok ou Instagram
     * Twitter/X: Utilise fxtwitter API (supporte vidéos ET images)
     * TikTok/Instagram: Utilise yt-dlp pour garantir la meilleure qualité
     */
    suspend fun extractMediaInfo(tweetUrl: String): Result<List<MediaItem>> = withContext(Dispatchers.IO) {
        try {
            // Détecter la plateforme et choisir le bon extracteur
            val platform = PlatformDetector.detectPlatform(tweetUrl)
            val result = if (platform == PlatformDetector.Platform.TWITTER) {
                android.util.Log.d("MediaRepository", "🐦 Utilisation de FxTwitter pour: $tweetUrl")
                fxTwitterExtractor.extractMediaInfo(tweetUrl)
            } else {
                android.util.Log.d("MediaRepository", "📹 Utilisation de yt-dlp pour: $tweetUrl")
                ytDlpExtractor.extractMediaInfo(tweetUrl)
            }

            when (result) {
                is YtDlpResult.SingleMedia -> {
                    val media = result.media
                    val mediaItem = MediaItem(
                        id = UUID.randomUUID().toString(),
                        url = tweetUrl,
                        downloadUrl = media.url,
                        thumbnailUrl = media.thumbnail,
                        type = mapMediaType(media.type),
                        filename = generateFilename(media.title, media.ext),
                        resolution = media.resolution,
                        qualityLabel = media.qualityLabel
                    )
                    Result.success(listOf(mediaItem))
                }

                is YtDlpResult.MultipleMedia -> {
                    val mediaItems = result.mediaList.map { media ->
                        MediaItem(
                            id = UUID.randomUUID().toString(),
                            url = tweetUrl,
                            downloadUrl = media.url,
                            thumbnailUrl = media.thumbnail,
                            type = mapMediaType(media.type),
                            filename = generateFilename(media.title, media.ext),
                            resolution = media.resolution,
                            qualityLabel = media.qualityLabel
                        )
                    }
                    Result.success(mediaItems)
                }

                is YtDlpResult.Error -> {
                    Result.failure(Exception(result.message))
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Result.failure(Exception("Erreur d'extraction: ${e.message}"))
        }
    }

    private fun mapMediaType(ytDlpType: com.dl.xvidpicdl.util.MediaType): MediaType {
        return when (ytDlpType) {
            com.dl.xvidpicdl.util.MediaType.VIDEO -> MediaType.VIDEO
            com.dl.xvidpicdl.util.MediaType.IMAGE -> MediaType.IMAGE
            com.dl.xvidpicdl.util.MediaType.GIF -> MediaType.GIF
        }
    }

    private fun generateFilename(title: String, extension: String): String {
        // Nettoyer le titre pour le nom de fichier
        val cleanTitle = title
            .replace(Regex("[^a-zA-Z0-9\\s-]"), "")
            .take(50)
            .trim()
            .replace(Regex("\\s+"), "_")

        val timestamp = System.currentTimeMillis()
        return if (cleanTitle.isNotEmpty()) {
            "${cleanTitle}_$timestamp.$extension"
        } else {
            "xvidpicdl_$timestamp.$extension"
        }
    }
}
