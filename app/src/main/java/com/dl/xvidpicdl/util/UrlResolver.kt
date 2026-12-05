package com.dl.xvidpicdl.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

data class HttpProbeResult(
    val statusCode: Int,
    val locationHeader: String?,
    val htmlSnippet: String? = null
)

/**
 * Résout les liens courts, liens de partage (Facebook share, fb.watch, fb.me, t.co,
 * tiktok.com/t, instagram.com/share) et raccourcisseurs génériques vers leur URL canonique.
 */
object UrlResolver {

    private const val MAX_HOPS = 8
    private const val MAX_HTML_SNIPPET_BYTES = 65_536

    // Curl-like User-Agent gets clean 302 redirects on fb.watch and shorteners (bare Chrome UA triggers HTTP 400 on fb.watch)
    private const val LIGHTWEIGHT_USER_AGENT = "curl/8.0"
    private const val BROWSER_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    private val noRedirectClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Suit les redirections HTTP et normalise chaque étape jusqu'à obtenir une URL canonique.
     * En cas d'erreur réseau, retourne la meilleure URL normalisée connue sans lever d'exception.
     */
    suspend fun resolve(url: String): String = withContext(Dispatchers.IO) {
        resolveWithProbe(url, MAX_HOPS) { targetUrl ->
            probeHttp(targetUrl)
        }
    }

    fun resolveWithProbe(
        initialUrl: String,
        maxHops: Int = MAX_HOPS,
        probe: (String) -> HttpProbeResult?
    ): String {
        var current = UrlNormalizer.normalize(initialUrl)
        val visited = mutableSetOf(current)

        repeat(maxHops) {
            if (!PlatformDetector.needsUrlResolution(current)) {
                return current
            }

            val result = probe(current) ?: return current

            if (result.statusCode in 300..399 && !result.locationHeader.isNullOrBlank()) {
                val resolvedTarget = UrlNormalizer.resolveHttpUrl(current, result.locationHeader) ?: return current
                val normalizedNext = UrlNormalizer.normalize(resolvedTarget)
                if (UrlNormalizer.isAuthWallUrl(normalizedNext)) {
                    return current
                }
                if (!visited.add(normalizedNext)) {
                    return current
                }
                current = normalizedNext
                return@repeat
            }

            if (result.statusCode in 200..299 && !result.htmlSnippet.isNullOrBlank()) {
                val canonical = UrlNormalizer.extractCanonicalUrlFromHtml(result.htmlSnippet, current)
                if (canonical != null && visited.add(canonical)) {
                    current = canonical
                    return@repeat
                }
            }

            return current
        }

        return current
    }

    private fun probeHttp(url: String): HttpProbeResult? {
        val lightweight = executeProbe(url, browserHeaders = false)
        if (lightweight != null && lightweight.statusCode !in setOf(400, 403, 406)) {
            return lightweight
        }
        return executeProbe(url, browserHeaders = true) ?: lightweight
    }

    private fun executeProbe(url: String, browserHeaders: Boolean): HttpProbeResult? {
        return try {
            val requestBuilder = Request.Builder()
                .url(url)
                .get()

            if (browserHeaders) {
                requestBuilder
                    .header("User-Agent", BROWSER_USER_AGENT)
                    .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .header("Sec-Fetch-Dest", "document")
                    .header("Sec-Fetch-Mode", "navigate")
                    .header("Sec-Fetch-Site", "none")
                    .header("Sec-Fetch-User", "?1")
            } else {
                requestBuilder
                    .header("User-Agent", LIGHTWEIGHT_USER_AGENT)
                    .header("Accept", "text/html,application/xhtml+xml,*/*;q=0.8")
            }

            noRedirectClient.newCall(requestBuilder.build()).execute().use { response ->
                val code = response.code
                val location = response.header("Location")
                val htmlSnippet = if (code in 200..299) {
                    val contentType = response.header("Content-Type").orEmpty()
                    if (contentType.contains("html", ignoreCase = true) || contentType.isBlank()) {
                        readLimitedSnippet(response)
                    } else {
                        null
                    }
                } else {
                    null
                }
                HttpProbeResult(
                    statusCode = code,
                    locationHeader = location,
                    htmlSnippet = htmlSnippet
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun readLimitedSnippet(response: okhttp3.Response): String? {
        val body = response.body ?: return null
        val source = body.source()
        source.request(MAX_HTML_SNIPPET_BYTES.toLong())
        val buffer = source.buffer.clone()
        val toRead = minOf(buffer.size, MAX_HTML_SNIPPET_BYTES.toLong())
        return if (toRead > 0) buffer.readUtf8(toRead) else null
    }
}
