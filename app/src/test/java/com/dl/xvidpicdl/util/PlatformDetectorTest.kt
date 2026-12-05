package com.dl.xvidpicdl.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlatformDetectorTest {

    @Test
    fun `accepts modern facebook share, reel, watch, php, group and short links`() {
        val validFacebookUrls = listOf(
            "https://www.facebook.com/share/r/1AbCdEfGh/",
            "https://www.facebook.com/share/v/1AbCdEfGh/",
            "https://www.facebook.com/share/p/1AbCdEfGh/",
            "https://www.facebook.com/share/1AbCdEfGh/",
            "https://www.facebook.com/reels/1195289147628387/",
            "https://www.facebook.com/reel/1195289147628387/",
            "https://www.facebook.com/watch/?ref=saved&v=647537299265662",
            "https://www.facebook.com/watch?v=647537299265662",
            "https://www.facebook.com/watch/live/?v=1823658634322275",
            "https://www.facebook.com/video.php?v=274175099429670",
            "https://www.facebook.com/story.php?story_fbid=pfbid0abc&id=100073071055552",
            "https://www.facebook.com/permalink.php?story_fbid=pfbid0abc&id=100068861234290",
            "https://www.facebook.com/photo/?fbid=123456789&set=a.123",
            "https://www.facebook.com/groups/1024490957622648/permalink/1396382447100162/",
            "https://www.facebook.com/videos/1195289147628387/",
            "https://www.facebook.com/ChristyClarkForBC/videos/vb.22819070941/10153870694020942/",
            "https://www.facebook.com/stories/123456/789012/",
            "https://fb.watch/7zK5NDl3Dw/",
            "https://fb.me/e/1AbCdEf",
            "https://web.facebook.com/share/r/1AbCdEf/",
            "https://fr-fr.facebook.com/watch/?v=647537299265662",
            "https://l.facebook.com/l.php?u=https%3A%2F%2Fwww.facebook.com%2Freel%2F1195289147628387",
            "HTTPS://WWW.FACEBOOK.COM/REEL/1195289147628387/"
        )

        for (url in validFacebookUrls) {
            assertEquals("Expected FACEBOOK for $url", PlatformDetector.Platform.FACEBOOK, PlatformDetector.detectPlatform(url))
            assertTrue("Expected valid Facebook URL: $url", PlatformDetector.isValidUrl(url))
        }
    }

    @Test
    fun `rejects facebook homepage without content path`() {
        assertEquals(PlatformDetector.Platform.FACEBOOK, PlatformDetector.detectPlatform("https://www.facebook.com/"))
        assertFalse(PlatformDetector.isValidUrl("https://www.facebook.com/"))
    }

    @Test
    fun `accepts youtube shorts, short links, and reordered watch query params`() {
        val validYouTubeUrls = listOf(
            "https://www.youtube.com/shorts/tPEE9ZwTmy0",
            "https://youtube.com/shorts/tPEE9ZwTmy0?si=abcdef123",
            "https://m.youtube.com/shorts/tPEE9ZwTmy0?feature=share",
            "https://youtu.be/jNQXAC9IVRw?si=12345",
            "https://www.youtube.com/watch?si=abc&v=aqz-KE-bpKQ",
            "https://m.youtube.com/watch?feature=share&v=aqz-KE-bpKQ",
            "https://music.youtube.com/watch?v=aqz-KE-bpKQ",
            "HTTPS://YOUTU.BE/jNQXAC9IVRw"
        )

        for (url in validYouTubeUrls) {
            assertEquals("Expected YOUTUBE for $url", PlatformDetector.Platform.YOUTUBE, PlatformDetector.detectPlatform(url))
            assertTrue("Expected valid YouTube URL: $url", PlatformDetector.isValidUrl(url))
        }
    }

    @Test
    fun `accepts twitter, tiktok, instagram short and share links`() {
        val cases = listOf(
            "https://t.co/AbCdEf1234" to PlatformDetector.Platform.TWITTER,
            "https://x.com/i/web/status/1234567890" to PlatformDetector.Platform.TWITTER,
            "https://www.tiktok.com/t/ZT8abc123/" to PlatformDetector.Platform.TIKTOK,
            "https://m.tiktok.com/v/7123456789.html" to PlatformDetector.Platform.TIKTOK,
            "https://www.tiktok.com/@alice/photo/7123456789" to PlatformDetector.Platform.TIKTOK,
            "https://www.instagram.com/share/reel/BAcDeFg123/" to PlatformDetector.Platform.INSTAGRAM,
            "https://www.instagram.com/share/BAcDeFg123/" to PlatformDetector.Platform.INSTAGRAM,
            "https://instagr.am/reel/ABC123def/" to PlatformDetector.Platform.INSTAGRAM
        )

        for ((url, expectedPlatform) in cases) {
            assertEquals("Platform mismatch for $url", expectedPlatform, PlatformDetector.detectPlatform(url))
            assertTrue("Expected valid URL: $url", PlatformDetector.isValidUrl(url))
        }
    }

    @Test
    fun `accepts generic shortener links for redirect resolution`() {
        val shorteners = listOf(
            "https://bit.ly/3xAbCdE",
            "https://tinyurl.com/abc1234",
            "https://rb.gy/xyz123",
            "https://is.gd/abc123"
        )

        for (url in shorteners) {
            assertTrue("Expected valid shortener URL: $url", PlatformDetector.isValidUrl(url))
        }
    }

    @Test
    fun `does not false match unrelated domains ending in x dot com`() {
        assertEquals(PlatformDetector.Platform.UNKNOWN, PlatformDetector.detectPlatform("https://netflix.com/watch/12345"))
        assertEquals(PlatformDetector.Platform.UNKNOWN, PlatformDetector.detectPlatform("https://dropbox.com/s/abc/video.mp4"))
        assertFalse(PlatformDetector.isValidUrl("https://netflix.com/watch/12345"))
    }

    @Test
    fun `extracts urls cleanly from shared text including subdomains, short links, and trailing punctuation`() {
        assertEquals(
            "https://www.facebook.com/share/r/1AbCdEf/",
            PlatformDetector.extractUrlFromText("Regarde cette vidéo : https://www.facebook.com/share/r/1AbCdEf/.")
        )
        assertEquals(
            "https://web.facebook.com/reel/1195289147628387/",
            PlatformDetector.extractUrlFromText("Check https://web.facebook.com/reel/1195289147628387/)")
        )
        assertEquals(
            "https://fb.me/1AbCdEf",
            PlatformDetector.extractUrlFromText("Lien fb.me/1AbCdEf !")
        )
        assertEquals(
            "https://t.co/AbCdEf1234",
            PlatformDetector.extractUrlFromText("Post sur X: https://t.co/AbCdEf1234, cool")
        )
        assertEquals(
            "https://bit.ly/3xAbCdE",
            PlatformDetector.extractUrlFromText("Voir https://bit.ly/3xAbCdE")
        )
        assertEquals(
            "https://m.youtube.com/shorts/tPEE9ZwTmy0?si=xyz",
            PlatformDetector.extractUrlFromText("Short: https://m.youtube.com/shorts/tPEE9ZwTmy0?si=xyz")
        )
    }

    @Test
    fun `identifies short and share links that need redirect resolution`() {
        val needsResolution = listOf(
            "https://www.facebook.com/share/r/1AbCdEf/",
            "https://www.facebook.com/share/v/1AbCdEf/",
            "https://fb.watch/7zK5NDl3Dw/",
            "https://fb.me/e/1AbCdEf",
            "https://l.facebook.com/l.php?u=https%3A%2F%2Fexample.com",
            "https://t.co/AbCdEf1234",
            "https://vm.tiktok.com/ZM12345/",
            "https://www.tiktok.com/t/ZT8abc123/",
            "https://www.instagram.com/share/reel/BAcDeFg123/",
            "https://bit.ly/3xAbCdE"
        )
        for (url in needsResolution) {
            assertTrue("Expected needsUrlResolution=true for $url", PlatformDetector.needsUrlResolution(url))
        }

        val alreadyCanonical = listOf(
            "https://www.facebook.com/reel/1195289147628387/",
            "https://www.facebook.com/watch/?v=647537299265662",
            "https://www.youtube.com/shorts/tPEE9ZwTmy0",
            "https://x.com/alice/status/1234567890"
        )
        for (url in alreadyCanonical) {
            assertFalse("Expected needsUrlResolution=false for $url", PlatformDetector.needsUrlResolution(url))
        }
    }
}
