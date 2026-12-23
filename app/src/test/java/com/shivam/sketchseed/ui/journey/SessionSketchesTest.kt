package com.shivam.sketchseed.ui.journey

import com.shivam.sketchseed.domain.model.DayRecord
import com.shivam.sketchseed.domain.model.Difficulty
import com.shivam.sketchseed.domain.model.PlanStep
import com.shivam.sketchseed.domain.model.Round
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionSketchesTest {

    private fun record(day: Int, roundId: Int?) = DayRecord(
        day = day,
        promptText = "Thing $day",
        difficulty = Difficulty.EASY,
        completedOnEpochDay = 20_000L + day,
        roundId = roundId,
    )

    private val today = LocalDate.ofEpochDay(20_100L)

    @Test
    fun `sketches sit under their session, with the old ones last`() {
        val rounds = listOf(1, 2).map { Round(id = it, lengthDays = 7, startedOnEpochDay = 20_000L) }
        val records = listOf(record(1, null), record(2, null), record(3, 1), record(4, 2), record(5, 2))

        val sessions = records.bySession(rounds, today)

        assertEquals(listOf(2, 1, null), sessions.map { it.round?.id })
        assertEquals(listOf(listOf(5, 4), listOf(3), listOf(2, 1)), sessions.map { s -> s.sketches.map { it.number } })
    }

    @Test
    fun `random sketches have a place of their own and are not a session`() {
        val round = Round(id = 1, lengthDays = 7, startedOnEpochDay = 20_000L)
        val records = listOf(record(1, null), record(2, 1), record(3, null).copy(random = true))

        val state = JourneyUiState(sessions = records.bySession(listOf(round), today))

        assertEquals(listOf(3), state.sessions.single { it.random }.sketches.map { it.record.day })
        assertEquals(3, state.sketchCount)
        assertEquals(2, state.sessionCount)
    }

    private fun planned(id: Int) =
        Round(id = id, lengthDays = 7, plan = listOf(PlanStep("One line.", 7)), startedOnEpochDay = 20_000L)

    @Test
    fun `the running session leads, even before its first sketch`() {
        val rounds = listOf(planned(1).copy(stopped = true), planned(2))
        val records = listOf(record(1, 1), record(2, null).copy(random = true))

        val sessions = records.bySession(rounds, today)

        assertEquals(listOf(2, null, 1), sessions.map { it.round?.id })
        assertEquals(listOf(true, false, false), sessions.map { it.active })
        assertEquals(0, sessions.first().sketches.size)
    }

    @Test
    fun `the running session keeps its sketches when something random came later`() {
        val records = listOf(record(1, 1), record(2, 1), record(3, null).copy(random = true))

        val sessions = records.bySession(listOf(planned(1)), today)

        assertEquals(listOf(listOf(2, 1), listOf(3)), sessions.map { s -> s.sketches.map { it.number } })
    }

    @Test
    fun `a session that ended early is not running`() {
        val sessions = listOf(record(1, 1)).bySession(listOf(planned(1).copy(stopped = true)), today)

        assertEquals(listOf(false), sessions.map { it.active })
    }
}
