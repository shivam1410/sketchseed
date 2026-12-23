package com.shivam.sketchseed.domain.model

import com.shivam.sketchseed.tutorials.Tutorial
import java.time.LocalDate
import kotlinx.serialization.Serializable

/** What a round practises. The objects stay random; the exercise is what repeats. */
@Serializable
enum class Skill { MIX, LINES, SHAPES, PROPORTION, SHADING }

/**
 * A stretch of days someone chose to draw for.
 *
 * Counted in calendar days, so it ends whether or not every day was drawn. That is
 * the point: a missed day passes, nothing piles up behind it, and there is always a
 * fresh start close by.
 */
@Serializable
data class Round(
    val id: Int,
    val lengthDays: Int,
    val skill: Skill = Skill.MIX,
    val startedOnEpochDay: Long,
    /** Ended by hand before its last day. */
    val stopped: Boolean = false,
    /** A video to watch before drawing. */
    val watch: Tutorial? = null,
    val shuffledOnEpochDay: Long? = null,
    val shuffles: Int = 0,
    /** What the user called it. Blank for one they left unnamed. */
    val title: String = "",
    /**
     * When to remind, as minutes past midnight; empty for never. Null in a round from
     * before each had its own times, which uses the one in settings.
     */
    val reminders: List<Int>? = null,
) {
    /** False only for a hand-edited or damaged backup, whose numbers would crash the maths. */
    val isValid: Boolean
        get() = lengthDays in 1..MAX_DAYS &&
            shuffles in 0..MAX_SHUFFLES &&
            startedOnEpochDay in 0..MAX_EPOCH_DAY

    val lastDay: LocalDate get() = LocalDate.ofEpochDay(startedOnEpochDay + lengthDays - 1)

    fun isActive(today: LocalDate): Boolean = !stopped && !today.isAfter(lastDay)

    /** Counting today, and never more than the round holds. */
    fun daysLeft(today: LocalDate): Int =
        (lastDay.toEpochDay() - today.toEpochDay() + 1).coerceIn(0, lengthDays.toLong()).toInt()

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
        const val MAX_REMINDERS = 10

        /** Sorted, without repeats, and never more than [MAX_REMINDERS]. */
        fun tidyReminders(minutes: List<Int>): List<Int> =
            minutes.filter { it in 0 until 24 * 60 }.distinct().sorted().take(MAX_REMINDERS)

        /** The year 2243, which is far enough. */
        private const val MAX_EPOCH_DAY = 100_000L
    }
}
