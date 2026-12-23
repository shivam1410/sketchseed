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
    /** What to draw, about one for each sketch. */
    val subjects: List<String>,
    /** Which of [subjects] the goal asks for by name. */
    val named: List<String>,
    val avoid: List<Avoided>,
)

/** Why there is no plan. */
enum class PlanFailure { NO_KEY, BAD_KEY, ACCOUNT, BUSY, OFFLINE, REFUSED, UNREADABLE }

sealed interface PlanReply {
    data class Planned(val idea: PlanIdea) : PlanReply
    data class Failed(val why: PlanFailure) : PlanReply

    companion object {
        /** Reads a chat completion that came back as a success. */
        fun parse(body: String, sketches: Int, pack: List<Prompt>): PlanReply {
            val choice = try {
                appJson.decodeFromString(CompletionDto.serializer(), body).choices.firstOrNull()
            } catch (e: SerializationException) {
                null
            } ?: return Failed(PlanFailure.UNREADABLE)
            if (choice.message.refusal != null || choice.finishReason == "content_filter") {
                return Failed(PlanFailure.REFUSED)
            }
            // Cut short, so what is there may parse and still be wrong.
            if (choice.finishReason != "stop") return Failed(PlanFailure.UNREADABLE)

            val text = choice.message.content.orEmpty()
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
                    // Theirs first, in case the rest run past the limit.
                    subjects = Subjects.tidied(idea.named + idea.subjects).take(PlanRequest.MAX_SUBJECTS),
                    named = Subjects.tidied(idea.named).take(PlanRequest.MAX_SUBJECTS),
                    avoid = idea.avoid
                        .map { Avoided(it.what.trim().take(PlanStep.MAX_LABEL), it.subjects.filter(known::contains)) }
                        .filter { it.what.isNotEmpty() && it.subjects.isNotEmpty() },
                ),
            )
        }

        /** [body] tells an account with no credit from one that is only going too fast. */
        fun failureFor(status: Int, body: String = ""): PlanFailure = when (status) {
            401 -> PlanFailure.BAD_KEY
            // No access to the model or the region: nothing the app sends changes between accounts.
            400, 402, 403, 404 -> PlanFailure.ACCOUNT
            429 -> if ("insufficient_quota" in body) PlanFailure.ACCOUNT else PlanFailure.BUSY
            in 500..599 -> PlanFailure.BUSY
            else -> PlanFailure.UNREADABLE
        }
    }
}

@Serializable
private data class CompletionDto(val choices: List<ChoiceDto>)

@Serializable
private data class ChoiceDto(
    val message: MessageDto,
    @SerialName("finish_reason") val finishReason: String? = null,
)

@Serializable
private data class MessageDto(val content: String? = null, val refusal: String? = null)
