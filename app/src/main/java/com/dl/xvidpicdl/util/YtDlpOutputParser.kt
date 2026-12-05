package com.dl.xvidpicdl.util

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

/**
 * Parse la sortie JSON (objet simple, playlist ou NDJSON) de yt-dlp sans dépendance Android
 * et formate des messages d'erreur clairs par plateforme.
 */
object YtDlpOutputParser {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val IMAGE_EXTENSIONS = setOf("jpg", "jpeg", "png", "webp", "gif")

    fun parse(rawOutput: String, originalUrl: String): YouTubeResult {
        val trimmed = rawOutput.trim()
        if (trimmed.isEmpty()) {
            return YouTubeResult.Error("Aucune donnée retournée par yt-dlp")
        }

        // First try parsing as a single JSON object (from --dump-single-json or single-line --dump-json)
        val singleObject = tryParseJsonObject(trimmed)
        if (singleObject != null) {
            return parseRootObject(singleObject, originalUrl)
        }

        // Fallback: parse NDJSON lines (skipping any non-JSON warning/log lines)
        val parsedObjects = trimmed.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("{") && it.endsWith("}") }
            .mapNotNull { tryParseJsonObject(it) }
            .toList()

        return when {
            parsedObjects.isEmpty() -> YouTubeResult.Error("Erreur de parsing: sortie yt-dlp invalide")
            parsedObjects.size == 1 -> parseRootObject(parsedObjects.first(), originalUrl)
            else -> YouTubeResult.SuccessMultiple(parsedObjects.map { parseSingleEntry(it, originalUrl) })
        }
    }

    fun formatError(platformName: String, rawMessage: String?, hasCookies: Boolean): String {
        val cleaned = cleanRawError(rawMessage)
        val lower = cleaned.lowercase()

        if (platformName.equals("Facebook", ignoreCase = true) && !hasCookies) {
            val looksAuthOrParseBlocked = lower.contains("cannot parse data") ||
                lower.contains("login") ||
                lower.contains("cookies") ||
                lower.contains("registered users") ||
                lower.contains("private") ||
                lower.contains("sign in") ||
                lower.contains("no video formats") ||
                lower.contains("unsupported url") ||
                lower.contains("403")
            if (looksAuthOrParseBlocked) {
                return "Vidéo Facebook inaccessible ou privée. Essayez d'ajouter un fichier cookies Facebook dans les paramètres (ou vérifiez que le lien est public)."
            }
        }

        return if (cleaned.isNotBlank()) {
            "Erreur $platformName : $cleaned"
        } else {
            "Erreur $platformName : Extraction échouée"
        }
    }

    private fun parseRootObject(obj: JsonObject, originalUrl: String): YouTubeResult {
        val type = obj.optString("_type")
        if (type == "playlist" || type == "multi_video") {
            val entries = obj["entries"] as? JsonArray
            if (entries != null && entries.isNotEmpty()) {
                val items = entries.mapNotNull { it as? JsonObject }
                    .map { parseSingleEntry(it, originalUrl) }
                if (items.isNotEmpty()) {
                    return if (items.size == 1) {
                        YouTubeResult.Success(items.first())
                    } else {
                        YouTubeResult.SuccessMultiple(items)
                    }
                }
            }
        }

        return YouTubeResult.Success(parseSingleEntry(obj, originalUrl))
    }

    private fun parseSingleEntry(obj: JsonObject, originalUrl: String): YouTubeMedia {
        val title = obj.optString("title").ifBlank { "Media" }
        val uploader = obj.optString("uploader").ifBlank { obj.optString("channel") }
        val uploaderId = obj.optString("uploader_id").ifBlank { obj.optString("channel_id") }.ifBlank { null }
        val description = obj.optString("description").takeIf { it.isNotBlank() }
        val thumbnail = obj.optString("thumbnail").takeIf { it.isNotBlank() }
        val duration = obj.optLong("duration")
        val ext = obj.optString("ext").ifBlank { "mp4" }.lowercase()
        val directUrl = obj.optString("url").takeIf { it.isNotBlank() }
        val webpageUrl = obj.optString("webpage_url")
            .takeIf { it.isNotBlank() }
            ?.let { UrlNormalizer.normalize(it) }
            ?: originalUrl

        val formats = obj["formats"] as? JsonArray
        val bestHeight = maxOf(findBestHeight(formats), obj.optInt("height"))
        val qualityLabel = resolveQualityLabel(ext, bestHeight, formats)

        return YouTubeMedia(
            url = webpageUrl,
            title = title,
            uploader = uploader,
            uploaderId = uploaderId,
            description = description,
            thumbnail = thumbnail,
            duration = duration,
            height = bestHeight,
            qualityLabel = qualityLabel,
            ext = ext,
            directUrl = directUrl
        )
    }

    private fun findBestHeight(formats: JsonArray?): Int {
        if (formats == null) return 0
        var bestHeight = 0
        for (element in formats) {
            val format = element as? JsonObject ?: continue
            val vcodec = format.optString("vcodec")
            val height = format.optInt("height")
            if (!vcodec.equals("none", ignoreCase = true) && height > bestHeight) {
                bestHeight = height
            }
        }
        return bestHeight
    }

    private fun resolveQualityLabel(ext: String, bestHeight: Int, formats: JsonArray?): String {
        if (ext in IMAGE_EXTENSIONS) return "Image"
        return when {
            bestHeight >= 2160 -> "4K"
            bestHeight >= 1440 -> "2K"
            bestHeight >= 1080 -> "1080p"
            bestHeight >= 720 -> "720p"
            bestHeight >= 480 -> "480p"
            bestHeight > 0 -> "${bestHeight}p"
            else -> inferLabelFromFormatIds(formats)
        }
    }

    private fun inferLabelFromFormatIds(formats: JsonArray?): String {
        if (formats == null) return ""
        val ids = formats.mapNotNull { (it as? JsonObject)?.optString("format_id")?.lowercase() }.toSet()
        return when {
            "hd" in ids -> "HD"
            "sd" in ids -> "SD"
            else -> ""
        }
    }

    private fun cleanRawError(rawMessage: String?): String {
        if (rawMessage.isNullOrBlank()) return ""
        val firstLine = rawMessage.lineSequence()
            .map { it.trim() }
            .firstOrNull { it.isNotEmpty() }
            .orEmpty()
        return firstLine
            .substringBefore("; please report this issue")
            .removePrefix("ERROR:")
            .trim()
    }

    private fun tryParseJsonObject(text: String): JsonObject? {
        return try {
            json.parseToJsonElement(text) as? JsonObject
        } catch (_: Exception) {
            null
        }
    }

    private fun JsonObject.optString(key: String): String {
        val primitive = this[key] as? JsonPrimitive ?: return ""
        return primitive.contentOrNull ?: ""
    }

    private fun JsonObject.optInt(key: String): Int {
        val primitive = this[key] as? JsonPrimitive ?: return 0
        return primitive.intOrNull ?: primitive.doubleOrNull?.toInt() ?: 0
    }

    private fun JsonObject.optLong(key: String): Long {
        val primitive = this[key] as? JsonPrimitive ?: return 0L
        return primitive.longOrNull ?: primitive.doubleOrNull?.toLong() ?: 0L
    }
}
