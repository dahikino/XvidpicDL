package com.dl.xvidpicdl.util

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.dl.xvidpicdl.data.preferences.AppPreferences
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

    private val appPreferences = AppPreferences(context)

    companion object {
        // Format: meilleure vidéo >=1080p + meilleur audio, avec fallbacks
        private const val FORMAT_SELECTOR = "bestvideo[height>=1080][ext=mp4]+bestaudio[ext=m4a]/bestvideo[height>=1080]+bestaudio/best[height>=1080]/bestvideo+bestaudio/best"
    }

    fun downloadMedia(mediaItem: MediaItem): Flow<MediaItem> = flow {
        emit(mediaItem.copy(status = DownloadStatus.DOWNLOADING, progress = 0))

        try {
            YoutubeDLInitializer.initialize(context)

            val tempDir = File(context.cacheDir, "youtube_downloads")
            if (!tempDir.exists()) {
                tempDir.mkdirs()
            }

            val tempFilename = "yt_${System.currentTimeMillis()}.mp4"
            val tempFile = File(tempDir, tempFilename)

            android.util.Log.d("YouTubeDL", "Téléchargement: ${mediaItem.downloadUrl}")

            // Prepare cookies file if configured
            val cookiesFile = prepareCookiesFile()

            val request = YoutubeDLRequest(mediaItem.downloadUrl).apply {
                addOption("-f", FORMAT_SELECTOR)
                addOption("-o", tempFile.absolutePath)
                addOption("--no-playlist")
                addOption("--no-warnings")
                addOption("--no-check-certificates")
                addOption("--merge-output-format", "mp4")
                addOption("--extractor-args", "youtube:player_client=android")

                // Add cookies if available
                cookiesFile?.let { file ->
                    android.util.Log.d("YouTubeDL", "Using cookies file: ${file.absolutePath}")
                    addOption("--cookies", file.absolutePath)
                }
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
            val savedUri = saveToGallery(tempFile, mediaItem.filename)
            tempFile.delete()

            if (savedUri != null) {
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

    private fun saveToGallery(sourceFile: File, filename: String): String? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val contentResolver = context.contentResolver
                val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)

                val contentValues = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, filename)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/XvidpicDL")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }

                val uri = contentResolver.insert(collection, contentValues) ?: return null

                contentResolver.openOutputStream(uri)?.use { outputStream ->
                    sourceFile.inputStream().use { inputStream ->
                        inputStream.copyTo(outputStream)
                    }
                }

                contentValues.clear()
                contentValues.put(MediaStore.Video.Media.IS_PENDING, 0)
                contentResolver.update(uri, contentValues, null, null)

                uri.toString()
            } else {
                val directory = File(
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

    /**
     * Copies cookies from content Uri to a temp file for yt-dlp
     */
    private fun prepareCookiesFile(): File? {
        val cookiesUriString = appPreferences.getCookiesPath() ?: return null

        return try {
            val cookiesUri = Uri.parse(cookiesUriString)
            val cookiesDir = File(context.cacheDir, "cookies")
            if (!cookiesDir.exists()) {
                cookiesDir.mkdirs()
            }

            val tempCookiesFile = File(cookiesDir, "cookies.txt")

            context.contentResolver.openInputStream(cookiesUri)?.use { inputStream ->
                tempCookiesFile.outputStream().use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
            }

            if (tempCookiesFile.exists() && tempCookiesFile.length() > 0) {
                tempCookiesFile
            } else {
                android.util.Log.w("YouTubeDL", "Cookies file is empty or not found")
                null
            }
        } catch (e: Exception) {
            android.util.Log.e("YouTubeDL", "Failed to prepare cookies file: ${e.message}", e)
            null
        }
    }
}
