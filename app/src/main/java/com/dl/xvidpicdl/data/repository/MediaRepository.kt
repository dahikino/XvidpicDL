package com.dl.xvidpicdl.data.repository

import android.content.Context
import com.dl.xvidpicdl.data.api.NetworkModule
import com.dl.xvidpicdl.domain.model.BackendRequest
import com.dl.xvidpicdl.domain.model.MediaItem
import com.dl.xvidpicdl.domain.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Repository utilisant le backend XvidpicDL
 * Supporte: Twitter/X, Instagram, TikTok
 */
class MediaRepository(private val context: Context) {

    private val backendApi = NetworkModule.backendApi

    suspend fun extractMediaInfo(url: String): Result<List<MediaItem>> = withContext(Dispatchers.IO) {
        try {
            android.util.Log.d("MediaRepository", "🔗 Extraction via backend: $url")

            val request = BackendRequest(url = url)
            val response = backendApi.extractMedia(request)

            android.util.Log.d("MediaRepository", "✅ Réponse: ${response.media.size} médias trouvés")

            if (response.status != "success") {
                return@withContext Result.failure(Exception("Erreur serveur"))
            }

            val mediaItems = response.media.map { backendMedia ->
                MediaItem(
                    id = UUID.randomUUID().toString(),
                    url = url,
                    downloadUrl = backendMedia.url,
                    thumbnailUrl = backendMedia.thumbnail,
                    type = when (backendMedia.type) {
                        "video" -> MediaType.VIDEO
                        "gif" -> MediaType.GIF
                        else -> MediaType.IMAGE
                    },
                    filename = generateFilename(backendMedia.title, backendMedia.type),
                    resolution = backendMedia.quality ?: "Unknown",
                    qualityLabel = backendMedia.quality ?: ""
                )
            }

            Result.success(mediaItems)

        } catch (e: Exception) {
            android.util.Log.e("MediaRepository", "❌ Erreur: ${e.message}", e)
            Result.failure(Exception("Erreur d'extraction: ${e.message}"))
        }
    }

    private fun generateFilename(title: String?, type: String): String {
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

        return "${cleanTitle}_$timestamp.$ext"
    }
}
