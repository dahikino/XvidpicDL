package com.dl.xvidpicdl.util

data class SavedXPost(
    val id: String,
    val rootRelativePath: String,
    val text: String,
    val media: List<SavedXPostMedia>,
    val sourceUrl: String?,
    val authorHandle: String?,
    val authorName: String?,
    val savedAt: String?,
    val modifiedAtMillis: Long
)

data class SavedXPostMedia(
    val uri: String,
    val filename: String,
    val mimeType: String
)

data class SavedXPostFileRecord(
    val uri: String,
    val relativePath: String,
    val displayName: String,
    val mimeType: String?,
    val modifiedAtMillis: Long,
    val textContent: String?
)

object SavedXPostBundleIndex {
    private const val ROOT = "XvidpicDL/X_Posts"
    private const val POST_TEXT = "post.txt"
    private const val POST_METADATA = "post.json"

    fun build(records: List<SavedXPostFileRecord>): List<SavedXPost> {
        return records
            .mapNotNull { record -> record.rootRelativePath()?.let { it to record } }
            .groupBy(keySelector = { it.first }, valueTransform = { it.second })
            .mapNotNull { (root, groupRecords) -> groupToPost(root, groupRecords) }
            .sortedByDescending { it.modifiedAtMillis }
    }

    private fun groupToPost(rootRelativePath: String, records: List<SavedXPostFileRecord>): SavedXPost? {
        val postText = records
            .firstOrNull { it.displayName == POST_TEXT }
            ?.textContent
            ?.trim()
            .takeUnless { it.isNullOrBlank() }
            ?: return null

        val metadata = records
            .firstOrNull { it.displayName == POST_METADATA }
            ?.textContent
            ?.let { parseMetadata(it) }

        val media = records
            .filter { it.relativePath.normalizedRelativePath() == "$rootRelativePath/media" }
            .filterNot { it.displayName == POST_TEXT || it.displayName == POST_METADATA }
            .map {
                SavedXPostMedia(
                    uri = it.uri,
                    filename = it.displayName,
                    mimeType = it.mimeType ?: "application/octet-stream"
                )
            }
            .sortedBy { it.filename }

        return SavedXPost(
            id = rootRelativePath.substringAfterLast('/'),
            rootRelativePath = rootRelativePath,
            text = postText,
            media = media,
            sourceUrl = metadata?.sourceUrl,
            authorHandle = metadata?.authorHandle,
            authorName = metadata?.authorName,
            savedAt = metadata?.savedAt,
            modifiedAtMillis = records.maxOfOrNull { it.modifiedAtMillis } ?: 0L
        )
    }

    private fun SavedXPostFileRecord.rootRelativePath(): String? {
        val normalized = relativePath.normalizedRelativePath()
        if (!normalized.startsWith("$ROOT/")) return null

        val bundleName = normalized.removePrefix("$ROOT/").substringBefore('/').takeIf { it.isNotBlank() }
            ?: return null
        return "$ROOT/$bundleName"
    }

    private fun String.normalizedRelativePath(): String {
        return trim('/')
            .removePrefix("Download/")
            .removePrefix("Downloads/")
            .trim('/')
    }

    private fun parseMetadata(jsonText: String): SavedXPostMetadata? {
        return SavedXPostMetadata(
            sourceUrl = jsonText.jsonString("sourceUrl"),
            authorHandle = jsonText.jsonString("authorHandle"),
            authorName = jsonText.jsonString("authorName"),
            savedAt = jsonText.jsonString("savedAt")
        )
    }

    private fun String.jsonString(name: String): String? {
        val pattern = Regex(""""${Regex.escape(name)}"\s*:\s*"((?:\\.|[^"\\])*)"""")
        return pattern.find(this)
            ?.groupValues
            ?.get(1)
            ?.unescapeJsonString()
            ?.takeIf { it.isNotBlank() }
    }

    private fun String.unescapeJsonString(): String {
        return replace("\\\"", "\"")
            .replace("\\\\", "\\")
            .replace("\\n", "\n")
            .replace("\\r", "\r")
            .replace("\\t", "\t")
    }

    private data class SavedXPostMetadata(
        val sourceUrl: String?,
        val authorHandle: String?,
        val authorName: String?,
        val savedAt: String?
    )
}
