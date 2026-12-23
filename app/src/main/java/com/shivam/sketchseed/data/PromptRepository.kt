package com.shivam.sketchseed.data

import android.content.Context
import com.shivam.sketchseed.domain.Goal
import com.shivam.sketchseed.domain.GoalPack
import com.shivam.sketchseed.domain.model.PromptPack
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/** Reads the bundled subjects and plans out of assets, once each, and keeps them in memory. */
class PromptRepository(
    private val context: Context,
    private val json: Json = appJson,
) {
    private val mutex = Mutex()
    private var cached: PromptPack? = null
    private var cachedGoals: List<Goal>? = null

    /**
     * @throws IOException if the bundled pack is missing or unreadable. That is
     * a packaging failure rather than a runtime condition, so it is surfaced
     * rather than papered over with an empty pack.
     */
    suspend fun pack(): PromptPack = cached ?: mutex.withLock {
        cached ?: load(PROMPTS, PromptPack.serializer()).also { cached = it }
    }

    /** The ready-made goals and their plans. Throws like [pack]. */
    suspend fun goals(): List<Goal> = cachedGoals ?: mutex.withLock {
        cachedGoals ?: load(PLANS, GoalPack.serializer()).goals.also { cachedGoals = it }
    }

    private suspend fun <T> load(asset: String, serializer: KSerializer<T>): T = withContext(Dispatchers.IO) {
        val raw = try {
            context.assets.open(asset).bufferedReader().use { it.readText() }
        } catch (e: IOException) {
            throw IOException("Bundled '$asset' could not be read", e)
        }
        json.decodeFromString(serializer, raw)
    }

    private companion object {
        const val PROMPTS = "prompts.json"
        const val PLANS = "plans.json"
    }
}
