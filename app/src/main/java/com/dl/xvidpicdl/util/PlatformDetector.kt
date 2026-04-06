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

            // YouTube
            cleanUrl.contains("youtube.com") ||
            cleanUrl.contains("youtu.be") ||
            cleanUrl.contains("m.youtube.com") -> Platform.YOUTUBE

            // Facebook
            cleanUrl.contains("facebook.com") ||
            cleanUrl.contains("fb.watch") ||
            cleanUrl.contains("fb.com") ||
            cleanUrl.contains("m.facebook.com") -> Platform.FACEBOOK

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
            Platform.FACEBOOK -> "Collez un lien Facebook (vidéo ou reel)"
            Platform.INSTAGRAM -> "Collez un lien Instagram (post, reel ou story)"
            Platform.UNKNOWN -> "Collez un lien Twitter, TikTok, YouTube, Facebook ou Instagram"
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

    private fun isValidYouTubeUrl(url: String): Boolean {
        val youtubePatterns = listOf(
            Regex("""youtube\.com/watch\?v=[a-zA-Z0-9_-]+"""),    // Standard
            Regex("""youtube\.com/shorts/[a-zA-Z0-9_-]+"""),      // Shorts
            Regex("""youtube\.com/live/[a-zA-Z0-9_-]+"""),        // Live
            Regex("""youtube\.com/v/[a-zA-Z0-9_-]+"""),           // Embed v
            Regex("""youtube\.com/embed/[a-zA-Z0-9_-]+"""),       // Embed
            Regex("""youtu\.be/[a-zA-Z0-9_-]+"""),                // Short link
            Regex("""m\.youtube\.com/watch\?v=[a-zA-Z0-9_-]+""")  // Mobile
        )
        return youtubePatterns.any { it.find(url) != null }
    }

    private fun isValidFacebookUrl(url: String): Boolean {
        val facebookPatterns = listOf(
            Regex("""facebook\.com/.+/videos/\d+"""),             // Video page
            Regex("""facebook\.com/watch/?\?v=\d+"""),            // Watch
            Regex("""facebook\.com/reel/\d+"""),                  // Reel
            Regex("""facebook\.com/.+/posts/"""),                 // Post with video
            Regex("""fb\.watch/[a-zA-Z0-9_-]+"""),               // Short link
            Regex("""fb\.com/.+"""),                              // Short domain
            Regex("""m\.facebook\.com/.+""")                      // Mobile
        )
        return facebookPatterns.any { it.find(url) != null }
    }

    private fun isValidInstagramUrl(url: String): Boolean {
        val instagramPatterns = listOf(
            Regex("""instagram\.com/p/[a-zA-Z0-9_-]+"""),        // Post
            Regex("""instagram\.com/reel/[a-zA-Z0-9_-]+"""),     // Reel
            Regex("""instagram\.com/reels/[a-zA-Z0-9_-]+"""),    // Reels
            Regex("""instagram\.com/stories/[^/]+/\d+"""),       // Story
            Regex("""instagram\.com/tv/[a-zA-Z0-9_-]+"""),       // IGTV
            Regex("""instagr\.am/p/[a-zA-Z0-9_-]+""")           // Short link
        )
        return instagramPatterns.any { it.find(url) != null }
    }

    /**
     * Extrait une URL de plateforme supportée depuis un texte qui peut contenir
     * un titre, une description, etc. (ex: copié-collé depuis X/Twitter)
     * Retourne le texte original si aucune URL n'est trouvée.
     */
    fun extractUrlFromText(text: String): String {
        val urlPattern = Regex(
            "(https?://)?(www\\.)?(twitter\\.com|x\\.com|mobile\\.twitter\\.com|mobile\\.x\\.com|" +
            "tiktok\\.com|vm\\.tiktok\\.com|vt\\.tiktok\\.com|" +
            "youtube\\.com|youtu\\.be|m\\.youtube\\.com|" +
            "facebook\\.com|m\\.facebook\\.com|fb\\.watch|fb\\.com|" +
            "instagram\\.com|instagr\\.am)/[^\\s]+"
        )
        val match = urlPattern.find(text) ?: return text.trim()
        val url = match.value
        return if (!url.startsWith("http")) "https://$url" else url
    }

    /**
     * Exemple d'URLs pour chaque plateforme
     */
    fun getExampleUrl(platform: Platform): String {
        return when (platform) {
            Platform.TWITTER -> "https://x.com/user/status/123..."
            Platform.TIKTOK -> "https://tiktok.com/@user/video/123..."
            Platform.YOUTUBE -> "https://youtube.com/watch?v=..."
            Platform.FACEBOOK -> "https://facebook.com/watch/?v=123..."
            Platform.INSTAGRAM -> "https://instagram.com/reel/ABC123..."
            Platform.UNKNOWN -> "https://..."
        }
    }
}
