package com.dl.xvidpicdl.util

import com.dl.xvidpicdl.domain.model.MediaType

object DownloadRouting {

    private const val FFMPEG_FORMAT_SELECTOR =
        "bestvideo[height>=1080][ext=mp4]+bestaudio[ext=m4a]/" +
            "bestvideo[height>=1080]+bestaudio/" +
            "best[height>=1080]/" +
            "bestvideo[ext=mp4]+bestaudio[ext=m4a]/" +
            "bestvideo+bestaudio/" +
            "best[ext=mp4]/best"

    private const val PROGRESSIVE_FORMAT_SELECTOR =
        "best[vcodec!=none][acodec!=none][ext=mp4]/best[ext=mp4]/best"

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

    fun formatSelector(hasFfmpeg: Boolean): String {
        return if (hasFfmpeg) FFMPEG_FORMAT_SELECTOR else PROGRESSIVE_FORMAT_SELECTOR
    }

    fun shouldMergeOutput(hasFfmpeg: Boolean): Boolean = hasFfmpeg

    /**
     * Pour un média unique, passe l'URL de la page canonique à yt-dlp afin d'utiliser
     * l'extracteur natif (meilleure qualité 1080p+, fusion audio/vidéo et gestion des cookies)
     * plutôt qu'une URL CDN directe potentiellement en 360p ou expirée.
     * Pour un carrousel multi-éléments, conserve l'URL directe propre à chaque élément.
     */
    fun ytDlpTargetUrl(pageUrl: String, downloadUrl: String, isMultiItem: Boolean = false): String {
        if (!isMultiItem && pageUrl.isNotBlank()) {
            return pageUrl
        }
        return downloadUrl.ifBlank { pageUrl }
    }

    fun createTempFilename(mediaId: String, extension: String = "mp4"): String {
        val safeMediaId = mediaId.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "media" }
        return "yt_${safeMediaId}_${System.nanoTime()}.$extension"
    }

    fun createTempDirName(mediaId: String): String {
        val safeMediaId = mediaId.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "media" }
        return "job_${safeMediaId}_${System.nanoTime()}"
    }

    private fun isDirectTwitterVideoUrl(downloadUrl: String): Boolean {
        return downloadUrl.contains("video.twimg.com/", ignoreCase = true)
    }
}
