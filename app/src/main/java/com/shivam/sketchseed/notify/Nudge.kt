package com.shivam.sketchseed.notify

import com.shivam.sketchseed.domain.model.Round
import java.time.LocalDate

/** What a reminder should say when its time comes. */
enum class Nudge {
    /** There is a sketch waiting. */
    DRAW,

    /** The session ran out yesterday. */
    SESSION_OVER,

    /** Nothing is running, so there is nothing to draw until one is started. */
    START_SESSION,

    /** Today is drawn, so take down whatever is showing. */
    CLEAR,

    /** Already said today by an earlier reminder, or left to the calendar. */
    SILENT,
    ;

    companion object {
        /**
         * [isFirst] is the day's earliest reminder. Without a session, only that one speaks.
         *
         * [inCalendar] is when a calendar reminds about the session instead. It has nothing
         * to say once the session is over, so that still comes from here.
         */
        fun of(
            round: Round?,
            drawnToday: Boolean,
            today: LocalDate,
            isFirst: Boolean,
            inCalendar: Boolean = false,
        ): Nudge = when {
            drawnToday -> CLEAR
            round != null && round.isActive(today) -> if (inCalendar) SILENT else DRAW
            !isFirst -> SILENT
            round != null && !round.stopped && today == round.lastDay?.plusDays(1) -> SESSION_OVER
            else -> START_SESSION
        }
    }
}
