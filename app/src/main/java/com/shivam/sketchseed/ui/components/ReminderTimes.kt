package com.shivam.sketchseed.ui.components

import android.text.format.DateFormat
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.shivam.sketchseed.R
import com.shivam.sketchseed.data.Settings
import com.shivam.sketchseed.domain.model.Round
import java.time.LocalTime
import java.util.Calendar

/** The times a session reminds at, none to ten. Tap one to move it, or its cross to drop it. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReminderTimes(times: List<Int>, onChange: (List<Int>) -> Unit, modifier: Modifier = Modifier) {
    // The time being moved, or ADDING for a new one.
    var editing by rememberSaveable { mutableStateOf<Int?>(null) }

    Column(modifier) {
        if (times.isEmpty()) {
            Text(
                text = stringResource(R.string.reminders_none),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            times.forEach { minute ->
                val time = formatTime(minute.toTime())
                InputChip(
                    selected = false,
                    onClick = { editing = minute },
                    label = { Text(time) },
                    trailingIcon = {
                        Icon(
                            Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.reminders_remove, time),
                            modifier = Modifier
                                .clickable(role = Role.Button) { onChange(times - minute) }
                                .padding(7.dp)
                                .size(18.dp),
                        )
                    },
                )
            }
            if (times.size < Round.MAX_REMINDERS) {
                AssistChip(
                    onClick = { editing = ADDING },
                    label = { Text(stringResource(R.string.reminders_add)) },
                    leadingIcon = {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    },
                )
            }
        }
    }

    editing?.let { minute ->
        ReminderTimePicker(
            initial = (if (minute == ADDING) times.nextSuggestion() else minute).toTime(),
            onDismiss = { editing = null },
            onConfirm = { at ->
                onChange(Round.tidyReminders(times - minute + (at.hour * 60 + at.minute)))
                editing = null
            },
        )
    }
}

private const val ADDING = -1

/** An hour after the last, so that accepting it always adds one rather than repeating one. */
private fun List<Int>.nextSuggestion(): Int =
    lastOrNull()?.let { (it + 60) % (24 * 60) } ?: Settings.DEFAULT_REMINDER_MINUTE

private fun Int.toTime(): LocalTime = LocalTime.of(this / 60, this % 60)

/** Localised clock time, so 18:00 or 6:00 PM depending on the phone. */
@Composable
private fun formatTime(at: LocalTime): String {
    val context = LocalContext.current
    val calendar = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, at.hour)
        set(Calendar.MINUTE, at.minute)
    }
    return DateFormat.getTimeFormat(context).format(calendar.time)
}

/** Wraps Material's time picker in a dialog, since it does not ship as one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderTimePicker(
    initial: LocalTime,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit,
) {
    val state = rememberTimePickerState(
        initialHour = initial.hour,
        initialMinute = initial.minute,
        is24Hour = DateFormat.is24HourFormat(LocalContext.current),
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_reminder_pick)) },
        text = { TimePicker(state = state) },
        confirmButton = {
            TextButton(onClick = { onConfirm(LocalTime.of(state.hour, state.minute)) }) {
                Text(stringResource(R.string.settings_reminder_set))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
