package com.shivam.sketchseed.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.shivam.sketchseed.R
import com.shivam.sketchseed.calendar.PhoneCalendar
import com.shivam.sketchseed.calendar.SessionCalendar
import com.shivam.sketchseed.ui.components.SectionHeader

/** Which of the phone's calendars sessions go in. [calendars] is null until the app may look. */
@Composable
fun CalendarSection(
    calendars: List<PhoneCalendar>?,
    chosen: Long?,
    onAnswered: () -> Unit,
    onChoose: (Long?) -> Unit,
) {
    var denied by remember { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(RequestMultiplePermissions()) { granted ->
        denied = granted.values.any { !it }
        onAnswered()
    }

    Column(Modifier.fillMaxWidth()) {
        SectionHeader(stringResource(R.string.settings_calendar_header))
        Text(
            text = stringResource(R.string.settings_calendar_explainer),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))

        if (calendars == null) {
            OutlinedButton(
                onClick = { ask.launch(SessionCalendar.PERMISSIONS) },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.settings_calendar_choose))
            }
            if (denied) Note(R.string.settings_calendar_denied)
            return@Column
        }

        Column(Modifier.selectableGroup()) {
            Choice(stringResource(R.string.settings_calendar_none), null, chosen == null) { onChoose(null) }
            calendars.forEach { calendar ->
                Choice(
                    name = calendar.name,
                    account = calendar.account.takeIf { it != calendar.name },
                    selected = chosen == calendar.id,
                ) { onChoose(calendar.id) }
            }
        }
        if (calendars.isEmpty()) Note(R.string.settings_calendar_empty)
    }
}

@Composable
private fun Choice(name: String, account: String?, selected: Boolean, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(name) },
        supportingContent = account?.let { { Text(it) } },
        leadingContent = { RadioButton(selected = selected, onClick = null) },
        modifier = Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
    )
}

@Composable
private fun Note(text: Int) = Text(
    text = stringResource(text),
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)
