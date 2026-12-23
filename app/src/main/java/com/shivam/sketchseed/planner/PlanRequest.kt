package com.shivam.sketchseed.planner

import com.shivam.sketchseed.data.appJson
import com.shivam.sketchseed.domain.model.PlanStep
import com.shivam.sketchseed.domain.model.Prompt
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonObjectBuilder
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

/** A plan to ask for: a new one, or with [current] and [change] a revision. */
data class PlanRequest(
    val goal: String,
    val sketches: Int,
    val current: List<PlanStep> = emptyList(),
    val change: String = "",
    /** Steps of this session already drawn, for context. */
    val practised: List<PlanStep> = emptyList(),
) {
    /** The Messages API request. [pack] is sent so what to avoid can be named exactly. */
    fun toJson(pack: List<Prompt>): String = buildJsonObject {
        put("model", MODEL)
        put("max_tokens", 16_000)
        put("system", SYSTEM)
        putJsonArray("messages") {
            add(
                buildJsonObject {
                    put("role", "user")
                    put("content", brief(pack).toString())
                },
            )
        }
        putJsonObject("output_config") {
            put("effort", "medium")
            putJsonObject("format") {
                put("type", "json_schema")
                put("schema", SCHEMA)
            }
        }
        // Lets another model answer if this one's safety check turns down a harmless goal.
        put("fallbacks", "default")
    }.toString()

    private fun brief(pack: List<Prompt>) = buildJsonObject {
        put("goal", goal)
        put("sketches", sketches)
        if (practised.isNotEmpty()) put("already_practised", steps(practised))
        if (current.isNotEmpty()) put("current_plan", steps(current))
        if (change.isNotBlank()) put("requested_change", change)
        putJsonArray("built_in_subjects") { pack.forEach { add(it.text) } }
    }

    private fun steps(steps: List<PlanStep>) =
        appJson.encodeToJsonElement(ListSerializer(PlanStep.serializer()), steps)

    companion object {
        const val MODEL = "claude-opus-5-6"
        const val FALLBACK_BETA = "server-side-fallback-2026-07-01"

        private const val SYSTEM = """You plan short drawing courses for one person, who may have ADHD, draws in pencil on paper, and has a few minutes a day.

You get a JSON brief: their goal, how many sketches to plan, and the app's built-in subjects. The app picks what to draw each day. You write how to draw it.

Steps:
- Each step is one instruction of under 12 words that works for almost any subject, such as "Shade it in three tones: light, middle, dark." Refer to the subject as "it" and never name one.
- Each builds on the one before. Hold a step for 2 or 3 sketches, or longer in a long plan. Use at most 40 steps.
- The "sketches" of all steps add up to exactly the number asked for.
- "theme" is one or two words shared by neighbouring steps, about a week's worth each.
- "solid" is true when the step needs a subject with depth, as light and form do.
- With 4 or more sketches, the last step has "redraw" true and "sketches" 1: the app brings back the first subject to compare. In a longer plan each theme ends the same way. Elsewhere "redraw" is false.
- "how" is a short image search that shows the technique, such as "three tone shading drawing".

Also:
- "title" is under 40 characters, in plain words.
- "subjects" are things the goal says they want to draw, in their words, such as "my bike". Split a big one into parts that are easier to start, such as "my cat's ears". If the goal is about a kind of subject, add a few of that kind. Otherwise leave it empty. At most 12, each under 40 characters.
- "avoid" is for what they say they don't want to draw: "what" in their words, and "subjects" copied exactly from the built-in list. Otherwise leave it empty.
- With a current plan and a requested change, change what was asked and keep the rest.

Write in the language of the goal. Be plain and encouraging, never scolding."""

        private fun JsonObjectBuilder.type(name: String, type: String) =
            putJsonObject(name) { put("type", type) }

        private fun shape(vararg names: String, properties: JsonObjectBuilder.() -> Unit): JsonObject =
            buildJsonObject {
                put("type", "object")
                put("additionalProperties", false)
                putJsonArray("required") { names.forEach { add(it) } }
                putJsonObject("properties", properties)
            }

        private fun JsonObjectBuilder.list(name: String, items: JsonObject) = putJsonObject(name) {
            put("type", "array")
            put("items", items)
        }

        private val STRING = JsonObject(mapOf("type" to JsonPrimitive("string")))

        private val SCHEMA = shape("title", "steps", "subjects", "avoid") {
            type("title", "string")
            list(
                "steps",
                shape("text", "sketches", "theme", "solid", "redraw", "how") {
                    type("text", "string")
                    type("sketches", "integer")
                    type("theme", "string")
                    type("solid", "boolean")
                    type("redraw", "boolean")
                    type("how", "string")
                },
            )
            list("subjects", STRING)
            list(
                "avoid",
                shape("what", "subjects") {
                    type("what", "string")
                    list("subjects", STRING)
                },
            )
        }
    }
}
