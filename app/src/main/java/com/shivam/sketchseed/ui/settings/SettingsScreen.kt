package com.shivam.sketchseed.ui.settings

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.StartIntentSenderForResult
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shivam.sketchseed.BuildConfig
import com.shivam.sketchseed.R
import com.shivam.sketchseed.data.Settings
import com.shivam.sketchseed.ui.components.SectionHeader
import com.shivam.sketchseed.update.UpdateChecker

private const val TAG = "SettingsScreen"

private const val ZIP_MIME = "application/zip"

/** Some file pickers hide zips behind a generic type, so offer both. */
private const val ANY_MIME = "*/*"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val consentRequest by viewModel.consentRequest.collectAsStateWithLifecycle()
    val updateState by viewModel.update.state.collectAsStateWithLifecycle()
    val driveMessage by viewModel.driveMessage.collectAsStateWithLifecycle()
    val hasAiKey by viewModel.hasAiKey.collectAsStateWithLifecycle()
    val calendars by viewModel.calendars.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var page by rememberSaveable { mutableStateOf(SettingsPage.HOME) }
    val goBack = { if (page == SettingsPage.HOME) onBack() else page = SettingsPage.HOME }
    BackHandler(enabled = page != SettingsPage.HOME) { page = SettingsPage.HOME }
    var confirmingReset by remember { mutableStateOf(false) }

    // This is the moment the screen is in front of someone, and UpdateFlow decides
    // whether enough time has passed to ask.
    LifecycleResumeEffect(viewModel) {
        // The install permission may have been granted while we were away.
        viewModel.update.refreshInstallPermission()
        viewModel.update.checkOnOpen()
        viewModel.refreshCalendars()
        onPauseOrDispose { }
    }
    var confirmingRestore by remember { mutableStateOf(false) }

    // Google hands back a PendingIntent when the user has to approve Drive
    // access; the result carries the token, so it goes straight back to the VM.
    val consentLauncher = rememberLauncherForActivityResult(StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.onConsentResult(result.data)
        } else {
            viewModel.onConsentDismissed()
        }
    }

    // Storage Access Framework: no permissions, and the user picks the location,
    // so an exported backup can land anywhere including a different cloud.
    val defaultExportName = stringResource(R.string.settings_file_default_name)
    val exportLauncher = rememberLauncherForActivityResult(CreateDocument(ZIP_MIME)) { uri ->
        uri?.let(viewModel::exportToFile)
    }
    var pendingImport by remember { mutableStateOf<android.net.Uri?>(null) }
    val importLauncher = rememberLauncherForActivityResult(OpenDocument()) { uri ->
        // Confirm before overwriting, same as the Drive restore.
        pendingImport = uri
    }

    LaunchedEffect(consentRequest) {
        consentRequest?.let { pending ->
            consentLauncher.launch(IntentSenderRequest.Builder(pending).build())
        }
    }

    driveMessage?.let { message ->
        val text = driveMessageText(message)
        LaunchedEffect(message) {
            snackbarHostState.showSnackbar(text)
            viewModel.consumeDriveMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(page.title)) },
                navigationIcon = {
                    IconButton(onClick = goBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(key(page) { rememberScrollState() })
                .padding(horizontal = 20.dp),
        ) {
            Spacer(Modifier.height(8.dp))

            when (page) {
                SettingsPage.HOME -> SettingsHome(
                    state = state,
                    calendar = calendarStatus(calendars, state.settings.calendarId),
                    hasAiKey = hasAiKey,
                    onOpen = { page = it },
                    onReset = { confirmingReset = true },
                    update = {
                        UpdateRow(
                            state = updateState,
                            onCheck = viewModel.update::checkNow,
                            onDownload = viewModel.update::download,
                            onInstall = viewModel.update::install,
                            onOpenPermissionSettings = {
                                openIntent(context, viewModel.update.installPermissionIntent)
                            },
                            onOpenReleaseNotes = { openUrl(context, UpdateChecker.RELEASES_PAGE_URL) },
                        )
                    },
                )

                SettingsPage.CALENDAR -> CalendarSection(
                    calendars = calendars,
                    chosen = state.settings.calendarId,
                    onAnswered = viewModel::refreshCalendars,
                    onChoose = viewModel::setCalendar,
                    calendarReminds = state.settings.calendarReminds,
                    onCalendarReminds = viewModel::setCalendarReminds,
                )

                SettingsPage.AI ->
                    AiSection(hasKey = hasAiKey, onSave = viewModel::saveAiKey, onRemove = viewModel::removeAiKey)

                SettingsPage.DRIVE -> DriveSection(
                    state = state,
                    onAuto = viewModel::setAutoDriveBackup,
                    onBackUp = viewModel::backUpToDrive,
                    onRestore = { confirmingRestore = true },
                    onDisconnect = viewModel::disconnectDrive,
                )

                SettingsPage.FILE -> FileSection(
                    busy = state.driveBusy,
                    onExport = { exportLauncher.launch(defaultExportName) },
                    onImport = { importLauncher.launch(arrayOf(ZIP_MIME, ANY_MIME)) },
                )
            }

            Spacer(Modifier.height(40.dp))
        }
    }

    pendingImport?.let { uri ->
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text(stringResource(R.string.settings_file_import_confirm_title)) },
            text = { Text(stringResource(R.string.settings_file_import_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingImport = null
                        viewModel.importFromFile(uri)
                    },
                ) {
                    Text(
                        text = stringResource(R.string.settings_drive_restore_action),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingImport = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (confirmingRestore) {
        AlertDialog(
            onDismissRequest = { confirmingRestore = false },
            title = { Text(stringResource(R.string.settings_drive_restore_confirm_title)) },
            text = { Text(stringResource(R.string.settings_drive_restore_confirm_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingRestore = false
                        viewModel.restoreFromDrive()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.settings_drive_restore_action),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingRestore = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }

    if (confirmingReset) {
        AlertDialog(
            onDismissRequest = { confirmingReset = false },
            title = { Text(stringResource(R.string.settings_reset_confirm_title)) },
            text = {
                Text(
                    pluralStringResource(
                        R.plurals.settings_reset_confirm_body,
                        state.completedCount,
                        state.completedCount,
                    ),
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmingReset = false
                        viewModel.resetJourney()
                    },
                ) {
                    Text(
                        text = stringResource(R.string.settings_reset_confirm_action),
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmingReset = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

/** Settings, and the pages its rows lead to. */
private enum class SettingsPage(@StringRes val title: Int) {
    HOME(R.string.settings_title),
    CALENDAR(R.string.settings_calendar_header),
    AI(R.string.settings_ai_header),
    DRIVE(R.string.settings_drive_header),
    FILE(R.string.settings_file_header),
}

@Composable
private fun SettingsHome(
    state: SettingsUiState,
    calendar: String,
    hasAiKey: Boolean,
    onOpen: (SettingsPage) -> Unit,
    onReset: () -> Unit,
    update: @Composable () -> Unit,
) {
    SectionHeader(stringResource(R.string.settings_sessions_header))
    SettingsCard {
        SettingsRow(Icons.Outlined.CalendarMonth, stringResource(SettingsPage.CALENDAR.title), calendar) {
            onOpen(SettingsPage.CALENDAR)
        }
        RowDivider()
        SettingsRow(
            icon = Icons.Outlined.AutoAwesome,
            title = stringResource(SettingsPage.AI.title),
            summary = stringResource(if (hasAiKey) R.string.settings_ai_on else R.string.settings_ai_off),
        ) { onOpen(SettingsPage.AI) }
    }

    SectionHeader(stringResource(R.string.settings_danger_header))
    SettingsCard {
        SettingsRow(
            icon = Icons.Outlined.CloudUpload,
            title = stringResource(SettingsPage.DRIVE.title),
            summary = driveStatus(state.settings.lastDriveBackupEpochSecond),
        ) { onOpen(SettingsPage.DRIVE) }
        RowDivider()
        SettingsRow(
            icon = Icons.Outlined.FolderZip,
            title = stringResource(SettingsPage.FILE.title),
            summary = stringResource(R.string.settings_file_summary),
        ) { onOpen(SettingsPage.FILE) }
        RowDivider()
        ListItem(
            colors = onCard(),
            headlineContent = {
                Text(stringResource(R.string.settings_reset_title), color = MaterialTheme.colorScheme.error)
            },
            supportingContent = { Text(stringResource(R.string.settings_reset_summary)) },
            leadingContent = {
                Icon(Icons.Outlined.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error)
            },
            modifier = Modifier.clickable(enabled = !state.busy, role = Role.Button, onClick = onReset),
        )
    }

    SectionHeader(stringResource(R.string.settings_about_header))
    SettingsCard { update() }
    Text(
        text = stringResource(R.string.settings_about_version, BuildConfig.VERSION_NAME),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** A copy the user can see and keep, next to the hidden one in Drive. */
@Composable
private fun FileSection(busy: Boolean, onExport: () -> Unit, onImport: () -> Unit) {
    SettingsNote(stringResource(R.string.settings_file_explainer))
    OutlinedButton(onClick = onExport, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.settings_file_export))
    }
    Spacer(Modifier.height(8.dp))
    OutlinedButton(onClick = onImport, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
        Text(stringResource(R.string.settings_file_import))
    }
}

/** Opens the releases page in whatever the user browses with. */
private fun openUrl(context: Context, url: String) {
    openIntent(context, Intent(Intent.ACTION_VIEW, url.toUri()))
}

private fun openIntent(context: Context, intent: Intent) {
    try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        Log.w(TAG, "Nothing on this device could handle ${intent.action}", e)
    }
}
