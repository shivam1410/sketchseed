package com.shivam.sketchseed.ui.journey

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.shivam.sketchseed.R
import com.shivam.sketchseed.domain.model.Round
import com.shivam.sketchseed.ui.components.StatPill
import com.shivam.sketchseed.ui.round.PlanBlock
import com.shivam.sketchseed.ui.round.sessionTitle
import java.io.File
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val DATE: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

/**
 * Everything drawn so far, newest first, under the session it was drawn in.
 *
 * Only what exists is here. No locked squares and no gaps: the count is
 * the one number, and it cannot go down.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JourneyScreen(
    onBack: () -> Unit,
    onOpenDay: (Int) -> Unit,
    resolvePhoto: (String) -> File?,
    viewModel: JourneyViewModel = viewModel(factory = JourneyViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val planner by viewModel.planner.state.collectAsStateWithLifecycle()
    var renaming by remember { mutableStateOf<Round?>(null) }
    // Held here, so closing a plan finds the page where it was left.
    val grid = rememberLazyGridState()
    val plan = planner.draft

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (plan != null) R.string.plan_title else R.string.journey_title)) },
                navigationIcon = {
                    IconButton(onClick = if (plan != null) viewModel.planner::discard else onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        if (plan != null) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 24.dp, end = 24.dp, bottom = 40.dp),
            ) {
                PlanBlock(plan, planner, viewModel.planner, onEndSession = viewModel::stopRound)
            }
            return@Scaffold
        }

        LazyVerticalGrid(
            state = grid,
            columns = GridCells.Adaptive(minSize = 96.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 20.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    StatPill(
                        label = stringResource(R.string.journey_stat_sketches),
                        value = state.sketchCount.toString(),
                    )
                    StatPill(
                        label = stringResource(R.string.journey_stat_rounds),
                        value = state.sessionCount.toString(),
                    )
                }
            }

            if (!state.loading && state.sessions.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(
                        text = stringResource(R.string.journey_empty),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
            }

            state.sessions.forEach { session ->
                item(key = "session-${session.round?.id}-${session.random}", span = { GridItemSpan(maxLineSpan) }) {
                    SessionHeader(
                        session = session,
                        onEdit = { if (session.active) viewModel.editPlan(session) else renaming = session.round },
                    )
                }
                items(session.sketches, key = { it.record.day }) { sketch ->
                    SketchTile(
                        sketch = sketch,
                        photo = sketch.record.photoFileName?.let(resolvePhoto),
                        onClick = { onOpenDay(sketch.record.day) },
                    )
                }
            }
        }
    }

    renaming?.let { round ->
        RenameDialog(
            round = round,
            onDismiss = { renaming = null },
            onConfirm = { title ->
                viewModel.rename(round.id, title)
                renaming = null
            },
        )
    }
}

/**
 * Which session these were drawn in, and when.
 *
 * The pencil opens the whole plan of the running one. A past one can only be renamed.
 */
@Composable
private fun SessionHeader(session: SessionSketches, onEdit: () -> Unit) {
    val dates = session.sketches.map { it.record.completedOn }
    val first = dates.minOrNull()?.format(DATE)
    val last = dates.maxOrNull()?.format(DATE)

    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(sessionTitle(session.round, session.random), style = MaterialTheme.typography.titleMedium)
            Text(
                text = if (first == null) {
                    stringResource(R.string.session_no_sketches)
                } else {
                    stringResource(
                        R.string.session_summary,
                        if (first == last) first else "$first – $last",
                        pluralStringResource(
                            R.plurals.session_sketches,
                            session.sketches.size,
                            session.sketches.size,
                        ),
                    )
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (session.round != null) {
            IconButton(onClick = onEdit) {
                Icon(
                    Icons.Outlined.Edit,
                    contentDescription = stringResource(
                        if (session.active) R.string.plan_open else R.string.session_rename,
                    ),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun RenameDialog(round: Round, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var title by rememberSaveable { mutableStateOf(round.title) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.session_rename)) },
        text = {
            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(Round.MAX_TITLE) },
                placeholder = { Text(stringResource(R.string.session_untitled, round.id)) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(title) }) {
                Text(stringResource(R.string.session_rename_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun SketchTile(sketch: NumberedSketch, photo: File?, onClick: () -> Unit) {
    val record = sketch.record
    val description = stringResource(R.string.journey_sketch, sketch.number, record.promptText)

    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        if (photo != null) {
            AsyncImage(
                model = photo,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        SketchLabel(number = sketch.number, caption = record.promptText, onImage = photo != null)
        if (record.extras.isNotEmpty()) {
            ExtrasBadge(
                count = record.extras.size,
                modifier = Modifier.align(Alignment.TopEnd).padding(4.dp),
            )
        }
    }
}

/** Marks a day that carries bonus sketches beyond its own prompt. */
@Composable
private fun ExtrasBadge(count: Int, modifier: Modifier = Modifier) {
    val spoken = pluralStringResource(R.plurals.extras_count, count, count)
    Text(
        text = stringResource(R.string.extras_badge, count),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onPrimary,
        modifier = modifier
            .clip(RoundedCornerShape(percent = 50))
            .background(MaterialTheme.colorScheme.primary)
            .padding(horizontal = 6.dp, vertical = 2.dp)
            .semantics { contentDescription = spoken },
    )
}

@Composable
private fun SketchLabel(
    number: Int,
    caption: String,
    onImage: Boolean,
) {
    // A scrim keeps the number legible over an arbitrary photograph.
    val scrim = if (onImage) {
        Modifier.background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.35f))
    } else {
        Modifier
    }
    val tint = if (onImage) Color.White else MaterialTheme.colorScheme.onSurface

    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(scrim)
            .padding(6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = number.toString(),
                style = MaterialTheme.typography.titleMedium,
                color = tint,
            )
            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = tint.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
