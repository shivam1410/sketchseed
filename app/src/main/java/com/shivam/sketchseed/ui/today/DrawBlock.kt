package com.shivam.sketchseed.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.shivam.sketchseed.R
import com.shivam.sketchseed.domain.DailyPrompt
import com.shivam.sketchseed.domain.model.Round
import com.shivam.sketchseed.ui.round.exercise
import com.shivam.sketchseed.ui.round.label
import com.shivam.sketchseed.ui.round.sessionTitle
import com.shivam.sketchseed.ui.theme.OverlineStyle
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private val DATE: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

/** Today's subject and one way to look at it. */
@Composable
fun DrawBlock(
    mode: TodayMode.Draw,
    savingPhoto: Boolean,
    references: @Composable () -> Unit,
    onShuffle: () -> Unit,
    onMarkDone: () -> Unit,
    onAddPhoto: () -> Unit,
    onSeeHow: (String) -> Unit,
) {
    val daily = mode.daily
    val position = mode.position

    Spacer(Modifier.height(24.dp))

    Text(
        text = sessionTitle(mode.round),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(4.dp))
    Text(
        text = if (position != null) {
            stringResource(R.string.sketch_of, position, mode.round.lengthDays)
        } else {
            stringResource(
                R.string.sketch_and_days_left,
                mode.number,
                pluralStringResource(R.plurals.days_left, mode.daysLeft, mode.daysLeft),
            )
        }.uppercase(),
        style = OverlineStyle,
        color = MaterialTheme.colorScheme.primary,
    )

    Spacer(Modifier.height(12.dp))

    Text(
        text = daily.prompt.text,
        style = MaterialTheme.typography.displayMedium,
        textAlign = TextAlign.Center,
    )

    daily.redrawOf?.let { earlier ->
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.redraw_hint, earlier.completedOn.format(DATE)),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }

    ShuffleButton(daily.shufflesLeft, onShuffle)
    Spacer(Modifier.height(8.dp))
    ExerciseCard(daily, onSeeHow)

    Spacer(Modifier.height(12.dp))
    references()
    Spacer(Modifier.height(20.dp))

    // Both as tall as the taller, for when large text wraps one of them.
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.height(IntrinsicSize.Min),
    ) {
        val half = Modifier.weight(1f).fillMaxHeight()
        PhotoButton(savingPhoto, R.string.finish_with_photo, onAddPhoto, half)
        OutlinedButton(
            onClick = onMarkDone,
            enabled = !savingPhoto,
            contentPadding = PaddingValues(horizontal = 8.dp),
            modifier = half,
        ) {
            Text(stringResource(R.string.finish_without_photo), textAlign = TextAlign.Center)
        }
    }
}

@Composable
fun ShuffleButton(left: Int, onShuffle: () -> Unit, label: Int = R.string.shuffle) {
    TextButton(onClick = onShuffle, enabled = left > 0) {
        Icon(Icons.Outlined.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            if (left > 0) {
                stringResource(label, left, Round.MAX_SHUFFLES)
            } else {
                stringResource(R.string.shuffle_none)
            },
        )
    }
}

/** What to practise. [onSeeHow] looks up what it means, for someone who has never done it. */
@Composable
private fun ExerciseCard(daily: DailyPrompt, onSeeHow: (String) -> Unit) {
    val heading = daily.step?.theme ?: stringResource(daily.skill.label)

    Card(Modifier.fillMaxWidth()) {
        Row {
            Column(Modifier.weight(1f).padding(16.dp)) {
                if (heading.isNotBlank()) {
                    Text(
                        text = heading.uppercase(),
                        style = OverlineStyle,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(4.dp))
                }
                Text(
                    text = daily.exercise(LocalResources.current),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            daily.step?.how?.takeIf { it.isNotBlank() }?.let { how ->
                IconButton(onClick = { onSeeHow(how) }) {
                    Icon(
                        Icons.AutoMirrored.Outlined.HelpOutline,
                        contentDescription = stringResource(R.string.see_how),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
fun PhotoButton(
    savingPhoto: Boolean,
    labelId: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
) {
    Button(
        onClick = onClick,
        enabled = !savingPhoto,
        contentPadding = PaddingValues(horizontal = 8.dp),
        modifier = modifier,
    ) {
        if (savingPhoto) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        } else {
            Icon(
                Icons.Outlined.PhotoCamera,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(stringResource(labelId), textAlign = TextAlign.Center)
    }
}
