package com.shivam.sketchseed.tutorials

import android.content.Context
import com.shivam.sketchseed.data.appJson
import com.shivam.sketchseed.domain.model.Skill
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer

/** A hand-picked tutorial and the skill it is good for. MIX means a general start. */
@Serializable
data class StarterTutorial(val skill: Skill, val tutorial: Tutorial)

/**
 * The few tutorials that come with the app.
 *
 * Kept short on purpose. A big library is an easy way to spend the evening watching
 * someone else draw.
 */
class StarterTutorials(private val context: Context) {

    /** @throws java.io.IOException if the bundled file is missing, a packaging fault. */
    suspend fun load(): List<StarterTutorial> = withContext(Dispatchers.IO) {
        val raw = context.assets.open("tutorials.json").bufferedReader().use { it.readText() }
        appJson.decodeFromString(ListSerializer(StarterTutorial.serializer()), raw)
    }
}
