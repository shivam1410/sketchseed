package com.shivam.sketchseed.ui.round

import com.shivam.sketchseed.domain.model.PlanStep
import com.shivam.sketchseed.planner.Avoided
import com.shivam.sketchseed.planner.PlanIdea
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanDraftTest {

    private val faces = Avoided("faces", listOf("Portrait"))
    private val idea = PlanIdea("Cats", listOf(PlanStep("Softer lines.", 1)), listOf("my cat", "my bike"), listOf("my bike"), listOf(faces))

    @Test
    fun `a revision keeps the title and does not bring back what was taken off`() {
        val draft = PlanDraft(
            title = "Mine",
            goal = "cats",
            steps = listOf(PlanStep("One line.", 2)),
            subjects = listOf("my hat", "a mug"),
            named = listOf("my hat"),
            removed = setOf("my cat", "faces"),
        )

        val revised = draft.revised(idea)

        assertEquals("Mine", revised.title)
        assertEquals(listOf("Softer lines."), revised.steps.map { it.text })
        assertEquals(listOf("my hat", "my bike"), revised.subjects)
        assertTrue(revised.avoid.isEmpty())
    }

    @Test
    fun `changing the last sketch still brings the first subject back`() {
        val draft = PlanDraft("", "cats", listOf(PlanStep("Again.", 1, redraw = true)))

        val revised = draft.revised(idea)

        assertTrue(revised.steps.single().redraw)
        assertEquals("Cats", revised.title)
        assertEquals(listOf(faces), revised.avoid)
    }
}
