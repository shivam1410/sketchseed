package com.shivam.sketchseed.ui.daydetail

import com.shivam.sketchseed.domain.model.DayRecord
import com.shivam.sketchseed.domain.model.Difficulty
import com.shivam.sketchseed.domain.model.Round
import com.shivam.sketchseed.ui.journey.bySession
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class SketchPagesTest {

    private fun record(day: Int, roundId: Int?, redrawOf: Int? = null) = DayRecord(
        day = day,
        promptText = "Thing $day",
        difficulty = Difficulty.EASY,
        completedOnEpochDay = 20_000L + day,
        roundId = roundId,
        redrawOf = redrawOf,
    )

    /** Two days after the third sketch, one after the fourth. */
    private val today = LocalDate.ofEpochDay(20_005L)
    private val rounds = listOf(Round(id = 1, lengthDays = 7, startedOnEpochDay = 20_000L))
    private val records = listOf(record(1, null), record(2, null), record(3, 1), record(4, 1, redrawOf = 1))

    @Test
    fun `swiping follows the order Journey shows, across sessions`() {
        val shown = records.bySession(rounds, today).flatMap { it.sketches }.map { it.number }

        assertEquals(listOf(4, 3, 2, 1), records.pages(rounds, today).map { it.number })
        assertEquals(shown, records.pages(rounds, today).map { it.number })
    }

    @Test
    fun `each page carries its own session and the sketch it drew again`() {
        val pages = records.pages(rounds, today)

        assertEquals(listOf(1, 1, null, null), pages.map { it.round?.id })
        assertEquals(listOf(1, null, null, null), pages.map { it.earlier?.day })
    }

    @Test
    fun `another sketch can be added for two days and no longer`() {
        val pages = records.pages(rounds, today)

        assertEquals(listOf(true, true, false, false), pages.map { it.canAddExtra })
        assertEquals(listOf(false, false, false, false), pages.map { it.isToday })
        assertEquals(true, records.pages(rounds, today.minusDays(1)).first().isToday)
    }
}
