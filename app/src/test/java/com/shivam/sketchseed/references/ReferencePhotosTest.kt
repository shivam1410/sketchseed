package com.shivam.sketchseed.references

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReferencePhotosTest {

    private fun reply(
        id: String = "0ece65aa-ff93-4f95-9bc0-8349981ff230",
        license: String = "by-nc",
        page: String = "https://www.flickr.com/photos/1/2",
    ) = """{"result_count":1,"results":[{"id":"$id","title":"Tree Fork","creator":"richard",
        "license":"$license","license_version":"2.0","foreign_landing_url":"$page",
        "url":"https://elsewhere.example/a.jpg"}]}"""

    @Test
    fun `a photo carries the credit its licence asks for`() {
        assertEquals(
            ReferencePhoto(
                imageUrl = "https://api.openverse.org/v1/images/0ece65aa-ff93-4f95-9bc0-8349981ff230/thumb/",
                title = "Tree Fork",
                creator = "richard",
                license = "CC BY-NC 2.0",
                pageUrl = "https://www.flickr.com/photos/1/2",
            ),
            ReferencePhoto.parse(reply())?.single(),
        )
    }

    @Test
    fun `the sharp photo comes from the same place`() {
        assertEquals(
            "https://api.openverse.org/v1/images/0ece65aa-ff93-4f95-9bc0-8349981ff230/thumb/?full_size=true",
            ReferencePhoto.parse(reply())?.single()?.fullUrl,
        )
    }

    @Test
    fun `public domain is not dressed up as a licence`() {
        assertEquals("Public domain", ReferencePhoto.parse(reply(license = "pdm"))?.single()?.license)
        assertEquals("CC0", ReferencePhoto.parse(reply(license = "cc0"))?.single()?.license)
    }

    @Test
    fun `an id that is not one, or an odd link, is not used`() {
        assertEquals(emptyList<ReferencePhoto>(), ReferencePhoto.parse(reply(id = "../../x")))
        assertNull(ReferencePhoto.parse(reply(page = "javascript:alert(1)"))?.single()?.pageUrl)
    }

    @Test
    fun `finding nothing is not the same as failing`() {
        assertEquals(emptyList<ReferencePhoto>(), ReferencePhoto.parse("""{"results":[]}"""))
        assertNull(ReferencePhoto.parse("<html>busy</html>"))
    }

    @Test
    fun `a search sends the subject and does not narrow by category`() {
        val url = ReferenceClient.searchUrl("a bottle", page = 2)

        assertEquals("a bottle", url.queryParameter("q"))
        assertEquals("2", url.queryParameter("page"))
        assertEquals(setOf("q", "page_size", "page"), url.queryParameterNames)
    }
}
