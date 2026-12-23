package com.shivam.sketchseed.ui.today

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.shivam.sketchseed.R
import com.shivam.sketchseed.domain.model.DayRecord
import com.shivam.sketchseed.ui.capture.rememberSketchCaptureSheet
import com.shivam.sketchseed.ui.components.ThenAndNow
import com.shivam.sketchseed.ui.extras.ExtraComposer
import com.shivam.sketchseed.ui.extras.ExtraSketchesSection
import com.shivam.sketchseed.ui.round.ChooseRoundBlock
import com.shivam.sketchseed.ui.round.PlanBlock
import com.shivam.sketchseed.ui.search.ReferenceSearch
import java.io.File
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TodayScreen(
    onOpenJourney: () -> Unit,
    onOpenTutorials: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDay: (Int) -> Unit,
    onOpenRandom: () -> Unit,
    resolvePhoto: (String) -> File?,
    viewModel: TodayViewModel = viewModel(factory = TodayViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val planner by viewModel.planner.state.collectAsStateWithLifecycle()
    val references by viewModel.references.state.collectAsStateWithLifecycle()
    val pageScroll = rememberScrollState()
    val planScroll = key(planner.draft != null) { rememberScrollState() }
    val forms = rememberSaveableStateHolder()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    // An app left open overnight must roll over to the new day.
    LifecycleResumeEffect(viewModel) {
        viewModel.refreshDate()
        onPauseOrDispose { }
    }

    state.errorMessage?.let { messageId ->
        val message = stringResource(messageId)
        LaunchedEffect(messageId) {
            snackbarHostState.showSnackbar(message)
            viewModel.dismissError()
        }
    }

    // The plan is a page of its own, with a way back in place of the shortcuts.
    val planning = planner.draft != null
    var stopping by remember { mutableStateOf(false) }
    val noBrowserMessage = stringResource(R.string.no_browser_found)
    val captureFailedMessage = stringResource(R.string.capture_failed)
    val captureFailed: () -> Unit = {
        scope.launch { snackbarHostState.showSnackbar(captureFailedMessage) }
    }
    val addPhoto = rememberSketchCaptureSheet(
        onCaptured = viewModel::onSketchCaptured,
        onFailed = captureFailed,
    )

    val openLink: (String) -> Unit = { url ->
        if (!ReferenceSearch.open(context, url.toUri())) {
            scope.launch { snackbarHostState.showSnackbar(noBrowserMessage) }
        }
    }

    val extraDraft by viewModel.extras.draft.collectAsStateWithLifecycle()
    val savingExtra by viewModel.extras.savingPhotoOf.collectAsStateWithLifecycle()
    val addExtraPhoto = rememberSketchCaptureSheet(
        onCaptured = viewModel.extras::onPhotoCaptured,
        onFailed = captureFailed,
    )

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(if (planning) R.string.plan_title else R.string.app_name),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        // Five shortcuts leave little room for it on a narrow phone.
                        autoSize = TextAutoSize.StepBased(minFontSize = 14.sp, maxFontSize = 22.sp),
                    )
                },
                navigationIcon = {
                    if (planning) {
                        IconButton(onClick = viewModel.planner::discard) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                            )
                        }
                    }
                },
                actions = {
                    if (planning) return@TopAppBar
                    if (state.mode is TodayMode.Running) {
                        IconButton(onClick = viewModel::editPlan) {
                            Icon(
                                Icons.Outlined.Edit,
                                contentDescription = stringResource(R.string.plan_open),
                            )
                        }
                    }
                    IconButton(onClick = onOpenRandom) {
                        Icon(
                            Icons.Outlined.Casino,
                            contentDescription = stringResource(R.string.random_title),
                        )
                    }
                    IconButton(onClick = onOpenJourney) {
                        Icon(
                            Icons.Outlined.GridView,
                            contentDescription = stringResource(R.string.journey_title),
                        )
                    }
                    IconButton(onClick = onOpenTutorials) {
                        Icon(
                            Icons.Outlined.VideoLibrary,
                            contentDescription = stringResource(R.string.tutorials_title),
                        )
                    }
                    IconButton(onClick = onOpenSettings) {
                        Icon(
                            Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.settings_open),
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
                // A plan opens at its top, and closing it finds the page where it was left.
                .verticalScroll(if (planner.draft != null) planScroll else pageScroll)
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val draft = planner.draft
            if (draft != null) {
                PlanBlock(draft, planner, viewModel.planner, onEndSession = { stopping = true })
                return@Column
            }

            when (val mode = state.mode) {
                TodayMode.Loading -> LoadingBlock()

                // Kept, so coming back from a plan finds the form as it was left.
                is TodayMode.Choose -> forms.SaveableStateProvider("choose") {
                    ChooseRoundBlock(
                        mode = mode,
                        planner = planner,
                        initialReminders = state.reminderTimes,
                        resolvePhoto = resolvePhoto,
                        onOpenSketch = onOpenDay,
                        onPlan = viewModel.planner::plan,
                        onStopPlanning = viewModel.planner::stopAsking,
                        onOpenSettings = onOpenSettings,
                    )
                }

                is TodayMode.Draw -> DrawBlock(
                    mode = mode,
                    savingPhoto = state.savingPhoto,
                    references = {
                        ReferencesSection(
                            prompt = mode.daily.prompt,
                            state = references,
                            onLoad = viewModel.references::load,
                            onOpenPage = openLink,
                        )
                    },
                    onShuffle = viewModel::shuffle,
                    onMarkDone = viewModel::markDone,
                    onAddPhoto = addPhoto,
                    onSeeHow = { openLink(ReferenceSearch.googleImages(it).toString()) },
                )

                is TodayMode.Rest -> RestBlock(
                    finished = mode.finished,
                    earlierPhoto = mode.earlier?.photoFileName?.let(resolvePhoto),
                    savingPhoto = state.savingPhoto,
                    photo = mode.finished.photoFileName?.let(resolvePhoto),
                    onAddPhoto = addPhoto,
                    onOpenDay = { onOpenDay(mode.finished.day) },
                    extras = {
                        ExtraSketchesSection(
                            extras = mode.finished.extras,
                            resolvePhoto = resolvePhoto,
                            onAdd = viewModel.extras::start,
                            savingPhotoOf = savingExtra,
                            onPhoto = viewModel.extras::replacePhoto,
                            onPhotoFailed = captureFailed,
                            onRemovePhoto = viewModel.extras::removePhoto,
                            onRemove = viewModel.extras::remove,
                        )
                    },
                )
            }

            Spacer(Modifier.height(40.dp))
        }
    }

    extraDraft?.let { open ->
        ExtraComposer(
            draft = open,
            photo = open.photoFileName?.let(resolvePhoto),
            onTitleChange = viewModel.extras::setTitle,
            onAddPhoto = addExtraPhoto,
            onSave = viewModel.extras::save,
            onCancel = viewModel.extras::cancel,
        )
    }

    if (stopping) {
        AlertDialog(
            onDismissRequest = { stopping = false },
            title = { Text(stringResource(R.string.round_stop_title)) },
            text = { Text(stringResource(R.string.round_stop_body)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        stopping = false
                        viewModel.stopRound()
                    },
                ) { Text(stringResource(R.string.round_stop_action)) }
            },
            dismissButton = {
                TextButton(onClick = { stopping = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

}

@Composable
private fun LoadingBlock() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(320.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator()
    }
}

@Composable
private fun RestBlock(
    finished: DayRecord,
    earlierPhoto: File?,
    savingPhoto: Boolean,
    photo: File?,
    onAddPhoto: () -> Unit,
    onOpenDay: () -> Unit,
    extras: @Composable () -> Unit,
) {
    Spacer(Modifier.height(48.dp))

    Icon(
        Icons.Filled.Check,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(44.dp),
    )

    Spacer(Modifier.height(16.dp))

    Text(
        text = stringResource(R.string.done_today_title),
        style = MaterialTheme.typography.headlineMedium,
        textAlign = TextAlign.Center,
    )

    Spacer(Modifier.height(8.dp))

    Text(
        text = finished.promptText,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )

    Spacer(Modifier.height(20.dp))

    if (photo != null && earlierPhoto != null) {
        ThenAndNow(then = earlierPhoto, now = photo)
        Spacer(Modifier.height(16.dp))
    } else if (photo != null) {
        AsyncImage(
            model = photo,
            contentDescription = finished.promptText,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onOpenDay),
        )
        Spacer(Modifier.height(16.dp))
    }

    Text(
        text = stringResource(R.string.done_today_body),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
    Spacer(Modifier.height(24.dp))

    PhotoButton(
        savingPhoto = savingPhoto,
        labelId = if (photo == null) R.string.add_sketch_photo else R.string.retake_sketch_photo,
        onClick = onAddPhoto,
    )

    Spacer(Modifier.height(28.dp))

    // Somewhere for spare appetite to go on a day that took two minutes.
    extras()
}
