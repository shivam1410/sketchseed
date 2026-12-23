package com.shivam.sketchseed.domain

import com.shivam.sketchseed.domain.model.DayRecord
import com.shivam.sketchseed.domain.model.PlanStep
import com.shivam.sketchseed.domain.model.Prompt
import com.shivam.sketchseed.domain.model.Round
import com.shivam.sketchseed.domain.model.Skill
import com.shivam.sketchseed.domain.model.sketches
import com.shivam.sketchseed.domain.model.stepAfter
import java.time.LocalDate
import kotlin.random.Random

/**
 * What to draw today.
 *
 * Worked out from the round, the date and the shuffles used rather than stored, so
 * the reminder and the screen agree without either of them writing anything.
 */
data class DailyPrompt(
    val prompt: Prompt,
    val shufflesLeft: Int,
    /** What to practise, or null in a round from before they had plans. */
    val step: PlanStep? = null,
    /** For a round without a plan. Never [Skill.MIX]: a mixed round settles on one skill a day. */
    val skill: Skill = Skill.LINES,
    /** Picks one of the skill's exercises. Any non-negative number is fine. */
    val twistSeed: Int = 0,
    /** The earlier sketch this asks for again, if it does. */
    val redrawOf: DayRecord? = null,
) {
    companion object {
        /** In a round without a plan, every this many sketches an old one comes round again. */
        const val REDRAW_EVERY = 10

        fun of(
            round: Round,
            records: List<DayRecord>,
            subjects: Subjects,
            today: LocalDate,
        ): DailyPrompt {
            // A random sketch made this morning should not change what the session asks for.
            val before = records.filter { it.completedOn < today }
            val shuffles = round.shufflesOn(today)
            val seed = round.id * 100_003L + today.toEpochDay()
            val step = round.plan.stepAfter(round.sketchesIn(records).size)

            // Shuffling away from a redraw gives an ordinary subject.
            val again = when {
                shuffles > 0 -> null
                step == null -> oldestDue(before)
                step.redraw -> firstDue(round, records)
                else -> null
            }
            val order = subjects
                .copy(wanted = round.subjects, avoided = round.avoided)
                .ordered(seed, before, solidOnly = step?.solid == true)
            val twist = Random(seed * 31 + shuffles)

            return DailyPrompt(
                prompt = again?.asPrompt(subjects.pack) ?: order[shuffles % order.size],
                shufflesLeft = Round.MAX_SHUFFLES - shuffles,
                step = step,
                skill = round.skill.takeUnless { it == Skill.MIX }
                    ?: (Skill.entries - Skill.MIX).random(twist),
                twistSeed = twist.nextInt(0, Int.MAX_VALUE),
                redrawOf = again,
            )
        }

        /** Looked up again for its search words, which a record does not keep. */
        private fun DayRecord.asPrompt(pack: List<Prompt>): Prompt =
            pack.firstOrNull { it.text == promptText }
                ?: Prompt(day = day, text = promptText, difficulty = difficulty)

        /** The oldest photographed sketch not yet redrawn, when one is due. */
        private fun oldestDue(records: List<DayRecord>): DayRecord? {
            if ((records.size + 1) % REDRAW_EVERY != 0) return null
            val redrawn = records.mapNotNullTo(mutableSetOf()) { it.redrawOf }
            return records
                .filter { it.photoFileName != null && it.redrawOf == null && it.day !in redrawn }
                .minByOrNull { it.completedOnEpochDay }
        }

        /** The round's first sketch at its very end; before that, the first since the last redraw. */
        private fun firstDue(round: Round, records: List<DayRecord>): DayRecord? {
            val drawn = round.sketchesIn(records)
            if (drawn.size == round.plan.sketches - 1) return drawn.firstOrNull()
            return drawn.takeLastWhile { it.redrawOf == null }.firstOrNull()
        }
    }
}
