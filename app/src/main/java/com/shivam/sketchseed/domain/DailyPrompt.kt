package com.shivam.sketchseed.domain

import com.shivam.sketchseed.domain.model.DayRecord
import com.shivam.sketchseed.domain.model.Difficulty
import com.shivam.sketchseed.domain.model.Prompt
import com.shivam.sketchseed.domain.model.Round
import com.shivam.sketchseed.domain.model.Skill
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
    /** Never [Skill.MIX]: a mixed round settles on one skill a day. */
    val skill: Skill,
    /** Picks one of the skill's exercises. Any non-negative number is fine. */
    val twistSeed: Int,
    val shufflesLeft: Int,
    /** The earlier sketch this asks for again, if it does. */
    val redrawOf: DayRecord? = null,
) {
    companion object {
        /** Every this many sketches, an old one comes round again. */
        const val REDRAW_EVERY = 10

        /** Hard subjects wait until this many sketches are behind someone. */
        const val HARD_AFTER = 30

        fun of(
            round: Round,
            records: List<DayRecord>,
            prompts: List<Prompt>,
            today: LocalDate,
        ): DailyPrompt {
            val shuffles = round.shufflesOn(today)
            val day = Random(round.id * 100_003L + today.toEpochDay())
            val order = subjects(records, prompts).shuffled(day)

            val twist = Random(day.nextLong() + shuffles)
            val skill = round.skill.takeUnless { it == Skill.MIX }
                ?: (Skill.entries - Skill.MIX).random(twist)

            // Shuffling away from a redraw gives an ordinary prompt.
            val again = if (shuffles == 0) redrawCandidate(records) else null

            return DailyPrompt(
                prompt = again
                    ?.let { Prompt(day = it.day, text = it.promptText, difficulty = it.difficulty) }
                    ?: order[shuffles % order.size],
                skill = skill,
                twistSeed = twist.nextInt(0, Int.MAX_VALUE),
                shufflesLeft = Round.MAX_SHUFFLES - shuffles,
                redrawOf = again,
            )
        }

        /** Undrawn subjects, or all of them again once those run low. */
        private fun subjects(records: List<DayRecord>, prompts: List<Prompt>): List<Prompt> {
            val suitable = prompts.filter {
                it.difficulty != Difficulty.HARD || records.size >= HARD_AFTER
            }
            val drawn = records.mapTo(mutableSetOf()) { it.promptText }
            return suitable.filter { it.text !in drawn }
                .takeIf { it.size > Round.MAX_SHUFFLES }
                ?: suitable
        }

        /** The oldest photographed sketch not yet redrawn, when one is due. */
        private fun redrawCandidate(records: List<DayRecord>): DayRecord? {
            if ((records.size + 1) % REDRAW_EVERY != 0) return null
            val redrawn = records.mapNotNullTo(mutableSetOf()) { it.redrawOf }
            return records
                .filter { it.photoFileName != null && it.redrawOf == null && it.day !in redrawn }
                .minByOrNull { it.completedOnEpochDay }
        }
    }
}
