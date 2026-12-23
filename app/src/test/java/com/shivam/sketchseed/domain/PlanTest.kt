package com.shivam.sketchseed.domain

import com.shivam.sketchseed.data.appJson
import com.shivam.sketchseed.domain.model.DayRecord
import com.shivam.sketchseed.domain.model.Difficulty
import com.shivam.sketchseed.domain.model.PlanStep
import com.shivam.sketchseed.domain.model.PromptPack
import com.shivam.sketchseed.domain.model.Round
import com.shivam.sketchseed.domain.model.afterSketches
import com.shivam.sketchseed.domain.model.firstSketches
import com.shivam.sketchseed.domain.model.fittedTo
import com.shivam.sketchseed.domain.model.sketches
import com.shivam.sketchseed.domain.model.stepAfter
import com.shivam.sketchseed.domain.model.tidied
import java.io.File
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanTest {

    private val goals = appJson.decodeFromString(
        GoalPack.serializer(),
        File("src/main/assets/plans.json").readText(),
    ).goals
    private val pack = appJson.decodeFromString(
        PromptPack.serializer(),
        File("src/main/assets/prompts.json").readText(),
    ).prompts

    private val plan = listOf(
        PlanStep("One", sketches = 2),
        PlanStep("Two", sketches = 4),
        PlanStep("Again", redraw = true),
    )
    private val start = LocalDate.of(2026, 12, 23)
    private val round = Round(id = 1, lengthDays = 7, startedOnEpochDay = start.toEpochDay(), plan = plan)

    private fun drawn(count: Int) = (1..count).map {
        DayRecord(it, "Thing $it", Difficulty.EASY, start.toEpochDay() + it, roundId = 1)
    }

    @Test
    fun `every bundled goal plans every length exactly`() {
        goals.forEach { goal ->
            (1..Round.MAX_DAYS).forEach { count ->
                val steps = goal.plan(count)
                assertEquals("${goal.title} for $count", count, steps.sketches)
                assertEquals("${goal.title} for $count", steps, steps.tidied())
                if (count >= 4) assertTrue(steps.last().redraw)
            }
        }
    }

    @Test
    fun `a week is three steps of two and the first one again`() {
        val week = goals.first().plan(7)

        assertEquals(listOf(2, 2, 2, 1), week.map { it.sketches })
        assertEquals(1, week.map { it.theme }.distinct().size)
        assertEquals(3, goals.first().plan(21).map { it.theme }.distinct().size)
    }

    @Test
    fun `the bundled subjects are usable`() {
        assertEquals(pack.size, pack.map { it.text }.toSet().size)
        assertEquals(pack.size, pack.map { it.day }.toSet().size)
        assertEquals("shoe", pack.first { it.text == "A shoe by your door" }.searchTerm)
        assertTrue(pack.filter { it.text.startsWith("Something") }.all { it.examples.size > 1 })
    }

    @Test
    fun `the step follows the sketches made`() {
        assertEquals(listOf("One", "One", "Two", "Two", "Two", "Two", "Again"), (0..6).map { plan.stepAfter(it)?.text })
        assertNull(plan.stepAfter(7))
    }

    @Test
    fun `cutting a plan anywhere loses nothing`() {
        (0..7).forEach { at ->
            assertEquals(at, plan.firstSketches(at).sketches)
            assertEquals(7 - at, plan.afterSketches(at).sketches)
        }
    }

    @Test
    fun `any plan can be made to fit and still end where it did`() {
        (1..30).forEach { count -> assertEquals(count, plan.fittedTo(count).sketches) }
        assertTrue(plan.fittedTo(3).last().redraw)
        assertEquals(1, plan.fittedTo(20).last().sketches)
        assertEquals(emptyList<PlanStep>(), emptyList<PlanStep>().fittedTo(5))
    }

    @Test
    fun `the last sketch is the first one again, however long it took`() {
        val daily = DailyPrompt.of(round, drawn(6), Subjects(pack), start.plusDays(200))

        assertEquals("Thing 1", daily.prompt.text)
        assertEquals(1, daily.redrawOf?.day)
    }

    @Test
    fun `a week's end goes back to that week's first, and the end to the very first`() {
        val twoWeeks = round.copy(lengthDays = 9, plan = plan + PlanStep("Three") + PlanStep("Again", redraw = true))
        val seven = drawn(7).map { if (it.day == 7) it.copy(redrawOf = 1) else it }

        assertEquals(1, DailyPrompt.of(twoWeeks, drawn(6), Subjects(pack), start.plusDays(20)).redrawOf?.day)
        assertNull(DailyPrompt.of(twoWeeks, seven, Subjects(pack), start.plusDays(20)).redrawOf)
        val eight = seven + drawn(8).last()
        assertEquals(1, DailyPrompt.of(twoWeeks, eight, Subjects(pack), start.plusDays(20)).redrawOf?.day)

        val longer = twoWeeks.copy(lengthDays = 10, plan = twoWeeks.plan + PlanStep("Four"))
        assertEquals(8, DailyPrompt.of(longer, eight, Subjects(pack), start.plusDays(20)).redrawOf?.day)
    }
}
