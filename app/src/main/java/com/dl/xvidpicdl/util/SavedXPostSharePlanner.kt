package com.dl.xvidpicdl.util

import android.content.Intent

data class SavedXPostSharePlan(
    val action: String,
    val mimeType: String
)

// A single attempt to hand a saved post to the X composer.
//
// Each attempt uses an action + MIME combination the installed X app actually declares a share filter
// for, so the composer ("create a post") opens instead of the launch failing and dropping to the
// generic Android share sheet. Notably X declares NO ACTION_SEND_MULTIPLE + video/* filter, so a
// multi-video post must degrade to a single-video ACTION_SEND (see xComposeAttempts).
data class SavedXPostShareAttempt(
    val action: String,
    val mimeType: String,
    val media: List<SavedXPostMedia>
)

object SavedXPostSharePlanner {

    // Plan used for the generic Android share sheet fallback (X not installed). The system chooser
    // handles any MIME type, so a wildcard is fine here.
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

    // Ordered attempts to open the X composer, richest first.
    //
    // X can post only a single media kind per tweet (up to 4 photos, OR one video, OR text) and — as
    // verified against the installed app via `cmd package query-activities` — declares NO
    // ACTION_SEND_MULTIPLE + video/* share filter. So a multi-video post firing SEND_MULTIPLE video/*
    // resolves to zero X activities, throws ActivityNotFoundException, and drops the user into the
    // generic share sheet ("share but not create a post"). Instead we emit concrete candidates and let
    // the caller launch the first X accepts: SEND_MULTIPLE video/* degrades to a single-video
    // ACTION_SEND, which X does declare a filter for. The final text/plain attempt always resolves.
    fun xComposeAttempts(media: List<SavedXPostMedia>): List<SavedXPostShareAttempt> {
        val images = media.filter { it.mimeType.startsWith("image/") }
        val videos = media.filter { it.mimeType.startsWith("video/") }
        val attempts = LinkedHashSet<SavedXPostShareAttempt>()

        // Richest attempt(s) honoring X's single-kind composer. For mixed posts X cannot combine
        // photos and video, so prefer the video (the primary content of such posts) then the images.
        if (videos.isNotEmpty()) attempts.add(sendAttempt(videos, "video/*"))
        if (images.isNotEmpty()) attempts.add(sendAttempt(images, "image/*"))

        // A single primary media item as ACTION_SEND. Covers the case where X declares SEND but not
        // SEND_MULTIPLE for a kind, and the unknown-MIME case where we still want the composer to open.
        media.firstOrNull()?.let { first ->
            val type = when {
                first.mimeType.startsWith("video/") -> "video/*"
                first.mimeType.startsWith("image/") -> "image/*"
                else -> "image/*"
            }
            attempts.add(SavedXPostShareAttempt(Intent.ACTION_SEND, type, listOf(first)))
        }

        // Text only — X always accepts text/plain, so the composer opens even when no media resolves.
        attempts.add(SavedXPostShareAttempt(Intent.ACTION_SEND, "text/plain", emptyList()))

        return attempts.toList()
    }

    private fun sendAttempt(media: List<SavedXPostMedia>, mimeType: String) =
        SavedXPostShareAttempt(
            action = if (media.size > 1) Intent.ACTION_SEND_MULTIPLE else Intent.ACTION_SEND,
            mimeType = mimeType,
            media = media
        )
}
