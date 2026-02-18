package com.dl.xvidpicdl.util

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.dl.xvidpicdl.data.api.NetworkModule
import com.dl.xvidpicdl.domain.model.DownloadStatus
import com.dl.xvidpicdl.domain.model.MediaItem
import com.dl.xvidpicdl.domain.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream

class DownloadManager(private val context: Context) {

    private val client = NetworkModule.downloadClient

    fun downloadMedia(mediaItem: MediaItem): Flow<MediaItem> = flow {
        emit(mediaItem.copy(status = DownloadStatus.DOWNLOADING, progress = 0))

        try {
            val request = Request.Builder()
                .url(mediaItem.downloadUrl)
                .build()

            val response = client.newCall(request).execute()

            if (!response.isSuccessful) {
                emit(mediaItem.copy(status = DownloadStatus.FAILED))
                return@flow
            }

            val body = response.body ?: run {
                emit(mediaItem.copy(status = DownloadStatus.FAILED))
                return@flow
            }

            val contentLength = body.contentLength()
            val inputStream = body.byteStream()

            val savedUri = saveToGallery(
                context = context,
                filename = mediaItem.filename,
                mediaType = mediaItem.type,
                inputStream = inputStream,
                contentLength = contentLength
            ) { progress ->
                // Progress updates would require a more complex callback mechanism
            }

            if (savedUri != null) {
                saveTweetText(mediaItem)
                emit(mediaItem.copy(status = DownloadStatus.COMPLETED, progress = 100, fileUri = savedUri))
            } else {
                emit(mediaItem.copy(status = DownloadStatus.FAILED))
            }

        } catch (e: Exception) {
            e.printStackTrace()
            emit(mediaItem.copy(status = DownloadStatus.FAILED))
        }
    }.flowOn(Dispatchers.IO)

    private fun saveToGallery(
        context: Context,
        filename: String,
        mediaType: MediaType,
        inputStream: java.io.InputStream,
        contentLength: Long,
        onProgress: (Int) -> Unit
    ): String? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // Use MediaStore for Android 10+
                val contentResolver = context.contentResolver

                val mimeType = when (mediaType) {
                    MediaType.VIDEO -> "video/mp4"
                    MediaType.GIF -> "image/gif"
                    MediaType.IMAGE -> "image/jpeg"
                }

                val collection = when (mediaType) {
                    MediaType.VIDEO -> MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    else -> MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                }

                val relativePath = when (mediaType) {
                    MediaType.VIDEO -> Environment.DIRECTORY_MOVIES + "/XvidpicDL"
                    else -> Environment.DIRECTORY_PICTURES + "/XvidpicDL"
                }

                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, filename)
                    put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }

                val uri = contentResolver.insert(collection, contentValues)
                    ?: return null

                contentResolver.openOutputStream(uri)?.use { outputStream ->
                    val buffer = ByteArray(8192)
                    var bytesRead: Int
                    var totalBytesRead = 0L

                    while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                        outputStream.write(buffer, 0, bytesRead)
                        totalBytesRead += bytesRead
                        if (contentLength > 0) {
                            val progress = ((totalBytesRead * 100) / contentLength).toInt()
                            onProgress(progress)
                        }
                    }
                }

                contentValues.clear()
                contentValues.put(MediaStore.MediaColumns.IS_PENDING, 0)
                contentResolver.update(uri, contentValues, null, null)

                uri.toString()
            } else {
                // Legacy storage for older Android versions
                val directory = when (mediaType) {
                    MediaType.VIDEO -> File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
                        "XvidpicDL"
                    )
                    else -> File(
                        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                        "XvidpicDL"
                    )
                }

                if (!directory.exists()) {
                    directory.mkdirs()
                }

                val file = File(directory, filename)
                FileOutputStream(file).use { outputStream ->
                    val buffer = ByteArray(8192)
                    var bytesRead: Int
                    var totalBytesRead = 0L

                    while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                        outputStream.write(buffer, 0, bytesRead)
                        totalBytesRead += bytesRead
                        if (contentLength > 0) {
                            val progress = ((totalBytesRead * 100) / contentLength).toInt()
                            onProgress(progress)
                        }
                    }
                }

                android.net.Uri.fromFile(file).toString()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    private fun saveTweetText(mediaItem: MediaItem) {
        val tweetText = mediaItem.tweetText
        if (tweetText.isNullOrBlank()) return

        try {
            val baseName = mediaItem.filename.substringBeforeLast('.')
            val txtFilename = "$baseName.txt"

            val content = buildString {
                val handle = mediaItem.tweetAuthorHandle
                val author = mediaItem.tweetAuthor
                if (handle != null || author != null) {
                    if (handle != null) append("@$handle")
                    if (author != null) append(" - $author")
                    append("\n\n")
                }
                append(tweetText)
                append("\n\nSource: ${mediaItem.url}")
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val contentResolver = context.contentResolver
                val contentValues = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, txtFilename)
                    put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                    put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/XvidpicDL")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }

                val uri = contentResolver.insert(
                    MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
                    contentValues
                ) ?: return

                contentResolver.openOutputStream(uri)?.use { it.write(content.toByteArray()) }

                contentValues.clear()
                contentValues.put(MediaStore.Downloads.IS_PENDING, 0)
                contentResolver.update(uri, contentValues, null, null)
            } else {
                val directory = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOCUMENTS),
                    "XvidpicDL"
                )
                if (!directory.exists()) directory.mkdirs()
                File(directory, txtFilename).writeText(content)
            }
        } catch (e: Exception) {
            android.util.Log.w("DownloadManager", "Failed to save tweet text: ${e.message}")
        }
    }
}
