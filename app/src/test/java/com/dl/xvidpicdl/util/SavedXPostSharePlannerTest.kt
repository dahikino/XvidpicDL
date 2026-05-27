package com.dl.xvidpicdl.util

import org.junit.Assert.assertEquals
import org.junit.Test

class SavedXPostSharePlannerTest {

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
