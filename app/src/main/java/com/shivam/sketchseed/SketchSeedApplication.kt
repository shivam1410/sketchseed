package com.shivam.sketchseed

import android.app.Application
import com.shivam.sketchseed.backup.AutoBackupScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectIndexed
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class SketchSeedApplication : Application() {

    lateinit var container: AppContainer
        private set

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        scheduleBackups()
        scheduleReminders()
        keepCalendar()
    }

    /** Outlives the screen that asked, since a share closes as soon as it is saved. */
    fun refreshTutorialDetails() {
        scope.launch { container.tutorialRepository.fillMissingDetails() }
    }

    /**
     * Keeps the daily reminders in step with the round they belong to.
     *
     * Watching rather than calling the scheduler from each screen, so starting a round,
     * changing its times and restoring a backup are all covered. Re-scheduling on every
     * launch is harmless, and repairs a queue the system or an app upgrade cleared.
     */
    private fun scheduleReminders() {
        scope.launch {
            combine(
                container.settingsRepository.settings,
                container.journeyRepository.rounds,
            ) { settings, rounds -> settings.remindersFor(rounds.lastOrNull()) }
                .distinctUntilChanged()
                .collectIndexed { index, times ->
                    container.reminders.schedule(times, sparingDue = index == 0)
                }
        }
    }

    /** Watched for the same reason as the reminders: no path that changes a session is missed. */
    private fun keepCalendar() {
        scope.launch {
            combine(
                container.settingsRepository.settings.map { it.calendarId },
                container.journeyRepository.rounds,
                container.journeyRepository.records,
            ) { calendar, rounds, records -> Triple(calendar, rounds, records) }
                .distinctUntilChanged()
                .collect { container.syncCalendar() }
        }
    }

    /**
     * Keeps Drive in step with the journey.
     *
     * Watching the records here rather than calling the scheduler from each
     * screen means every path that changes the journey — finishing a day,
     * attaching a photo, saving a tutorial, restoring — schedules a backup, and
     * none can be forgotten. The first emission is dropped because it is just the initial
     * read, not a change.
     */
    private fun scheduleBackups() {
        scope.launch {
            if (!container.settingsRepository.settings.first().autoDriveBackup) return@launch

            AutoBackupScheduler.schedulePeriodic(this@SketchSeedApplication)

            combine(
                container.journeyRepository.records,
                container.journeyRepository.rounds,
                container.tutorialRepository.tutorials,
                container.subjectRepository.mine,
            ) { records, rounds, tutorials, subjects -> listOf(records, rounds, tutorials, subjects) }
                // Settings share the same store, so without this the timestamp a
                // backup writes when it finishes would queue the next backup.
                .distinctUntilChanged()
                .drop(1)
                .collect { AutoBackupScheduler.scheduleSoon(this@SketchSeedApplication) }
        }
    }
}
