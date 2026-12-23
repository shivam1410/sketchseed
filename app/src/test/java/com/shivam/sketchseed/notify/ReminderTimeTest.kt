package com.shivam.sketchseed.notify

import com.shivam.sketchseed.data.Settings
import com.shivam.sketchseed.domain.model.Round
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * When the reminder next comes round.
 *
 * Worth testing because the failure is invisible: get the roll-to-tomorrow wrong
 * and reminders either fire the instant they are switched on, or silently not at
 * all for a day.
 */
class ReminderTimeTest {

    private val day = LocalDate.of(2026, 8, 3)

    private fun at(hour: Int, minute: Int = 0) = LocalDateTime.of(day, LocalTime.of(hour, minute))

    @Test
    fun `the time comes from settings, and a bad one cannot crash the scheduler`() {
        assertEquals(LocalTime.of(18, 0), Settings().reminderTime)
        assertEquals(LocalTime.of(7, 30), Settings(reminderMinute = 7 * 60 + 30).reminderTime)
        assertEquals(LocalTime.of(23, 59), Settings(reminderMinute = 99_999).reminderTime)
    }

    @Test
    fun `a session's own times win, and an older one uses the app-wide time`() {
        val round = Round(id = 1, lengthDays = 7, startedOnEpochDay = 0)

        assertEquals(listOf(18 * 60), Settings().remindersFor(null))
        assertEquals(listOf(18 * 60), Settings().remindersFor(round))
        assertEquals(emptyList<Int>(), Settings(remindersEnabled = false).remindersFor(round))
        assertEquals(emptyList<Int>(), Settings().remindersFor(round.copy(reminders = emptyList())))
        assertEquals(listOf(60), Settings().remindersFor(round.copy(reminders = listOf(60))))
    }

    @Test
    fun `there are never more than ten, whatever is asked for`() {
        assertEquals((0..9).toList(), Round.tidyReminders((0..30).reversed() + 5 + 9_999 + -1))
    }

    @Test
    fun `it is always due within the next twenty four hours`() {
        for (hour in 0..23) {
            val minutes = ReminderTime.initialDelay(LocalTime.of(18, 0), at(hour)).toMinutes()
            assertTrue("$hour:00 gave $minutes minutes", minutes in 1..(24 * 60))
        }
    }

    @Test
    fun `a slot later today is waited for, not skipped`() {
        val delay = ReminderTime.initialDelay(LocalTime.of(18, 0), at(14))

        assertEquals(4 * 60, delay.toMinutes())
    }

    @Test
    fun `a slot already past today rolls to tomorrow`() {
        val delay = ReminderTime.initialDelay(LocalTime.of(9, 0), at(14))

        assertEquals(19 * 60, delay.toMinutes())
    }

    @Test
    fun `enabling exactly on the hour does not fire immediately`() {
        // Otherwise switching reminders on at 09:00 would nudge on the spot,
        // which reads as a bug rather than a reminder.
        val delay = ReminderTime.initialDelay(LocalTime.of(9, 0), at(9))

        assertEquals(24 * 60, delay.toMinutes())
    }

    @Test
    fun `a minute before the slot waits only that minute`() {
        val delay = ReminderTime.initialDelay(LocalTime.of(22, 0), at(21, 59))

        assertEquals(1, delay.toMinutes())
    }

    // ── Staleness: a job the OS held back must not nudge for a slot long gone ──

    @Test
    fun `a run on time is not stale`() {
        assertFalse(ReminderTime.isStale(LocalTime.of(9, 0), at(9, 0)))
    }

    @Test
    fun `a run a few minutes late is still worth posting`() {
        // WorkManager is inexact by design; nine seconds to a few minutes is normal.
        assertFalse(ReminderTime.isStale(LocalTime.of(9, 0), at(9, 12)))
    }

    @Test
    fun `a run just inside the tolerance still posts`() {
        assertFalse(ReminderTime.isStale(LocalTime.of(9, 0), at(10, 59)))
    }

    @Test
    fun `a run hours late is stale`() {
        // The reported symptom: a deferred job runs when the app is next opened, and
        // a morning nudge arrives at teatime.
        assertTrue(ReminderTime.isStale(LocalTime.of(9, 0), at(15, 30)))
    }

    @Test
    fun `lateness is measured against the nearest occurrence, not today's`() {
        // 00:30 against a 22:00 slot is two and a half hours late, not twenty-one
        // and a half early. Getting this wrong would mark every after-midnight run
        // stale regardless of its slot.
        assertEquals(150, ReminderTime.drift(LocalTime.of(22, 0), at(0, 30)).toMinutes())
    }

    @Test
    fun `a night slot run shortly after midnight is judged on that basis`() {
        assertFalse(ReminderTime.isStale(LocalTime.of(22, 0), at(23, 30)))
        assertTrue(ReminderTime.isStale(LocalTime.of(22, 0), at(1, 30)))
    }

    @Test
    fun `drift is positive when late and negative when early`() {
        assertTrue(ReminderTime.drift(LocalTime.of(9, 0), at(10, 0)).toMinutes() > 0)
        assertTrue(ReminderTime.drift(LocalTime.of(9, 0), at(8, 0)).toMinutes() < 0)
    }
}
