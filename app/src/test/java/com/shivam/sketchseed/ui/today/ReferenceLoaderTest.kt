package com.shivam.sketchseed.ui.today

import com.shivam.sketchseed.references.ReferencePhoto
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReferenceLoaderTest {

    private val asked = mutableListOf<Pair<String, Int>>()

    private fun photo(title: String) = ReferencePhoto("https://x/$title", title, "someone", "CC0", pageUrl = null)

    private fun loader(search: suspend (String, Int) -> List<ReferencePhoto>?) =
        ReferenceLoader(CoroutineScope(Dispatchers.Unconfined)) { subject, page ->
            asked += subject to page
            search(subject, page)
        }

    private val ReferenceLoader.titles get() = state.value?.photos?.map { it.title }

    @Test
    fun `refetching shows other photos, then comes round to the first`() {
        val loader = loader { _, page -> if (page <= 2) listOf(photo("page $page")) else emptyList() }

        loader.load("a bottle")
        assertEquals(listOf("page 1"), loader.titles)
        loader.refetch()
        assertEquals(listOf("page 2"), loader.titles)
        loader.refetch()
        assertEquals(listOf("page 1"), loader.titles)
    }

    @Test
    fun `a failed search is retried where it failed`() {
        var online = false
        val loader = loader { _, page -> if (online) listOf(photo("page $page")) else null }

        loader.load("a bottle")
        assertNull(loader.titles)
        online = true
        loader.refetch()

        assertEquals(listOf("page 1"), loader.titles)
    }

    @Test
    fun `nothing found is not asked for in circles`() {
        val loader = loader { _, _ -> emptyList() }

        loader.load("a bottle")
        loader.refetch()

        assertEquals(listOf("a bottle" to 1, "a bottle" to 1), asked)
        assertEquals(emptyList<String>(), loader.titles)
    }

    @Test
    fun `one search at a time, and a late answer does not replace a newer subject`() {
        val slow = CompletableDeferred<List<ReferencePhoto>>()
        val loader = loader { subject, _ -> if (subject == "a bottle") slow.await() else listOf(photo(subject)) }

        loader.load("a bottle")
        loader.load("a bottle")
        loader.load("a shoe")
        slow.complete(listOf(photo("a bottle")))

        assertEquals(listOf("a bottle" to 1, "a shoe" to 1), asked)
        assertEquals(listOf("a shoe"), loader.titles)
    }
}
