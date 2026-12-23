package com.shivam.sketchseed.ui.round

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shivam.sketchseed.R
import com.shivam.sketchseed.domain.model.PlanStep
import com.shivam.sketchseed.domain.model.Round
import com.shivam.sketchseed.domain.model.sketches
import com.shivam.sketchseed.planner.PlanModel
import com.shivam.sketchseed.ui.components.AddSubjects
import com.shivam.sketchseed.ui.components.RemovableChips
import com.shivam.sketchseed.ui.components.SectionHeader

/** Plans up to this long are shown whole; longer ones a theme at a time. */
private const val SHORT_PLAN = 10

/**
 * A plan to look over: everything in it can be changed, and nothing needs to be.
 *
 * [onEndSession] is for one that is running, and is called once that is confirmed.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlanBlock(
    draft: PlanDraft,
    state: PlannerState,
    planner: SessionPlanner,
    onEndSession: () -> Unit = {},
) {
    BackHandler(onBack = planner::discard)

    var editing by rememberSaveable { mutableStateOf<Int?>(null) }
    var asking by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth()) {
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = draft.title,
            onValueChange = planner::setTitle,
            label = { Text(stringResource(R.string.round_title_header)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(24.dp))

        // Sessions begun before 2.4 have no plan, but can still be named and ended.
        if (draft.round?.plan?.isEmpty() == true) {
            Text(stringResource(R.string.plan_none), style = MaterialTheme.typography.bodyLarge)
            Decide(draft.round, enabled = true, planner::accept, onEndSession)
            return@Column
        }

        if (draft.round != null) {
            Text(
                text = stringResource(R.string.plan_ahead_title),
                style = MaterialTheme.typography.headlineMedium,
            )
        }
        Text(
            text = stringResource(R.string.plan_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))

        // An answer on its way will replace the steps, so an edit now would be lost.
        Steps(draft, enabled = !state.working, onEdit = { editing = it })

        Spacer(Modifier.height(12.dp))
        when {
            state.working -> Working(R.string.plan_reworking, planner::stopAsking)
            state.hasKey -> FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val easier = stringResource(R.string.plan_easier_request)
                OutlinedButton(onClick = { planner.revise(easier) }) {
                    Text(stringResource(R.string.plan_easier))
                }
                OutlinedButton(onClick = { asking = true }) {
                    Text(stringResource(R.string.plan_change))
                }
                OutlinedButton(onClick = { planner.regenerate(PlanModel.TERRA) }) {
                    Text(stringResource(R.string.plan_again))
                }
                OutlinedButton(onClick = { planner.regenerate(PlanModel.SOL) }) {
                    Text(stringResource(R.string.plan_again_sol))
                }
            }
        }
        state.error?.let { PlanError(it) }

        Spacer(Modifier.height(20.dp))
        SectionHeader(stringResource(R.string.plan_subjects_header))
        RemovableChips(draft.subjects, planner::removeSubject)
        AddSubjects(planner::addSubjects)

        if (draft.avoid.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            SectionHeader(stringResource(R.string.plan_avoid_header))
            RemovableChips(
                items = draft.avoid.map { it.what },
                onRemove = { what -> draft.avoid.first { it.what == what }.let(planner::removeAvoided) },
            )
        }

        Decide(draft.round, enabled = !state.working, planner::accept, onEndSession)
    }

    editing?.let { index ->
        draft.steps.getOrNull(index)?.let { step ->
            TextDialog(
                title = R.string.plan_step_edit,
                initial = step.text,
                maxLength = PlanStep.MAX_TEXT,
                confirm = R.string.plan_save,
                onDismiss = { editing = null },
                onConfirm = {
                    planner.setStep(index, it)
                    editing = null
                },
            )
        }
    }
    if (asking) {
        TextDialog(
            title = R.string.plan_change_title,
            initial = "",
            placeholder = R.string.plan_change_hint,
            maxLength = Round.MAX_GOAL,
            confirm = R.string.plan_change_action,
            onDismiss = { asking = false },
            onConfirm = {
                planner.revise(it)
                asking = false
            },
        )
    }
}

/** Starts a new session, or saves or ends the running [round]. */
@Composable
private fun Decide(round: Round?, enabled: Boolean, onAccept: () -> Unit, onEndSession: () -> Unit) {
    Spacer(Modifier.height(24.dp))
    Button(onClick = onAccept, enabled = enabled, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(if (round == null) R.string.round_start_action else R.string.plan_save))
    }
    if (round != null) EndSession(onEndSession)
}

@Composable
private fun EndSession(onConfirm: () -> Unit) {
    var asking by rememberSaveable { mutableStateOf(false) }

    Spacer(Modifier.height(12.dp))
    TextButton(
        onClick = { asking = true },
        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(stringResource(R.string.round_stop))
    }

    if (asking) {
        AlertDialog(
            onDismissRequest = { asking = false },
            title = { Text(stringResource(R.string.round_stop_title)) },
            text = { Text(stringResource(R.string.round_stop_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        asking = false
                        onConfirm()
                    },
                ) { Text(stringResource(R.string.round_stop_action)) }
            },
            dismissButton = {
                TextButton(onClick = { asking = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }
}

private data class Numbered(val index: Int, val first: Int, val step: PlanStep)

@Composable
private fun Steps(draft: PlanDraft, enabled: Boolean, onEdit: (Int) -> Unit) {
    var first = draft.done + 1
    val steps = draft.steps.mapIndexed { index, step ->
        Numbered(index, first, step).also { first += step.sketches }
    }

    if (draft.steps.sketches <= SHORT_PLAN) {
        steps.forEach { StepRow(it, enabled, onEdit) }
        return
    }

    // Neighbours with the same theme belong together; the same theme can come round again.
    val groups = steps.fold(emptyList<List<Numbered>>()) { groups, next ->
        if (groups.lastOrNull()?.last()?.step?.theme == next.step.theme) {
            groups.dropLast(1) + listOf(groups.last() + next)
        } else {
            groups + listOf(listOf(next))
        }
    }
    var open by rememberSaveable { mutableStateOf<Int?>(0) }
    groups.forEachIndexed { at, group ->
        val count = group.sumOf { it.step.sketches }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button) { open = at.takeIf { open != at } }
                .padding(vertical = 12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = group.first().step.theme.ifBlank { stringResource(R.string.plan_part, at + 1) },
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = pluralStringResource(R.plurals.session_sketches, count, count),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                if (open == at) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                contentDescription = null,
            )
        }
        if (open == at) group.forEach { StepRow(it, enabled, onEdit) }
    }
}

@Composable
private fun StepRow(numbered: Numbered, enabled: Boolean, onEdit: (Int) -> Unit) {
    val last = numbered.first + numbered.step.sketches - 1
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                enabled = enabled,
                onClickLabel = stringResource(R.string.plan_step_edit),
                role = Role.Button,
            ) { onEdit(numbered.index) }
            .padding(vertical = 10.dp),
    ) {
        Text(
            text = if (last == numbered.first) "$last" else "${numbered.first}–$last",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.widthIn(min = 52.dp),
        )
        Text(
            text = numbered.step.text,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Icon(
            Icons.Outlined.Edit,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
    }
}

/** An answer is on its way, and can be given up on. */
@Composable
fun Working(label: Int, onCancel: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
        Spacer(Modifier.width(12.dp))
        Text(stringResource(label), modifier = Modifier.weight(1f))
        TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
    }
}

@Composable
fun PlanError(message: Int) {
    Text(
        text = stringResource(message),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.error,
        textAlign = TextAlign.Start,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun TextDialog(
    title: Int,
    initial: String,
    maxLength: Int,
    confirm: Int,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    placeholder: Int? = null,
) {
    var text by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(maxLength) },
                placeholder = placeholder?.let { { Text(stringResource(it)) } },
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(text) }, enabled = text.isNotBlank()) {
                Text(stringResource(confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
