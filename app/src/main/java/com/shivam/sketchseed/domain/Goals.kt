package com.shivam.sketchseed.domain

import com.shivam.sketchseed.domain.model.PlanStep
import kotlinx.serialization.Serializable

/** Something to get better at, as authored in `assets/plans.json`. */
@Serializable
data class Goal(
    val title: String,
    val themes: List<Theme>,
) {
    /**
     * A plan of [count] sketches.
     *
     * Cut into blocks of about a week, one theme each, coming round again when the themes
     * run out: the same step on new subjects is practice, not repetition. A block closes by
     * drawing its first subject again, which is where the progress shows.
     */
    fun plan(count: Int): List<PlanStep> {
        val blocks = maxOf(1, (count + BLOCK / 2) / BLOCK)
        return (0 until blocks).flatMap { index ->
            // Spreads what does not divide evenly over the later blocks.
            val size = count * (index + 1) / blocks - count * index / blocks
            themes[index % themes.size].block(size, last = index == blocks - 1)
        }
    }

    private fun Theme.block(size: Int, last: Boolean): List<PlanStep> {
        val redraw = size >= MIN_WITH_REDRAW
        val room = if (redraw) size - 1 else size
        val used = steps.take(room)
        val practice = used.mapIndexed { index, step ->
            // The first steps get the spare sketches.
            val sketches = room / used.size + if (index < room % used.size) 1 else 0
            step.copy(theme = name, solid = solid, sketches = sketches)
        }
        val closing = PlanStep(
            text = if (last) CLOSING else WEEK_CLOSING,
            theme = name,
            redraw = true,
        )
        return if (redraw) practice + closing else practice
    }

    private companion object {
        const val BLOCK = 7
        const val MIN_WITH_REDRAW = 4

        // English like the steps around them, which are content rather than interface.
        const val WEEK_CLOSING = "Draw it again with what you've practised since."
        const val CLOSING = "Draw your first one again. Use everything from this session."
    }
}

@Serializable
data class Theme(
    val name: String,
    val solid: Boolean = false,
    val steps: List<PlanStep>,
)

@Serializable
data class GoalPack(val goals: List<Goal>)
