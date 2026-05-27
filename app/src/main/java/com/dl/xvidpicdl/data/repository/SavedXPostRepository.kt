package com.dl.xvidpicdl.data.repository

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import androidx.core.content.FileProvider
import com.dl.xvidpicdl.util.SavedXPost
import com.dl.xvidpicdl.util.SavedXPostBundleIndex
import com.dl.xvidpicdl.util.SavedXPostFileRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class SavedXPostRepository(private val context: Context) {

    suspend fun loadSavedPosts(): List<SavedXPost> = withContext(Dispatchers.IO) {
        val records = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            loadFromMediaStore()
        } else {
            loadFromLegacyDownloads()
        }
        SavedXPostBundleIndex.build(records)
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun loadFromMediaStore(): List<SavedXPostFileRecord> {
        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val projection = arrayOf(
            MediaStore.Downloads._ID,
            MediaStore.Downloads.DISPLAY_NAME,
            MediaStore.Downloads.MIME_TYPE,
            MediaStore.Downloads.RELATIVE_PATH,
            MediaStore.Downloads.DATE_MODIFIED
        )
        val records = mutableListOf<SavedXPostFileRecord>()

        context.contentResolver.query(
            collection,
            projection,
            "${MediaStore.Downloads.RELATIVE_PATH} LIKE ?",
            arrayOf("%XvidpicDL/X_Posts/%"),
            "${MediaStore.Downloads.DATE_MODIFIED} DESC"
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DISPLAY_NAME)
            val mimeColumn = cursor.getColumnIndexOrThrow(MediaStore.Downloads.MIME_TYPE)
            val pathColumn = cursor.getColumnIndexOrThrow(MediaStore.Downloads.RELATIVE_PATH)
            val modifiedColumn = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DATE_MODIFIED)

            while (cursor.moveToNext()) {
                val uri = ContentUris.withAppendedId(collection, cursor.getLong(idColumn))
                val displayName = cursor.getString(nameColumn) ?: continue
                val mimeType = cursor.getString(mimeColumn)
                val relativePath = cursor.getString(pathColumn) ?: continue
                records.add(
                    SavedXPostFileRecord(
                        uri = uri.toString(),
                        relativePath = relativePath,
                        displayName = displayName,
                        mimeType = mimeType,
                        modifiedAtMillis = cursor.getLong(modifiedColumn) * 1000,
                        textContent = if (displayName == "post.txt" || displayName == "post.json") {
                            context.contentResolver.openInputStream(uri)
                                ?.bufferedReader()
                                ?.use { it.readText() }
                        } else {
                            null
                        }
                    )
                )
            }
        }

        return records
    }

    private fun loadFromLegacyDownloads(): List<SavedXPostFileRecord> {
        val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val root = File(downloads, "XvidpicDL/X_Posts")
        if (!root.exists()) return emptyList()

        return root.walkTopDown()
            .filter { it.isFile }
            .map { file ->
                val relativePath = file.parentFile
                    ?.relativeTo(downloads)
                    ?.path
                    ?.replace(File.separatorChar, '/')
                    ?: ""
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                SavedXPostFileRecord(
                    uri = uri.toString(),
                    relativePath = relativePath,
                    displayName = file.name,
                    mimeType = mimeTypeFor(file),
                    modifiedAtMillis = file.lastModified(),
                    textContent = if (file.name == "post.txt" || file.name == "post.json") file.readText() else null
                )
            }
            .toList()
    }

    private fun mimeTypeFor(file: File): String {
        return when (file.extension.lowercase()) {
            "mp4", "mov", "m4v", "webm" -> "video/mp4"
            "gif" -> "image/gif"
            "png" -> "image/png"
            "jpg", "jpeg" -> "image/jpeg"
            "json" -> "application/json"
            "txt" -> "text/plain"
            else -> "application/octet-stream"
        }
    }
}
