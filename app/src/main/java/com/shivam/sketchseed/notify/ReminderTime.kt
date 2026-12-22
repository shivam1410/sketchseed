package com.shivam.sketchseed.notify

import java.time.Duration
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * When the daily reminder is due, and when it has come too late to be useful.
 *
 * There is one a day. Three were easy to stop seeing; one that lands on a moment
 * already in the day, like the end of dinner, has something to hold on to. The time
 * itself lives in [com.shivam.sketchseed.data.Settings].
 */
object ReminderTime {

    /**
     * How far a run may drift from its slot and still be worth posting.
     *
     * A nudge an hour late is still a nudge. "After dinner" arriving at breakfast
     * is a different message entirely.
     */
    val TOLERANCE: Duration = Duration.ofHours(2)

    /**
     * How long until [at] next comes round.
     *
     * Rolls to tomorrow when the time has already passed today, which is the
     * case for most times whenever reminders are switched on. Exactly-now
     * counts as passed, so moving a reminder onto the current minute does not
     * fire one on the spot.
     */
    fun initialDelay(at: LocalTime, now: LocalDateTime): Duration {
        val todayAt = now.toLocalDate().atTime(at)
        val next = if (todayAt.isAfter(now)) todayAt else todayAt.plusDays(1)
        return Duration.between(now, next)
    }

    /**
     * How far [now] sits from the nearest occurrence of [at]; positive is late.
     *
     * Measured against the nearest occurrence in either direction rather than
     * today's, so a run just after midnight is judged against last night's time
     * instead of being scored as almost a full day early.
     */
    fun drift(at: LocalTime, now: LocalDateTime): Duration {
        val todayAt = now.toLocalDate().atTime(at)
        return listOf(todayAt.minusDays(1), todayAt, todayAt.plusDays(1))
            .map { Duration.between(it, now) }
            .minByOrNull { it.absolute() }
            ?: Duration.ZERO
    }

    /**
     * Whether a run at [now] has drifted too far from [at] to post.
     *
     * WorkManager is inexact by design, and Doze, battery saver or an app
     * upgrade can hold a job for hours — it then runs at the next opportunity,
     * which is usually the moment the app is opened. Without this the user gets
     * a reminder the instant they open the app, naming a time long past.
     */
    fun isStale(at: LocalTime, now: LocalDateTime, tolerance: Duration = TOLERANCE): Boolean =
        drift(at, now).absolute() > tolerance

    /** [Duration.abs] is Java 18; this has to run on API 26. */
    private fun Duration.absolute(): Duration = if (isNegative) negated() else this
}
