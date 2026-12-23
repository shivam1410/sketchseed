package com.shivam.sketchseed.domain

import com.shivam.sketchseed.domain.model.DayRecord
import com.shivam.sketchseed.domain.model.Difficulty
import com.shivam.sketchseed.domain.model.Prompt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SubjectsTest {

    private val pack = (1..30).map { Prompt(it, "Thing $it", Difficulty.EASY, flat = it % 2 == 0) } +
        (31..50).map { Prompt(it, "Around $it", Difficulty.EASY, around = true) }
    private val mine = listOf("my bike", "my cat")

    private fun drawn(vararg texts: String) = texts.mapIndexed { index, text ->
        DayRecord(index + 1, text, Difficulty.EASY, completedOnEpochDay = 20_000L + index)
    }

    private fun firsts(subjects: Subjects, records: List<DayRecord> = emptyList(), solid: Boolean = false) =
        (1L..1000L).map { subjects.ordered(it, records, solid).first() }

    @Test
    fun `the user's own come up far more than their number, and this session's more still`() {
        val listed = firsts(Subjects(pack, mine)).count { it.text in mine }
        val asked = firsts(Subjects(pack, mine, wanted = listOf("my bike")))

        assertTrue("$listed", listed in 250..420)
        assertTrue(asked.count { it.text == "my bike" } > asked.count { it.text == "my cat" })
    }

    @Test
    fun `a session with subjects of its own draws nothing else, and new ones first`() {
        val planned = Subjects(pack, mine, wanted = (1..8).map { "Planned $it" })
        val order = planned.ordered(3, drawn("Planned 1", "a", "b", "c", "d", "e", "Planned 2"))

        assertTrue(firsts(planned).all { it.text.startsWith("Planned") })
        assertEquals(7, order.size)
        assertEquals("Planned 1", order.last().text)
    }

    @Test
    fun `adding one never reorders the rest`() {
        val before = Subjects(pack).ordered(7, emptyList()).filter { !it.around }
        val after = Subjects(pack, mine).ordered(7, emptyList()).filter { !it.around && it.text !in mine }

        assertEquals(before, after)
    }

    @Test
    fun `one of their own rests for a while and then returns`() {
        val fresh = drawn("my bike", "Thing 1")
        val rested = drawn("my bike", "Thing 1", "Thing 2", "Thing 3", "Thing 4", "Thing 5")

        assertFalse(firsts(Subjects(pack, mine), fresh).any { it.text == "my bike" })
        assertTrue(firsts(Subjects(pack, mine), rested).any { it.text == "my bike" })
    }

    @Test
    fun `what a session leaves out, or cannot use, never comes up`() {
        val avoiding = firsts(Subjects(pack, avoided = listOf("Thing 1", "around 31")))

        assertFalse(avoiding.any { it.text == "Thing 1" || it.text == "Around 31" })
        assertFalse(firsts(Subjects(pack), solid = true).any { it.flat })
    }

    @Test
    fun `there is always something, even with everything ruled out`() {
        val small = pack.take(3)

        assertTrue(Subjects(small, avoided = small.map { it.text }).ordered(1, emptyList()).isNotEmpty())
        assertTrue(Subjects(small).ordered(1, drawn("Thing 1", "Thing 2", "Thing 3")).isNotEmpty())
    }

    @Test
    fun `a typed list is split, trimmed and said once`() {
        assertEquals(listOf("my bike", "my cat"), Subjects.parse(" my bike, my cat,, My Bike\n"))
        assertEquals("bike", Prompt(0, "My bike", Difficulty.EASY).searchTerm)
    }
}
