package com.shivam.sketchseed.calendar

import com.shivam.sketchseed.domain.model.DayRecord
import com.shivam.sketchseed.domain.model.Difficulty
import com.shivam.sketchseed.domain.model.PlanStep
import com.shivam.sketchseed.domain.model.Round
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SessionEventTest {

    private val start = LocalDate.of(2026, 3, 2)
    private val times = listOf(9 * 60, 13 * 60, 18 * 60)
    private val round = Round(
        id = 1,
        lengthDays = 7,
        startedOnEpochDay = start.toEpochDay(),
        plan = listOf(PlanStep("Slowly", sketches = 7)),
    )

    private fun drawn(day: Int, on: LocalDate, random: Boolean = false) = DayRecord(
        day = day,
        promptText = "Mug",
        difficulty = Difficulty.EASY,
        completedOnEpochDay = on.toEpochDay(),
        roundId = 1.takeUnless { random },
        random = random,
    )

    private fun event(
        records: List<DayRecord> = emptyList(),
        on: LocalDate = start,
        round: Round? = this.round,
        times: List<Int> = this.times,
    ) = SessionEvent.of(round, records, times, "Sketch", on)

    @Test
    fun `it starts at the last reminder and notifies at each of them`() {
        val event = event()!!

        assertEquals(18 * 60, event.startMinute)
        assertEquals(listOf(0, 5 * 60, 9 * 60), event.notifyBefore)
        assertEquals(start, event.firstDay)
        assertEquals(7, event.days)
    }

    @Test
    fun `drawing moves it to tomorrow, and a missed day moves it along`() {
        val one = listOf(drawn(1, start))

        val after = event(one)!!
        assertEquals(start.plusDays(1), after.firstDay)
        assertEquals(6, after.days)

        val later = event(one, start.plusDays(4))!!
        assertEquals(start.plusDays(4), later.firstDay)
        assertEquals(6, later.days)
    }

    @Test
    fun `a random sketch does not move it`() {
        assertEquals(event(), event(listOf(drawn(1, start, random = true))))
    }

    @Test
    fun `a session begun after drawing today starts tomorrow`() {
        val next = round.copy(id = 2, startedOnEpochDay = start.plusDays(1).toEpochDay())
        val event = event(listOf(drawn(1, start)), round = next)!!

        assertEquals(start.plusDays(1), event.firstDay)
        assertEquals(7, event.days)
    }

    @Test
    fun `an older session keeps its last day`() {
        val old = round.copy(plan = emptyList())

        assertEquals(5, event(on = start.plusDays(2), round = old)!!.days)
        assertNull(event(listOf(drawn(1, start.plusDays(6))), start.plusDays(6), old))
    }

    @Test
    fun `there is none without a running session or a time`() {
        assertNull(event(round = null))
        assertNull(event(times = emptyList()))
        assertNull(event(round = round.copy(stopped = true)))
        assertNull(event(round = round.copy(finishedOnEpochDay = start.toEpochDay())))
    }
}
