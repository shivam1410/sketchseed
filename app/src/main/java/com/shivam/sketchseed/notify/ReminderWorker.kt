package com.shivam.sketchseed.notify

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.shivam.sketchseed.SketchSeedApplication
import com.shivam.sketchseed.domain.DailyPrompt
import com.shivam.sketchseed.domain.Subjects
import java.io.IOException
import java.time.LocalTime
import kotlinx.coroutines.flow.first

/**
 * Nudges about a day that has not been drawn yet, or a session that has not been started.
 *
 * The "no further notifications once the day is done" rule is enforced here
 * rather than by cancelling work when a day is completed. Deciding at fire time
 * is the version that cannot drift: whatever else happens — the app is killed,
 * the day is drawn on another device and restored, the clock rolls over — the
 * worker asks the same question it always asks, which is whether there is
 * something to draw right now.
 */
class ReminderWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as? SketchSeedApplication)?.container
            ?: return Result.failure()

        // A day may have gone by undrawn with the app closed, and the event moves along with it.
        container.syncCalendar()

        val settings = container.settingsRepository.settings.first()
        val round = container.journeyRepository.rounds.first().lastOrNull()
        val times = settings.remindersFor(round)
        if (times.isEmpty()) return Result.success()

        // A held-back job runs at the next opportunity, which is usually the moment
        // the app is opened — so without this the user taps the icon and is handed a
        // reminder for a time hours gone. Better to say nothing than the wrong thing.
        val minute = inputData.getInt(KEY_MINUTE, times.first())
        val at = LocalTime.of(minute / 60, minute % 60)
        if (ReminderTime.isStale(at, container.now())) {
            Log.i(TAG, "${ReminderTime.drift(at, container.now()).toMinutes()}min off $at; skipping")
            return Result.success()
        }

        val today = container.today()
        val records = container.journeyRepository.records.first()

        val nudge = Nudge.of(
            round = round,
            drawnToday = records.any { it.completedOn == today },
            today = today,
            isFirst = minute == times.first(),
            // Asked of the calendar itself: an event that is gone must not leave silence behind.
            inCalendar = settings.calendarReminds && container.calendar.holdsSession(settings.calendarId),
        )

        when (nudge) {
            Nudge.DRAW -> {
                val pack = try {
                    container.promptRepository.pack()
                } catch (e: IOException) {
                    Log.e(TAG, "Prompt pack unreadable; nothing to remind about", e)
                    return Result.failure()
                }
                val subjects = Subjects(pack.prompts, mine = container.subjectRepository.mine.first())
                val daily = DailyPrompt.of(checkNotNull(round), records, subjects, today)
                container.reminders.showPrompt(daily.prompt.text)
            }

            Nudge.SESSION_OVER -> container.reminders.showRoundOver()
            Nudge.START_SESSION -> container.reminders.showStartSession()
            Nudge.CLEAR -> container.reminders.clear()
            Nudge.SILENT -> Unit
        }
        return Result.success()
    }

    companion object {
        const val KEY_MINUTE = "minute"
        private const val TAG = "ReminderWorker"
    }
}
