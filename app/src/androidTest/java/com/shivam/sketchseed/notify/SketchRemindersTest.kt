package com.shivam.sketchseed.notify

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationManagerCompat
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.shivam.sketchseed.domain.model.Round
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Guards when the reminders are actually scheduled to fire.
 *
 * Instrumented rather than a JVM test because the bug lived in WorkManager's own
 * bookkeeping, not in our arithmetic. [ReminderTime.initialDelay] was always
 * correct; what went wrong was the point WorkManager measured it from.
 *
 * WorkManager fires periodic work at `last_enqueue_time + initialDelay`, and
 * [androidx.work.ExistingPeriodicWorkPolicy.UPDATE] preserves the *original*
 * `last_enqueue_time`. Rescheduling therefore wrote a fresh, correct delay and
 * then added it to a stale anchor, so every reminder fired early by however long
 * ago that slot was first created — which is why the 6pm and 10pm nudges ended
 * up arming for late morning.
 *
 * The invariant these tests hold is the one that was violated: a slot must be
 * scheduled `initialDelay` from *now*, no matter how many times it has already
 * been scheduled.
 */
@RunWith(AndroidJUnit4::class)
class SketchRemindersTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val reminders = SketchReminders(context)
    private val work = WorkManager.getInstance(context)

    @After
    fun tearDown() {
        reminders.cancel()
    }

    /**
     * How far off the promised fire time the reminder currently is, in millis.
     *
     * Filtered to the live record: cancelling and re-enqueueing leaves the cancelled
     * generation in the table until WorkManager prunes it.
     */
    private fun drift(): Long {
        val at = System.currentTimeMillis()
        val live = work.getWorkInfosForUniqueWork(SketchReminders.workName(0)).get()
            .single { !it.state.isFinished }
        return (live.nextScheduleTimeMillis - at) - live.initialDelayMillis
    }

    private fun assertOnTime() {
        val drift = drift()
        assertTrue("fires ${-drift}ms early", kotlin.math.abs(drift) < TOLERANCE_MS)
    }

    @Test
    fun reschedulingReAnchorsInsteadOfKeepingTheOriginalEnqueueTime() {
        // The gap is load-bearing. Under the old UPDATE policy the anchor stayed
        // put, so the second schedule came out exactly this much early; with the
        // two calls back to back the error would be milliseconds and invisible.
        reminders.schedule(listOf(18 * 60), LocalDateTime.now())
        assertOnTime()
        Thread.sleep(GAP_MS)
        reminders.schedule(listOf(18 * 60), LocalDateTime.now())
        assertOnTime()
    }

    @Test
    fun aMovedReminderIsNotRoundedDownToTheMinute() {
        // Duration.toMinutes() truncates, which fired every reminder up to 59
        // seconds early. Seconds still on the clock are what exposes it.
        val now = LocalDateTime.now().withSecond(37)
        val target = now.toLocalTime().plusMinutes(90)

        reminders.schedule(listOf(target.hour * 60 + target.minute), now)

        assertOnTime()
    }

    @Test
    fun theRemindersAnUpgradeLeavesBehindAreCancelled() {
        SketchReminders.RETIRED_WORK_NAMES.forEach {
            work.enqueueUniquePeriodicWork(
                it,
                ExistingPeriodicWorkPolicy.KEEP,
                PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
                    .setInitialDelay(5, TimeUnit.HOURS)
                    .build(),
            ).result.get()
        }

        reminders.schedule(listOf(18 * 60))

        SketchReminders.RETIRED_WORK_NAMES.forEach { name ->
            assertTrue(work.getWorkInfosForUniqueWork(name).get().all { it.state.isFinished })
        }
    }

    @Test
    fun thereIsOneJobPerTimeAndDroppingTimesDropsTheirJobs() {
        fun live() = (0 until Round.MAX_REMINDERS).count { index ->
            work.getWorkInfosForUniqueWork(SketchReminders.workName(index)).get()
                .any { !it.state.isFinished }
        }

        reminders.schedule((1..10).map { it * 60 })
        assertEquals(10, live())
        reminders.schedule(listOf(9 * 60, 20 * 60))
        assertEquals(2, live())
        reminders.schedule(emptyList())
        assertEquals(0, live())
    }

    @Test
    fun launchingRefreshesAReminderThatIsNotDueYet() {
        val later = LocalTime.now().plusHours(3)
        val times = listOf(later.hour * 60 + later.minute)
        fun id() = work.getWorkInfosForUniqueWork(SketchReminders.workName(0)).get()
            .single { !it.state.isFinished }.id

        reminders.schedule(times)
        val before = id()
        reminders.schedule(times, sparingDue = true)

        assertNotEquals(before, id())
    }

    @Test
    fun theChannelIsHighImportanceSoEachNudgeActuallySurfaces() {
        // At IMPORTANCE_DEFAULT a reminder made a sound but never showed a banner.
        reminders.ensureChannel()

        val channel = NotificationManagerCompat.from(context)
            .getNotificationChannelCompat(SketchReminders.CHANNEL_ID)

        assertNotNull("reminder channel was not created", channel)
        assertEquals(NotificationManager.IMPORTANCE_HIGH, channel?.importance)
    }

    @Test
    fun theRetiredChannelIsRemovedRatherThanLeftAlongsideTheNewOne() {
        // Android locks a channel's importance after creation, so the id had to
        // change. Leaving the old one behind would show the user two identical
        // "Daily reminders" entries in system settings, only one of which works.
        val manager = NotificationManagerCompat.from(context)
        manager.createNotificationChannel(
            NotificationChannel(
                SketchReminders.RETIRED_CHANNEL_ID,
                "stale",
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )

        reminders.ensureChannel()

        assertNull(
            "the old IMPORTANCE_DEFAULT channel is still listed",
            manager.getNotificationChannelCompat(SketchReminders.RETIRED_CHANNEL_ID),
        )
    }

    @Test
    fun cancellingLeavesNoScheduledWorkBehind() {
        reminders.schedule(listOf(18 * 60), LocalDateTime.now())
        reminders.cancel()

        val infos = work.getWorkInfosForUniqueWork(SketchReminders.workName(0)).get()
        assertTrue("live work after cancel", infos.all { it.state.isFinished })
    }

    private companion object {
        /** Enough to absorb enqueue latency, far tighter than the bug's error. */
        val TOLERANCE_MS = TimeUnit.SECONDS.toMillis(2)
        val GAP_MS = TimeUnit.SECONDS.toMillis(6)
    }
}
