package com.shivam.sketchseed.ui.round

import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.SavedStateHandle
import com.shivam.sketchseed.AppContainer
import com.shivam.sketchseed.R
import com.shivam.sketchseed.data.appJson
import com.shivam.sketchseed.domain.Subjects
import com.shivam.sketchseed.domain.model.PlanStep
import com.shivam.sketchseed.domain.model.Round
import com.shivam.sketchseed.domain.model.afterSketches
import com.shivam.sketchseed.domain.model.firstSketches
import com.shivam.sketchseed.domain.model.sketches
import com.shivam.sketchseed.planner.Avoided
import com.shivam.sketchseed.planner.PlanFailure
import com.shivam.sketchseed.planner.PlanIdea
import com.shivam.sketchseed.planner.PlanModel
import com.shivam.sketchseed.planner.PlanReply
import com.shivam.sketchseed.planner.PlanRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.Serializable

/** A plan on screen, not yet agreed to. */
@Serializable
data class PlanDraft(
    val title: String,
    val goal: String,
    /** Only what is still to be drawn. */
    val steps: List<PlanStep>,
    /** What the session will draw. */
    val subjects: List<String> = emptyList(),
    /** Which of [subjects] the user named or typed, and so join their own list. */
    val named: List<String> = emptyList(),
    val avoid: List<Avoided> = emptyList(),
    /** Taken off either list, so a revision does not bring it back. */
    val removed: Set<String> = emptySet(),
    val reminders: List<Int> = emptyList(),
    /** The running round this would change, or null for a new one. */
    val round: Round? = null,
    /** How many of [round]'s sketches are drawn already. */
    val done: Int = 0,
    /** Who wrote it, and so who changes it. */
    val model: PlanModel = PlanModel.TERRA,
) {
    /** A revision keeps the title and what the user named, which are theirs by then. */
    fun revised(idea: PlanIdea): PlanDraft {
        val closing = idea.steps.last()
        // With one sketch left there is no telling the AI that it is the closing one.
        val closes = steps.lastOrNull()?.redraw == true && closing.sketches == 1
        return copy(
            title = title.ifBlank { idea.title },
            steps = idea.steps.dropLast(1) + closing.copy(redraw = closing.redraw || closes),
            subjects = Subjects.tidied(named.filter(subjects::contains) + (idea.subjects - removed)),
            named = Subjects.tidied(named + idea.named),
            avoid = (avoid + idea.avoid.filter { it.what !in removed }).distinctBy { it.what.lowercase() },
        )
    }
}

data class PlannerState(
    val hasKey: Boolean = false,
    val draft: PlanDraft? = null,
    /** Waiting for an AI's answer. */
    val working: Boolean = false,
    @param:StringRes val error: Int? = null,
)

/**
 * Turns a goal into a plan to look over, and a plan into a session.
 *
 * Nothing is saved until it is agreed to. Every step here can be walked back from.
 */
class SessionPlanner(
    private val container: AppContainer,
    private val scope: CoroutineScope,
    private val saved: SavedStateHandle,
    private val onStart: suspend (PlanDraft) -> Unit = {},
) {
    private val _state = MutableStateFlow(PlannerState(draft = restored()))
    val state: StateFlow<PlannerState> = _state.asStateFlow()

    private var asking: Job? = null

    init {
        // Written by an AI and paid for, or edited by hand, so it outlives the process.
        scope.launch {
            _state.map { it.draft }.distinctUntilChanged().collect { draft ->
                saved[DRAFT] = draft?.let { appJson.encodeToString(PlanDraft.serializer(), it) }
            }
        }
        scope.launch {
            container.aiKey.hasKey.collect { has -> _state.update { it.copy(hasKey = has) } }
        }
    }

    /** Asks for a plan. */
    fun plan(choice: RoundChoice) = ask(
        PlanDraft(title = "", goal = choice.goal, steps = emptyList(), reminders = choice.reminders),
        PlanRequest(goal = choice.goal, sketches = choice.sketches),
    )

    private fun restored(): PlanDraft? = saved.get<String>(DRAFT)?.let {
        try {
            appJson.decodeFromString(PlanDraft.serializer(), it)
        } catch (e: SerializationException) {
            Log.e(TAG, "The saved draft is unreadable", e)
            null
        }
    }

    /** Opens what is left of [round]'s plan, [done] sketches in. */
    fun edit(round: Round, done: Int) = show(
        PlanDraft(
            title = round.title,
            goal = round.goal,
            steps = round.plan.afterSketches(done),
            subjects = round.subjects,
            round = round,
            done = done,
        ),
    )

    /** Asks again for a plan unlike the one on screen. */
    fun regenerate(model: PlanModel) {
        val draft = _state.value.draft ?: return
        ask(
            draft,
            PlanRequest(
                goal = draft.goal,
                sketches = draft.steps.sketches,
                model = model,
                current = draft.steps,
                subjects = draft.subjects,
                practised = draft.practised(),
            ),
        )
    }

    /** Has the plan on screen reworked. */
    fun revise(change: String) {
        val draft = _state.value.draft ?: return
        ask(
            draft,
            PlanRequest(
                goal = draft.goal,
                sketches = draft.steps.sketches,
                current = draft.steps,
                subjects = draft.subjects,
                change = change.take(Round.MAX_GOAL),
                model = draft.model,
                practised = draft.practised(),
            ),
        )
    }

    private fun PlanDraft.practised() = round?.plan?.firstSketches(done).orEmpty()

    private fun ask(draft: PlanDraft, request: PlanRequest) {
        if (_state.value.working) return
        _state.update { it.copy(working = true, error = null) }
        asking = scope.launch {
            // Cancelling throws here, and stopAsking has already tidied up.
            val loved = container.subjectRepository.mine.first()
            val reply = container.planClient.plan(request.copy(loved = loved), container.promptRepository.pack().prompts)
            when (reply) {
                // The lists on screen may have been edited while it thought.
                is PlanReply.Planned -> show((_state.value.draft ?: draft).revised(reply.idea).copy(model = request.model))
                is PlanReply.Failed -> _state.update { it.copy(error = reply.why.message) }
            }
            _state.update { it.copy(working = false) }
        }
    }

    /** Gives up on an answer and keeps what was there before. */
    fun stopAsking() {
        asking?.cancel()
        _state.update { it.copy(working = false, error = null) }
    }

    // ── Editing by hand ──────────────────────────────────────────────────────

    fun setTitle(title: String) = change { it.copy(title = title.take(Round.MAX_TITLE)) }

    fun setStep(index: Int, text: String) = change { draft ->
        val tidy = text.trim().take(PlanStep.MAX_TEXT)
        if (tidy.isEmpty()) return@change draft
        draft.copy(
            steps = draft.steps.mapIndexed { at, step ->
                // The old search would show how to do something else.
                if (at == index && step.text != tidy) step.copy(text = tidy, how = "") else step
            },
        )
    }

    fun addSubjects(text: String) = change {
        val typed = Subjects.parse(text)
        it.copy(subjects = Subjects.tidied(typed + it.subjects), named = Subjects.tidied(it.named + typed))
    }

    fun removeSubject(subject: String) = change { it.copy(subjects = it.subjects - subject, removed = it.removed + subject) }

    fun removeAvoided(avoided: Avoided) = change { it.copy(avoid = it.avoid - avoided, removed = it.removed + avoided.what) }

    // ── Deciding ─────────────────────────────────────────────────────────────

    fun accept() {
        val draft = _state.value.draft ?: return
        if (_state.value.working) return
        discard()
        scope.launch {
            container.subjectRepository.add(draft.named.filter(draft.subjects::contains))
            if (draft.round == null) {
                onStart(draft)
            } else {
                // From the stored round, in case today's sketch was finished meanwhile.
                val drawn = draft.round.sketchesIn(container.journeyRepository.records.first()).size
                val extra = drawn - draft.done
                container.journeyRepository.renameRound(draft.round.id, draft.title)
                container.journeyRepository.changePlan(
                    draft.round.id,
                    draft.round.plan.firstSketches(drawn) + draft.steps.afterSketches(extra),
                    subjects = draft.subjects,
                    avoided = draft.round.avoided + draft.avoid.flatMap { it.subjects },
                )
            }
        }
    }

    /** Back to where it was opened from, giving up on any answer still on its way. */
    fun discard() {
        stopAsking()
        _state.update { it.copy(draft = null) }
    }

    private fun show(draft: PlanDraft) = _state.update { it.copy(draft = draft, error = null) }

    private fun change(block: (PlanDraft) -> PlanDraft) =
        _state.update { state -> state.copy(draft = state.draft?.let(block)) }

    private companion object {
        const val TAG = "SessionPlanner"
        const val DRAFT = "plan_draft"
    }
}

@get:StringRes
private val PlanFailure.message: Int
    get() = when (this) {
        PlanFailure.NO_KEY, PlanFailure.BAD_KEY -> R.string.plan_failed_key
        PlanFailure.ACCOUNT -> R.string.plan_failed_account
        PlanFailure.BUSY -> R.string.plan_failed_busy
        PlanFailure.OFFLINE -> R.string.plan_failed_offline
        PlanFailure.REFUSED -> R.string.plan_failed_refused
        PlanFailure.UNREADABLE -> R.string.plan_failed_unreadable
    }
