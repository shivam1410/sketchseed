package com.shivam.sketchseed.notify

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.work.WorkManager
import com.shivam.sketchseed.data.Settings
import java.time.LocalDateTime
import java.util.UUID
import java.util.concurrent.TimeUnit
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * That a clock change re-anchors the reminders.
 *
 * Scope worth being honest about: this drives [ClockChangeReceiver.onReceive]
 * directly. It does not prove Android delivers the broadcast — TIMEZONE_CHANGED is
 * protected, so it cannot be sent from a test or from adb, and changing the
 * emulator's timezone needs root a Play Store image does not give. Delivery rests
 * on the manifest filter; what is tested here is that the handler does the right
 * thing once called.
 */
@RunWith(AndroidJUnit4::class)
class ClockChangeReceiverTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val reminders = SketchReminders(context)
    private val work = WorkManager.getInstance(context)

    @After
    fun tearDown() {
        reminders.cancel()
    }

    private fun liveWork() =
        work.getWorkInfosForUniqueWork(SketchReminders.WORK_NAME).get()
            .filterNot { it.state.isFinished }
            .single()

    /**
     * The work's identity, which changes only if it was genuinely re-enqueued.
     *
     * Deliberately not the scheduled time. Re-anchoring recomputes the delay to the
     * *same* wall-clock target, so with the timezone unchanged the fire moment must
     * not move — that invariance is the fix working, not evidence of a no-op.
     */
    private fun id() = liveWork().id

    private fun nextRun() = liveWork().nextScheduleTimeMillis

    private fun deliver(action: String) =
        ClockChangeReceiver().onReceive(context, Intent(action))

    @Test
    fun aTimezoneChangeReEnqueuesTheReminder() {
        reminders.schedule(Settings(), LocalDateTime.now())
        val before = id()
        val runBefore = nextRun()
        Thread.sleep(GAP_MS)

        deliver(Intent.ACTION_TIMEZONE_CHANGED)

        // onReceive hands off to a coroutine, so wait for the effect.
        assertTrue("nothing was re-enqueued within $SETTLE_MS ms", awaitReEnqueue(before))

        // Same target, freshly anchored: the delay shrank by exactly the time that
        // passed, so the moment it fires is unchanged.
        assertTrue("drifted off its target", Math.abs(nextRun() - runBefore) < TOLERANCE_MS)
    }

    @Test
    fun aManualClockChangeAlsoReEnqueues() {
        reminders.schedule(Settings(), LocalDateTime.now())
        val before = id()
        Thread.sleep(GAP_MS)

        deliver(Intent.ACTION_TIME_CHANGED)

        assertTrue("a manual clock set must re-anchor too", awaitReEnqueue(before))
    }

    @Test
    fun anUnrelatedBroadcastIsIgnored() {
        reminders.schedule(Settings(), LocalDateTime.now())
        val before = id()
        Thread.sleep(GAP_MS)

        deliver(Intent.ACTION_BATTERY_LOW)
        Thread.sleep(SETTLE_MS)

        assertEquals("the reminder must be untouched", before, id())
    }

    /** Polls rather than sleeping blind, so a fast machine is not punished. */
    private fun awaitReEnqueue(before: UUID): Boolean {
        val deadline = System.currentTimeMillis() + SETTLE_MS
        while (System.currentTimeMillis() < deadline) {
            if (id() != before) return true
            Thread.sleep(200)
        }
        return false
    }

    private companion object {
        val GAP_MS = TimeUnit.SECONDS.toMillis(4)

        /** Enqueue latency; far below the 4s gap that would signal real drift. */
        val TOLERANCE_MS = TimeUnit.SECONDS.toMillis(2)
        val SETTLE_MS = TimeUnit.SECONDS.toMillis(10)
    }
}
