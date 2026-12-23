package com.shivam.sketchseed.domain

import com.shivam.sketchseed.domain.model.PlanStep
import com.shivam.sketchseed.domain.model.Round
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoundTest {

    private val start = LocalDate.of(2026, 12, 23)
    private val round = Round(id = 1, lengthDays = 7, startedOnEpochDay = start.toEpochDay())

    @Test
    fun `a round lasts exactly its days, drawn or not`() {
        assertTrue(round.isActive(start))
        assertTrue(round.isActive(start.plusDays(6)))
        assertFalse(round.isActive(start.plusDays(7)))
    }

    @Test
    fun `days left counts today and never overruns`() {
        assertEquals(7, round.daysLeft(start))
        assertEquals(1, round.daysLeft(start.plusDays(6)))
        assertEquals(0, round.daysLeft(start.plusDays(30)))
        // A round set to begin tomorrow, because today is already drawn.
        assertEquals(7, round.daysLeft(start.minusDays(1)))
    }

    @Test
    fun `stopping ends it at once`() {
        assertFalse(round.copy(stopped = true).isActive(start))
    }

    @Test
    fun `one with a plan runs until its last sketch, not a date`() {
        val planned = round.copy(plan = listOf(PlanStep("Slowly", sketches = 7)))

        assertTrue(planned.isValid)
        assertTrue(planned.isActive(start.plusDays(300)))
        assertFalse(planned.copy(finishedOnEpochDay = start.toEpochDay()).isActive(start))
        assertFalse(planned.copy(lengthDays = 9).isValid)
    }
}
