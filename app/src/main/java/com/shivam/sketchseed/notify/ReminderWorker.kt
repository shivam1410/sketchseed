package com.shivam.sketchseed.notify

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.shivam.sketchseed.SketchSeedApplication
import com.shivam.sketchseed.domain.DailyPrompt
import java.io.IOException
import kotlinx.coroutines.flow.first

/**
 * Nudges about a day that has not been drawn yet.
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

        val settings = container.settingsRepository.settings.first()
        if (!settings.remindersEnabled) {
            Log.i(TAG, "Reminders are switched off")
            return Result.success()
        }

        // A held-back job runs at the next opportunity, which is usually the moment
        // the app is opened — so without this the user taps the icon and is handed a
        // reminder for a time hours gone. Better to say nothing than the wrong thing.
        val at = settings.reminderTime
        if (ReminderTime.isStale(at, container.now())) {
            Log.i(TAG, "${ReminderTime.drift(at, container.now()).toMinutes()}min off $at; skipping")
            return Result.success()
        }

        val today = container.today()
        val records = container.journeyRepository.records.first()
        val round = container.journeyRepository.rounds.first().lastOrNull()

        when {
            round == null || records.any { it.completedOn == today } -> container.reminders.clear()

            round.isActive(today) -> {
                val pack = try {
                    container.promptRepository.pack()
                } catch (e: IOException) {
                    Log.e(TAG, "Prompt pack unreadable; nothing to remind about", e)
                    return Result.failure()
                }
                val daily = DailyPrompt.of(round, records, pack.prompts, today)
                container.reminders.showPrompt(daily.prompt.text, settings.reminderCue)
            }

            // Once, the day after it ran out. Not again: a finished round is not a debt.
            !round.stopped && today == round.lastDay.plusDays(1) -> container.reminders.showRoundOver()

            else -> container.reminders.clear()
        }
        return Result.success()
    }

    private companion object {
        const val TAG = "ReminderWorker"
    }
}
