package com.shivam.sketchseed.planner

import com.shivam.sketchseed.data.appJson
import com.shivam.sketchseed.domain.Subjects
import com.shivam.sketchseed.domain.model.PlanStep
import com.shivam.sketchseed.domain.model.Prompt
import com.shivam.sketchseed.domain.model.Round
import com.shivam.sketchseed.domain.model.fittedTo
import com.shivam.sketchseed.domain.model.tidied
import kotlinx.serialization.SerialName
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable

/** Something the user asked not to draw, and the bundled subjects that means. */
@Serializable
data class Avoided(val what: String, val subjects: List<String>)

/** What an AI made of a goal. */
@Serializable
data class PlanIdea(
    val title: String,
    val steps: List<PlanStep>,
    /** Things to draw that the goal mentions, or that suit it. */
    val subjects: List<String>,
    val avoid: List<Avoided>,
)

/** Why there is no plan. */
enum class PlanFailure { NO_KEY, BAD_KEY, ACCOUNT, BUSY, OFFLINE, REFUSED, UNREADABLE }

sealed interface PlanReply {
    data class Planned(val idea: PlanIdea) : PlanReply
    data class Failed(val why: PlanFailure) : PlanReply

    companion object {
        /** Reads a reply from the Messages API that came back as a success. */
        fun parse(body: String, sketches: Int, pack: List<Prompt>): PlanReply {
            val message = try {
                appJson.decodeFromString(MessageDto.serializer(), body)
            } catch (e: SerializationException) {
                return Failed(PlanFailure.UNREADABLE)
            }
            if (message.stopReason == "refusal") return Failed(PlanFailure.REFUSED)
            // Cut short or off the schema, so what is there may parse and still be wrong.
            if (message.stopReason != "end_turn") return Failed(PlanFailure.UNREADABLE)

            val text = message.content.lastOrNull { it.type == "text" }?.text.orEmpty()
            val idea = try {
                appJson.decodeFromString(PlanIdea.serializer(), text)
            } catch (e: SerializationException) {
                return Failed(PlanFailure.UNREADABLE)
            }
            val steps = idea.steps.tidied().fittedTo(sketches)
            if (steps.isEmpty()) return Failed(PlanFailure.UNREADABLE)

            val known = pack.mapTo(mutableSetOf()) { it.text }
            return Planned(
                PlanIdea(
                    title = idea.title.trim().take(Round.MAX_TITLE),
                    steps = steps,
                    subjects = Subjects.tidied(idea.subjects).take(MAX_SUBJECTS),
                    avoid = idea.avoid
                        .map { Avoided(it.what.trim().take(PlanStep.MAX_LABEL), it.subjects.filter(known::contains)) }
                        .filter { it.what.isNotEmpty() && it.subjects.isNotEmpty() },
                ),
            )
        }

        private const val MAX_SUBJECTS = 12

        fun failureFor(status: Int): PlanFailure = when (status) {
            401, 403 -> PlanFailure.BAD_KEY
            // No credit, or no access to the model: nothing the app sends changes between accounts.
            400, 402, 404 -> PlanFailure.ACCOUNT
            429, in 500..599 -> PlanFailure.BUSY
            else -> PlanFailure.UNREADABLE
        }
    }
}

@Serializable
private data class MessageDto(
    val content: List<BlockDto>,
    @SerialName("stop_reason") val stopReason: String? = null,
)

@Serializable
private data class BlockDto(val type: String, val text: String? = null)
