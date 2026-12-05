package com.dl.xvidpicdl.util

import com.dl.xvidpicdl.domain.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadRoutingTest {

    @Test
    fun `twitter direct video urls bypass yt-dlp even with cookies`() {
        val useYtDlp = DownloadRouting.shouldUseYtDlp(
            platform = PlatformDetector.Platform.TWITTER,
            mediaType = MediaType.VIDEO,
            hasCookies = true,
            downloadUrl = "https://video.twimg.com/amplify_video/2043352067381547008/vid/avc1/576x1024/xaeqeu_AK1TPeuQ6.mp4?tag=21"
        )

        assertFalse(useYtDlp)
    }

    @Test
    fun `youtube videos still use yt-dlp`() {
        val useYtDlp = DownloadRouting.shouldUseYtDlp(
            platform = PlatformDetector.Platform.YOUTUBE,
            mediaType = MediaType.VIDEO,
            hasCookies = false,
            downloadUrl = "https://www.youtube.com/watch?v=abc123"
        )

        assertTrue(useYtDlp)
    }

    @Test
    fun `temp filenames stay unique for same media id`() {
        val first = DownloadRouting.createTempFilename("same-id")
        val second = DownloadRouting.createTempFilename("same-id")

        assertNotEquals(first, second)
        assertTrue(first.endsWith(".mp4"))
        assertTrue(second.endsWith(".mp4"))
    }

    @Test
    fun `format selector uses merged streams only when ffmpeg is available`() {
        val withFfmpeg = DownloadRouting.formatSelector(hasFfmpeg = true)
        val withoutFfmpeg = DownloadRouting.formatSelector(hasFfmpeg = false)

        assertTrue(withFfmpeg.contains("+"))
        assertTrue(DownloadRouting.shouldMergeOutput(hasFfmpeg = true))

        assertFalse("Progressive fallback must not request stream merging without ffmpeg", withoutFfmpeg.contains("+"))
        assertTrue(withoutFfmpeg.contains("best"))
        assertFalse(DownloadRouting.shouldMergeOutput(hasFfmpeg = false))
    }

    @Test
    fun `single video yt-dlp target prefers canonical webpage url over raw cdn stream url`() {
        val target = DownloadRouting.ytDlpTargetUrl(
            pageUrl = "https://www.youtube.com/shorts/tPEE9ZwTmy0",
            downloadUrl = "https://rr5---sn.googlevideo.com/videoplayback?itag=18",
            isMultiItem = false
        )
        assertEquals("https://www.youtube.com/shorts/tPEE9ZwTmy0", target)

        val fbTarget = DownloadRouting.ytDlpTargetUrl(
            pageUrl = "https://www.facebook.com/watch/?v=647537299265662",
            downloadUrl = "https://video-mrs2-1.xx.fbcdn.net/o1/v/t2/video.mp4",
            isMultiItem = false
        )
        assertEquals("https://www.facebook.com/watch/?v=647537299265662", fbTarget)
    }

    @Test
    fun `multi-item carousel keeps distinct direct stream url when items share parent page url`() {
        val target = DownloadRouting.ytDlpTargetUrl(
            pageUrl = "https://www.instagram.com/p/ABC123/",
            downloadUrl = "https://scontent.cdninstagram.com/slide2.mp4",
            isMultiItem = true
        )
        assertEquals("https://scontent.cdninstagram.com/slide2.mp4", target)
    }
}
