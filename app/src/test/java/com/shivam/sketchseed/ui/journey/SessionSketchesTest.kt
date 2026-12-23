package com.shivam.sketchseed.ui.journey

import com.shivam.sketchseed.domain.model.DayRecord
import com.shivam.sketchseed.domain.model.Difficulty
import com.shivam.sketchseed.domain.model.Round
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

    @Test
    fun `sketches sit under their session, with the old ones last`() {
        val rounds = listOf(1, 2).map { Round(id = it, lengthDays = 7, startedOnEpochDay = 20_000L) }
        val records = listOf(record(1, null), record(2, null), record(3, 1), record(4, 2), record(5, 2))

        val sessions = records.bySession(rounds)

        assertEquals(listOf(2, 1, null), sessions.map { it.round?.id })
        assertEquals(listOf(listOf(5, 4), listOf(3), listOf(2, 1)), sessions.map { s -> s.sketches.map { it.number } })
    }

    @Test
    fun `random sketches have a place of their own and are not a session`() {
        val round = Round(id = 1, lengthDays = 7, startedOnEpochDay = 20_000L)
        val records = listOf(record(1, null), record(2, 1), record(3, null).copy(random = true))

        val state = JourneyUiState(sessions = records.bySession(listOf(round)))

        assertEquals(listOf(3), state.sessions.single { it.random }.sketches.map { it.record.day })
        assertEquals(3, state.sketchCount)
        assertEquals(2, state.sessionCount)
    }
}
