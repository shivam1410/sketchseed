package com.shivam.sketchseed.calendar

import android.Manifest
import android.content.ContentProviderOperation
import android.content.ContentUris
import android.content.Context
import android.content.OperationApplicationException
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteException
import android.os.RemoteException
import android.provider.CalendarContract
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Reminders
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.shivam.sketchseed.R
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** A calendar on this phone that events can be added to. */
data class PhoneCalendar(
    val id: Long,
    val name: String,
    val account: String,
    val maxNotifications: Int,
    val color: Int,
)

/**
 * Keeps the running session in one of the phone's calendars, as a single event.
 *
 * Which event is remembered on this phone only. It means nothing on another, so it is
 * not part of a backup.
 */
class SessionCalendar(
    private val context: Context,
    private val dataStore: DataStore<Preferences>,
) {
    private val resolver get() = context.contentResolver

    /** Two at once could each add the event. */
    private val writing = Mutex()

    val permitted: Boolean
        get() = PERMISSIONS.all {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }

    /** The calendars that can be written to, or none without permission to look. */
    suspend fun calendars(): List<PhoneCalendar> = withContext(Dispatchers.IO) {
        if (!permitted) return@withContext emptyList()
        try {
            resolver.query(
                Calendars.CONTENT_URI,
                arrayOf(
                    Calendars._ID,
                    Calendars.CALENDAR_DISPLAY_NAME,
                    Calendars.ACCOUNT_NAME,
                    Calendars.MAX_REMINDERS,
                    Calendars.CALENDAR_COLOR,
                ),
                "${Calendars.CALENDAR_ACCESS_LEVEL} >= ${Calendars.CAL_ACCESS_CONTRIBUTOR}",
                null,
                "${Calendars.ACCOUNT_NAME}, ${Calendars.CALENDAR_DISPLAY_NAME}",
            )?.use { rows ->
                buildList {
                    while (rows.moveToNext()) {
                        add(
                            PhoneCalendar(
                                id = rows.getLong(0),
                                name = rows.getString(1).orEmpty(),
                                account = rows.getString(2).orEmpty(),
                                maxNotifications = rows.getInt(3),
                                color = rows.getInt(4),
                            ),
                        )
                    }
                }
            }.orEmpty()
        } catch (e: SecurityException) {
            Log.w(TAG, "Not allowed to read calendars", e)
            emptyList()
        } catch (e: SQLiteException) {
            Log.e(TAG, "The calendars could not be read", e)
            emptyList()
        }
    }

    /**
     * Makes [event] the one event in calendar [calendarId]. Null for either takes it out.
     *
     * Does nothing when that is how it was left, so it can be called freely.
     */
    suspend fun show(calendarId: Long?, event: SessionEvent?, zone: ZoneId = ZoneId.systemDefault()) =
        writing.withLock {
            withContext(Dispatchers.IO) {
                val stored = dataStore.data.first()
                val wanted = if (calendarId == null || event == null) null else "$calendarId $zone $event $LINK"
                if (wanted == stored[WRITTEN] || !permitted) return@withContext

                try {
                    val calendar = calendars().firstOrNull { it.id == calendarId }
                    val id = put(stored[EVENT_ID], calendar.takeIf { wanted != null }, event, zone)
                    dataStore.edit {
                        if (id == null || wanted == null) {
                            it.remove(EVENT_ID)
                            it.remove(WRITTEN)
                        } else {
                            it[EVENT_ID] = id
                            it[WRITTEN] = wanted
                        }
                    }
                } catch (e: SecurityException) {
                    Log.w(TAG, "Not allowed to write to the calendar", e)
                } catch (e: RemoteException) {
                    Log.e(TAG, "The calendar did not answer", e)
                } catch (e: OperationApplicationException) {
                    Log.e(TAG, "The calendar turned the event down", e)
                } catch (e: IllegalArgumentException) {
                    Log.e(TAG, "The calendar turned the event down", e)
                } catch (e: SQLiteException) {
                    Log.e(TAG, "The calendar could not be written", e)
                }
            }
        }

    /** @return the event's ID, or null when there is none now. */
    private fun put(old: Long?, calendar: PhoneCalendar?, event: SessionEvent?, zone: ZoneId): Long? {
        // Changed in place where it can be, so a notification already seen is not sent again.
        val kept = old?.takeIf { calendar != null && isOurs(it, calendar.id) }
        if (old != null && kept == null) {
            resolver.delete(Events.CONTENT_URI, "${Events._ID} = ? AND $OURS", arrayOf("$old", context.packageName))
        }
        if (calendar == null || event == null) return null

        val start = event.firstDay.atTime(LocalTime.of(event.startMinute / 60, event.startMinute % 60))
        val write = if (kept == null) {
            ContentProviderOperation.newInsert(Events.CONTENT_URI)
                .withValue(Events.CALENDAR_ID, calendar.id)
                .withValue(Events.CUSTOM_APP_PACKAGE, context.packageName)
        } else {
            ContentProviderOperation.newUpdate(ContentUris.withAppendedId(Events.CONTENT_URI, kept))
        }
            .withValue(Events.TITLE, event.title)
            // A link in the description, as Google Calendar shows nothing for CUSTOM_APP_URI.
            .withValue(Events.DESCRIPTION, context.getString(R.string.calendar_event_link, LINK))
            .withValue(Events.DTSTART, start.atZone(zone).toInstant().toEpochMilli())
            .withValue(Events.DURATION, DURATION)
            .withValue(Events.RRULE, "FREQ=DAILY;COUNT=${event.days}")
            .withValue(Events.EVENT_TIMEZONE, zone.id)
            // Two minutes of drawing should not make anyone look busy.
            .withValue(Events.AVAILABILITY, Events.AVAILABILITY_FREE)
            .build()

        val forget = kept?.let {
            ContentProviderOperation.newDelete(Reminders.CONTENT_URI)
                .withSelection("${Reminders.EVENT_ID} = ?", arrayOf("$it"))
                .build()
        }
        // Google's calendars take five. The ones nearest the start are kept.
        val notify = event.notifyBefore.take(calendar.maxNotifications.coerceAtLeast(1)).map { minutes ->
            ContentProviderOperation.newInsert(Reminders.CONTENT_URI)
                .apply {
                    if (kept == null) withValueBackReference(Reminders.EVENT_ID, 0) else withValue(Reminders.EVENT_ID, kept)
                }
                .withValue(Reminders.MINUTES, minutes)
                .withValue(Reminders.METHOD, Reminders.METHOD_ALERT)
                .build()
        }
        val done = resolver.applyBatch(CalendarContract.AUTHORITY, ArrayList(listOfNotNull(write, forget) + notify))
        return kept ?: done.first().uri?.let(ContentUris::parseId)
    }

    /** Whether the session's event is really there, so that its notifications can be relied on. */
    suspend fun holdsSession(calendarId: Long?): Boolean = withContext(Dispatchers.IO) {
        val id = dataStore.data.first()[EVENT_ID]
        if (id == null || calendarId == null || !permitted) return@withContext false
        try {
            isOurs(id, calendarId)
        } catch (e: SecurityException) {
            Log.w(TAG, "Not allowed to read the calendar", e)
            false
        } catch (e: SQLiteException) {
            Log.e(TAG, "The calendar could not be read", e)
            false
        }
    }

    /**
     * Whether [id] is still the event this app added to [calendarId].
     *
     * Clearing a calendar app's data can hand the same number to someone else's event.
     */
    private fun isOurs(id: Long, calendarId: Long): Boolean = resolver.query(
        Events.CONTENT_URI,
        arrayOf(Events._ID),
        "${Events._ID} = ? AND $OURS AND ${Events.CALENDAR_ID} = ? AND ${Events.DELETED} = 0",
        arrayOf("$id", context.packageName, "$calendarId"),
        null,
    )?.use { it.count > 0 } == true

    companion object {
        /** Reading is only for listing the calendars and finding the event again. */
        val PERMISSIONS = arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)

        private const val TAG = "SessionCalendar"
        /** Opens the app. Part of how an event was written, so ones from before it had a link get one. */
        private const val LINK = "sketchseed://today"
        private const val DURATION = "PT15M"
        private const val OURS = "${Events.CUSTOM_APP_PACKAGE} = ?"
        private val EVENT_ID = longPreferencesKey("calendar_event_id")

        /** How the event was last written, to tell when it needs writing again. */
        private val WRITTEN = stringPreferencesKey("calendar_event_written")
    }
}
