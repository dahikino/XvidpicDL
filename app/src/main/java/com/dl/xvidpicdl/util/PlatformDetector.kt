package com.dl.xvidpicdl.util

/**
 * Détecte et valide les URLs des différentes plateformes supportées
 */
object PlatformDetector {

    enum class Platform(val displayName: String, val icon: String) {
        TWITTER("Twitter/X", "𝕏"),
        TIKTOK("TikTok", "🎵"),
        YOUTUBE("YouTube", "▶"),
        FACEBOOK("Facebook", "📘"),
        INSTAGRAM("Instagram", "📷"),
        UNKNOWN("Inconnue", "❓")
    }

    private val SHORTENER_DOMAINS = setOf(
        "bit.ly",
        "bitly.com",
        "tinyurl.com",
        "rb.gy",
        "ow.ly",
        "is.gd",
        "v.gd",
        "cutt.ly",
        "shorturl.at",
        "goo.gl",
        "buff.ly",
        "rebrand.ly",
        "tiny.cc",
        "dlvr.it",
        "lnkd.in",
        "t.ly",
        "s.id",
        "x.co",
        "bit.do",
        "short.io",
        "bl.ink",
        "ift.tt",
        "trib.al",
        "spr.ly",
        "urlz.fr",
        "lc.cx"
    )

    private val HOST_REGEX = Regex("""^[a-z0-9](?:[a-z0-9-]*[a-z0-9])?(?:\.[a-z0-9](?:[a-z0-9-]*[a-z0-9])?)+$""")

    private val TWITTER_PATTERNS = listOf(
        Regex("""(?:[\w-]+\.)?(?:twitter\.com|x\.com)/[^/\s]+/status/\d+""", RegexOption.IGNORE_CASE),
        Regex("""(?:[\w-]+\.)?(?:twitter\.com|x\.com)/i/(?:web/)?status/\d+""", RegexOption.IGNORE_CASE),
        Regex("""(?:^|://)t\.co/[a-zA-Z0-9]+""", RegexOption.IGNORE_CASE)
    )

    private val TIKTOK_PATTERNS = listOf(
        Regex("""(?:[\w-]+\.)?tiktok\.com/@[^/\s]+/(?:video|photo)/\d+""", RegexOption.IGNORE_CASE),
        Regex("""(?:[\w-]+\.)?tiktok\.com/t/[a-zA-Z0-9_-]+""", RegexOption.IGNORE_CASE),
        Regex("""m\.tiktok\.com/v/\d+""", RegexOption.IGNORE_CASE),
        Regex("""(?:vm|vt)\.tiktok\.com/[a-zA-Z0-9_-]+""", RegexOption.IGNORE_CASE)
    )

    private val YOUTUBE_PATTERNS = listOf(
        Regex("""(?:[\w-]+\.)?youtube\.com/watch\?(?:[^#\s]*&)?v=[a-zA-Z0-9_-]+""", RegexOption.IGNORE_CASE),
        Regex("""(?:[\w-]+\.)?youtube\.com/shorts/[a-zA-Z0-9_-]+""", RegexOption.IGNORE_CASE),
        Regex("""(?:[\w-]+\.)?youtube\.com/live/[a-zA-Z0-9_-]+""", RegexOption.IGNORE_CASE),
        Regex("""(?:[\w-]+\.)?youtube\.com/(?:v|embed)/[a-zA-Z0-9_-]+""", RegexOption.IGNORE_CASE),
        Regex("""(?:^|://)youtu\.be/[a-zA-Z0-9_-]+""", RegexOption.IGNORE_CASE)
    )

    private val FACEBOOK_PATTERNS = listOf(
        Regex("""(?:[\w-]+\.)?facebook\.com/share/(?:[a-z]+/)?[a-zA-Z0-9._-]+""", RegexOption.IGNORE_CASE),
        Regex("""(?:[\w-]+\.)?facebook\.com/reels?/\d+""", RegexOption.IGNORE_CASE),
        Regex("""(?:[\w-]+\.)?facebook\.com/watch(?:/live)?/?\?(?:[^#\s]*&)?(?:v|video_id)=\d+""", RegexOption.IGNORE_CASE),
        Regex("""(?:[\w-]+\.)?facebook\.com/(?:[^/\s]+/)?videos/(?:[^/?#\s]+/)?\d+""", RegexOption.IGNORE_CASE),
        Regex("""(?:[\w-]+\.)?facebook\.com/[^/\s]+/posts/[^/?#\s]+""", RegexOption.IGNORE_CASE),
        Regex("""(?:[\w-]+\.)?facebook\.com/groups/[^/\s]+/(?:permalink|posts)/(?:[^/?#\s]+/)?[^/?#\s]+""", RegexOption.IGNORE_CASE),
        Regex("""(?:[\w-]+\.)?facebook\.com/(?:video/video\.php|video\.php|video/embed|plugins/video\.php|story\.php|permalink\.php|photo\.php|photo/?)\?[^\s#]+""", RegexOption.IGNORE_CASE),
        Regex("""(?:[\w-]+\.)?facebook\.com/(?:stories|events|watchparty)/[^/?#\s]+""", RegexOption.IGNORE_CASE),
        Regex("""(?:[\w-]+\.)?facebook\.com/ads/library/?\?(?:[^#\s]*&)?id=\d+""", RegexOption.IGNORE_CASE),
        Regex("""(?:l|lm)\.facebook\.com/l\.php\?(?:[^#\s]*&)?u=[^\s#]+""", RegexOption.IGNORE_CASE),
        Regex("""(?:[\w-]+\.)?facebook\.com/(?:l\.php|flx/warn/?)\?(?:[^#\s]*&)?u=[^\s#]+""", RegexOption.IGNORE_CASE),
        Regex("""(?:m|mbasic|touch)\.facebook\.com/[^/?#\s]+""", RegexOption.IGNORE_CASE),
        Regex("""(?:^|://)(?:www\.)?fb\.watch/[a-zA-Z0-9_-]+""", RegexOption.IGNORE_CASE),
        Regex("""(?:^|://)(?:www\.)?fb\.me/[^/?#\s]+""", RegexOption.IGNORE_CASE),
        Regex("""(?:^|://)(?:www\.)?fb\.com/[^/?#\s]+""", RegexOption.IGNORE_CASE)
    )

    private val INSTAGRAM_PATTERNS = listOf(
        Regex("""(?:[\w-]+\.)?instagram\.com/(?:p|reel|reels|tv)/[a-zA-Z0-9_-]+""", RegexOption.IGNORE_CASE),
        Regex("""(?:[\w-]+\.)?instagram\.com/stories/[^/\s]+/\d+""", RegexOption.IGNORE_CASE),
        Regex("""(?:[\w-]+\.)?instagram\.com/share/(?:(?:reel|p|tv)/)?[a-zA-Z0-9_-]+""", RegexOption.IGNORE_CASE),
        Regex("""(?:^|://)(?:www\.)?instagr\.am/(?:p|reel|reels|tv|share)/[a-zA-Z0-9_-]+""", RegexOption.IGNORE_CASE)
    )

    private val FACEBOOK_REDIRECT_PATH_REGEX = Regex(
        """^/(?:share/|l\.php|flx/warn|login(?:\.php)?)""",
        RegexOption.IGNORE_CASE
    )

    private val EXTRACT_URL_PATTERN: Regex by lazy {
        val shortenerGroup = SHORTENER_DOMAINS.joinToString("|") { Regex.escape(it) }
        Regex(
            """(?<![\w.-])(?:https?://)?(?:(?:[\w-]+\.)?(?:twitter\.com|x\.com|tiktok\.com|youtube\.com|facebook\.com|instagram\.com)|t\.co|youtu\.be|fb\.watch|fb\.com|fb\.me|instagr\.am|(?:www\.)?(?:$shortenerGroup))/[^\s]+""",
            RegexOption.IGNORE_CASE
        )
    }

    private const val TRAILING_PUNCTUATION = ".,!?;:)>]'\"»”’"

    /**
     * Détecte la plateforme depuis une URL en vérifiant les frontières de domaine
     */
    fun detectPlatform(url: String): Platform {
        val host = extractHost(url) ?: return Platform.UNKNOWN

        return when {
            hostMatches(host, "twitter.com") ||
                hostMatches(host, "x.com") ||
                host == "t.co" -> Platform.TWITTER

            hostMatches(host, "tiktok.com") -> Platform.TIKTOK

            hostMatches(host, "youtube.com") ||
                host == "youtu.be" -> Platform.YOUTUBE

            hostMatches(host, "facebook.com") ||
                hostMatches(host, "fb.watch") ||
                hostMatches(host, "fb.com") ||
                hostMatches(host, "fb.me") -> Platform.FACEBOOK

            hostMatches(host, "instagram.com") ||
                hostMatches(host, "instagr.am") -> Platform.INSTAGRAM

            else -> Platform.UNKNOWN
        }
    }

    /**
     * Indique si l'URL appartient à un raccourcisseur générique connu (ex: bit.ly, tinyurl.com)
     */
    fun isShortenerUrl(url: String): Boolean {
        val host = extractHost(url) ?: return false
        val normalizedHost = host.removePrefix("www.")
        if (normalizedHost !in SHORTENER_DOMAINS) return false
        val path = extractPathAndQuery(url)
        return path.length > 1 && path.startsWith("/")
    }

    /**
     * Indique si l'URL est un lien court, de partage ou de redirection qui doit être résolu avant extraction
     */
    fun needsUrlResolution(url: String): Boolean {
        if (isShortenerUrl(url)) return true
        val host = extractHost(url) ?: return false
        val path = extractPathAndQuery(url)

        return when {
            host == "t.co" -> true
            hostMatches(host, "fb.watch") || hostMatches(host, "fb.me") || hostMatches(host, "fb.com") -> true
            host == "l.facebook.com" || host == "lm.facebook.com" -> true
            hostMatches(host, "facebook.com") && FACEBOOK_REDIRECT_PATH_REGEX.containsMatchIn(path) -> true
            host == "vm.tiktok.com" || host == "vt.tiktok.com" -> true
            hostMatches(host, "tiktok.com") && path.startsWith("/t/", ignoreCase = true) -> true
            hostMatches(host, "instagram.com") && path.startsWith("/share/", ignoreCase = true) -> true
            hostMatches(host, "instagr.am") -> true
            else -> false
        }
    }

    /**
     * Valide une URL pour les plateformes supportées ou raccourcisseurs reconnus
     */
    fun isValidUrl(url: String): Boolean {
        if (url.isBlank()) return false

        val cleanUrl = url.trim()
        if (isShortenerUrl(cleanUrl)) return true

        val platform = detectPlatform(cleanUrl)

        return when (platform) {
            Platform.TWITTER -> isValidTwitterUrl(cleanUrl)
            Platform.TIKTOK -> isValidTikTokUrl(cleanUrl)
            Platform.YOUTUBE -> isValidYouTubeUrl(cleanUrl)
            Platform.FACEBOOK -> isValidFacebookUrl(cleanUrl)
            Platform.INSTAGRAM -> isValidInstagramUrl(cleanUrl)
            Platform.UNKNOWN -> false
        }
    }

    /**
     * Retourne un message d'aide selon la plateforme
     */
    fun getHelpMessage(platform: Platform): String {
        return when (platform) {
            Platform.TWITTER -> "Collez un lien de tweet (twitter.com ou x.com)"
            Platform.TIKTOK -> "Collez un lien TikTok (vidéo ou profil)"
            Platform.YOUTUBE -> "Collez un lien YouTube (vidéo ou short)"
            Platform.FACEBOOK -> "Collez un lien Facebook (vidéo, reel ou lien de partage)"
            Platform.INSTAGRAM -> "Collez un lien Instagram (post, reel ou story)"
            Platform.UNKNOWN -> "Collez un lien Twitter, TikTok, YouTube, Facebook ou Instagram"
        }
    }

    private fun isValidTwitterUrl(url: String): Boolean =
        TWITTER_PATTERNS.any { it.containsMatchIn(url) }

    private fun isValidTikTokUrl(url: String): Boolean =
        TIKTOK_PATTERNS.any { it.containsMatchIn(url) }

    private fun isValidYouTubeUrl(url: String): Boolean =
        YOUTUBE_PATTERNS.any { it.containsMatchIn(url) }

    private fun isValidFacebookUrl(url: String): Boolean =
        FACEBOOK_PATTERNS.any { it.containsMatchIn(url) }

    private fun isValidInstagramUrl(url: String): Boolean =
        INSTAGRAM_PATTERNS.any { it.containsMatchIn(url) }

    /**
     * Extrait une URL de plateforme supportée ou raccourcisseur depuis un texte qui peut contenir
     * un titre, une description, etc. (ex: copié-collé depuis X/Twitter ou Facebook)
     * Retourne le texte original si aucune URL n'est trouvée.
     */
    fun extractUrlFromText(text: String): String {
        val match = EXTRACT_URL_PATTERN.find(text) ?: return text.trim()
        val url = match.value.trimEnd { it in TRAILING_PUNCTUATION }
        return if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
            "https://$url"
        } else {
            url
        }
    }

    /**
     * Exemple d'URLs pour chaque plateforme
     */
    fun getExampleUrl(platform: Platform): String {
        return when (platform) {
            Platform.TWITTER -> "https://x.com/user/status/123..."
            Platform.TIKTOK -> "https://tiktok.com/@user/video/123..."
            Platform.YOUTUBE -> "https://youtube.com/watch?v=..."
            Platform.FACEBOOK -> "https://facebook.com/share/r/..."
            Platform.INSTAGRAM -> "https://instagram.com/reel/ABC123..."
            Platform.UNKNOWN -> "https://..."
        }
    }

    internal fun extractHost(url: String): String? {
        val trimmed = url.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return null
        val withoutScheme = when {
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed.substring(8)
            trimmed.startsWith("http://", ignoreCase = true) -> trimmed.substring(7)
            trimmed.contains("://") -> return null
            else -> trimmed
        }
        val authority = withoutScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        val hostPart = authority.substringAfterLast('@').substringBefore(':').lowercase()
        return hostPart.takeIf { HOST_REGEX.matches(it) }
    }

    private fun extractPathAndQuery(url: String): String {
        val trimmed = url.trim()
        val withoutScheme = when {
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed.substring(8)
            trimmed.startsWith("http://", ignoreCase = true) -> trimmed.substring(7)
            else -> trimmed
        }
        val slashIndex = withoutScheme.indexOf('/')
        return if (slashIndex == -1) "" else withoutScheme.substring(slashIndex)
    }

    private fun hostMatches(host: String, domain: String): Boolean {
        return host == domain || host.endsWith(".$domain")
    }
}
