package com.dl.xvidpicdl.util

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.dl.xvidpicdl.domain.model.DownloadStatus
import com.dl.xvidpicdl.domain.model.MediaItem
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File

/**
 * Gestionnaire de téléchargement via yt-dlp (YouTube, Shorts, Facebook, Instagram, fallback authentifié).
 * Fusionne vidéo+audio en haute qualité (1080p+) via FFmpeg lorsque disponible, avec repli progressif sûr.
 */
class YouTubeDownloadManager(private val context: Context) {

    fun downloadMedia(
        mediaItem: MediaItem,
        cookiesFilePath: String? = null,
        isMultiItem: Boolean = false
    ): Flow<MediaItem> = flow {
        emit(mediaItem.copy(status = DownloadStatus.DOWNLOADING, progress = 0))

        var jobDir: File? = null
        try {
            YoutubeDLInitializer.initialize(context)
            val hasFfmpeg = YoutubeDLInitializer.isFfmpegAvailable()

            val tempRoot = File(context.cacheDir, "youtube_downloads")
            if (!tempRoot.exists()) {
                tempRoot.mkdirs()
            }

            jobDir = File(tempRoot, DownloadRouting.createTempDirName(mediaItem.id)).apply {
                mkdirs()
            }

            val targetUrl = DownloadRouting.ytDlpTargetUrl(
                pageUrl = mediaItem.url,
                downloadUrl = mediaItem.downloadUrl,
                isMultiItem = isMultiItem
            )
            val outputTemplate = File(jobDir, "media.%(ext)s").absolutePath
            val formatSelector = DownloadRouting.formatSelector(hasFfmpeg)

            android.util.Log.d("YouTubeDL", "Téléchargement (ffmpeg=$hasFfmpeg): $targetUrl")
            if (cookiesFilePath != null) {
                android.util.Log.d("YouTubeDL", "Utilisation cookies: $cookiesFilePath")
            }

            val request = YoutubeDLRequest(targetUrl).apply {
                addOption("-f", formatSelector)
                addOption("-o", outputTemplate)
                addOption("--no-playlist")
                addOption("--no-warnings")
                addOption("--no-check-certificates")
                if (DownloadRouting.shouldMergeOutput(hasFfmpeg)) {
                    addOption("--merge-output-format", "mp4")
                }
                cookiesFilePath?.let { addOption("--cookies", it) }
            }

            val response = YoutubeDL.getInstance().execute(request) { progress, _, _ ->
                android.util.Log.d("YouTubeDL", "Progression: ${progress.toInt()}%")
            }

            if (response.exitCode != 0) {
                android.util.Log.e("YouTubeDL", "Échec: ${response.err}")
                emit(mediaItem.copy(status = DownloadStatus.FAILED))
                return@flow
            }

            val downloadedFile = findDownloadedMediaFile(jobDir)
            if (downloadedFile == null || !downloadedFile.exists() || downloadedFile.length() == 0L) {
                android.util.Log.e("YouTubeDL", "Fichier téléchargé introuvable dans ${jobDir.absolutePath}")
                emit(mediaItem.copy(status = DownloadStatus.FAILED))
                return@flow
            }

            val finalExt = downloadedFile.extension.lowercase().ifBlank { "mp4" }
            val finalFilename = replaceExtension(mediaItem.filename, finalExt)
            val mimeType = mimeTypeForExtension(finalExt)

            android.util.Log.d("YouTubeDL", "Déplacement vers galerie: $finalFilename ($mimeType)")
            val xPostBundle = XPostBundleFormatter.from(mediaItem)
            val savedUri = saveToGallery(downloadedFile, finalFilename, mimeType, xPostBundle)

            if (savedUri != null) {
                if (xPostBundle != null) {
                    XPostBundleStorage.savePostFilesOnce(context, xPostBundle)
                }
                android.util.Log.d("YouTubeDL", "Sauvegardé: $savedUri")
                emit(
                    mediaItem.copy(
                        filename = finalFilename,
                        status = DownloadStatus.COMPLETED,
                        progress = 100,
                        fileUri = savedUri
                    )
                )
            } else {
                emit(mediaItem.copy(status = DownloadStatus.FAILED))
            }

        } catch (e: Exception) {
            android.util.Log.e("YouTubeDL", "Erreur: ${e.message}", e)
            emit(mediaItem.copy(status = DownloadStatus.FAILED))
        } finally {
            jobDir?.deleteRecursively()
        }
    }.flowOn(Dispatchers.IO)

    private fun findDownloadedMediaFile(jobDir: File): File? {
        val candidates = jobDir.listFiles()
            ?.filter { file ->
                file.isFile &&
                    !file.name.endsWith(".part", ignoreCase = true) &&
                    !file.name.endsWith(".ytdl", ignoreCase = true)
            }
            .orEmpty()
        return candidates.firstOrNull { it.extension.equals("mp4", ignoreCase = true) }
            ?: candidates.maxByOrNull { it.length() }
    }

    private fun replaceExtension(filename: String, newExt: String): String {
        val base = filename.substringBeforeLast('.', filename)
        return "$base.$newExt"
    }

    private fun mimeTypeForExtension(ext: String): String {
        return when (ext.lowercase()) {
            "webm" -> "video/webm"
            "mkv" -> "video/x-matroska"
            "mov" -> "video/quicktime"
            else -> "video/mp4"
        }
    }

    private fun saveToGallery(
        sourceFile: File,
        filename: String,
        mimeType: String,
        xPostBundle: XPostBundle?
    ): String? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val contentResolver = context.contentResolver
                val collection = if (xPostBundle != null) {
                    MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                } else {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                }
                val relativePath = xPostBundle?.let {
                    Environment.DIRECTORY_DOWNLOADS + "/" + it.mediaRelativePath
                } ?: Environment.DIRECTORY_MOVIES + "/XvidpicDL"

                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }

                val uri = contentResolver.insert(collection, contentValues) ?: return null

                contentResolver.openOutputStream(uri)?.use { outputStream ->
                    sourceFile.inputStream().use { inputStream ->
                        inputStream.copyTo(outputStream)
                    }
                }

                contentValues.clear()
                contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                contentResolver.update(uri, contentValues, null, null)

                uri.toString()
            } else {
                val directory = xPostBundle?.let {
                    File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                        it.mediaRelativePath
                    )
                } ?: File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                    "XvidpicDL"
                )
                if (!directory.exists()) {
                    directory.mkdirs()
                }

                val destFile = File(directory, filename)
                sourceFile.copyTo(destFile, overwrite = true)

                android.net.Uri.fromFile(destFile).toString()
            }
        } catch (e: Exception) {
            android.util.Log.e("YouTubeDL", "Erreur sauvegarde: ${e.message}", e)
            null
        }
    }
}
