package com.shivam.sketchseed.ui.today

import com.shivam.sketchseed.domain.DailyPrompt
import com.shivam.sketchseed.domain.Subjects
import com.shivam.sketchseed.domain.model.DayRecord
import com.shivam.sketchseed.domain.model.Round
import java.time.LocalDate

/** What the user should be looking at today. */
sealed interface TodayMode {
    data object Loading : TodayMode

    /** A round is running, whether or not today's sketch is done. */
    sealed interface Running : TodayMode {
        val round: Round

        /** How many of its sketches are done. */
        val drawn: Int
    }

    /** No round is running, so pick one. [finished] is the one that just ended, if any. */
    data class Choose(
        val finished: Round?,
        /** What was drawn in it. */
        val made: List<DayRecord>,
        /** The latest round however it ended, or null when this is the first. */
        val previous: Round?,
    ) : TodayMode

    /** There is something to draw. */
    data class Draw(
        override val round: Round,
        override val drawn: Int,
        val daily: DailyPrompt,
        /** This will be the user's nth sketch. */
        val number: Int,
        val daysLeft: Int,
    ) : Running {
        /** Which sketch of its plan this is, or null in a round without one. */
        val position: Int? get() = (drawn + 1).takeIf { round.plan.isNotEmpty() }
    }

    /** Today's sketch is done. [earlier] is the one it drew again, if it did. */
    data class Rest(
        override val round: Round,
        override val drawn: Int,
        val finished: DayRecord,
        val earlier: DayRecord?,
    ) : Running

    companion object {
        fun of(
            records: List<DayRecord>,
            round: Round?,
            subjects: Subjects,
            today: LocalDate,
        ): TodayMode {
            if (subjects.pack.isEmpty()) return Loading

            // A random sketch leaves the session where it was, so its next step still stands.
            val done = records.firstOrNull { it.completedOn == today && !it.random }
            // The last day drawn is the end; waiting for tomorrow to say so wastes the moment.
            val finishedToday = done != null && done.roundId == round?.id && today == round?.lastDay

            if (round == null || !round.isActive(today) || finishedToday) {
                return Choose(
                    finished = round?.takeUnless { it.stopped },
                    made = records.filter { round != null && it.roundId == round.id },
                    previous = round,
                )
            }

            val drawn = round.sketchesIn(records).size
            if (done != null) {
                return Rest(round, drawn, done, earlier = records.firstOrNull { it.day == done.redrawOf })
            }

            return Draw(
                round = round,
                drawn = drawn,
                daily = DailyPrompt.of(round, records, subjects, today),
                number = records.size + 1,
                daysLeft = round.daysLeft(today),
            )
        }
    }
}
