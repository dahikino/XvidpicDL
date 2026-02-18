package com.dl.xvidpicdl.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

// fxtwitter API response models
@Serializable
data class FxTwitterResponse(
    val code: Int? = null,
    val message: String? = null,
    val tweet: FxTweet? = null
)

@Serializable
data class FxTweet(
    val url: String? = null,
    val text: String? = null,
    val author: FxAuthor? = null,
    val media: FxMedia? = null,
    val quote: FxTweet? = null  // Quoted tweet
)

@Serializable
data class FxAuthor(
    val name: String? = null,
    val screen_name: String? = null
)

@Serializable
data class FxMedia(
    val all: List<FxMediaItem>? = null,
    val photos: List<FxPhoto>? = null,
    val videos: List<FxVideo>? = null
)

@Serializable
data class FxMediaItem(
    val type: String? = null,
    val url: String? = null
)

@Serializable
data class FxPhoto(
    val url: String? = null
)

@Serializable
data class FxVideo(
    val url: String? = null,
    val thumbnail_url: String? = null,
    val duration: Double? = null  // Duration peut être décimal (ex: 142.315)
)

// TikWM API response models
@Serializable
data class TikWmResponse(
    val code: Int? = null,
    val msg: String? = null,
    val data: TikWmData? = null
)

@Serializable
data class TikWmData(
    val id: String? = null,
    val title: String? = null,
    val cover: String? = null,
    val duration: Int? = null,
    val play: String? = null,  // Video URL without watermark
    val wmplay: String? = null,  // Video URL with watermark
    val size: Long? = null,
    val wm_size: Long? = null
)

data class MediaItem(
    val id: String,
    val url: String,
    val downloadUrl: String,
    val thumbnailUrl: String?,
    val type: MediaType,
    val filename: String,
    val status: DownloadStatus = DownloadStatus.PENDING,
    val progress: Int = 0,
    val resolution: String = "Unknown",
    val qualityLabel: String = "",
    val fileUri: String? = null,  // URI du fichier téléchargé
    val tweetText: String? = null,
    val tweetAuthor: String? = null,
    val tweetAuthorHandle: String? = null
)

enum class MediaType {
    VIDEO,
    IMAGE,
    GIF
}

enum class DownloadStatus {
    PENDING,
    DOWNLOADING,
    COMPLETED,
    FAILED
}
