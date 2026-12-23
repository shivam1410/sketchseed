package com.shivam.sketchseed.ui.today

import android.os.SystemClock
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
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
import kotlinx.coroutines.delay

private val DATE: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
private const val TWO_MINUTES_MS = 2 * 60 * 1000L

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
    onOpenPlan: () -> Unit,
    onStopRound: () -> Unit,
) {
    val daily = mode.daily

    Spacer(Modifier.height(24.dp))

    if (mode.welcomeBack) {
        Text(
            text = stringResource(R.string.welcome_back),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
    }

    Text(
        text = sessionTitle(mode.round),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(4.dp))
    Text(
        text = if (mode.position != null) {
            stringResource(R.string.sketch_of, mode.position, mode.round.lengthDays)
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
    TwoMinutes(subject = daily.prompt.text)

    Spacer(Modifier.height(12.dp))
    references()
    Spacer(Modifier.height(20.dp))

    PhotoButton(
        savingPhoto = savingPhoto,
        labelId = R.string.finish_with_photo,
        onClick = onAddPhoto,
    )
    TextButton(onClick = onMarkDone, enabled = !savingPhoto) {
        Text(stringResource(R.string.finish_without_photo))
    }

    Spacer(Modifier.height(24.dp))
    if (mode.position != null) {
        TextButton(onClick = onOpenPlan) { Text(stringResource(R.string.plan_open)) }
    }
    TextButton(onClick = onStopRound) {
        Text(
            text = stringResource(R.string.round_stop),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
        Column(Modifier.padding(16.dp)) {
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
            daily.step?.how?.takeIf { it.isNotBlank() }?.let { how ->
                TextButton(onClick = { onSeeHow(how) }, contentPadding = PaddingValues(0.dp)) {
                    Text(stringResource(R.string.see_how))
                }
            }
        }
    }
}

/**
 * A two-minute start.
 *
 * Starting is the hard part, so the promise is small and the end is visible. It
 * never finishes the day by itself, and nothing happens if it is ignored.
 */
@Composable
private fun TwoMinutes(subject: String) {
    // Zero is not started, and a new subject is a new start.
    var endsAt by rememberSaveable(subject) { mutableLongStateOf(0L) }
    var now by rememberSaveable(subject) { mutableLongStateOf(0L) }

    LaunchedEffect(endsAt) {
        while (endsAt != 0L && now < endsAt) {
            now = SystemClock.elapsedRealtime()
            delay(250)
        }
    }

    when {
        endsAt == 0L -> OutlinedButton(
            onClick = {
                now = SystemClock.elapsedRealtime()
                endsAt = now + TWO_MINUTES_MS
            },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Outlined.Timer, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.two_minutes_start))
        }

        now < endsAt -> {
            val seconds = (endsAt - now + 999) / 1000
            Text(
                text = stringResource(R.string.two_minutes_left, seconds / 60, seconds % 60),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }

        else -> Text(
            text = stringResource(R.string.two_minutes_done),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun PhotoButton(savingPhoto: Boolean, labelId: Int, onClick: () -> Unit) {
    Button(onClick = onClick, enabled = !savingPhoto, modifier = Modifier.fillMaxWidth()) {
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
        Text(stringResource(labelId))
    }
}
