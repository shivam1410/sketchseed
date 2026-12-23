package com.shivam.sketchseed.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.shivam.sketchseed.R
import com.shivam.sketchseed.calendar.PhoneCalendar
import com.shivam.sketchseed.calendar.SessionCalendar
import com.shivam.sketchseed.ui.components.SectionHeader
import com.shivam.sketchseed.ui.theme.OverlineStyle

/** Which of the phone's calendars sessions go in. [calendars] is null until the app may look. */
@Composable
fun CalendarSection(
    calendars: List<PhoneCalendar>?,
    chosen: Long?,
    onAnswered: () -> Unit,
    onChoose: (Long?) -> Unit,
    calendarReminds: Boolean,
    onCalendarReminds: (Boolean) -> Unit,
) {
    var denied by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(RequestMultiplePermissions()) { granted ->
        denied = granted.values.any { !it }
        onAnswered()
    }

    SettingsNote(stringResource(R.string.settings_calendar_explainer))

    if (calendars == null) {
        OutlinedButton(
            onClick = { ask.launch(SessionCalendar.PERMISSIONS) },
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
        ) {
            Text(stringResource(R.string.settings_calendar_choose))
        }
        if (denied) SettingsNote(stringResource(R.string.settings_calendar_denied))
        return
    }

    // Above the calendars, since there can be a long list of them.
    val canRemind = calendars.any { it.id == chosen }
    SettingsCard {
        ListItem(
            colors = onCard(),
            headlineContent = { Text(stringResource(R.string.settings_calendar_reminds)) },
            supportingContent = { Text(stringResource(R.string.settings_calendar_reminds_summary)) },
            trailingContent = {
                Switch(checked = calendarReminds && canRemind, onCheckedChange = null, enabled = canRemind)
            },
            modifier = Modifier.toggleable(
                value = calendarReminds && canRemind,
                enabled = canRemind,
                role = Role.Switch,
                onValueChange = onCalendarReminds,
            ),
        )
    }

    if (calendars.isEmpty()) SettingsNote(stringResource(R.string.settings_calendar_empty))
    Column(Modifier.selectableGroup()) {
        SettingsCard {
            Choice(stringResource(R.string.settings_calendar_none), null, chosen == null) { onChoose(null) }
        }
        calendars.groupBy { it.account }.forEach { (account, theirs) ->
            // Not SectionHeader: an address in capitals is hard to read.
            Text(
                text = account,
                style = OverlineStyle,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            SettingsCard {
                theirs.forEach { calendar ->
                    Choice(calendar.name, calendar.color, chosen == calendar.id) { onChoose(calendar.id) }
                }
            }
        }
    }
}

/** What Settings says about the calendar without opening its page. */
@Composable
fun calendarStatus(calendars: List<PhoneCalendar>?, chosen: Long?): String = when (chosen) {
    null -> stringResource(R.string.settings_calendar_off)
    else -> calendars?.firstOrNull { it.id == chosen }?.name ?: stringResource(R.string.settings_calendar_missing)
}

@Composable
private fun Choice(name: String, color: Int?, selected: Boolean, onClick: () -> Unit) {
    ListItem(
        colors = onCard(),
        headlineContent = { Text(name) },
        leadingContent = color?.let {
            // Some calendars leave the alpha out, which would make the dot invisible.
            { Box(Modifier.size(12.dp).background(Color(it).copy(alpha = 1f), CircleShape)) }
        },
        trailingContent = { RadioButton(selected = selected, onClick = null) },
        modifier = Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
    )
}
