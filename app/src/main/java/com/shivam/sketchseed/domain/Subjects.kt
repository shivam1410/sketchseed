package com.shivam.sketchseed.domain

import com.shivam.sketchseed.domain.model.DayRecord
import com.shivam.sketchseed.domain.model.Difficulty
import com.shivam.sketchseed.domain.model.Prompt
import com.shivam.sketchseed.domain.model.Round
import java.time.LocalDate
import kotlin.math.ln
import kotlin.random.Random

/** Everything there is to draw: what ships with the app, and what the user would love to. */
data class Subjects(
    val pack: List<Prompt>,
    /** The user's own list. */
    val mine: List<String> = emptyList(),
    /** What the current session is about. With enough of these, nothing else comes up in it. */
    val wanted: List<String> = emptyList(),
    /** Texts from [pack] this session leaves out. */
    val avoided: List<String> = emptyList(),
) {
    /**
     * The suitable subjects in the order [seed] puts them; the first is the pick.
     *
     * Each gets a score of its own from the seed, so adding or drawing one leaves the
     * others in the order they were.
     */
    // ponytail: an addition can still land on top and become today's subject. Storing the
    // day's pick would stop that, if it ever bothers anyone.
    fun ordered(seed: Long, records: List<DayRecord>, solidOnly: Boolean = false): List<Prompt> {
        val drawn = records.sortedBy { it.completedAt }.map { it.promptText.lowercase() }
        val recent = drawn.takeLast(OWN_REST).toSet()
        val lately = drawn.takeLast(AROUND_REST).toSet()
        val ever = drawn.toSet()
        val left = avoided.mapTo(mutableSetOf()) { it.lowercase() }

        val suitable = pack.filter {
            it.text.lowercase() !in left &&
                !(solidOnly && it.flat) &&
                (it.difficulty != Difficulty.HARD || records.size >= HARD_AFTER)
        }
        val (around, objects) = suitable.partition { it.around }
        val asked = wanted.mapTo(mutableSetOf()) { it.lowercase() }
        val rolled = wanted.filter { it.lowercase() !in recent }.map(::own)
            .sortedBy { Random(seed * 31 + it.text.hashCode()).nextDouble() }
        if (rolled.size > Round.MAX_SHUFFLES) return rolled.sortedBy { it.text.lowercase() in ever }
        val own = mine.filter { it.lowercase() !in recent }

        val fresh = listOf(
            WANTED to rolled,
            MINE to own.filter { it.lowercase() !in asked }.map(::own),
            AROUND to around.filter { it.text.lowercase() !in lately },
            OBJECTS to objects.filter { it.text.lowercase() !in ever },
        )
        // Too few to shuffle through, so what was drawn long ago may come round again.
        val groups = if (fresh.sumOf { it.second.size } > Round.MAX_SHUFFLES) {
            fresh
        } else {
            val rested = suitable.filter { it.text.lowercase() !in recent }
            listOf(OBJECTS to rested.ifEmpty { suitable }.ifEmpty { pack })
        }

        return groups
            .flatMap { (weight, prompts) -> prompts.map { it to weight / prompts.size } }
            .sortedBy { (prompt, weight) ->
                val roll = Random(seed * 31 + prompt.text.hashCode()).nextDouble()
                -ln(1 - roll) / weight
            }
            .map { it.first }
    }

    /** A subject for a sketch outside any session, [skipped] of today's already passed over. */
    fun random(records: List<DayRecord>, today: LocalDate, skipped: Int): Prompt =
        ordered(-today.toEpochDay(), records).let { it[skipped % it.size] }

    companion object {
        /** Hard subjects wait until this many sketches are behind someone. */
        const val HARD_AFTER = 30

        /** Sketches before the same thing is offered again. */
        private const val OWN_REST = 5
        private const val AROUND_REST = 20

        /** How often each kind comes up, against the others. */
        private const val WANTED = 4.0
        private const val MINE = 2.0
        private const val AROUND = 3.0
        private const val OBJECTS = 1.0

        const val MAX_MINE = 100
        const val MAX_LENGTH = 40

        /** One of the user's own, in the shape of a bundled one. */
        fun own(text: String) = Prompt(day = 0, text = text, difficulty = Difficulty.MEDIUM)

        /** Splits "my bike, my cat" into subjects, trimmed and without repeats. */
        fun parse(text: String): List<String> = tidied(text.split(',', '\n'))

        fun tidied(subjects: List<String>): List<String> = subjects
            .map { it.trim().take(MAX_LENGTH).trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .take(MAX_MINE)
    }
}
