package com.dl.xvidpicdl.util

import org.junit.Assert.assertEquals
import org.junit.Test

class UrlResolverTest {

    @Test
    fun `follows facebook share redirect and unwraps login next into canonical reel url`() {
        val responses = mapOf(
            "https://www.facebook.com/share/r/1AbCdEfGh/" to HttpProbeResult(
                statusCode = 302,
                locationHeader = "https://www.facebook.com/login/?next=https%3A%2F%2Fwww.facebook.com%2Freels%2F1195289147628387%2F"
            )
        )

        val resolved = UrlResolver.resolveWithProbe("https://www.facebook.com/share/r/1AbCdEfGh/") { responses[it] }

        assertEquals("https://www.facebook.com/reel/1195289147628387/", resolved)
    }

    @Test
    fun `follows fb watch redirect chain to canonical watch url`() {
        val responses = mapOf(
            "https://fb.watch/7zK5NDl3Dw/" to HttpProbeResult(
                statusCode = 302,
                locationHeader = "https://www.facebook.com/watch/?v=762932621316078&ref=sharing"
            )
        )

        val resolved = UrlResolver.resolveWithProbe("https://fb.watch/7zK5NDl3Dw/") { responses[it] }

        assertEquals("https://www.facebook.com/watch/?v=762932621316078", resolved)
    }

    @Test
    fun `follows generic shortener and t co redirects across multiple hops`() {
        val responses = mapOf(
            "https://bit.ly/3xAbCdE" to HttpProbeResult(
                statusCode = 301,
                locationHeader = "https://t.co/AbCdEf1234"
            ),
            "https://t.co/AbCdEf1234" to HttpProbeResult(
                statusCode = 302,
                locationHeader = "https://x.com/alice/status/1234567890"
            )
        )

        val resolved = UrlResolver.resolveWithProbe("https://bit.ly/3xAbCdE") { responses[it] }

        assertEquals("https://x.com/alice/status/1234567890", resolved)
    }

    @Test
    fun `falls back to html canonical url when share link returns 200`() {
        val responses = mapOf(
            "https://www.facebook.com/share/v/1AbCdEfGh/" to HttpProbeResult(
                statusCode = 200,
                locationHeader = null,
                htmlSnippet = """<html><head><link rel="canonical" href="https://www.facebook.com/watch/?v=647537299265662" /></head></html>"""
            )
        )

        val resolved = UrlResolver.resolveWithProbe("https://www.facebook.com/share/v/1AbCdEfGh/") { responses[it] }

        assertEquals("https://www.facebook.com/watch/?v=647537299265662", resolved)
    }

    @Test
    fun `stops safely on redirect loops and rejects non http schemes`() {
        val loopResponses = mapOf(
            "https://bit.ly/loop1" to HttpProbeResult(302, "https://bit.ly/loop2"),
            "https://bit.ly/loop2" to HttpProbeResult(302, "https://bit.ly/loop1")
        )
        assertEquals(
            "https://bit.ly/loop2",
            UrlResolver.resolveWithProbe("https://bit.ly/loop1") { loopResponses[it] }
        )

        val unsafeResponses = mapOf(
            "https://bit.ly/bad" to HttpProbeResult(302, "file:///etc/passwd")
        )
        assertEquals(
            "https://bit.ly/bad",
            UrlResolver.resolveWithProbe("https://bit.ly/bad") { unsafeResponses[it] }
        )
    }

    @Test
    fun `keeps original share url when redirect lands on a login wall without a content next url`() {
        val responses = mapOf(
            "https://www.facebook.com/share/r/1PrivateReel/" to HttpProbeResult(
                statusCode = 302,
                locationHeader = "https://www.facebook.com/login/?next=https%3A%2F%2Fwww.facebook.com%2Fshare%2Fr%2F1PrivateReel%2F"
            )
        )

        val resolved = UrlResolver.resolveWithProbe("https://www.facebook.com/share/r/1PrivateReel/") { responses[it] }

        assertEquals("https://www.facebook.com/share/r/1PrivateReel/", resolved)
    }

    @Test
    fun `does not probe already canonical urls`() {
        var probed = false
        val resolved = UrlResolver.resolveWithProbe("https://www.youtube.com/shorts/tPEE9ZwTmy0") {
            probed = true
            null
        }
        assertEquals("https://www.youtube.com/shorts/tPEE9ZwTmy0", resolved)
        assertEquals(false, probed)
    }
}
