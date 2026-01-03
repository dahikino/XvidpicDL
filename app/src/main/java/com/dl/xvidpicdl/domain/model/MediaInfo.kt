package com.dl.xvidpicdl.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class CobaltRequest(
    val url: String,
    val videoQuality: String = "1080",
    val audioFormat: String = "mp3",
    val filenameStyle: String = "basic",
    val downloadMode: String = "auto",
    val twitterGif: Boolean = true
)

@Serializable
data class CobaltResponse(
    val status: String,
    val url: String? = null,
    val picker: List<PickerItem>? = null,
    val filename: String? = null,
    val error: CobaltError? = null
)

@Serializable
data class PickerItem(
    val type: String,
    val url: String,
    val thumb: String? = null
)

@Serializable
data class CobaltError(
    val code: String? = null
)

data class MediaItem(
    val id: String,
    val url: String,
    val downloadUrl: String,
    val thumbnailUrl: String?,
    val type: MediaType,
    val filename: String,
    val status: DownloadStatus = DownloadStatus.PENDING,
    val progress: Int = 0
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
