package com.dl.xvidpicdl.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class YtDlpOutputParserTest {

    @Test
    fun `parses single facebook video json with hd format fallback label and webpage url`() {
        val json = """
            {
              "title": "Sample Facebook Reel",
              "uploader": "Creator",
              "webpage_url": "https://www.facebook.com/reel/1195289147628387/",
              "ext": "mp4",
              "url": "https://video.xx.fbcdn.net/stream.mp4",
              "formats": [
                {"format_id": "sd", "ext": "mp4"},
                {"format_id": "hd", "ext": "mp4"}
              ]
            }
        """.trimIndent()

        val result = YtDlpOutputParser.parse(json, "https://www.facebook.com/share/r/1AbCdEf/")

        assertTrue(result is YouTubeResult.Success)
        val media = (result as YouTubeResult.Success).media
        assertEquals("Sample Facebook Reel", media.title)
        assertEquals("https://www.facebook.com/reel/1195289147628387/", media.url)
        assertEquals("https://video.xx.fbcdn.net/stream.mp4", media.directUrl)
        assertEquals("HD", media.qualityLabel)
    }

    @Test
    fun `parses playlist json entries and multi-line ndjson`() {
        val playlistJson = """
            {
              "_type": "playlist",
              "entries": [
                {"title": "Slide 1", "ext": "jpg", "url": "https://cdn.example/1.jpg"},
                {"title": "Slide 2", "ext": "mp4", "url": "https://cdn.example/2.mp4", "formats": [{"vcodec": "avc1", "height": 1080}]}
              ]
            }
        """.trimIndent()

        val playlistResult = YtDlpOutputParser.parse(playlistJson, "https://www.instagram.com/p/ABC123/")
        assertTrue(playlistResult is YouTubeResult.SuccessMultiple)
        val items = (playlistResult as YouTubeResult.SuccessMultiple).mediaList
        assertEquals(2, items.size)
        assertTrue(items[0].isImage)
        assertEquals("1080p", items[1].qualityLabel)

        val ndjson = """
            WARNING: something noisy
            {"title": "Video 1", "ext": "mp4", "url": "https://cdn.example/v1.mp4"}
            {"title": "Video 2", "ext": "mp4", "url": "https://cdn.example/v2.mp4"}
        """.trimIndent()

        val ndjsonResult = YtDlpOutputParser.parse(ndjson, "https://www.facebook.com/user/posts/123")
        assertTrue(ndjsonResult is YouTubeResult.SuccessMultiple)
        assertEquals(2, (ndjsonResult as YouTubeResult.SuccessMultiple).mediaList.size)
    }

    @Test
    fun `formats platform specific errors and facebook cookie hint`() {
        val fbParseError = YtDlpOutputParser.formatError(
            platformName = "Facebook",
            rawMessage = "ERROR: [facebook] 12345: Cannot parse data",
            hasCookies = false
        )
        assertTrue(fbParseError.contains("Facebook"))
        assertTrue(fbParseError.contains("cookies", ignoreCase = true))
        assertTrue(!fbParseError.contains("YouTube"))

        val ytError = YtDlpOutputParser.formatError(
            platformName = "YouTube",
            rawMessage = "ERROR: [youtube] abc: Video unavailable",
            hasCookies = false
        )
        assertTrue(ytError.contains("YouTube"))
        assertTrue(ytError.contains("Video unavailable"))
    }
}
