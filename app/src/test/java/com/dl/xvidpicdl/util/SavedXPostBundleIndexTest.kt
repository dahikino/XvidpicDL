package com.dl.xvidpicdl.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedXPostBundleIndexTest {

    @Test
    fun `groups post text metadata and media from one saved bundle`() {
        val posts = SavedXPostBundleIndex.build(
            listOf(
                record("content://downloads/1", "Download/XvidpicDL/X_Posts/alice_123/", "post.txt", "text/plain", "Texte a republier\n"),
                record("content://downloads/2", "Download/XvidpicDL/X_Posts/alice_123/", "post.json", "application/json", """{"sourceUrl":"https://x.com/alice/status/123","authorHandle":"alice","authorName":"Alice","savedAt":"2026-05-27T06:00:00Z"}"""),
                record("content://downloads/3", "Download/XvidpicDL/X_Posts/alice_123/media/", "clip.mp4", "video/mp4", null)
            )
        )

        assertEquals(1, posts.size)
        val post = posts.single()
        assertEquals("alice_123", post.id)
        assertEquals("Texte a republier", post.text)
        assertEquals("https://x.com/alice/status/123", post.sourceUrl)
        assertEquals("alice", post.authorHandle)
        assertEquals("Alice", post.authorName)
        assertEquals("2026-05-27T06:00:00Z", post.savedAt)
        assertEquals("clip.mp4", post.media.single().filename)
        assertEquals("content://downloads/3", post.media.single().uri)
    }

    @Test
    fun `sorts posts by newest modified file first`() {
        val posts = SavedXPostBundleIndex.build(
            listOf(
                record("content://downloads/1", "Download/XvidpicDL/X_Posts/old_1/", "post.txt", "text/plain", "old", modifiedAtMillis = 1_000),
                record("content://downloads/2", "Download/XvidpicDL/X_Posts/new_2/", "post.txt", "text/plain", "new", modifiedAtMillis = 2_000)
            )
        )

        assertEquals(listOf("new_2", "old_1"), posts.map { it.id })
    }

    @Test
    fun `ignores incomplete bundle files outside X post root`() {
        val posts = SavedXPostBundleIndex.build(
            listOf(
                record("content://downloads/1", "Download/XvidpicDL/", "post.txt", "text/plain", "wrong root"),
                record("content://downloads/2", "Download/XvidpicDL/X_Posts/no_text/media/", "image.jpg", "image/jpeg", null)
            )
        )

        assertTrue(posts.isEmpty())
    }

    private fun record(
        uri: String,
        relativePath: String,
        filename: String,
        mimeType: String?,
        content: String?,
        modifiedAtMillis: Long = 1_000
    ) = SavedXPostFileRecord(
        uri = uri,
        relativePath = relativePath,
        displayName = filename,
        mimeType = mimeType,
        modifiedAtMillis = modifiedAtMillis,
        textContent = content
    )
}
