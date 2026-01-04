package com.dl.xvidpicdl.util

/**
 * Détecte et valide les URLs des différentes plateformes supportées
 */
object PlatformDetector {

    enum class Platform(val displayName: String, val icon: String) {
        TWITTER("Twitter/X", "𝕏"),
        TIKTOK("TikTok", "🎵"),
        INSTAGRAM("Instagram", "📷"),
        UNKNOWN("Inconnue", "❓")
    }

    /**
     * Détecte la plateforme depuis une URL
     */
    fun detectPlatform(url: String): Platform {
        val cleanUrl = url.trim().lowercase()

        return when {
            // Twitter/X
            cleanUrl.contains("twitter.com") ||
            cleanUrl.contains("x.com") ||
            cleanUrl.contains("t.co") -> Platform.TWITTER

            // TikTok
            cleanUrl.contains("tiktok.com") ||
            cleanUrl.contains("vm.tiktok.com") ||
            cleanUrl.contains("vt.tiktok.com") -> Platform.TIKTOK

            // Instagram
            cleanUrl.contains("instagram.com") ||
            cleanUrl.contains("instagr.am") -> Platform.INSTAGRAM

            else -> Platform.UNKNOWN
        }
    }

    /**
     * Valide une URL pour les plateformes supportées
     */
    fun isValidUrl(url: String): Boolean {
        if (url.isBlank()) return false

        val cleanUrl = url.trim()
        val platform = detectPlatform(cleanUrl)

        return when (platform) {
            Platform.TWITTER -> isValidTwitterUrl(cleanUrl)
            Platform.TIKTOK -> isValidTikTokUrl(cleanUrl)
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
            Platform.INSTAGRAM -> "Collez un lien Instagram (post, reel ou story)"
            Platform.UNKNOWN -> "Collez un lien Twitter, TikTok ou Instagram"
        }
    }

    private fun isValidTwitterUrl(url: String): Boolean {
        val twitterPatterns = listOf(
            Regex("""(?:twitter\.com|x\.com)/[^/]+/status/\d+"""),
            Regex("""(?:twitter\.com|x\.com)/i/status/\d+"""),
            Regex("""t\.co/[a-zA-Z0-9]+""")
        )
        return twitterPatterns.any { it.find(url) != null }
    }

    private fun isValidTikTokUrl(url: String): Boolean {
        val tiktokPatterns = listOf(
            Regex("""tiktok\.com/@[^/]+/video/\d+"""),
            Regex("""vm\.tiktok\.com/[a-zA-Z0-9]+"""),
            Regex("""vt\.tiktok\.com/[a-zA-Z0-9]+""")
        )
        return tiktokPatterns.any { it.find(url) != null }
    }

    private fun isValidInstagramUrl(url: String): Boolean {
        val instagramPatterns = listOf(
            Regex("""instagram\.com/p/[a-zA-Z0-9_-]+"""),      // Post
            Regex("""instagram\.com/reel/[a-zA-Z0-9_-]+"""),   // Reel
            Regex("""instagram\.com/stories/[^/]+/\d+"""),     // Story
            Regex("""instagr\.am/p/[a-zA-Z0-9_-]+""")          // Short link
        )
        return instagramPatterns.any { it.find(url) != null }
    }

    /**
     * Exemple d'URLs pour chaque plateforme
     */
    fun getExampleUrl(platform: Platform): String {
        return when (platform) {
            Platform.TWITTER -> "https://x.com/user/status/123..."
            Platform.TIKTOK -> "https://tiktok.com/@user/video/123..."
            Platform.INSTAGRAM -> "https://instagram.com/p/ABC..."
            Platform.UNKNOWN -> "https://..."
        }
    }
}
