package com.shivam.sketchseed.tutorials

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TutorialTest {

    private val video = Tutorial(TutorialKind.VIDEO, "dQw4w9WgXcQ")
    private val playlist = Tutorial(TutorialKind.PLAYLIST, "PLBCF2DAC6FFB574DE")

    @Test
    fun `urls are rebuilt from the id`() {
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", video.url)
        assertEquals("https://www.youtube.com/playlist?list=PLBCF2DAC6FFB574DE", playlist.url)
    }

    @Test
    fun `a video has a thumbnail at once and a playlist only once details arrive`() {
        assertEquals("https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg", video.thumbnailUrl)
        assertNull(playlist.thumbnailUrl)
        assertEquals(
            "https://i.ytimg.com/vi/GvgqDSnpRQM/hqdefault.jpg",
            playlist.copy(coverVideoId = "GvgqDSnpRQM").thumbnailUrl,
        )
    }

    @Test
    fun `an id that could alter the url is not valid`() {
        assertTrue(video.isValid)
        assertTrue(playlist.isValid)
        assertFalse(video.copy(id = "../../evil").isValid)
        assertFalse(playlist.copy(id = "PL&x=1").isValid)
        assertFalse(playlist.copy(coverVideoId = "../x").isValid)
    }

    @Test
    fun `details are read from an oEmbed reply`() {
        val body = """{"title":"Google Search Stories","author_name":"Search Stories",
            "thumbnail_url":"https://i.ytimg.com/vi/GvgqDSnpRQM/hqdefault.jpg","height":113}"""

        assertEquals(
            TutorialDetails("Google Search Stories", "Search Stories", "GvgqDSnpRQM"),
            TutorialDetails.parse(body),
        )
    }

    @Test
    fun `an unusable reply yields nothing`() {
        assertNull(TutorialDetails.parse("Unauthorized"))
        assertNull(TutorialDetails.parse("[]"))
        assertNull(TutorialDetails.parse("""{"author_name":"no title"}"""))
    }

    @Test
    fun `a thumbnail from elsewhere is ignored`() {
        val body = """{"title":"T","thumbnail_url":"https://example.com/vi/GvgqDSnpRQM/a.jpg"}"""

        assertNull(TutorialDetails.parse(body)?.coverVideoId)
    }
}
