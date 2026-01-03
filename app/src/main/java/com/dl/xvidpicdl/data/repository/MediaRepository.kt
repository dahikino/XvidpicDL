package com.dl.xvidpicdl.data.repository

import com.dl.xvidpicdl.data.api.NetworkModule
import com.dl.xvidpicdl.domain.model.CobaltRequest
import com.dl.xvidpicdl.domain.model.CobaltResponse
import com.dl.xvidpicdl.domain.model.MediaItem
import com.dl.xvidpicdl.domain.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.UUID

class MediaRepository {

    private val cobaltApi = NetworkModule.cobaltApi

    suspend fun extractMediaInfo(tweetUrl: String): Result<List<MediaItem>> = withContext(Dispatchers.IO) {
        try {
            val request = CobaltRequest(url = tweetUrl)
            val response = cobaltApi.getMediaInfo(request = request)

            when (response.status) {
                "redirect", "tunnel" -> {
                    val url = response.url ?: return@withContext Result.failure(
                        Exception("No URL in response")
                    )
                    val mediaItem = MediaItem(
                        id = UUID.randomUUID().toString(),
                        url = tweetUrl,
                        downloadUrl = url,
                        thumbnailUrl = null,
                        type = determineMediaType(url),
                        filename = response.filename ?: generateFilename(url)
                    )
                    Result.success(listOf(mediaItem))
                }

                "picker" -> {
                    val picker = response.picker ?: return@withContext Result.failure(
                        Exception("No picker items in response")
                    )
                    val mediaItems = picker.map { item ->
                        MediaItem(
                            id = UUID.randomUUID().toString(),
                            url = tweetUrl,
                            downloadUrl = item.url,
                            thumbnailUrl = item.thumb,
                            type = when (item.type) {
                                "video" -> MediaType.VIDEO
                                "gif" -> MediaType.GIF
                                else -> MediaType.IMAGE
                            },
                            filename = generateFilename(item.url)
                        )
                    }
                    Result.success(mediaItems)
                }

                "error" -> {
                    val errorCode = response.error?.code ?: "unknown"
                    Result.failure(Exception("Cobalt error: $errorCode"))
                }

                else -> {
                    Result.failure(Exception("Unknown response status: ${response.status}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun determineMediaType(url: String): MediaType {
        val lowercaseUrl = url.lowercase()
        return when {
            lowercaseUrl.contains(".mp4") || lowercaseUrl.contains("video") -> MediaType.VIDEO
            lowercaseUrl.contains(".gif") -> MediaType.GIF
            else -> MediaType.IMAGE
        }
    }

    private fun generateFilename(url: String): String {
        val timestamp = System.currentTimeMillis()
        val extension = when {
            url.contains(".mp4") -> "mp4"
            url.contains(".gif") -> "gif"
            url.contains(".png") -> "png"
            url.contains(".webp") -> "webp"
            else -> "jpg"
        }
        return "xvidpicdl_$timestamp.$extension"
    }
}
