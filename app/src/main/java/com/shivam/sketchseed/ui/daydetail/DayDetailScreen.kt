package com.shivam.sketchseed.ui.daydetail

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.ImageNotSupported
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.shivam.sketchseed.R
import com.shivam.sketchseed.domain.model.DayRecord
import com.shivam.sketchseed.ui.capture.rememberSketchCaptureSheet
import com.shivam.sketchseed.ui.components.DifficultyChip
import com.shivam.sketchseed.ui.components.ThenAndNow
import com.shivam.sketchseed.ui.extras.ExtraComposer
import com.shivam.sketchseed.ui.extras.ExtraSketchesSection
import com.shivam.sketchseed.ui.extras.PHOTO_DATE
import com.shivam.sketchseed.ui.round.sessionTitle
import java.io.File
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlinx.coroutines.launch

private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayDetailScreen(
    onBack: () -> Unit,
    resolvePhoto: (String) -> File?,
    viewModel: DayDetailViewModel = viewModel(factory = DayDetailViewModel.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val captureFailedMessage = stringResource(R.string.capture_failed)

    val addPhoto = rememberSketchCaptureSheet(
        onCaptured = viewModel::onSketchCaptured,
        onFailed = { scope.launch { snackbarHostState.showSnackbar(captureFailedMessage) } },
    )

    val draft by viewModel.extras.draft.collectAsStateWithLifecycle()
    val addExtraPhoto = rememberSketchCaptureSheet(
        onCaptured = viewModel.extras::onPhotoCaptured,
        onFailed = { scope.launch { snackbarHostState.showSnackbar(captureFailedMessage) } },
    )

    state.errorMessage?.let { messageId ->
        val message = stringResource(messageId)
        LaunchedEffect(messageId) {
            snackbarHostState.showSnackbar(message)
            viewModel.dismissError()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    state.pages.getOrNull(state.index)?.let {
                        Text(stringResource(R.string.day_detail_title, it.number))
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back),
                        )
                    }
                },
            )
        },
    ) { padding ->
        // The pager needs to know where to start, so it waits for the sketches.
        if (state.pages.isNotEmpty()) {
            val pager = rememberPagerState(initialPage = state.index) { state.pages.size }

            LaunchedEffect(pager.currentPage) {
                state.pages.getOrNull(pager.currentPage)?.let { viewModel.show(it.record.day) }
            }

            HorizontalPager(
                state = pager,
                // The neighbours are ready before the finger moves.
                beyondViewportPageCount = 1,
                // The spinner belongs to this sketch, so stay on it until the photo is saved.
                userScrollEnabled = !state.savingPhoto,
                key = { state.pages[it].record.day },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
            ) { index ->
                val page = state.pages[index]
                // Mid-swipe the page touched may not be the settled one, so say which it is.
                fun onThisPage(action: () -> Unit): () -> Unit = {
                    viewModel.show(page.record.day)
                    action()
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    CompletedDay(
                        record = page.record,
                        session = sessionTitle(page.round),
                        photo = page.record.photoFileName?.let(resolvePhoto),
                        earlierPhoto = page.earlier?.photoFileName?.let(resolvePhoto),
                        savingPhoto = state.savingPhoto,
                        onAddPhoto = onThisPage(addPhoto),
                        onRemovePhoto = onThisPage(viewModel::removePhoto),
                    )

                    if (page.canAddExtra || page.record.extras.isNotEmpty()) {
                        Spacer(Modifier.height(32.dp))

                        ExtraSketchesSection(
                            extras = page.record.extras,
                            resolvePhoto = resolvePhoto,
                            onAdd = if (page.canAddExtra) onThisPage(viewModel.extras::start) else null,
                            onRemove = { id ->
                                viewModel.show(page.record.day)
                                page.record.extras.firstOrNull { it.id == id }
                                    ?.let(viewModel.extras::remove)
                            },
                            isToday = page.isToday,
                        )
                    }

                    Spacer(Modifier.height(40.dp))
                }
            }
        }
    }

    draft?.let { open ->
        ExtraComposer(
            draft = open,
            photo = open.photoFileName?.let(resolvePhoto),
            onTitleChange = viewModel.extras::setTitle,
            onAddPhoto = addExtraPhoto,
            onSave = viewModel.extras::save,
            onCancel = viewModel.extras::cancel,
        )
    }
}

@Composable
private fun CompletedDay(
    record: DayRecord,
    session: String,
    photo: File?,
    earlierPhoto: File?,
    savingPhoto: Boolean,
    onAddPhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
) {
    Spacer(Modifier.height(16.dp))

    Text(
        text = record.promptText,
        style = MaterialTheme.typography.displaySmall,
        textAlign = TextAlign.Center,
    )

    Spacer(Modifier.height(12.dp))
    DifficultyChip(record.difficulty)
    Spacer(Modifier.height(8.dp))

    Text(
        text = session,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
    Text(
        text = stringResource(
            R.string.day_detail_completed_on,
            record.completedOn.format(DATE_FORMAT),
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )

    record.photoTakenAt?.let {
        Text(
            text = stringResource(R.string.photo_taken, it.format(PHOTO_DATE)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    record.twist?.let {
        Spacer(Modifier.height(8.dp))
        Text(
            text = it,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
        )
    }

    Spacer(Modifier.height(24.dp))

    if (photo != null && earlierPhoto != null) {
        ThenAndNow(then = earlierPhoto, now = photo)
        Spacer(Modifier.height(16.dp))
    }

    if (photo != null) {
        AsyncImage(
            model = photo,
            contentDescription = record.promptText,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp)),
        )
    } else {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    Icons.Outlined.ImageNotSupported,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(28.dp),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.day_detail_no_photo),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    Spacer(Modifier.height(24.dp))

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FilledTonalButton(
            onClick = onAddPhoto,
            enabled = !savingPhoto,
            modifier = Modifier.weight(1f),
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
            Text(
                stringResource(
                    if (photo == null) R.string.add_sketch_photo else R.string.retake_sketch_photo,
                ),
            )
        }

        if (photo != null) {
            TextButton(onClick = onRemovePhoto) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.delete_photo))
            }
        }
    }
}
