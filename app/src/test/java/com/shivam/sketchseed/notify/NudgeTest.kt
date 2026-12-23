package com.shivam.sketchseed.notify

import com.shivam.sketchseed.domain.model.PlanStep
import com.shivam.sketchseed.domain.model.Round
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class NudgeTest {

    private val start = LocalDate.of(2026, 8, 3)
    private val round = Round(id = 1, lengthDays = 7, startedOnEpochDay = start.toEpochDay())

    private fun nudge(round: Round?, day: LocalDate, drawn: Boolean = false, first: Boolean = true) =
        Nudge.of(round, drawn, day, first)

    @Test
    fun `with no session it asks for one, every day until there is`() {
        assertEquals(Nudge.START_SESSION, nudge(null, start))
        assertEquals(Nudge.START_SESSION, nudge(round.copy(stopped = true), start.plusDays(1)))
        assertEquals(Nudge.START_SESSION, nudge(round, round.lastDay!!.plusDays(2)))
        assertEquals(Nudge.START_SESSION, nudge(round, round.lastDay!!.plusDays(30)))
    }

    @Test
    fun `the day after one runs out it says so instead`() {
        assertEquals(Nudge.SESSION_OVER, nudge(round, round.lastDay!!.plusDays(1)))
    }

    @Test
    fun `with no session only the first reminder of the day speaks`() {
        assertEquals(Nudge.SILENT, nudge(null, start, first = false))
        assertEquals(Nudge.SILENT, nudge(round, round.lastDay!!.plusDays(1), first = false))
    }

    @Test
    fun `during a session every reminder is about the sketch`() {
        assertEquals(Nudge.DRAW, nudge(round, start))
        assertEquals(Nudge.DRAW, nudge(round, round.lastDay!!, first = false))
    }

    @Test
    fun `a calendar takes over the sketch, and nothing else`() {
        fun quiet(round: Round?, day: LocalDate, drawn: Boolean = false) =
            Nudge.of(round, drawn, day, isFirst = true, inCalendar = true)

        assertEquals(Nudge.SILENT, quiet(round, start))
        assertEquals(Nudge.CLEAR, quiet(round, start, drawn = true))
        assertEquals(Nudge.SESSION_OVER, quiet(round, round.lastDay!!.plusDays(1)))
        assertEquals(Nudge.START_SESSION, quiet(null, start))
    }

    @Test
    fun `nothing arrives once today is drawn, session or not`() {
        assertEquals(Nudge.CLEAR, nudge(round, start, drawn = true))
        assertEquals(Nudge.CLEAR, nudge(null, start, drawn = true))
    }

    @Test
    fun `a planned session keeps asking until it is finished`() {
        val planned = round.copy(plan = listOf(PlanStep("Slowly", sketches = 7)))
        val finished = planned.copy(finishedOnEpochDay = start.plusDays(20).toEpochDay())

        assertEquals(Nudge.DRAW, nudge(planned, start.plusDays(20)))
        assertEquals(Nudge.SESSION_OVER, nudge(finished, start.plusDays(21)))
        assertEquals(Nudge.START_SESSION, nudge(finished, start.plusDays(22)))
    }
}
