package com.shivam.sketchseed.ui.settings

import android.text.format.Formatter
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shivam.sketchseed.R

/**
 * The one place an update is ever mentioned.
 *
 * Every state says what happened *and* what it means for the app on the phone,
 * because the honest answer to most of them is "nothing changed" — a check that
 * failed and a download that was thrown away both leave a working app, and
 * saying so is the difference between an update prompt and an alarm.
 */
@Composable
fun UpdateRow(
    state: UpdateState,
    onCheck: () -> Unit,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
    onOpenPermissionSettings: () -> Unit,
    onOpenReleaseNotes: () -> Unit,
) {
    val context = LocalContext.current

    val headline = when (state) {
        UpdateState.Idle -> stringResource(R.string.settings_update_check)
        UpdateState.Checking -> stringResource(R.string.settings_update_checking)
        UpdateState.UpToDate -> stringResource(R.string.settings_update_current)
        UpdateState.CheckFailed -> stringResource(R.string.settings_update_check_failed)
        is UpdateState.Available ->
            stringResource(R.string.settings_update_available, state.release.version)

        is UpdateState.Downloading ->
            stringResource(R.string.settings_update_downloading, state.release.version)

        is UpdateState.ReadyToInstall ->
            stringResource(R.string.settings_update_ready, state.release.version)

        is UpdateState.NeedsInstallPermission ->
            stringResource(R.string.settings_update_permission)

        is UpdateState.DownloadFailed -> stringResource(
            if (state.corrupt) R.string.settings_update_corrupt else R.string.settings_update_failed,
        )
    }

    val supporting = when (state) {
        UpdateState.Idle -> stringResource(R.string.settings_update_check_summary)
        UpdateState.Checking -> null
        UpdateState.UpToDate -> stringResource(R.string.settings_update_current_summary)
        UpdateState.CheckFailed -> stringResource(R.string.settings_update_check_failed_summary)
        is UpdateState.Available -> stringResource(
            R.string.settings_update_available_summary,
            state.release.name,
            Formatter.formatShortFileSize(context, state.release.apkSizeBytes),
        )

        is UpdateState.Downloading -> stringResource(
            R.string.settings_update_downloading_summary,
            Formatter.formatShortFileSize(context, state.downloadedBytes),
            Formatter.formatShortFileSize(context, state.totalBytes),
        )

        is UpdateState.ReadyToInstall -> stringResource(R.string.settings_update_ready_summary)
        is UpdateState.NeedsInstallPermission ->
            stringResource(R.string.settings_update_permission_summary)

        is UpdateState.DownloadFailed -> stringResource(
            if (state.corrupt) {
                R.string.settings_update_corrupt_summary
            } else {
                R.string.settings_update_failed_summary
            },
        )
    }

    // Only the states with nothing in flight re-check on a tap. Making the row
    // clickable mid-download would offer to throw the download away by accident.
    val onRowClick = when (state) {
        UpdateState.Idle, UpdateState.UpToDate, UpdateState.CheckFailed -> onCheck
        else -> null
    }

    ListItem(
        colors = onCard(),
        headlineContent = { Text(headline) },
        supportingContent = supporting?.let { { Text(it) } },
        trailingContent = {
            when (state) {
                UpdateState.Checking -> CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                )

                is UpdateState.Downloading -> CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                )

                is UpdateState.Available -> Button(onClick = onDownload) {
                    Text(stringResource(R.string.settings_update_download))
                }

                is UpdateState.ReadyToInstall -> Button(onClick = onInstall) {
                    Text(stringResource(R.string.settings_update_install))
                }

                is UpdateState.NeedsInstallPermission ->
                    Button(onClick = onOpenPermissionSettings) {
                        Text(stringResource(R.string.settings_update_permission_action))
                    }

                is UpdateState.DownloadFailed -> OutlinedButton(onClick = onDownload) {
                    Text(stringResource(R.string.settings_update_retry))
                }

                UpdateState.Idle, UpdateState.UpToDate, UpdateState.CheckFailed -> Unit
            }
        },
        modifier = onRowClick?.let { Modifier.clickable(onClick = it) } ?: Modifier,
    )

    // Offered only once there is a specific release to read about.
    if (state is UpdateState.Available || state is UpdateState.ReadyToInstall) {
        TextButton(onClick = onOpenReleaseNotes, modifier = Modifier.padding(start = 4.dp)) {
            Icon(
                Icons.AutoMirrored.Outlined.OpenInNew,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.settings_update_notes))
        }
    }
}
