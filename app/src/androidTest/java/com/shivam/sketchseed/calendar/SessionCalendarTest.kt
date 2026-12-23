package com.shivam.sketchseed.calendar

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.CalendarContract
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Reminders
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The real calendar provider, in calendars made for the test.
 *
 * They belong to no account, so nothing here can sync to anyone's own calendar.
 */
@RunWith(AndroidJUnit4::class)
class SessionCalendarTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val file = File(context.cacheDir, "calendar-${System.nanoTime()}.preferences_pb")
    private val calendar = SessionCalendar(context, PreferenceDataStoreFactory.create { file })
    private val zone = ZoneId.of("Asia/Kolkata")
    private var first = 0L
    private var second = 0L

    private val event = SessionEvent("Sketch: Cats", LocalDate.of(2030, 3, 2), 18 * 60, 7, listOf(0, 300, 540))

    @Before
    fun setUp() {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        SessionCalendar.PERMISSIONS.forEach { automation.grantRuntimePermission(context.packageName, it) }
        first = addCalendar(maxReminders = 5)
        second = addCalendar(maxReminders = 2)
    }

    @After
    fun tearDown() {
        listOf(first, second).forEach {
            context.contentResolver.delete(asSyncAdapter(ContentUris.withAppendedId(Calendars.CONTENT_URI, it)), null, null)
        }
        file.delete()
    }

    @Test
    fun aSessionIsOneDailyEventWithItsNotifications() = runTest {
        calendar.show(first, event, zone)

        assertTrue(calendar.holdsSession(first))
        val row = events(first).single()
        assertEquals("Sketch: Cats", row[1])
        assertEquals("FREQ=DAILY;COUNT=7", row[2])
        assertEquals(event.firstDay.atTime(18, 0).atZone(zone).toInstant().toEpochMilli().toString(), row[3])
        assertEquals(listOf(0, 300, 540), notifications(row[0]!!))
        assertEquals("<a href=\"sketchseed://today\">Open Sketch Seed</a>", row[4])
    }

    @Test
    fun aChangeKeepsTheSameEvent() = runTest {
        calendar.show(first, event, zone)
        val before = events(first).single()[0]
        calendar.show(first, event.copy(firstDay = event.firstDay.plusDays(1), days = 6, notifyBefore = listOf(0)), zone)

        val row = events(first).single()
        assertEquals(before, row[0])
        assertEquals("FREQ=DAILY;COUNT=6", row[2])
        assertEquals(listOf(0), notifications(row[0]!!))
    }

    @Test
    fun anotherCalendarTakesItOverWithinItsOwnLimit() = runTest {
        calendar.show(first, event, zone)
        calendar.show(second, event, zone)

        assertTrue(events(first).isEmpty())
        assertEquals(listOf(0, 300), notifications(events(second).single()[0]!!))
    }

    @Test
    fun theEndOfASessionLeavesOtherEventsAlone() = runTest {
        val other = ContentValues().apply {
            put(Events.CALENDAR_ID, first)
            put(Events.TITLE, "Dentist")
            put(Events.DTSTART, 0L)
            put(Events.DTEND, 60_000L)
            put(Events.EVENT_TIMEZONE, zone.id)
        }
        context.contentResolver.insert(Events.CONTENT_URI, other)
        calendar.show(first, event, zone)
        calendar.show(first, null, zone)

        assertEquals("Dentist", events(first).single()[1])
    }

    @Test
    fun oneDeletedByHandComesBackOnlyWithAChange() = runTest {
        calendar.show(first, event, zone)
        context.contentResolver.delete(
            ContentUris.withAppendedId(Events.CONTENT_URI, events(first).single()[0]!!.toLong()), null, null,
        )
        assertFalse(calendar.holdsSession(first))

        calendar.show(first, event, zone)
        assertTrue(events(first).isEmpty())
        calendar.show(first, event.copy(days = 6), zone)
        assertEquals(1, events(first).size)
    }

    private fun addCalendar(maxReminders: Int): Long {
        val values = ContentValues().apply {
            put(Calendars.ACCOUNT_NAME, ACCOUNT)
            put(Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
            put(Calendars.NAME, "test")
            put(Calendars.CALENDAR_DISPLAY_NAME, "test")
            put(Calendars.CALENDAR_COLOR, 0)
            put(Calendars.CALENDAR_ACCESS_LEVEL, Calendars.CAL_ACCESS_OWNER)
            put(Calendars.OWNER_ACCOUNT, ACCOUNT)
            put(Calendars.MAX_REMINDERS, maxReminders)
        }
        return ContentUris.parseId(context.contentResolver.insert(asSyncAdapter(Calendars.CONTENT_URI), values)!!)
    }

    private fun asSyncAdapter(uri: Uri): Uri = uri.buildUpon()
        .appendQueryParameter(CalendarContract.CALLER_IS_SYNCADAPTER, "true")
        .appendQueryParameter(Calendars.ACCOUNT_NAME, ACCOUNT)
        .appendQueryParameter(Calendars.ACCOUNT_TYPE, CalendarContract.ACCOUNT_TYPE_LOCAL)
        .build()

    private fun events(calendarId: Long): List<List<String?>> = context.contentResolver.query(
        Events.CONTENT_URI,
        arrayOf(Events._ID, Events.TITLE, Events.RRULE, Events.DTSTART, Events.DESCRIPTION),
        "${Events.CALENDAR_ID} = ? AND ${Events.DELETED} = 0",
        arrayOf("$calendarId"),
        null,
    )!!.use { rows -> buildList { while (rows.moveToNext()) add(List(5, rows::getString)) } }

    private fun notifications(eventId: String): List<Int> = context.contentResolver.query(
        Reminders.CONTENT_URI,
        arrayOf(Reminders.MINUTES),
        "${Reminders.EVENT_ID} = ?",
        arrayOf(eventId),
        Reminders.MINUTES,
    )!!.use { rows -> buildList { while (rows.moveToNext()) add(rows.getInt(0)) } }

    private companion object {
        const val ACCOUNT = "sketchseed-test"
    }
}
