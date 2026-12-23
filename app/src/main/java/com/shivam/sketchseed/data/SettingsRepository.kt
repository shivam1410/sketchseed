package com.shivam.sketchseed.data

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import com.shivam.sketchseed.domain.model.Round
import java.io.IOException
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/** User-facing toggles. */
data class Settings(
    /** When the last successful Drive backup finished, or null if never. */
    val lastDriveBackupEpochSecond: Long? = null,
    /**
     * When the app last asked GitHub for the newest release, or null if never.
     *
     * Only throttles the automatic check; see `UpdateSchedule`.
     */
    val lastUpdateCheckEpochSecond: Long? = null,
    /** Whether to back up to Drive on its own after each finished day. */
    val autoDriveBackup: Boolean = true,
    /**
     * Whether to nudge about an undrawn day. On by default — a habit app that
     * waits to be remembered is not doing its job.
     */
    val remindersEnabled: Boolean = true,
    /**
     * When the reminder fires, as minutes past midnight.
     *
     * Stored as minutes rather than a formatted string so there is nothing to
     * parse and no locale to get wrong.
     */
    val reminderMinute: Int = DEFAULT_REMINDER_MINUTE,
    /** The phone calendar sessions are put in, or null for none. */
    val calendarId: Long? = null,
    /** Whether that calendar does the reminding about a running session, in place of the app. */
    val calendarReminds: Boolean = false,
) {
    /** Those [round] asks for, or the single app-wide one from before rounds had their own. */
    fun remindersFor(round: Round?): List<Int> = round?.reminders
        ?: if (remindersEnabled) listOf(reminderTime.toSecondOfDay() / 60) else emptyList()

    /** Clamped so a corrupt or out-of-range value cannot crash the scheduler. */
    val reminderTime: LocalTime
        get() = reminderMinute.coerceIn(0, 24 * 60 - 1).let { LocalTime.of(it / 60, it % 60) }

    companion object {
        const val DEFAULT_REMINDER_MINUTE = 18 * 60
    }
}

class SettingsRepository(
    private val dataStore: DataStore<Preferences>,
) {
    val settings: Flow<Settings> = dataStore.data
        .catch { cause ->
            if (cause is IOException) {
                Log.e(TAG, "Could not read settings; falling back to defaults", cause)
                emit(emptyPreferences())
            } else {
                throw cause
            }
        }
        .map { prefs ->
            Settings(
                lastDriveBackupEpochSecond = prefs[KEY_LAST_DRIVE_BACKUP],
                lastUpdateCheckEpochSecond = prefs[KEY_LAST_UPDATE_CHECK],
                autoDriveBackup = prefs[KEY_AUTO_DRIVE_BACKUP] ?: true,
                remindersEnabled = prefs[KEY_REMINDERS] ?: true,
                reminderMinute = prefs[KEY_REMINDER_MINUTE] ?: Settings.DEFAULT_REMINDER_MINUTE,
                calendarId = prefs[KEY_CALENDAR],
                calendarReminds = prefs[KEY_CALENDAR_REMINDS] ?: false,
            )
        }

    suspend fun setAutoDriveBackup(enabled: Boolean) {
        dataStore.edit { it[KEY_AUTO_DRIVE_BACKUP] = enabled }
    }

    suspend fun setLastDriveBackup(epochSecond: Long) {
        dataStore.edit { it[KEY_LAST_DRIVE_BACKUP] = epochSecond }
    }

    suspend fun setLastUpdateCheck(epochSecond: Long) {
        dataStore.edit { it[KEY_LAST_UPDATE_CHECK] = epochSecond }
    }

    suspend fun setCalendar(id: Long?) {
        dataStore.edit { if (id == null) it.remove(KEY_CALENDAR) else it[KEY_CALENDAR] = id }
    }

    suspend fun setCalendarReminds(enabled: Boolean) {
        dataStore.edit { it[KEY_CALENDAR_REMINDS] = enabled }
    }

    private companion object {
        const val TAG = "SettingsRepository"
        val KEY_LAST_DRIVE_BACKUP = longPreferencesKey("last_drive_backup")
        val KEY_LAST_UPDATE_CHECK = longPreferencesKey("last_update_check")
        val KEY_AUTO_DRIVE_BACKUP = booleanPreferencesKey("auto_drive_backup")
        val KEY_CALENDAR = longPreferencesKey("calendar_id")
        val KEY_CALENDAR_REMINDS = booleanPreferencesKey("calendar_reminds")
        val KEY_REMINDERS = booleanPreferencesKey("reminders_enabled")

        /** Named for the middle of the three reminders there used to be, whose time it keeps. */
        val KEY_REMINDER_MINUTE = intPreferencesKey("reminder_minute_evening")
    }
}
