package com.shivam.sketchseed.data

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.shivam.sketchseed.domain.Subjects
import com.shivam.sketchseed.domain.model.DayRecord
import com.shivam.sketchseed.domain.model.ExtraSketch
import com.shivam.sketchseed.domain.model.PlanStep
import com.shivam.sketchseed.domain.model.Prompt
import com.shivam.sketchseed.domain.model.Round
import com.shivam.sketchseed.domain.model.sketches
import java.io.IOException
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

/**
 * Stores the finished sketches and the rounds they were drawn in.
 *
 * At one small record a day this stays tiny for years, so each is kept as one JSON
 * blob rather than a database. That keeps the backed-up footprint tiny and removes an
 * entire schema-migration surface.
 */
class JourneyRepository(
    private val dataStore: DataStore<Preferences>,
    private val json: Json = appJson,
) {
    private val serializer = ListSerializer(DayRecord.serializer())
    private val roundSerializer = ListSerializer(Round.serializer())

    private val preferences: Flow<Preferences> = dataStore.data
        .catch { cause ->
            if (cause is IOException) {
                Log.e(TAG, "Could not read journey data; treating as empty", cause)
                emit(emptyPreferences())
            } else {
                throw cause
            }
        }

    val records: Flow<List<DayRecord>> =
        preferences.map { it.decode(KEY_RECORDS, serializer) }.distinctUntilChanged()

    /** Oldest first. The last one is the current round, or the most recent. */
    val rounds: Flow<List<Round>> =
        preferences.map { it.decode(KEY_ROUNDS, roundSerializer) }.distinctUntilChanged()

    /**
     * Records a finished sketch under the next free number.
     *
     * Takes the wall-clock moment rather than a date: the drawing day it counts
     * for is derived from it once, here, and then fixed. See [DayRecord].
     *
     * A second one for the same drawing day is ignored, so a double tap cannot
     * finish a day twice. Anything more drawn that day is an extra, or a [random] one,
     * of which there can be any number.
     *
     * The last sketch of a round's plan finishes the round in the same write.
     *
     * @return the number it was filed under, or null when it was ignored.
     */
    suspend fun complete(
        prompt: Prompt,
        completedAt: LocalDateTime,
        photoFileName: String? = null,
        roundId: Int? = null,
        twist: String? = null,
        redrawOf: Int? = null,
        photoTakenAt: Long? = null,
        random: Boolean = false,
    ): Int? {
        var filed: Int? = null
        dataStore.edit { prefs ->
            val current = prefs.decode(KEY_RECORDS, serializer)
            val record = DayRecord.of(prompt, completedAt, photoFileName).copy(
                day = (current.maxOfOrNull { it.day } ?: 0) + 1,
                roundId = roundId,
                twist = twist,
                redrawOf = redrawOf,
                photoTakenAtEpochSecond = photoTakenAt,
                random = random,
            )
            val taken = !random && current.any { !it.random && it.completedOn == record.completedOn }
            filed = record.day.takeUnless { taken }
            if (taken) return@edit

            val updated = current + record
            prefs[KEY_RECORDS] = json.encodeToString(serializer, updated)

            val rounds = prefs.decode(KEY_ROUNDS, roundSerializer).map { round ->
                val finished = round.id == roundId && round.plan.isNotEmpty() &&
                    round.sketchesIn(updated).size >= round.lengthDays
                if (finished) round.copy(finishedOnEpochDay = record.completedOnEpochDay) else round
            }
            prefs[KEY_ROUNDS] = json.encodeToString(roundSerializer, rounds)
        }
        return filed
    }

    /**
     * Begins a round. [startsOn] may be tomorrow, when today is already drawn.
     *
     * Does nothing while one is running, so a double tap cannot begin two.
     */
    suspend fun startRound(
        plan: List<PlanStep>,
        startsOn: LocalDate,
        title: String = "",
        reminders: List<Int>? = null,
        goal: String = "",
        subjects: List<String> = emptyList(),
        avoided: List<String> = emptyList(),
    ) = mutateRounds { current ->
        val running = current.lastOrNull()?.isActive(startsOn) == true
        if (running || plan.isEmpty()) return@mutateRounds current
        current + Round(
            id = (current.maxOfOrNull { it.id } ?: 0) + 1,
            lengthDays = plan.sketches,
            plan = plan,
            goal = goal.trim().take(Round.MAX_GOAL),
            subjects = Subjects.tidied(subjects),
            avoided = avoided,
            startedOnEpochDay = startsOn.toEpochDay(),
            title = title.trim().take(Round.MAX_TITLE),
            reminders = reminders?.let(Round::tidyReminders),
        )
    }

    /** Swaps today's prompt for another, while there are shuffles left. */
    suspend fun shuffle(today: LocalDate) = mutateLatestRound { it.shuffled(today) }

    suspend fun renameRound(id: Int, title: String) = mutateRounds { rounds ->
        rounds.map { if (it.id == id) it.copy(title = title.trim().take(Round.MAX_TITLE)) else it }
    }

    /**
     * Changes what is still to come in round [id]. Sketches already drawn keep the
     * exercise they were drawn with, which each of them holds for itself.
     */
    suspend fun changePlan(
        id: Int,
        plan: List<PlanStep>,
        subjects: List<String>,
        avoided: List<String>,
    ) = mutateRounds { rounds ->
        rounds.map { round ->
            // Finished behind the editor's back, or a plan of another length: leave it be.
            val fits = round.id == id && round.finishedOnEpochDay == null && plan.sketches == round.lengthDays
            if (fits) {
                round.copy(plan = plan, subjects = Subjects.tidied(subjects), avoided = avoided.distinct())
            } else {
                round
            }
        }
    }

    suspend fun stopRound() = mutateLatestRound { it.copy(stopped = true) }

    /** Attaches or replaces the sketch photo for an already-finished day. */
    suspend fun setPhoto(day: Int, photoFileName: String?, takenAt: Long? = null) = mutate { current ->
        current.map { if (it.day == day) it.copy(photoFileName = photoFileName, photoTakenAtEpochSecond = takenAt) else it }
    }

    /**
     * Adds a bonus sketch to an already-finished day.
     *
     * A no-op on a day that is not finished: extras hang off a completed day
     * rather than standing in for one.
     */
    suspend fun addExtra(day: Int, extra: ExtraSketch) = mutate { current ->
        current.map { if (it.day == day) it.copy(extras = it.extras + extra) else it }
    }

    /** Gives an extra another photo, or none. One left with neither photo nor title goes too. */
    suspend fun setExtraPhoto(
        day: Int,
        extraId: String,
        photoFileName: String?,
        takenAt: Long? = null,
    ) = mutate { current ->
        current.map { record ->
            if (record.day != day) return@map record
            record.copy(
                extras = record.extras.map { extra ->
                    if (extra.id == extraId) {
                        extra.copy(photoFileName = photoFileName, photoTakenAtEpochSecond = takenAt)
                    } else {
                        extra
                    }
                }.filterNot { it.id == extraId && it.isEmpty },
            )
        }
    }

    suspend fun removeExtra(day: Int, extraId: String) = mutate { current ->
        current.map {
            if (it.day == day) {
                it.copy(extras = it.extras.filterNot { extra -> extra.id == extraId })
            } else {
                it
            }
        }
    }

    /**
     * Swaps the whole journey for [records].
     *
     * Used by restore, which deliberately replaces rather than merges: a
     * half-merged journey where some days came from the phone and some from a
     * backup would be impossible for anyone to reason about.
     */
    suspend fun replaceAll(records: List<DayRecord>, rounds: List<Round>) {
        dataStore.edit { prefs ->
            prefs[KEY_ROUNDS] = json.encodeToString(roundSerializer, rounds)
            prefs[KEY_RECORDS] = json.encodeToString(serializer, records.sortedBy { it.day })
        }
    }

    suspend fun reset() {
        dataStore.edit {
            it.remove(KEY_RECORDS)
            it.remove(KEY_ROUNDS)
        }
    }

    private suspend fun mutate(block: (List<DayRecord>) -> List<DayRecord>) {
        dataStore.edit { prefs ->
            val updated = block(prefs.decode(KEY_RECORDS, serializer)).sortedBy { it.day }
            prefs[KEY_RECORDS] = json.encodeToString(serializer, updated)
        }
    }

    private suspend fun mutateRounds(block: (List<Round>) -> List<Round>) {
        dataStore.edit { prefs ->
            val updated = block(prefs.decode(KEY_ROUNDS, roundSerializer))
            prefs[KEY_ROUNDS] = json.encodeToString(roundSerializer, updated)
        }
    }

    private suspend fun mutateLatestRound(block: (Round) -> Round) = mutateRounds { current ->
        if (current.isEmpty()) current else current.dropLast(1) + block(current.last())
    }

    private fun <T> Preferences.decode(
        key: Preferences.Key<String>,
        serializer: KSerializer<List<T>>,
    ): List<T> {
        val raw = this[key] ?: return emptyList()
        return try {
            json.decodeFromString(serializer, raw)
        } catch (e: SerializationException) {
            // A malformed blob is unrecoverable, but crashing on every launch is
            // worse than starting empty. Surface it loudly in the log.
            Log.e(TAG, "${key.name} is corrupt and will be ignored", e)
            emptyList()
        }
    }

    private companion object {
        const val TAG = "JourneyRepository"
        val KEY_RECORDS = stringPreferencesKey("journey_records")
        val KEY_ROUNDS = stringPreferencesKey("rounds")
    }
}
