package com.dl.xvidpicdl.util

import android.content.Intent

data class SavedXPostSharePlan(
    val action: String,
    val mimeType: String
)

object SavedXPostSharePlanner {
    fun plan(media: List<SavedXPostMedia>): SavedXPostSharePlan {
        val action = if (media.size > 1) Intent.ACTION_SEND_MULTIPLE else Intent.ACTION_SEND
        val mimeType = when {
            media.isEmpty() -> "text/plain"
            media.all { it.mimeType.startsWith("image/") } -> "image/*"
            media.all { it.mimeType.startsWith("video/") } -> "video/*"
            else -> "*/*"
        }
        return SavedXPostSharePlan(action = action, mimeType = mimeType)
    }
}
