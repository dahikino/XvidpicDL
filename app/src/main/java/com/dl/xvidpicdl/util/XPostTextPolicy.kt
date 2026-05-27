package com.dl.xvidpicdl.util

data class XPostTextStatus(
    val count: Int,
    val limit: Int,
    val remaining: Int,
    val overLimit: Boolean
)

object XPostTextPolicy {
    const val STANDARD_POST_LIMIT = 280

    fun status(text: String): XPostTextStatus {
        val count = text.trim().length
        return XPostTextStatus(
            count = count,
            limit = STANDARD_POST_LIMIT,
            remaining = STANDARD_POST_LIMIT - count,
            overLimit = count > STANDARD_POST_LIMIT
        )
    }

    fun shortShareText(text: String): String {
        val clean = text.trim()
        if (clean.length <= STANDARD_POST_LIMIT) return clean

        val ellipsis = "..."
        val maxTextLength = STANDARD_POST_LIMIT - ellipsis.length
        val candidate = clean.take(maxTextLength).trimEnd()
        val wordBoundary = candidate.lastIndexOf(' ')
        val prefix = if (wordBoundary > maxTextLength / 2) {
            candidate.take(wordBoundary).trimEnd()
        } else {
            candidate
        }
        return "$prefix$ellipsis"
    }
}
