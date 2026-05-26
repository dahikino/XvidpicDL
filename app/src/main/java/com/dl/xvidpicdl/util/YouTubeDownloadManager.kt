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
 * Gestionnaire de téléchargement spécialisé pour YouTube
 * Utilise yt-dlp pour télécharger et fusionner vidéo+audio en haute qualité (1080p+)
 */
class YouTubeDownloadManager(private val context: Context) {

    companion object {
        // Format: meilleure vidéo >=1080p + meilleur audio, avec fallbacks
        private const val FORMAT_SELECTOR = "bestvideo[height>=1080][ext=mp4]+bestaudio[ext=m4a]/bestvideo[height>=1080]+bestaudio/best[height>=1080]/bestvideo+bestaudio/best"
    }

    fun downloadMedia(mediaItem: MediaItem, cookiesFilePath: String? = null): Flow<MediaItem> = flow {
        emit(mediaItem.copy(status = DownloadStatus.DOWNLOADING, progress = 0))

        try {
            YoutubeDLInitializer.initialize(context)

            val tempDir = File(context.cacheDir, "youtube_downloads")
            if (!tempDir.exists()) {
                tempDir.mkdirs()
            }

            val tempFilename = DownloadRouting.createTempFilename(mediaItem.id)
            val tempFile = File(tempDir, tempFilename)

            android.util.Log.d("YouTubeDL", "Téléchargement: ${mediaItem.downloadUrl}")
            if (cookiesFilePath != null) {
                android.util.Log.d("YouTubeDL", "Utilisation cookies: $cookiesFilePath")
            }

            val request = YoutubeDLRequest(mediaItem.downloadUrl).apply {
                addOption("-f", FORMAT_SELECTOR)
                addOption("-o", tempFile.absolutePath)
                addOption("--no-playlist")
                addOption("--no-warnings")
                addOption("--no-check-certificates")
                addOption("--merge-output-format", "mp4")
                addOption("--extractor-args", "youtube:player_client=android")
                // Add cookies file if provided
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

            if (!tempFile.exists()) {
                android.util.Log.e("YouTubeDL", "Fichier temp introuvable")
                emit(mediaItem.copy(status = DownloadStatus.FAILED))
                return@flow
            }

            android.util.Log.d("YouTubeDL", "Déplacement vers galerie...")
            val xPostBundle = XPostBundleFormatter.from(mediaItem)
            val savedUri = saveToGallery(tempFile, mediaItem.filename, xPostBundle)
            tempFile.delete()

            if (savedUri != null) {
                if (xPostBundle != null) {
                    XPostBundleStorage.savePostFilesOnce(context, xPostBundle)
                }
                android.util.Log.d("YouTubeDL", "Sauvegardé: $savedUri")
                emit(mediaItem.copy(status = DownloadStatus.COMPLETED, progress = 100, fileUri = savedUri))
            } else {
                emit(mediaItem.copy(status = DownloadStatus.FAILED))
            }

        } catch (e: Exception) {
            android.util.Log.e("YouTubeDL", "Erreur: ${e.message}", e)
            emit(mediaItem.copy(status = DownloadStatus.FAILED))
        }
    }.flowOn(Dispatchers.IO)

    private fun saveToGallery(sourceFile: File, filename: String, xPostBundle: XPostBundle?): String? {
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
                    put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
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
