package com.dl.xvidpicdl.util

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import java.io.File
import java.util.Collections

object XPostBundleStorage {
    private val savedBundlePaths = Collections.synchronizedSet(mutableSetOf<String>())

    fun savePostFilesOnce(context: Context, bundle: XPostBundle) {
        if (!savedBundlePaths.add(bundle.rootRelativePath)) return

        saveTextToDownloads(
            context = context,
            relativePath = bundle.rootRelativePath,
            filename = bundle.postTextFilename,
            mimeType = "text/plain",
            content = bundle.postTextContent
        )
        saveTextToDownloads(
            context = context,
            relativePath = bundle.rootRelativePath,
            filename = bundle.metadataFilename,
            mimeType = "application/json",
            content = bundle.metadataJson()
        )
    }

    fun saveTextToDownloads(
        context: Context,
        relativePath: String,
        filename: String,
        mimeType: String,
        content: String
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val contentResolver = context.contentResolver
            val contentValues = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, filename)
                put(MediaStore.Downloads.MIME_TYPE, mimeType)
                put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/" + relativePath)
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
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                relativePath
            )
            if (!directory.exists()) directory.mkdirs()
            File(directory, filename).writeText(content)
        }
    }
}
