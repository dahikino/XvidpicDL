package com.dl.xvidpicdl.util

import com.dl.xvidpicdl.domain.model.MediaItem
import java.time.Instant
import java.util.Locale

data class XPostBundle(
    val rootRelativePath: String,
    val mediaRelativePath: String,
    val postTextFilename: String,
    val metadataFilename: String,
    val postTextContent: String,
    val sourceUrl: String,
    val postId: String,
    val authorHandle: String?,
    val authorName: String?
) {
    fun metadataJson(savedAtIso: String = Instant.now().toString()): String {
        return buildString {
            append("{")
            appendJsonField("platform", "X")
            append(",")
            appendJsonField("postId", postId)
            append(",")
            appendJsonField("sourceUrl", sourceUrl)
            append(",")
            appendJsonField("authorHandle", authorHandle)
            append(",")
            appendJsonField("authorName", authorName)
            append(",")
            appendJsonField("text", postTextContent.trimEnd())
            append(",")
            appendJsonField("mediaDirectory", "media")
            append(",")
            appendJsonField("savedAt", savedAtIso)
            append("}")
        }
    }

    private fun StringBuilder.appendJsonField(name: String, value: String?) {
        append("\"")
        append(name.escapeJson())
        append("\":")
        if (value == null) {
            append("null")
        } else {
            append("\"")
            append(value.escapeJson())
            append("\"")
        }
    }
}

object XPostBundleFormatter {
    private const val ROOT = "XvidpicDL/X_Posts"
    private val statusRegex = Regex("""(?:twitter\.com|x\.com)/(?:([^/?#]+)/)?(?:i/)?status/(\d+)""", RegexOption.IGNORE_CASE)

    fun from(mediaItem: MediaItem): XPostBundle? {
        val text = mediaItem.tweetText?.trimEnd().takeUnless { it.isNullOrBlank() } ?: return null
        val match = statusRegex.find(mediaItem.url) ?: return null
        val urlHandle = match.groupValues.getOrNull(1).orEmpty().takeUnless { it.equals("i", ignoreCase = true) }
        val postId = match.groupValues[2]
        val handle = mediaItem.tweetAuthorHandle?.takeIf { it.isNotBlank() } ?: urlHandle
        val safeHandle = handle?.sanitizePathPart()?.takeIf { it.isNotBlank() }
        val directoryName = safeHandle?.let { "${it}_$postId" } ?: "post_$postId"
        val root = "$ROOT/$directoryName"

        return XPostBundle(
            rootRelativePath = root,
            mediaRelativePath = "$root/media",
            postTextFilename = "post.txt",
            metadataFilename = "post.json",
            postTextContent = "$text\n",
            sourceUrl = mediaItem.url,
            postId = postId,
            authorHandle = handle,
            authorName = mediaItem.tweetAuthor?.takeIf { it.isNotBlank() }
        )
    }

    private fun String.sanitizePathPart(): String {
        return lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9_-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
            .take(48)
    }
}

private fun String.escapeJson(): String {
    return buildString {
        for (char in this@escapeJson) {
            when (char) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> {
                    if (char.code < 0x20) {
                        append("\\u")
                        append(char.code.toString(16).padStart(4, '0'))
                    } else {
                        append(char)
                    }
                }
            }
        }
    }
}
