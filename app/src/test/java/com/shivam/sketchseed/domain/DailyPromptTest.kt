package com.shivam.sketchseed.domain

import com.shivam.sketchseed.domain.model.DayRecord
import com.shivam.sketchseed.domain.model.Difficulty
import com.shivam.sketchseed.domain.model.Prompt
import com.shivam.sketchseed.domain.model.Round
import com.shivam.sketchseed.domain.model.Skill
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyPromptTest {

    private val today = LocalDate.of(2026, 12, 23)
    private val round = Round(id = 1, lengthDays = 7, startedOnEpochDay = today.toEpochDay())

    private val prompts = (1..40).map {
        Prompt(it, "Thing $it", if (it % 4 == 0) Difficulty.HARD else Difficulty.EASY)
    }

    private fun drawn(count: Int, photos: Boolean = true) = (1..count).map {
        DayRecord(
            day = it,
            promptText = "Thing $it",
            difficulty = Difficulty.EASY,
            completedOnEpochDay = today.toEpochDay() - 100 + it,
            photoFileName = if (photos) "$it.jpg" else null,
        )
    }

    private fun pick(
        round: Round = this.round,
        records: List<DayRecord> = emptyList(),
        on: LocalDate = today,
    ) = DailyPrompt.of(round, records, Subjects(prompts), on)

    @Test
    fun `the same day always gives the same prompt`() {
        assertEquals(pick(), pick())
    }

    @Test
    fun `different days are not all the same`() {
        val week = (0L..6L).map { pick(on = today.plusDays(it)).prompt.text }

        assertTrue(week.toSet().size > 3)
    }

    @Test
    fun `each shuffle gives something not yet seen that day`() {
        val seen = generateSequence(round) { it.shuffled(today) }.take(4).map { pick(it).prompt.text }

        assertEquals(4, seen.toSet().size)
    }

    @Test
    fun `shuffles run out and come back the next day`() {
        val spent = generateSequence(round) { it.shuffled(today) }.elementAt(5)

        assertEquals(0, pick(spent).shufflesLeft)
        assertEquals(3, pick(spent, on = today.plusDays(1)).shufflesLeft)
    }

    @Test
    fun `nothing already drawn comes up while there is something new`() {
        val records = drawn(20)
        val offered = (0L..200L).map { pick(records = records, on = today.plusDays(it)).prompt.text }

        assertTrue(offered.none { text -> records.any { it.promptText == text } })
    }

    @Test
    fun `running out of subjects starts them over instead of failing`() {
        val everything = drawn(41)

        assertTrue(pick(records = everything).prompt.text.isNotBlank())
    }

    @Test
    fun `hard subjects wait`() {
        val early = (0L..200L).map { pick(on = today.plusDays(it)).prompt.difficulty }
        val later = (0L..200L).map { pick(records = drawn(30), on = today.plusDays(it)).prompt.difficulty }

        assertTrue(Difficulty.HARD !in early)
        assertTrue(Difficulty.HARD in later)
    }

    @Test
    fun `every tenth sketch is the oldest one again`() {
        assertEquals(1, pick(records = drawn(9)).redrawOf?.day)
        assertEquals("Thing 1", pick(records = drawn(9)).prompt.text)
        assertNull(pick(records = drawn(8)).redrawOf)
    }

    @Test
    fun `a sketch is only brought back once, and only if there is a picture`() {
        val records = drawn(19).map { if (it.day == 10) it.copy(redrawOf = 1) else it }

        assertEquals(2, pick(records = records).redrawOf?.day)
        assertNull(pick(records = drawn(9, photos = false)).redrawOf)
    }

    @Test
    fun `a redraw can be shuffled away`() {
        val shuffled = pick(round.shuffled(today), drawn(9))

        assertNull(shuffled.redrawOf)
        assertNotEquals("Thing 1", shuffled.prompt.text)
    }

    @Test
    fun `a round's skill is kept, and a mix settles on a real one`() {
        assertEquals(Skill.SHADING, pick(round.copy(skill = Skill.SHADING)).skill)
        assertNotEquals(Skill.MIX, pick().skill)
    }
}
