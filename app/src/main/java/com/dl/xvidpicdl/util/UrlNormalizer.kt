package com.dl.xvidpicdl.util

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * Normalise et désencapsule les URLs de plateformes (notamment Facebook et YouTube Shorts)
 * pour produire des URLs canoniques compatibles avec yt-dlp et les APIs directes.
 */
object UrlNormalizer {

    private val FACEBOOK_REEL_REGEX = Regex("""^/reels?/(\d+)(?:/.*)?$""", RegexOption.IGNORE_CASE)
    private val FACEBOOK_WATCH_PATH_REGEX = Regex("""^/watch(/live)?/?$""", RegexOption.IGNORE_CASE)
    private val YOUTUBE_SHORTS_REGEX = Regex("""^/shorts/([a-zA-Z0-9_-]+)(?:/.*)?$""", RegexOption.IGNORE_CASE)
    private val DIGITS_REGEX = Regex("""^\d+$""")

    private val CANONICAL_LINK_PATTERNS = listOf(
        Regex("""<link\b[^>]*\brel\s*=\s*["']canonical["'][^>]*\bhref\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE),
        Regex("""<link\b[^>]*\bhref\s*=\s*["']([^"']+)["'][^>]*\brel\s*=\s*["']canonical["']""", RegexOption.IGNORE_CASE),
        Regex("""<meta\b[^>]*\bproperty\s*=\s*["']og:url["'][^>]*\bcontent\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE),
        Regex("""<meta\b[^>]*\bcontent\s*=\s*["']([^"']+)["'][^>]*\bproperty\s*=\s*["']og:url["']""", RegexOption.IGNORE_CASE),
        Regex("""<meta\b[^>]*\bhttp-equiv\s*=\s*["']refresh["'][^>]*\bcontent\s*=\s*["'][^"']*?url\s*=\s*([^"';\s]+)["']""", RegexOption.IGNORE_CASE)
    )

    fun normalize(rawUrl: String): String {
        var current = rawUrl.trim()
        if (current.isEmpty()) return current

        // Unwrap nested redirect wrappers (l.facebook.com, login/?next=, plugins/video.php?href=)
        repeat(4) {
            val unwrapped = unwrapRedirectWrapper(current) ?: return@repeat
            if (unwrapped == current) return@repeat
            current = unwrapped
        }

        return canonicalizeUrl(current)
    }

    fun extractCanonicalUrlFromHtml(html: String, baseUrl: String): String? {
        if (html.isBlank()) return null
        val normalizedBase = normalize(baseUrl)

        for (pattern in CANONICAL_LINK_PATTERNS) {
            val rawTarget = pattern.find(html)?.groupValues?.getOrNull(1)
                ?.replace("&amp;", "&")
                ?.trim()
                ?: continue

            val resolved = resolveHttpUrl(baseUrl, rawTarget) ?: continue
            val candidate = normalize(resolved)
            if (candidate == normalizedBase) continue
            if (isNonContentFacebookUrl(candidate)) continue
            return candidate
        }

        return null
    }

    private fun unwrapRedirectWrapper(url: String): String? {
        val uri = parseHttpUri(url) ?: return null
        val host = uri.host?.lowercase() ?: return null
        val path = uri.rawPath.orEmpty()
        val query = parseQueryParams(uri.rawQuery)

        // l.facebook.com/l.php?u=... / facebook.com/flx/warn/?u=...
        if (host == "l.facebook.com" || host == "lm.facebook.com" ||
            (isFacebookHost(host) && (path.equals("/l.php", ignoreCase = true) || path.startsWith("/flx/warn", ignoreCase = true)))
        ) {
            val target = query["u"] ?: return null
            return resolveHttpUrl(url, target)
        }

        // facebook.com/plugins/video.php?href=...
        if (isFacebookHost(host) && path.equals("/plugins/video.php", ignoreCase = true)) {
            val href = query["href"] ?: return null
            return resolveHttpUrl(url, href)
        }

        // facebook.com/login/?next=... or /login.php?next=...
        if (isFacebookHost(host) && (path.equals("/login", ignoreCase = true) ||
                path.equals("/login/", ignoreCase = true) ||
                path.equals("/login.php", ignoreCase = true))
        ) {
            val next = query["next"] ?: return null
            val resolvedNext = resolveHttpUrl("https://www.facebook.com/", next) ?: return null
            if (isNonContentFacebookUrl(resolvedNext)) return null
            return resolvedNext
        }

        return null
    }

    private fun canonicalizeUrl(url: String): String {
        val uri = parseHttpUri(url) ?: return url
        val host = uri.host?.lowercase() ?: return url
        val path = uri.rawPath.orEmpty()
        val query = parseQueryParams(uri.rawQuery)

        // Facebook canonicalization
        if (isFacebookHost(host) && host != "l.facebook.com" && host != "lm.facebook.com") {
            // /reels/<id> or /reel/<id> -> https://www.facebook.com/reel/<id>/
            val reelMatch = FACEBOOK_REEL_REGEX.matchEntire(path)
            if (reelMatch != null) {
                return "https://www.facebook.com/reel/${reelMatch.groupValues[1]}/"
            }

            // /watch/?...&v=<id> or /watch/live/?...&v=<id>
            val watchMatch = FACEBOOK_WATCH_PATH_REGEX.matchEntire(path)
            if (watchMatch != null) {
                val videoId = query["v"] ?: query["video_id"]
                if (videoId != null && DIGITS_REGEX.matches(videoId)) {
                    val liveSegment = if (watchMatch.groupValues[1].equals("/live", ignoreCase = true)) "/live" else ""
                    return "https://www.facebook.com/watch$liveSegment/?v=$videoId"
                }
            }

            // Mobile/web/regional Facebook subdomains -> www.facebook.com
            if (host != "www.facebook.com") {
                return rebuildUrl("https", "www.facebook.com", path, uri.rawQuery)
            }
        }

        // YouTube Shorts canonicalization (e.g. m.youtube.com/shorts/<id>?feature=share)
        if (host == "youtube.com" || host.endsWith(".youtube.com")) {
            val shortsMatch = YOUTUBE_SHORTS_REGEX.matchEntire(path)
            if (shortsMatch != null) {
                return "https://www.youtube.com/shorts/${shortsMatch.groupValues[1]}"
            }
        }

        return url
    }

    internal fun isAuthWallUrl(url: String): Boolean {
        val uri = parseHttpUri(url) ?: return false
        val path = uri.rawPath.orEmpty().lowercase()
        return path == "/login" ||
            path.startsWith("/login/") ||
            path.startsWith("/login.php") ||
            path.startsWith("/checkpoint") ||
            path.startsWith("/accounts/login")
    }

    private fun isNonContentFacebookUrl(url: String): Boolean {
        val uri = parseHttpUri(url) ?: return true
        val host = uri.host?.lowercase() ?: return true
        if (!isFacebookHost(host)) return false

        val path = uri.rawPath.orEmpty().lowercase()
        return path.isEmpty() ||
            path == "/" ||
            path.startsWith("/login") ||
            path.startsWith("/home.php") ||
            path.startsWith("/checkpoint") ||
            path.startsWith("/recover") ||
            path.startsWith("/reg") ||
            path.startsWith("/r.php") ||
            path.startsWith("/share/")
    }

    private fun isFacebookHost(host: String): Boolean {
        return host == "facebook.com" || host.endsWith(".facebook.com")
    }

    internal fun parseHttpUri(url: String): URI? {
        return try {
            val uri = URI(url)
            val scheme = uri.scheme?.lowercase()
            if (scheme == "http" || scheme == "https") uri else null
        } catch (_: Exception) {
            null
        }
    }

    internal fun resolveHttpUrl(baseUrl: String, target: String): String? {
        return try {
            val resolved = URI(baseUrl).resolve(target.trim())
            val scheme = resolved.scheme?.lowercase()
            if ((scheme == "http" || scheme == "https") && !resolved.host.isNullOrBlank()) {
                resolved.toString()
            } else {
                null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun parseQueryParams(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrBlank()) return emptyMap()
        val result = LinkedHashMap<String, String>()
        for (pair in rawQuery.split('&')) {
            if (pair.isEmpty()) continue
            val idx = pair.indexOf('=')
            val key = decodeUrlComponent(if (idx >= 0) pair.substring(0, idx) else pair)
            val value = if (idx >= 0) decodeUrlComponent(pair.substring(idx + 1)) else ""
            if (key.isNotEmpty() && !result.containsKey(key)) {
                result[key] = value
            }
        }
        return result
    }

    private fun decodeUrlComponent(value: String): String {
        return try {
            URLDecoder.decode(value, StandardCharsets.UTF_8.name())
        } catch (_: Exception) {
            value
        }
    }

    private fun rebuildUrl(scheme: String, host: String, rawPath: String, rawQuery: String?): String {
        val pathPart = rawPath.ifEmpty { "/" }
        return if (rawQuery.isNullOrEmpty()) {
            "$scheme://$host$pathPart"
        } else {
            "$scheme://$host$pathPart?$rawQuery"
        }
    }
}
