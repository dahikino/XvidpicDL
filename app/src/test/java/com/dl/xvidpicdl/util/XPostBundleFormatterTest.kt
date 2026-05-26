package com.dl.xvidpicdl.util

import com.dl.xvidpicdl.domain.model.MediaItem
import com.dl.xvidpicdl.domain.model.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class XPostBundleFormatterTest {

    @Test
    fun `twitter media gets a stable per post bundle directory`() {
        val mediaItem = twitterMediaItem(
            url = "https://x.com/alice/status/1234567890",
            filename = "first-video.mp4"
        )

        val bundle = XPostBundleFormatter.from(mediaItem)

        assertNotNull(bundle)
        assertEquals("XvidpicDL/X_Posts/alice_1234567890", bundle!!.rootRelativePath)
        assertEquals("XvidpicDL/X_Posts/alice_1234567890/media", bundle.mediaRelativePath)
        assertEquals("post.txt", bundle.postTextFilename)
        assertEquals("post.json", bundle.metadataFilename)
    }

    @Test
    fun `post text file contains only text that can be pasted back to X`() {
        val mediaItem = twitterMediaItem(tweetText = "Texte pret a reposter\navec une deuxieme ligne")

        val bundle = XPostBundleFormatter.from(mediaItem)

        assertEquals("Texte pret a reposter\navec une deuxieme ligne\n", bundle!!.postTextContent)
    }

    @Test
    fun `metadata keeps source and author context separate from repost text`() {
        val mediaItem = twitterMediaItem(
            url = "https://twitter.com/alice/status/1234567890",
            tweetText = "Citation \"importante\"",
            tweetAuthor = "Alice Example",
            tweetAuthorHandle = "alice"
        )

        val metadata = XPostBundleFormatter.from(mediaItem)!!.metadataJson(savedAtIso = "2026-05-26T21:00:00Z")

        assertTrue(metadata.contains("\"platform\":\"X\""))
        assertTrue(metadata.contains("\"sourceUrl\":\"https://twitter.com/alice/status/1234567890\""))
        assertTrue(metadata.contains("\"authorHandle\":\"alice\""))
        assertTrue(metadata.contains("\"authorName\":\"Alice Example\""))
        assertTrue(metadata.contains("\"text\":\"Citation \\\"importante\\\"\""))
        assertTrue(metadata.contains("\"mediaDirectory\":\"media\""))
    }

    @Test
    fun `non twitter or textless media does not create a post bundle`() {
        assertNull(
            XPostBundleFormatter.from(
                twitterMediaItem(url = "https://example.com/video/1")
            )
        )
        assertNull(
            XPostBundleFormatter.from(
                twitterMediaItem(tweetText = "")
            )
        )
    }

    private fun twitterMediaItem(
        url: String = "https://x.com/alice/status/1234567890",
        filename: String = "media.mp4",
        tweetText: String = "Texte du post",
        tweetAuthor: String = "Alice Example",
        tweetAuthorHandle: String = "alice"
    ) = MediaItem(
        id = "media-id",
        url = url,
        downloadUrl = "https://video.twimg.com/video.mp4",
        thumbnailUrl = null,
        type = MediaType.VIDEO,
        filename = filename,
        tweetText = tweetText,
        tweetAuthor = tweetAuthor,
        tweetAuthorHandle = tweetAuthorHandle
    )
}
