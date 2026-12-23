package com.shivam.sketchseed.calendar

import com.shivam.sketchseed.domain.model.DayRecord
import com.shivam.sketchseed.domain.model.Round
import java.time.LocalDate

/**
 * What is left of a session, as one daily event.
 *
 * It holds only what is still to come. A missed day is moved along rather than left
 * behind, and a day already drawn is not on it, so its later notifications never come.
 */
data class SessionEvent(
    val title: String,
    val firstDay: LocalDate,
    /** Minutes past midnight. */
    val startMinute: Int,
    val days: Int,
    /** How long before the start each notification comes, nearest first. */
    val notifyBefore: List<Int>,
) {
    companion object {
        /**
         * Null when there is nothing to put in a calendar.
         *
         * A calendar can only notify before an event starts, so a 9am event could not
         * notify at 6pm. The last of [reminders] is the start, and the rest come before it.
         */
        fun of(
            round: Round?,
            records: List<DayRecord>,
            reminders: List<Int>,
            title: String,
            today: LocalDate,
        ): SessionEvent? {
            if (round == null || !round.isActive(today)) return null
            val start = reminders.maxOrNull() ?: return null

            val drawnToday = records.any { it.completedOn == today && !it.random }
            val next = if (drawnToday) today.plusDays(1) else today
            val firstDay = maxOf(next, LocalDate.ofEpochDay(round.startedOnEpochDay))
            val days = if (round.plan.isEmpty()) {
                round.daysLeft(firstDay)
            } else {
                round.lengthDays - round.sketchesIn(records).size
            }
            if (days <= 0) return null
            return SessionEvent(title, firstDay, start, days, reminders.map { start - it }.sorted())
        }
    }
}
