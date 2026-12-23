package com.shivam.sketchseed.ui.settings

import android.text.format.DateUtils
import android.text.format.Formatter
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shivam.sketchseed.R
import com.shivam.sketchseed.data.Settings

/** The hidden copy in the user's own Drive. */
@Composable
fun DriveSection(
    state: SettingsUiState,
    onAuto: (Boolean) -> Unit,
    onBackUp: () -> Unit,
    onRestore: () -> Unit,
    onDisconnect: () -> Unit,
) {
    val context = LocalContext.current

    SettingsNote(stringResource(R.string.settings_drive_explainer))
    SettingsCard {
        ListItem(
            colors = onCard(),
            headlineContent = { Text(stringResource(R.string.settings_drive_auto_title)) },
            supportingContent = { Text(stringResource(R.string.settings_drive_auto_summary)) },
            trailingContent = {
                Switch(
                    checked = state.settings.autoDriveBackup,
                    enabled = !state.busy,
                    onCheckedChange = onAuto,
                )
            },
        )
    }

    SettingsNote(
        driveStatus(state.settings.lastDriveBackupEpochSecond) + "\n" + pluralStringResource(
            R.plurals.settings_backup_storage,
            state.usage.fileCount,
            Formatter.formatShortFileSize(context, state.usage.totalBytes),
            state.usage.fileCount,
        ),
    )
    Button(onClick = onBackUp, enabled = !state.driveBusy, modifier = Modifier.fillMaxWidth()) {
        if (state.driveBusy) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Spacer(Modifier.size(8.dp))
        }
        Text(stringResource(R.string.settings_drive_backup_now))
    }
    Spacer(Modifier.height(8.dp))
    OutlinedButton(onClick = onRestore, enabled = !state.driveBusy, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.settings_drive_restore))
    }
    Spacer(Modifier.height(4.dp))
    TextButton(onClick = onDisconnect, enabled = !state.driveBusy) {
        Text(stringResource(R.string.settings_drive_signout))
    }
}

/** When the last backup was, in the words both Settings and its page use. */
@Composable
fun driveStatus(lastBackup: Long?): String = lastBackup
    ?.let { stringResource(R.string.settings_drive_last, formatTimestamp(it)) }
    ?: stringResource(R.string.settings_drive_never)

/** "2 hours ago" style, so the last-backup line reads at a glance. */
private fun formatTimestamp(epochSecond: Long): String =
    DateUtils.getRelativeTimeSpanString(
        epochSecond * 1_000L,
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS,
    ).toString()

/**
 * Maps the ViewModel's sentinels onto localised text.
 *
 * The ViewModel deals in sentinels rather than strings so it stays free of
 * Android resource lookups; anything it could not classify is already a
 * human-readable message from the Drive layer and passes through unchanged.
 */
@Composable
fun driveMessageText(message: String): String = when {
    message.startsWith(SettingsViewModel.BACKED_UP) -> {
        val bytes = message.substringAfter(':', "").toLongOrNull() ?: 0L
        stringResource(
            R.string.settings_drive_backed_up,
            Formatter.formatShortFileSize(LocalContext.current, bytes),
        )
    }

    message.startsWith(SettingsViewModel.EXPORTED) -> {
        val bytes = message.substringAfter(':', "").toLongOrNull() ?: 0L
        stringResource(
            R.string.settings_file_exported,
            Formatter.formatShortFileSize(LocalContext.current, bytes),
        )
    }

    message == SettingsViewModel.NO_BACKUP -> stringResource(R.string.settings_drive_none)
    message == SettingsViewModel.SIGN_IN_FAILED ->
        stringResource(R.string.settings_drive_signin_cancelled)

    message == SettingsViewModel.SIGN_IN_CANCELLED ->
        stringResource(R.string.settings_drive_signin_cancelled)

    message.startsWith(SettingsViewModel.RESTORED) -> {
        val parts = message.split(':')
        stringResource(
            R.string.settings_drive_restored,
            parts.getOrNull(1)?.toIntOrNull() ?: 0,
            parts.getOrNull(2)?.toIntOrNull() ?: 0,
        )
    }

    else -> message
}
