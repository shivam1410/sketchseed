package com.shivam.sketchseed.domain.model

import java.time.LocalDate
import kotlinx.serialization.Serializable

/** What a round practises. The objects stay random; the exercise is what repeats. */
@Serializable
enum class Skill { MIX, LINES, SHAPES, PROPORTION, SHADING }

/**
 * A stretch of drawing someone chose, called a session on screen.
 *
 * With a [plan] it is counted in sketches: a day off changes nothing, and the next
 * sketch is still the next step. One from before plans is counted in calendar days
 * and keeps to them until it ends.
 */
@Serializable
data class Round(
    val id: Int,
    val lengthDays: Int,
    val skill: Skill = Skill.MIX,
    val startedOnEpochDay: Long,
    /** Ended by hand before its last day. */
    val stopped: Boolean = false,
    val shuffledOnEpochDay: Long? = null,
    val shuffles: Int = 0,
    /** What the user called it. Blank for one they left unnamed. */
    val title: String = "",
    /**
     * When to remind, as minutes past midnight; empty for never. Null in a round from
     * before each had its own times, which uses the one in settings.
     */
    val reminders: List<Int>? = null,
    /** What it practises, in order. Copied in, so a later version cannot rewrite it. */
    val plan: List<PlanStep> = emptyList(),
    /** What the user said they wanted, in their words. Before 2.5, perhaps a ready-made goal's. */
    val goal: String = "",
    /** Things to draw that were asked for with this session in mind. */
    val subjects: List<String> = emptyList(),
    /** Bundled subjects to leave out of it. */
    val avoided: List<String> = emptyList(),
    /** The drawing day its last sketch was made. Only with a [plan]. */
    val finishedOnEpochDay: Long? = null,
) {
    /** False only for a hand-edited or damaged backup, whose numbers would crash the maths. */
    val isValid: Boolean
        get() = lengthDays in 1..MAX_DAYS &&
            shuffles in 0..MAX_SHUFFLES &&
            startedOnEpochDay in 0..MAX_EPOCH_DAY &&
            (finishedOnEpochDay ?: 0) in 0..MAX_EPOCH_DAY &&
            (plan.isEmpty() || plan.all { it.sketches in 1..MAX_DAYS } && plan.sketches == lengthDays)

    /** The last day on the calendar, or for one with a plan the day it was finished, if it is. */
    val lastDay: LocalDate?
        get() = if (plan.isEmpty()) {
            LocalDate.ofEpochDay(startedOnEpochDay + lengthDays - 1)
        } else {
            finishedOnEpochDay?.let(LocalDate::ofEpochDay)
        }

    fun isActive(today: LocalDate): Boolean = !stopped &&
        if (plan.isEmpty()) lastDay?.isBefore(today) == false else finishedOnEpochDay == null

    /** What was drawn in it, oldest first. */
    fun sketchesIn(records: List<DayRecord>): List<DayRecord> =
        records.filter { it.roundId == id }.sortedWith(compareBy({ it.completedAt }, { it.day }))

    /** Counting today, and never more than the round holds. Only for one without a [plan]. */
    fun daysLeft(today: LocalDate): Int =
        (startedOnEpochDay + lengthDays - today.toEpochDay()).coerceIn(0, lengthDays.toLong()).toInt()

    /** Shuffles used on [today]; yesterday's do not carry over. */
    fun shufflesOn(today: LocalDate): Int =
        if (shuffledOnEpochDay == today.toEpochDay()) shuffles else 0

    /** Uses up one of [today]'s shuffles, or changes nothing when none are left. */
    fun shuffled(today: LocalDate): Round {
        val used = shufflesOn(today)
        if (used >= MAX_SHUFFLES) return this
        return copy(shuffledOnEpochDay = today.toEpochDay(), shuffles = used + 1)
    }

    companion object {
        /** Enough to dodge a boring subject, too few to spend the evening choosing. */
        const val MAX_SHUFFLES = 3
        const val MAX_DAYS = 365
        const val MAX_TITLE = 40
        const val MAX_GOAL = 300
        const val MAX_REMINDERS = 10

        /** Sorted, without repeats, and never more than [MAX_REMINDERS]. */
        fun tidyReminders(minutes: List<Int>): List<Int> =
            minutes.filter { it in 0 until 24 * 60 }.distinct().sorted().take(MAX_REMINDERS)

        /** The year 2243, which is far enough. */
        private const val MAX_EPOCH_DAY = 100_000L
    }
}
