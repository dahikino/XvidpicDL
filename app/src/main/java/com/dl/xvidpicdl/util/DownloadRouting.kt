package com.dl.xvidpicdl.util

import com.dl.xvidpicdl.domain.model.MediaType

object DownloadRouting {

    fun shouldUseYtDlp(
        platform: PlatformDetector.Platform,
        mediaType: MediaType,
        hasCookies: Boolean,
        downloadUrl: String
    ): Boolean {
        if (mediaType != MediaType.VIDEO) {
            return false
        }

        return when (platform) {
            PlatformDetector.Platform.YOUTUBE,
            PlatformDetector.Platform.FACEBOOK,
            PlatformDetector.Platform.INSTAGRAM -> true

            PlatformDetector.Platform.TWITTER -> hasCookies && !isDirectTwitterVideoUrl(downloadUrl)
            PlatformDetector.Platform.TIKTOK -> hasCookies
            else -> false
        }
    }

    fun createTempFilename(mediaId: String, extension: String = "mp4"): String {
        val safeMediaId = mediaId.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "media" }
        return "yt_${safeMediaId}_${System.nanoTime()}.$extension"
    }

    private fun isDirectTwitterVideoUrl(downloadUrl: String): Boolean {
        return downloadUrl.contains("video.twimg.com/", ignoreCase = true)
    }
}
