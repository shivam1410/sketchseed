package com.shivam.sketchseed.ui.round

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.shivam.sketchseed.domain.model.DayRecord
import com.shivam.sketchseed.domain.model.Round
import com.shivam.sketchseed.domain.model.Skill
import com.shivam.sketchseed.tutorials.StarterTutorial
import com.shivam.sketchseed.tutorials.Tutorial
import com.shivam.sketchseed.ui.components.ReminderTimes
import com.shivam.sketchseed.ui.components.SectionHeader
import com.shivam.sketchseed.ui.today.TodayMode
import com.shivam.sketchseed.ui.tutorials.TutorialRow
import java.io.File

/** What someone settled on for their next round. */
data class RoundChoice(
    val title: String,
    val days: Int,
    val reminders: List<Int>,
    val skill: Skill,
    val watch: Tutorial?,
)

private val LENGTHS = listOf(7, 21, 30)

/** The end of one round and the start of the next, on one screen so there is no gap between. */
@Composable
fun ChooseRoundBlock(
    mode: TodayMode.Choose,
    starters: List<StarterTutorial>,
    saved: List<Tutorial>,
    initialReminders: List<Int>,
    resolvePhoto: (String) -> File?,
    onOpenSketch: (Int) -> Unit,
    onStart: (RoundChoice) -> Unit,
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
    RoundForm((mode.previous?.id ?: 0) + 1, starters, saved, initialReminders, onStart)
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
    number: Int,
    starters: List<StarterTutorial>,
    saved: List<Tutorial>,
    initialReminders: List<Int>,
    onStart: (RoundChoice) -> Unit,
) {
    var days by rememberSaveable { mutableStateOf<Int?>(LENGTHS.first()) }
    var custom by rememberSaveable { mutableStateOf("") }
    var skill by rememberSaveable { mutableStateOf(Skill.MIX) }
    var watchId by rememberSaveable { mutableStateOf<String?>(null) }
    var title by rememberSaveable { mutableStateOf("") }
    var reminders by rememberSaveable { mutableStateOf(initialReminders) }
    var showMore by rememberSaveable { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }

    // Whatever suits the chosen skill first, then the user's own.
    val videos = (starters.filter { it.skill == skill }.map { it.tutorial } + saved)
        .distinctBy { it.id }
    val watch = videos.firstOrNull { it.id == watchId }
    val length = days ?: custom.toIntOrNull()?.takeIf { it in 1..Round.MAX_DAYS }

    Column(Modifier.fillMaxWidth()) {
        SectionHeader(stringResource(R.string.round_title_header))
        OutlinedTextField(
            value = title,
            onValueChange = { title = it.take(Round.MAX_TITLE) },
            placeholder = { Text(stringResource(R.string.session_untitled, number)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(20.dp))
        SectionHeader(stringResource(R.string.round_days_header))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LENGTHS.forEach { option ->
                FilterChip(
                    selected = days == option,
                    onClick = { days = option },
                    label = { Text(pluralStringResource(R.plurals.round_days, option, option)) },
                )
            }
            FilterChip(
                selected = days == null,
                onClick = { days = null },
                label = { Text(stringResource(R.string.round_days_custom)) },
            )
        }
        if (days == null) {
            OutlinedTextField(
                value = custom,
                onValueChange = { text -> custom = text.filter(Char::isDigit).take(3) },
                label = { Text(stringResource(R.string.round_days_custom_label, Round.MAX_DAYS)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
            )
        }

        Spacer(Modifier.height(20.dp))
        SectionHeader(stringResource(R.string.settings_reminders_header))
        ReminderTimes(times = reminders, onChange = { reminders = it })

        // Folded away: none of it needs deciding to begin.
        TextButton(onClick = { showMore = !showMore }) {
            Text(stringResource(if (showMore) R.string.round_fewer_options else R.string.round_more_options))
        }

        if (showMore) {
            Spacer(Modifier.height(8.dp))
            SectionHeader(stringResource(R.string.round_skill_header))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Skill.entries.forEach { option ->
                    FilterChip(
                        selected = skill == option,
                        onClick = { skill = option },
                        label = { Text(stringResource(option.label)) },
                    )
                }
            }

            Spacer(Modifier.height(20.dp))
            SectionHeader(stringResource(R.string.round_watch_header))
            if (watch == null) {
                TextButton(onClick = { picking = true }) { Text(stringResource(R.string.round_watch_pick)) }
            } else {
                TutorialRow(tutorial = watch, onOpen = { picking = true }, onRemove = { watchId = null })
            }
        }

        Spacer(Modifier.height(16.dp))
        Button(
            onClick = { length?.let { onStart(RoundChoice(title, it, reminders, skill, watch)) } },
            enabled = length != null,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.round_start_action))
        }
    }

    if (picking) {
        WatchPicker(
            videos = videos,
            onPick = {
                watchId = it.id
                picking = false
            },
            onDismiss = { picking = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WatchPicker(
    videos: List<Tutorial>,
    onPick: (Tutorial) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        LazyColumn(Modifier.padding(bottom = 24.dp)) {
            item { ListItem(headlineContent = { Text(stringResource(R.string.round_watch_why)) }) }
            items(videos, key = { it.id }) { TutorialRow(tutorial = it, onOpen = { onPick(it) }) }
        }
    }
}
