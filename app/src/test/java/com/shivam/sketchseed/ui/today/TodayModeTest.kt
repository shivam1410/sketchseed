package com.shivam.sketchseed.ui.today

import com.shivam.sketchseed.domain.Subjects
import com.shivam.sketchseed.domain.model.DayRecord
import com.shivam.sketchseed.domain.model.PlanStep
import com.shivam.sketchseed.domain.model.Difficulty
import com.shivam.sketchseed.domain.model.Prompt
import com.shivam.sketchseed.domain.model.Round
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TodayModeTest {

    private val start = LocalDate.of(2026, 12, 23)
    private val round = Round(id = 2, lengthDays = 7, startedOnEpochDay = start.toEpochDay())
    private val prompts = (1..20).map { Prompt(it, "Thing $it", Difficulty.EASY) }

    private fun record(day: Int, on: LocalDate, roundId: Int? = 2) = DayRecord(
        day = day,
        promptText = "Thing $day",
        difficulty = Difficulty.EASY,
        completedOnEpochDay = on.toEpochDay(),
        roundId = roundId,
    )

    private fun mode(records: List<DayRecord>, on: LocalDate, round: Round? = this.round) =
        TodayMode.of(records, round, Subjects(prompts), on)

    @Test
    fun `someone updating with old sketches picks a round and keeps the count`() {
        val old = (1..20).map { record(it, start.minusDays(100L - it), roundId = null) }

        val choose = mode(old, start, round = null) as TodayMode.Choose

        assertNull(choose.finished)
        assertTrue(choose.made.isEmpty())
        assertEquals(20, choose.totalSketches)
        assertEquals(21, (mode(old, start) as TodayMode.Draw).number)
    }

    @Test
    fun `a missed day changes nothing but the days left`() {
        val draw = mode(listOf(record(1, start)), start.plusDays(2)) as TodayMode.Draw

        assertEquals(2, draw.number)
        assertEquals(5, draw.daysLeft)
        assertFalse(draw.welcomeBack)
    }

    @Test
    fun `coming back after a gap is welcomed`() {
        assertTrue((mode(listOf(record(1, start)), start.plusDays(3)) as TodayMode.Draw).welcomeBack)
        assertFalse((mode(emptyList(), start.plusDays(3)) as TodayMode.Draw).welcomeBack)
    }

    @Test
    fun `drawing today means rest`() {
        assertTrue(mode(listOf(record(1, start)), start) is TodayMode.Rest)
    }

    @Test
    fun `a round ends with what was made in it, however little`() {
        val records = listOf(record(1, start.minusDays(9), roundId = 1), record(2, start))

        val over = mode(records, start.plusDays(7)) as TodayMode.Choose

        assertEquals(round, over.finished)
        assertEquals(listOf(2), over.made.map { it.day })
    }

    @Test
    fun `drawing on the last day ends the round there and then`() {
        assertTrue(mode(listOf(record(1, round.lastDay!!)), round.lastDay!!) is TodayMode.Choose)
    }

    @Test
    fun `a round begun after drawing today rests until tomorrow`() {
        val next = round.copy(id = 3, startedOnEpochDay = start.plusDays(1).toEpochDay())
        val records = listOf(record(1, start))

        assertTrue(mode(records, start, next) is TodayMode.Rest)
        assertEquals(7, (mode(records, start.plusDays(1), next) as TodayMode.Draw).daysLeft)
    }

    @Test
    fun `a planned session waits as long as it takes`() {
        val planned = round.copy(plan = listOf(PlanStep("Slowly", sketches = 7)))
        val draw = mode(listOf(record(1, start)), start.plusDays(90), planned) as TodayMode.Draw

        assertEquals(2, draw.position)
        assertEquals("Slowly", draw.daily.step?.text)
    }

    @Test
    fun `finishing the plan ends it there and then`() {
        val finished = round.copy(
            plan = listOf(PlanStep("Slowly", sketches = 7)),
            finishedOnEpochDay = start.toEpochDay(),
        )

        assertTrue(mode(listOf(record(1, start)), start, finished) is TodayMode.Choose)
    }

    @Test
    fun `a random sketch leaves today's step where it was`() {
        val planned = round.copy(plan = listOf(PlanStep("Slowly", sketches = 7)))
        val random = record(1, start, roundId = null).copy(random = true)
        val before = mode(emptyList(), start, planned) as TodayMode.Draw
        val after = mode(listOf(random), start, planned) as TodayMode.Draw

        assertEquals(1, after.position)
        assertEquals(before.daily, after.daily)
    }

    @Test
    fun `a round stopped by hand is not celebrated`() {
        assertNull((mode(emptyList(), start, round.copy(stopped = true)) as TodayMode.Choose).finished)
    }
}
