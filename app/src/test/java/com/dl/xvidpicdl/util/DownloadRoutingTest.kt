package com.dl.xvidpicdl.util

import com.dl.xvidpicdl.domain.model.MediaType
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
}
