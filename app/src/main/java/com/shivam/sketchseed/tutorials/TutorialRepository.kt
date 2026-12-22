package com.shivam.sketchseed.tutorials

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.shivam.sketchseed.data.appJson
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer

/** The saved videos and playlists, newest first, as one JSON blob like the journey. */
class TutorialRepository(
    private val dataStore: DataStore<Preferences>,
    private val fetchDetails: suspend (Tutorial) -> TutorialDetails? = OEmbedClient()::fetch,
) {
    private val serializer = ListSerializer(Tutorial.serializer())

    val tutorials: Flow<List<Tutorial>> = dataStore.data
        .catch { cause ->
            if (cause is IOException) {
                Log.e(TAG, "Could not read saved tutorials; treating as empty", cause)
                emit(emptyPreferences())
            } else {
                throw cause
            }
        }
        .map { it.decode() }
        // The store is shared, so it also emits for every unrelated setting.
        .distinctUntilChanged()

    /** @return false when it was already saved. */
    suspend fun add(tutorial: Tutorial): Boolean {
        var added = false
        mutate { current ->
            added = current.none { it.id == tutorial.id }
            if (added) listOf(tutorial) + current else current
        }
        return added
    }

    suspend fun remove(id: String) = mutate { current -> current.filterNot { it.id == id } }

    suspend fun replaceAll(tutorials: List<Tutorial>) = mutate { tutorials }

    /**
     * Asks YouTube to name anything still unnamed.
     *
     * Kept apart from [add] so that sharing never waits on, or fails with, the
     * network. Whatever could not be reached is simply tried again next time.
     */
    suspend fun fillMissingDetails() {
        tutorials.first().filter { it.title == null }.forEach { tutorial ->
            val details = fetchDetails(tutorial) ?: return@forEach
            mutate { current ->
                current.map {
                    if (it.id == tutorial.id) {
                        it.copy(
                            title = details.title,
                            author = details.author,
                            coverVideoId = details.coverVideoId,
                        )
                    } else {
                        it
                    }
                }
            }
        }
    }

    private suspend fun mutate(block: (List<Tutorial>) -> List<Tutorial>) {
        dataStore.edit { it[KEY] = appJson.encodeToString(serializer, block(it.decode())) }
    }

    private fun Preferences.decode(): List<Tutorial> {
        val raw = this[KEY] ?: return emptyList()
        return try {
            appJson.decodeFromString(serializer, raw)
        } catch (e: SerializationException) {
            Log.e(TAG, "Saved tutorials are corrupt and will be ignored", e)
            emptyList()
        }
    }

    private companion object {
        const val TAG = "TutorialRepository"
        val KEY = stringPreferencesKey("tutorials")
    }
}
