package com.dl.xvidpicdl.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SavedXPostSharePlannerTest {

    @Test
    fun `x compose never offers a wildcard type for mixed media`() {
        val attempts = SavedXPostSharePlanner.xComposeAttempts(
            listOf(media("image/jpeg"), media("video/mp4"))
        )

        // Candidates use concrete, deterministic types (image/*, video/*, text/plain) so the intent
        // targets X's composer directly rather than a wildcard that could resolve to any X share target.
        assertTrue(attempts.none { it.mimeType == "*/*" })
        // Video is the primary content of a mixed post, so it is offered first.
        assertEquals("android.intent.action.SEND", attempts.first().action)
        assertEquals("video/*", attempts.first().mimeType)
        // Images remain a fallback and a text-only attempt always terminates the chain.
        assertTrue(attempts.any { it.mimeType == "image/*" })
        assertEquals("text/plain", attempts.last().mimeType)
        assertTrue(attempts.last().media.isEmpty())
    }

    @Test
    fun `x compose degrades multiple videos to a single send before text`() {
        val attempts = SavedXPostSharePlanner.xComposeAttempts(
            listOf(media("video/mp4"), media("video/mp4"))
        )

        // Richest first: both videos via SEND_MULTIPLE...
        assertEquals("android.intent.action.SEND_MULTIPLE", attempts[0].action)
        assertEquals("video/*", attempts[0].mimeType)
        // ...then a single video via SEND (in case X declares SEND but not SEND_MULTIPLE for video)...
        assertEquals("android.intent.action.SEND", attempts[1].action)
        assertEquals("video/*", attempts[1].mimeType)
        assertEquals(1, attempts[1].media.size)
        // ...then text only.
        assertEquals("text/plain", attempts.last().mimeType)
    }

    @Test
    fun `x compose handles unknown mime by opening the composer as image then text`() {
        val attempts = SavedXPostSharePlanner.xComposeAttempts(listOf(media("application/octet-stream")))

        assertTrue(attempts.none { it.mimeType == "*/*" })
        assertEquals("image/*", attempts.first().mimeType)
        assertEquals("text/plain", attempts.last().mimeType)
    }

    @Test
    fun `x compose for text only post offers text send`() {
        val attempts = SavedXPostSharePlanner.xComposeAttempts(emptyList())

        assertEquals(1, attempts.size)
        assertEquals("android.intent.action.SEND", attempts.first().action)
        assertEquals("text/plain", attempts.first().mimeType)
    }

    @Test
    fun `shares text only posts as text`() {
        val plan = SavedXPostSharePlanner.plan(emptyList())

        assertEquals("android.intent.action.SEND", plan.action)
        assertEquals("text/plain", plan.mimeType)
    }

    @Test
    fun `shares one image as image send`() {
        val plan = SavedXPostSharePlanner.plan(listOf(media("image/jpeg")))

        assertEquals("android.intent.action.SEND", plan.action)
        assertEquals("image/*", plan.mimeType)
    }

    @Test
    fun `shares multiple videos as video send multiple`() {
        val plan = SavedXPostSharePlanner.plan(listOf(media("video/mp4"), media("video/mp4")))

        assertEquals("android.intent.action.SEND_MULTIPLE", plan.action)
        assertEquals("video/*", plan.mimeType)
    }

    @Test
    fun `shares mixed media as generic send multiple`() {
        val plan = SavedXPostSharePlanner.plan(listOf(media("image/jpeg"), media("video/mp4")))

        assertEquals("android.intent.action.SEND_MULTIPLE", plan.action)
        assertEquals("*/*", plan.mimeType)
    }

    private fun media(mimeType: String) = SavedXPostMedia(
        uri = "content://downloads/media",
        filename = "media",
        mimeType = mimeType
    )
}
