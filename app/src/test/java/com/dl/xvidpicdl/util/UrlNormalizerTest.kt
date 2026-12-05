package com.dl.xvidpicdl.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UrlNormalizerTest {

    @Test
    fun `normalizes plural facebook reels url to singular reel url for yt-dlp`() {
        assertEquals(
            "https://www.facebook.com/reel/1195289147628387/",
            UrlNormalizer.normalize("https://www.facebook.com/reels/1195289147628387/?s=single_unit")
        )
        assertEquals(
            "https://www.facebook.com/reel/1195289147628387/",
            UrlNormalizer.normalize("https://m.facebook.com/reels/1195289147628387")
        )
    }

    @Test
    fun `unwraps facebook external redirect and login next parameters`() {
        assertEquals(
            "https://www.facebook.com/reel/1195289147628387/",
            UrlNormalizer.normalize(
                "https://l.facebook.com/l.php?u=https%3A%2F%2Fwww.facebook.com%2Freel%2F1195289147628387%2F&h=AT0xyz"
            )
        )
        assertEquals(
            "https://www.facebook.com/watch/?v=647537299265662",
            UrlNormalizer.normalize(
                "https://www.facebook.com/login/?next=https%3A%2F%2Fm.facebook.com%2Fwatch%2F%3Fv%3D647537299265662%26_rdr"
            )
        )
        assertEquals(
            "https://www.facebook.com/gov.sg/videos/10154383743583686/",
            UrlNormalizer.normalize(
                "https://www.facebook.com/plugins/video.php?href=https%3A%2F%2Fwww.facebook.com%2Fgov.sg%2Fvideos%2F10154383743583686%2F&show_text=0"
            )
        )
    }

    @Test
    fun `does not unwrap facebook login next pointing back to home or login`() {
        val loginHome = "https://www.facebook.com/login.php?next=https%3A%2F%2Fwww.facebook.com%2Fhome.php"
        assertEquals(loginHome, UrlNormalizer.normalize(loginHome))
    }

    @Test
    fun `canonicalizes facebook mobile and regional subdomains and cleans watch tracking params`() {
        assertEquals(
            "https://www.facebook.com/watch/?v=647537299265662",
            UrlNormalizer.normalize("https://m.facebook.com/watch/?ref=saved&v=647537299265662&mibextid=abc&_rdr")
        )
        assertEquals(
            "https://www.facebook.com/watch/live/?v=1823658634322275",
            UrlNormalizer.normalize("https://fr-fr.facebook.com/watch/live/?ref=search&v=1823658634322275")
        )
        assertEquals(
            "https://www.facebook.com/reel/1195289147628387/",
            UrlNormalizer.normalize("https://web.facebook.com/reel/1195289147628387?fs=e&s=TIeQ9V&mibextid=0NULKw")
        )
        assertEquals(
            "https://www.facebook.com/cnn/videos/10155529876156509/",
            UrlNormalizer.normalize("https://mbasic.facebook.com/cnn/videos/10155529876156509/")
        )
    }

    @Test
    fun `canonicalizes mobile youtube shorts url`() {
        assertEquals(
            "https://www.youtube.com/shorts/tPEE9ZwTmy0",
            UrlNormalizer.normalize("https://m.youtube.com/shorts/tPEE9ZwTmy0?feature=share&si=abc")
        )
    }

    @Test
    fun `extracts canonical url from facebook html meta or canonical link`() {
        val htmlWithCanonical = """
            <html><head>
            <link rel="canonical" href="https://www.facebook.com/reel/1195289147628387/" />
            </head><body></body></html>
        """.trimIndent()
        assertEquals(
            "https://www.facebook.com/reel/1195289147628387/",
            UrlNormalizer.extractCanonicalUrlFromHtml(htmlWithCanonical, "https://www.facebook.com/share/r/1AbCdEf/")
        )

        val htmlWithOgUrl = """
            <html><head>
            <meta property="og:url" content="https://www.facebook.com/watch/?v=647537299265662&amp;ref=sharing" />
            </head><body></body></html>
        """.trimIndent()
        assertEquals(
            "https://www.facebook.com/watch/?v=647537299265662",
            UrlNormalizer.extractCanonicalUrlFromHtml(htmlWithOgUrl, "https://www.facebook.com/share/v/1AbCdEf/")
        )

        val htmlWithLoginCanonical = """
            <html><head>
            <link rel="canonical" href="https://www.facebook.com/login/" />
            </head><body></body></html>
        """.trimIndent()
        assertNull(
            UrlNormalizer.extractCanonicalUrlFromHtml(htmlWithLoginCanonical, "https://www.facebook.com/share/r/1AbCdEf/")
        )
    }
}
