package com.shivam.sketchseed.ui.round

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.shivam.sketchseed.R
import com.shivam.sketchseed.domain.Goal
import com.shivam.sketchseed.domain.Subjects
import com.shivam.sketchseed.domain.model.DayRecord
import com.shivam.sketchseed.domain.model.Round
import com.shivam.sketchseed.ui.components.ReminderTimes
import com.shivam.sketchseed.ui.components.SectionHeader
import com.shivam.sketchseed.ui.components.ThenAndNow
import com.shivam.sketchseed.ui.today.TodayMode
import java.io.File

/** What someone would like from their next round. */
data class RoundChoice(
    val goal: String,
    /** The ready-made one, or null when [goal] is in their own words. */
    val ready: Goal?,
    val sketches: Int,
    val subjects: List<String>,
    val reminders: List<Int>,
)

private val LENGTHS = listOf(7, 21, 30)

/** The end of one round and the start of the next, on one screen so there is no gap between. */
@Composable
fun ChooseRoundBlock(
    mode: TodayMode.Choose,
    planner: PlannerState,
    initialReminders: List<Int>,
    resolvePhoto: (String) -> File?,
    onOpenSketch: (Int) -> Unit,
    onPlan: (RoundChoice) -> Unit,
    onStopPlanning: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenRandom: () -> Unit,
) {
    Spacer(Modifier.height(32.dp))

    if (mode.finished != null) {
        Text(
            text = sessionTitle(mode.finished),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        RoundSummary(mode.made, resolvePhoto, onOpenSketch)
        Spacer(Modifier.height(40.dp))
    }

    Text(
        text = stringResource(
            if (mode.finished == null) R.string.round_start_title else R.string.round_next_title,
        ),
        style = MaterialTheme.typography.headlineMedium,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(8.dp))
    Text(
        text = stringResource(R.string.round_start_body),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
    // Said once, to someone arriving from the hundred days, so nobody fears for their sketches.
    if (mode.finished == null && mode.totalSketches > 0) {
        Spacer(Modifier.height(8.dp))
        Text(
            text = pluralStringResource(
                R.plurals.round_sketches_kept,
                mode.totalSketches,
                mode.totalSketches,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
        )
    }

    Spacer(Modifier.height(28.dp))
    RoundForm(planner, initialReminders, onPlan, onStopPlanning, onOpenSettings, onOpenRandom)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoundSummary(
    made: List<DayRecord>,
    resolvePhoto: (String) -> File?,
    onOpenSketch: (Int) -> Unit,
) {
    Text(
        text = if (made.isEmpty()) {
            stringResource(R.string.round_over_none)
        } else {
            pluralStringResource(R.plurals.round_over_made, made.size, made.size)
        },
        style = MaterialTheme.typography.displaySmall,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(16.dp))

    // Ending on the first subject again is the clearest thing a session has to say.
    val last = made.maxByOrNull { it.completedAt }
    val now = last?.photoFileName?.let(resolvePhoto)
    val then = made.firstOrNull { it.day == last?.redrawOf }?.photoFileName?.let(resolvePhoto)
    if (now != null && then != null) {
        ThenAndNow(then = then, now = now)
        Spacer(Modifier.height(16.dp))
    }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        made.forEach { record ->
            val photo = record.photoFileName?.let(resolvePhoto)
            if (photo != null) {
                AsyncImage(
                    model = photo,
                    contentDescription = record.promptText,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(96.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onOpenSketch(record.day) },
                )
            } else {
                FilterChip(
                    selected = false,
                    onClick = { onOpenSketch(record.day) },
                    label = { Text(record.promptText) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoundForm(
    planner: PlannerState,
    initialReminders: List<Int>,
    onPlan: (RoundChoice) -> Unit,
    onStopPlanning: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenRandom: () -> Unit,
) {
    // Which ready-made goal, or null for one in their own words.
    var picked by rememberSaveable { mutableStateOf<Int?>(0) }
    var goal by rememberSaveable { mutableStateOf("") }
    var sketches by rememberSaveable { mutableStateOf<Int?>(LENGTHS.first()) }
    var custom by rememberSaveable { mutableStateOf("") }
    var wanted by rememberSaveable { mutableStateOf("") }
    var reminders by rememberSaveable { mutableStateOf(initialReminders) }

    val length = sketches ?: custom.toIntOrNull()?.takeIf { it in 1..Round.MAX_DAYS }
    val ready = picked?.let(planner.goals::getOrNull)

    Column(Modifier.fillMaxWidth()) {
        SectionHeader(stringResource(R.string.goal_header))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            planner.goals.forEachIndexed { index, option ->
                FilterChip(
                    selected = picked == index,
                    onClick = { picked = index },
                    label = { Text(option.title) },
                )
            }
            FilterChip(
                selected = picked == null,
                onClick = { picked = null },
                label = { Text(stringResource(R.string.goal_own)) },
            )
        }
        if (picked == null) OwnGoal(goal, { goal = it }, planner.hasKey, onOpenSettings)

        Spacer(Modifier.height(20.dp))
        SectionHeader(stringResource(R.string.round_days_header))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LENGTHS.forEach { option ->
                FilterChip(
                    selected = sketches == option,
                    onClick = { sketches = option },
                    label = { Text(option.toString()) },
                )
            }
            FilterChip(
                selected = sketches == null,
                onClick = { sketches = null },
                label = { Text(stringResource(R.string.round_days_custom)) },
            )
        }
        if (sketches == null) {
            OutlinedTextField(
                value = custom,
                onValueChange = { text -> custom = text.filter(Char::isDigit).take(3) },
                label = { Text(stringResource(R.string.round_days_custom_label, Round.MAX_DAYS)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
            )
        }

        Spacer(Modifier.height(20.dp))
        SectionHeader(stringResource(R.string.goal_subjects_header))
        OutlinedTextField(
            value = wanted,
            onValueChange = { wanted = it.take(Round.MAX_GOAL) },
            placeholder = { Text(stringResource(R.string.subjects_hint)) },
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(20.dp))
        SectionHeader(stringResource(R.string.settings_reminders_header))
        ReminderTimes(times = reminders, onChange = { reminders = it })

        Spacer(Modifier.height(16.dp))
        planner.error?.let { PlanError(it) }
        if (planner.working) {
            Working(R.string.plan_working, onStopPlanning)
        } else {
            Button(
                onClick = {
                    length?.let {
                        onPlan(RoundChoice(ready?.title ?: goal.trim(), ready, it, Subjects.parse(wanted), reminders))
                    }
                },
                enabled = length != null && (ready != null || planner.hasKey && goal.isNotBlank()),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(if (picked == null) R.string.plan_write else R.string.plan_see))
            }
        }

        Spacer(Modifier.height(16.dp))
        OutlinedButton(onClick = onOpenRandom, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.random_offer))
        }
    }
}

/** A goal in the user's own words, which takes an AI to plan. */
@Composable
private fun OwnGoal(goal: String, onChange: (String) -> Unit, hasKey: Boolean, onOpenSettings: () -> Unit) {
    if (!hasKey) {
        Text(
            text = stringResource(R.string.goal_needs_key),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(onClick = onOpenSettings) { Text(stringResource(R.string.settings_open)) }
        return
    }
    OutlinedTextField(
        value = goal,
        onValueChange = { onChange(it.take(Round.MAX_GOAL)) },
        placeholder = { Text(stringResource(R.string.goal_hint)) },
        supportingText = { Text(stringResource(R.string.goal_sent)) },
        minLines = 3,
        modifier = Modifier.fillMaxWidth(),
    )
}
