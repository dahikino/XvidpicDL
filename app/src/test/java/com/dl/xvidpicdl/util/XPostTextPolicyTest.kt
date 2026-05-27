package com.dl.xvidpicdl.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class XPostTextPolicyTest {

    @Test
    fun `short text is within the standard X limit`() {
        val status = XPostTextPolicy.status("hello X")

        assertEquals(7, status.count)
        assertFalse(status.overLimit)
        assertEquals(273, status.remaining)
    }

    @Test
    fun `long text is marked over the standard X limit`() {
        val status = XPostTextPolicy.status("a".repeat(300))

        assertEquals(300, status.count)
        assertTrue(status.overLimit)
        assertEquals(-20, status.remaining)
    }

    @Test
    fun `short repost text fits the standard X limit and keeps word boundaries`() {
        val text = ("word ".repeat(80)).trim()

        val shortText = XPostTextPolicy.shortShareText(text)

        assertTrue(shortText.length <= XPostTextPolicy.STANDARD_POST_LIMIT)
        assertTrue(shortText.endsWith("..."))
        assertFalse(shortText.contains("  "))
    }

    @Test
    fun `short repost text leaves already short text unchanged`() {
        assertEquals("short post", XPostTextPolicy.shortShareText("short post"))
    }
}
