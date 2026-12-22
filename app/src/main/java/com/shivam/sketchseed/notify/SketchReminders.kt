package com.shivam.sketchseed.notify

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.shivam.sketchseed.MainActivity
import com.shivam.sketchseed.R
import com.shivam.sketchseed.data.Settings
import java.time.LocalDateTime
import java.util.concurrent.TimeUnit

/**
 * Posts and schedules the daily reminder.
 *
 * Everything that needs a Context lives here so the rest of the app can reach
 * reminders through the container without holding one.
 */
class SketchReminders(private val context: Context) {

    private val manager get() = NotificationManagerCompat.from(context)

    /** True once the user has allowed notifications, or on versions without the prompt. */
    val permitted: Boolean
        get() = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    /** False when the user has turned the app's notifications off in system settings. */
    val enabledInSystemSettings: Boolean get() = manager.areNotificationsEnabled()

    /**
     * Creates the reminder channel, retiring the earlier one.
     *
     * [NotificationManager.IMPORTANCE_HIGH] so the nudge gets a heads-up banner; at
     * IMPORTANCE_DEFAULT it made a sound but never surfaced.
     *
     * The id carries a version because Android locks a channel's importance once
     * it has been created — raising it in place reaches nobody who already has the
     * app. A new id is the only way the change lands on an existing install, and
     * the old channel is deleted so system settings does not list two.
     */
    fun ensureChannel() {
        manager.deleteNotificationChannel(RETIRED_CHANNEL_ID)
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.reminder_channel_name),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(R.string.reminder_channel_description)
            setShowBadge(true)
        }
        manager.createNotificationChannel(channel)
    }

    /** Nudges about [subject]. The words are small on purpose: two minutes is the whole ask. */
    fun showPrompt(subject: String, cue: String) = post(
        title = if (cue.isBlank()) {
            context.getString(R.string.reminder_title)
        } else {
            context.getString(R.string.reminder_title_after, cue)
        },
        text = context.getString(R.string.reminder_body, subject),
    )

    /** Says once that a round is over, since nothing else would bring anyone back. */
    fun showRoundOver() = post(
        title = context.getString(R.string.reminder_round_over_title),
        text = context.getString(R.string.reminder_round_over_body),
    )

    private fun post(title: String, text: String) {
        if (!permitted) {
            Log.i(TAG, "Not permitted to post notifications")
            return
        }

        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()

        try {
            manager.notify(NOTIFICATION_ID, notification)
        } catch (e: SecurityException) {
            // Permission can be revoked between the check above and here.
            Log.w(TAG, "Notification refused", e)
        }
    }

    /** Clears any showing reminder, e.g. once the day has been drawn. */
    fun clear() {
        manager.cancel(NOTIFICATION_ID)
    }

    // ── Scheduling ───────────────────────────────────────────────────────────

    /**
     * Queues the reminder as daily repeating work, clearing out the old extra two.
     *
     * WorkManager rather than exact alarms: a drawing reminder is fine arriving a
     * few minutes late, and this survives reboots and Doze without needing the
     * exact-alarm permission that Android now guards closely.
     */
    fun schedule(settings: Settings, now: LocalDateTime = LocalDateTime.now()) {
        ensureChannel()
        val work = WorkManager.getInstance(context)
        RETIRED_WORK_NAMES.forEach(work::cancelUniqueWork)

        val request = PeriodicWorkRequestBuilder<ReminderWorker>(1, TimeUnit.DAYS)
            // Milliseconds, not minutes: Duration.toMinutes() truncates, which
            // fired every reminder up to 59 seconds early.
            .setInitialDelay(
                ReminderTime.initialDelay(settings.reminderTime, now).toMillis(),
                TimeUnit.MILLISECONDS,
            )
            .build()

        // CANCEL_AND_REENQUEUE, not UPDATE.
        //
        // WorkManager fires periodic work at last_enqueue_time + initialDelay, and
        // UPDATE keeps the *original* last_enqueue_time. So the delay — correctly
        // measured from now — was being added to whenever the reminder was first
        // created, and it fired early by exactly that gap. Re-enqueueing resets the
        // anchor, and is harmless: ReminderWorker decides whether to notify when it
        // runs.
        work.enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE,
            request,
        )
    }

    fun cancel() {
        val work = WorkManager.getInstance(context)
        (RETIRED_WORK_NAMES + WORK_NAME).forEach(work::cancelUniqueWork)
        clear()
    }

    internal companion object {
        private const val TAG = "SketchReminders"

        /** Bump the suffix to change channel settings a user already has. */
        const val CHANNEL_ID = "daily-reminders-v2"

        /** The IMPORTANCE_DEFAULT channel this replaced; deleted on first run. */
        const val RETIRED_CHANNEL_ID = "daily-reminders"

        const val NOTIFICATION_ID = 1001

        const val WORK_NAME = "sketchseed-reminder-evening"

        /** The other two of the three reminders older versions scheduled. */
        val RETIRED_WORK_NAMES = listOf("sketchseed-reminder-morning", "sketchseed-reminder-night")
    }
}
