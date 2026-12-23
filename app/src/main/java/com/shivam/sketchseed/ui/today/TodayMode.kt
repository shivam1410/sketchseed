package com.shivam.sketchseed.ui.today

import com.shivam.sketchseed.domain.DailyPrompt
import com.shivam.sketchseed.domain.model.DayRecord
import com.shivam.sketchseed.domain.model.Prompt
import com.shivam.sketchseed.domain.model.Round
import java.time.LocalDate

/** What the user should be looking at today. */
sealed interface TodayMode {
    data object Loading : TodayMode

    /** No round is running, so pick one. [finished] is the one that just ended, if any. */
    data class Choose(
        val finished: Round?,
        /** What was drawn in it. */
        val made: List<DayRecord>,
        val totalSketches: Int,
        /** The latest round however it ended, or null when this is the first. */
        val previous: Round?,
    ) : TodayMode

    /** There is something to draw. */
    data class Draw(
        val round: Round,
        val daily: DailyPrompt,
        /** This will be the user's nth sketch. */
        val number: Int,
        val daysLeft: Int,
        val welcomeBack: Boolean,
    ) : TodayMode

    /** Today's sketch is done. [earlier] is the one it drew again, if it did. */
    data class Rest(val finished: DayRecord, val earlier: DayRecord?) : TodayMode

    companion object {
        /** Days since the last sketch that make this a return rather than a day off. */
        const val AWAY_DAYS = 3

        fun of(
            records: List<DayRecord>,
            round: Round?,
            prompts: List<Prompt>,
            today: LocalDate,
        ): TodayMode {
            if (prompts.isEmpty()) return Loading

            val done = records.firstOrNull { it.completedOn == today }
            // The last day drawn is the end; waiting for tomorrow to say so wastes the moment.
            val finishedToday = done != null && done.roundId == round?.id && today == round?.lastDay

            if (round == null || !round.isActive(today) || finishedToday) {
                return Choose(
                    finished = round?.takeUnless { it.stopped },
                    made = records.filter { round != null && it.roundId == round.id },
                    totalSketches = records.size,
                    previous = round,
                )
            }

            if (done != null) {
                return Rest(done, earlier = records.firstOrNull { it.day == done.redrawOf })
            }

            val last = records.maxOfOrNull { it.completedOn }
            return Draw(
                round = round,
                daily = DailyPrompt.of(round, records, prompts, today),
                number = records.size + 1,
                daysLeft = round.daysLeft(today),
                welcomeBack = last != null && !last.plusDays(AWAY_DAYS.toLong()).isAfter(today),
            )
        }
    }
}
