package com.shivam.sketchseed.tutorials

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YouTubeLinkTest {

    private val video = "dQw4w9WgXcQ"
    private val list = "PLBCF2DAC6FFB574DE"

    private fun assertVideo(text: String) =
        assertEquals(text, YouTubeLink(videoId = video), YouTubeLink.find(text))

    @Test
    fun `every shape of video link is recognised`() {
        assertVideo("https://youtu.be/$video")
        assertVideo("https://youtu.be/$video?si=AbC_123")
        assertVideo("https://www.youtube.com/watch?v=$video")
        assertVideo("https://m.youtube.com/watch?app=desktop&v=$video&t=42s")
        assertVideo("https://youtube.com/shorts/$video?feature=share")
        assertVideo("https://www.youtube.com/live/$video")
        assertVideo("youtu.be/$video")
    }

    @Test
    fun `a link is found inside surrounding text`() {
        assertVideo("Watch this: https://youtu.be/$video.")
        assertVideo("How to draw\nhttps://youtu.be/$video")
        assertVideo("https://example.com then https://youtu.be/$video")
    }

    @Test
    fun `a playlist link is a playlist`() {
        assertEquals(
            YouTubeLink(playlistId = list),
            YouTubeLink.find("https://youtube.com/playlist?list=$list&si=xyz"),
        )
    }

    @Test
    fun `a video inside a playlist carries both`() {
        assertEquals(
            YouTubeLink(videoId = video, playlistId = list),
            YouTubeLink.find("https://www.youtube.com/watch?v=$video&list=$list&index=3"),
        )
    }

    @Test
    fun `personal and generated lists are dropped in favour of the video`() {
        listOf("RD$video", "WL", "LL").forEach {
            assertVideo("https://www.youtube.com/watch?v=$video&list=$it")
        }
        assertNull(YouTubeLink.find("https://www.youtube.com/playlist?list=WL"))
    }

    @Test
    fun `anything else is refused`() {
        listOf(
            "",
            "just some words",
            "https://example.com/watch?v=$video",
            "https://youtube.com.example.test/watch?v=$video",
            "https://youtube.com@example.test/watch?v=$video",
            "javascript://youtube.com/watch?v=$video",
            "https://www.youtube.com/@prokotv",
            "https://www.youtube.com/watch?v=tooshort",
            "https://www.youtube.com/watch?v=$video%2F..",
            "https://youtu.be/",
            "https://[broken",
        ).forEach { assertNull(it, YouTubeLink.find(it)) }
    }
}
