package com.shivam.sketchseed.data

import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import com.shivam.sketchseed.domain.Subjects
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer

/** The things the user would love to draw, newest first. */
class SubjectRepository(private val dataStore: DataStore<Preferences>) {

    private val serializer = ListSerializer(String.serializer())

    val mine: Flow<List<String>> = dataStore.data
        .catch { cause ->
            if (cause is IOException) {
                Log.e(TAG, "Could not read the subject list; treating as empty", cause)
                emit(emptyPreferences())
            } else {
                throw cause
            }
        }
        .map { it.decode() }
        // The store is shared, so it also emits for every unrelated setting.
        .distinctUntilChanged()

    suspend fun add(subjects: List<String>) = mutate { current -> subjects + current }

    suspend fun remove(subject: String) = mutate { current -> current - subject }

    suspend fun replaceAll(subjects: List<String>) = mutate { subjects }

    private suspend fun mutate(block: (List<String>) -> List<String>) {
        dataStore.edit {
            it[KEY] = appJson.encodeToString(serializer, Subjects.tidied(block(it.decode())))
        }
    }

    private fun Preferences.decode(): List<String> {
        val raw = this[KEY] ?: return emptyList()
        return try {
            appJson.decodeFromString(serializer, raw)
        } catch (e: SerializationException) {
            Log.e(TAG, "The subject list is corrupt and will be ignored", e)
            emptyList()
        }
    }

    private companion object {
        const val TAG = "SubjectRepository"
        val KEY = stringPreferencesKey("my_subjects")
    }
}
