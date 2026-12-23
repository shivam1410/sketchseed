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

/** Who writes a plan. */
enum class PlanModel(val id: String) {
    /** Did as well as dearer ones on the same goal, for about half a cent. */
    TERRA("gpt-6.1-terra"),

    /** Twice the price, for when Terra's plan did not please. */
    SOL("gpt-6.2-sol"),
}

/**
 * A plan to ask for: a new one, or with [current] and [change] a revision.
 * With [current] and no [change] it is a new one, unlike the last.
 */
data class PlanRequest(
    val goal: String,
    val sketches: Int,
    val model: PlanModel = PlanModel.TERRA,
    val current: List<PlanStep> = emptyList(),
    val change: String = "",
    /** What [current] has the user draw. */
    val subjects: List<String> = emptyList(),
    /** The user's own list, to pick from where it suits. */
    val loved: List<String> = emptyList(),
    /** Steps of this session already drawn, for context. */
    val practised: List<PlanStep> = emptyList(),
) {
    /** The chat completions request. [pack] is sent so what to avoid can be named exactly. */
    fun toJson(pack: List<Prompt>): String = buildJsonObject {
        put("model", model.id)
        put("max_completion_tokens", 16_000)
        put("reasoning_effort", "medium")
        putJsonArray("messages") {
            add(
                buildJsonObject {
                    put("role", "system")
                    put("content", SYSTEM)
                },
            )
            add(
                buildJsonObject {
                    put("role", "user")
                    put("content", brief(pack).toString())
                },
            )
        }
        putJsonObject("response_format") {
            put("type", "json_schema")
            putJsonObject("json_schema") {
                put("name", "plan")
                put("strict", true)
                put("schema", SCHEMA)
            }
        }
    }.toString()

    private fun brief(pack: List<Prompt>) = buildJsonObject {
        put("goal", goal)
        put("sketches", sketches)
        // Spares, so there is still something to shuffle to near the end.
        put("subjects_wanted", minOf(sketches + SPARE_SUBJECTS, MAX_SUBJECTS))
        if (loved.isNotEmpty()) putJsonArray("loves_to_draw") { loved.forEach { add(it) } }
        if (practised.isNotEmpty()) put("already_practised", steps(practised))
        if (current.isNotEmpty()) put(if (change.isBlank()) "rejected_plan" else "current_plan", steps(current))
        if (subjects.isNotEmpty()) putJsonArray(if (change.isBlank()) "rejected_subjects" else "current_subjects") { subjects.forEach { add(it) } }
        if (change.isNotBlank()) put("requested_change", change)
        putJsonArray("built_in_subjects") { pack.forEach { add(it.text) } }
    }

    private fun steps(steps: List<PlanStep>) =
        appJson.encodeToJsonElement(ListSerializer(PlanStep.serializer()), steps)

    companion object {
        const val MAX_SUBJECTS = 40
        private const val SPARE_SUBJECTS = 4

        private const val SYSTEM = """You plan short drawing courses for one person, who may have ADHD, draws in pencil on paper, and has a few minutes a day.

You get a JSON brief: their goal, and how many sketches to plan. You write the steps, which say how to draw, and a list of subjects, which say what. Each day the app pairs the current step with a subject from your list.

Steps:
- Each step is one instruction of under 12 words that works for every subject on your list, such as "Shade it in three tones: light, middle, dark." Refer to the subject as "it" and never name one.
- Each builds on the one before. Hold a step for 2 or 3 sketches, or longer in a long plan. Use at most 40 steps.
- The "sketches" of all steps add up to exactly the number asked for.
- "theme" is one or two words shared by neighbouring steps, about a week's worth each.
- "solid" is true when the step is about form or light.
- With 4 or more sketches, the last step has "redraw" true and "sketches" 1: the app brings back the first subject to compare. In a longer plan each theme ends the same way. Elsewhere "redraw" is false.
- "how" is a short image search that shows the technique, such as "three tone shading drawing".

Subjects:
- "subjects" has as many as "subjects_wanted" says, each different and under 40 characters.
- Each is one plain thing they can find or picture and draw in a few minutes, such as "a mug" or "a shoe by the door". Choose them to suit the goal. Begin with easy ones.
- Include what the goal says they want to draw, in their words, such as "my bike". Split a big one into parts that are easier to start, such as "my cat's ears". Use things from "loves_to_draw" where they fit.
- "named" repeats the ones the goal itself asks for, spelled the same. Otherwise leave it empty.

Also:
- "title" is under 40 characters, in plain words.
- "avoid" is for what they say they don't want to draw: "what" in their words, and "subjects" copied exactly from the built-in list. Otherwise leave it empty.
- With a current plan and a requested change, change what was asked, in the steps or the subjects, and keep the rest.
- With a rejected plan, they did not like it. Take a clearly different approach to the same goal, with different steps and mostly different subjects.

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

        private val SCHEMA = shape("title", "steps", "subjects", "named", "avoid") {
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
            list("named", STRING)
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
