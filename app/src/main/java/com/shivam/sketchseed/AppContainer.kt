package com.shivam.sketchseed

import android.content.Context
import com.shivam.sketchseed.backup.BackupRepository
import com.shivam.sketchseed.backup.DriveAuthorizer
import com.shivam.sketchseed.backup.DriveClient
import com.shivam.sketchseed.calendar.SessionCalendar
import com.shivam.sketchseed.calendar.SessionEvent
import com.shivam.sketchseed.data.JourneyRepository
import com.shivam.sketchseed.data.PhotoStore
import com.shivam.sketchseed.data.PromptRepository
import com.shivam.sketchseed.data.SettingsRepository
import com.shivam.sketchseed.data.SubjectRepository
import com.shivam.sketchseed.data.appDataStore
import com.shivam.sketchseed.domain.DrawingDay
import com.shivam.sketchseed.notify.SketchReminders
import com.shivam.sketchseed.planner.AiKeyStore
import com.shivam.sketchseed.planner.PlanClient
import com.shivam.sketchseed.references.ReferenceClient
import com.shivam.sketchseed.tutorials.StarterTutorials
import com.shivam.sketchseed.tutorials.TutorialRepository
import com.shivam.sketchseed.update.UpdateChecker
import com.shivam.sketchseed.update.UpdateInstaller
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first

/**
 * Hand-rolled dependency container.
 *
 * The graph is five objects deep, so a DI framework would cost more than it
 * saves here.
 */
class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext

    val promptRepository = PromptRepository(appContext)
    val journeyRepository = JourneyRepository(appContext.appDataStore)
    val settingsRepository = SettingsRepository(appContext.appDataStore)
    val tutorialRepository = TutorialRepository(appContext.appDataStore)
    val starterTutorials = StarterTutorials(appContext)
    val subjectRepository = SubjectRepository(appContext.appDataStore)
    val aiKey = AiKeyStore(appContext.appDataStore)
    val planClient = PlanClient(readKey = aiKey::read)
    val references = ReferenceClient()
    val photoStore = PhotoStore(appContext)
    val reminders = SketchReminders(appContext)
    val calendar = SessionCalendar(appContext, appContext.appDataStore)

    val updateChecker = UpdateChecker()
    val updateInstaller = UpdateInstaller(appContext)

    val driveAuthorizer = DriveAuthorizer(appContext)
    val backupRepository = BackupRepository(
        context = appContext,
        journeyRepository = journeyRepository,
        promptRepository = promptRepository,
        photoStore = photoStore,
        settingsRepository = settingsRepository,
        tutorialRepository = tutorialRepository,
        subjectRepository = subjectRepository,
        drive = DriveClient(),
        appVersion = BuildConfig.VERSION_NAME,
    )

    /** Indirection so tests can pin the clock instead of reading the system one. */
    val now: () -> LocalDateTime = LocalDateTime::now

    /**
     * The same clock as one number, for durations rather than dates.
     *
     * Encoded at UTC like [com.shivam.sketchseed.domain.model.DayRecord] does:
     * a way of writing down the local wall clock, not a real instant. Only the
     * update-check interval reads it, and that only needs two readings to be
     * comparable with each other.
     */
    val nowEpochSecond: () -> Long = { now().toEpochSecond(ZoneOffset.UTC) }

    /**
     * The drawing day the app treats as current.
     *
     * Turns over at 6am rather than midnight, so someone drawing after midnight is
     * still finishing the day they believe they are in. See [DrawingDay]. Reminder
     * scheduling deliberately reads the wall clock instead — a 9am nudge means 9am.
     */
    val today: () -> LocalDate = { DrawingDay.of(now()) }

    /** Brings the chosen calendar, if there is one, up to date with the session. */
    suspend fun syncCalendar() {
        val settings = settingsRepository.settings.first()
        val round = journeyRepository.rounds.first().lastOrNull()
        val name = round?.title?.ifBlank { null } ?: appContext.getString(R.string.session_untitled, round?.id ?: 0)
        calendar.show(
            settings.calendarId,
            SessionEvent.of(
                round = round,
                records = journeyRepository.records.first(),
                reminders = settings.remindersFor(round),
                title = appContext.getString(R.string.calendar_event_title, name),
                today = today(),
            ),
        )
    }
}
