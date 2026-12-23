package com.shivam.sketchseed.domain.model

import kotlinx.serialization.Serializable

/** One thing to practise, for [sketches] sketches in a row, each of a different subject. */
@Serializable
data class PlanStep(
    /** The instruction, as it is shown on the day. */
    val text: String,
    val sketches: Int = 1,
    /** The part of the session it belongs to, such as "Light". */
    val theme: String = "",
    /** It is about form or light, so a leaf or an envelope would not do. */
    val solid: Boolean = false,
    /** Draws an earlier subject from this session again, to compare. */
    val redraw: Boolean = false,
    /** What to search for to see it done. */
    val how: String = "",
) {
    companion object {
        const val MAX_TEXT = 140
        const val MAX_LABEL = 40
    }
}

val List<PlanStep>.sketches: Int get() = sumOf { it.sketches }

/** The step for the sketch after [done] others, or null past the end. */
fun List<PlanStep>.stepAfter(done: Int): PlanStep? {
    var end = 0
    return firstOrNull { step ->
        end += step.sketches
        done < end
    }
}

/** The steps of the first [count] sketches, cutting one in two where the line falls inside it. */
fun List<PlanStep>.firstSketches(count: Int): List<PlanStep> {
    var left = count
    return mapNotNull { step ->
        val taken = minOf(left, step.sketches)
        left -= taken
        step.copy(sketches = taken).takeIf { taken > 0 }
    }
}

/** What [firstSketches] leaves behind. */
fun List<PlanStep>.afterSketches(count: Int): List<PlanStep> {
    var skip = count
    return mapNotNull { step ->
        val skipped = minOf(skip, step.sketches)
        skip -= skipped
        step.copy(sketches = step.sketches - skipped).takeIf { it.sketches > 0 }
    }
}

/**
 * Makes steps from outside the app safe to use: a backup, or an AI's reply.
 *
 * Text is cut to length and blank steps go. Counts are left for [fittedTo] or
 * [Round.isValid] to judge.
 */
fun List<PlanStep>.tidied(): List<PlanStep> =
    filter { it.text.isNotBlank() && it.sketches in 1..Round.MAX_DAYS }
        .take(Round.MAX_DAYS)
        .map {
            it.copy(
                text = it.text.trim().take(PlanStep.MAX_TEXT),
                theme = it.theme.trim().take(PlanStep.MAX_LABEL),
                how = it.how.trim().take(PlanStep.MAX_LABEL * 2),
            )
        }

/**
 * Exactly [count] sketches long, whatever was asked for.
 *
 * Trims from the end or stretches the last ordinary step, keeping a closing redraw last.
 */
fun List<PlanStep>.fittedTo(count: Int): List<PlanStep> {
    if (isEmpty() || count < 1) return emptyList()
    val closing = last().takeIf { it.redraw && count > 1 && size > 1 }?.copy(sketches = 1)
    val body = if (closing == null) this else dropLast(1)
    val room = count - if (closing == null) 0 else 1

    val short = room - body.sketches
    val fitted = if (short <= 0) {
        body.firstSketches(room)
    } else {
        val grow = body.indexOfLast { !it.redraw }.coerceAtLeast(0)
        body.mapIndexed { index, step ->
            if (index == grow) step.copy(sketches = step.sketches + short) else step
        }
    }
    return fitted + listOfNotNull(closing)
}
