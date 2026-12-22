package com.shivam.sketchseed.tutorials

import java.net.URI
import java.net.URISyntaxException

/**
 * What a YouTube link points at. At least one of the two is set; both are when a
 * video was shared from inside a playlist, and only the user knows which they meant.
 *
 * Only IDs are kept, never the address they came from. Any app can share text at
 * this one, so everything opened later is rebuilt from an ID that passed
 * [VIDEO_ID] or [PLAYLIST_ID].
 */
data class YouTubeLink(
    val videoId: String? = null,
    val playlistId: String? = null,
) {
    companion object {
        val VIDEO_ID = Regex("[A-Za-z0-9_-]{11}")
        val PLAYLIST_ID = Regex("[A-Za-z0-9_-]{12,64}")

        private val SITE_HOSTS = setOf("youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com")
        private const val SHORT_HOST = "youtu.be"
        private val VIDEO_PATHS = setOf("shorts", "live", "embed")

        /** Finds the first YouTube link in [text], which may have a title around it. */
        fun find(text: String): YouTubeLink? =
            text.split(Regex("\\s+")).firstNotNullOfOrNull(::parse)

        private fun parse(word: String): YouTubeLink? {
            val trimmed = word.trim('.', ',', '(', ')', '<', '>', '"')
            val uri = try {
                URI(if ("://" in trimmed) trimmed else "https://$trimmed")
            } catch (e: URISyntaxException) {
                // Not an address at all, which is the ordinary case for a word.
                return null
            }
            if (uri.scheme?.lowercase() !in setOf("http", "https")) return null

            val path = uri.path.orEmpty().split('/').filter { it.isNotEmpty() }
            val query = uri.rawQuery.orEmpty().split('&')
                .associate { it.substringBefore('=') to it.substringAfter('=', "") }

            val video = when (uri.host?.lowercase()) {
                SHORT_HOST -> path.firstOrNull()
                in SITE_HOSTS -> if (path.firstOrNull() in VIDEO_PATHS) path.getOrNull(1) else query["v"]
                else -> return null
            }?.takeIf(VIDEO_ID::matches)

            // "RD…" is a mix YouTube generates per viewer, so there is no list to
            // come back to. Watch Later (WL) and Liked (LL) are too short to match.
            val playlist = query["list"]
                ?.takeIf { PLAYLIST_ID.matches(it) && !it.startsWith("RD") }

            return YouTubeLink(video, playlist).takeIf { video != null || playlist != null }
        }
    }
}
