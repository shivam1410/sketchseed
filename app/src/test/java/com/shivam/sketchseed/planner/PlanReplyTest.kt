package com.shivam.sketchseed.planner

import com.shivam.sketchseed.domain.model.Difficulty
import com.shivam.sketchseed.domain.model.PlanStep
import com.shivam.sketchseed.domain.model.Prompt
import com.shivam.sketchseed.domain.model.sketches
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanReplyTest {

    private val pack = listOf("Portrait", "Apple").mapIndexed { i, it -> Prompt(i, it, Difficulty.EASY) }

    private val idea = """{"title":"Bikes and cats","steps":[
        {"text":"One line.","sketches":2,"theme":"Lines","solid":false,"redraw":false,"how":"line drawing"},
        {"text":"  ","sketches":2,"theme":"","solid":false,"redraw":false,"how":""},
        {"text":"Again.","sketches":1,"theme":"Lines","solid":false,"redraw":true,"how":""}],
        "subjects":["my bike","my bike"],
        "avoid":[{"what":"faces","subjects":["Portrait","Invented"]},{"what":"clouds","subjects":["Cloud"]}]}"""

    private fun body(text: String, stop: String = "end_turn") =
        """{"id":"msg_1","content":[{"type":"thinking","thinking":""},{"type":"text","text":${JsonPrimitive(text)}}],"stop_reason":"$stop"}"""

    private fun failure(body: String) = (PlanReply.parse(body, 7, pack) as PlanReply.Failed).why

    @Test
    fun `a plan is cleaned up and made the length that was asked for`() {
        val planned = (PlanReply.parse(body(idea), 7, pack) as PlanReply.Planned).idea

        assertEquals(7, planned.steps.sketches)
        assertEquals(listOf("One line.", "Again."), planned.steps.map { it.text })
        assertEquals(listOf("my bike"), planned.subjects)
        // Only what the app really has can be left out.
        assertEquals(listOf(Avoided("faces", listOf("Portrait"))), planned.avoid)
    }

    @Test
    fun `an answer that stopped for any other reason is not trusted`() {
        assertEquals(PlanFailure.REFUSED, failure(body("", "refusal")))
        assertEquals(PlanFailure.UNREADABLE, failure(body(idea, "max_tokens")))
        assertEquals(PlanFailure.UNREADABLE, failure(body(idea, "schema_enforcement_failed")))
        assertEquals(PlanFailure.UNREADABLE, failure(body("not json")))
        assertEquals(PlanFailure.UNREADABLE, failure("<html>"))
    }

    @Test
    fun `each error says what to do about it`() {
        assertEquals(PlanFailure.BAD_KEY, PlanReply.failureFor(401))
        assertEquals(PlanFailure.ACCOUNT, PlanReply.failureFor(400))
        assertEquals(PlanFailure.BUSY, PlanReply.failureFor(429))
        assertEquals(PlanFailure.BUSY, PlanReply.failureFor(529))
    }

    @Test
    fun `a request carries the goal, and a change carries the plan too`() {
        fun brief(request: PlanRequest): JsonObject {
            val content = Json.parseToJsonElement(request.toJson(pack)).jsonObject["messages"]!!
                .jsonArray.single().jsonObject["content"]!!.jsonPrimitive.content
            return Json.parseToJsonElement(content).jsonObject
        }

        val first = brief(PlanRequest(goal = "Draw \"my\" cat", sketches = 7))
        val change = brief(PlanRequest("Cats", 5, current = listOf(PlanStep("Slowly", 5)), change = "Easier"))

        assertEquals("Draw \"my\" cat", first["goal"]!!.jsonPrimitive.content)
        assertEquals(setOf("goal", "sketches", "built_in_subjects"), first.keys)
        assertEquals("Easier", change["requested_change"]!!.jsonPrimitive.content)
        assertEquals(1, change["current_plan"]!!.jsonArray.size)
    }

    @Test
    fun `every object in the schema closes itself, as the API insists`() {
        val request = Json.parseToJsonElement(PlanRequest("x", 7).toJson(pack)).jsonObject
        val schema = request["output_config"]!!.jsonObject["format"]!!.jsonObject["schema"]!!

        fun check(node: Any?) {
            when (node) {
                is JsonObject -> {
                    if (node["type"] == JsonPrimitive("object")) {
                        assertEquals(JsonPrimitive(false), node["additionalProperties"])
                        assertEquals(
                            node["properties"]!!.jsonObject.keys,
                            node["required"]!!.jsonArray.map { it.jsonPrimitive.content }.toSet(),
                        )
                    }
                    node.values.forEach(::check)
                }
                is JsonArray -> node.forEach(::check)
            }
        }
        check(schema)
        assertTrue(request["model"] == JsonPrimitive("claude-opus-5-6"))
    }
}
