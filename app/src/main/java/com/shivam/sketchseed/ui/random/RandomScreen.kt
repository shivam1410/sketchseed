package com.shivam.sketchseed.ui.random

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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shivam.sketchseed.R
import com.shivam.sketchseed.ui.capture.rememberSketchCaptureSheet
import com.shivam.sketchseed.ui.components.AddSubjects
import com.shivam.sketchseed.ui.components.RemovableChips
import com.shivam.sketchseed.ui.components.SectionHeader
import com.shivam.sketchseed.ui.search.ReferenceSearch
import com.shivam.sketchseed.ui.today.PhotoButton
import com.shivam.sketchseed.ui.today.ReferencesSection
import com.shivam.sketchseed.ui.today.ShuffleButton
import kotlinx.coroutines.launch

/** Something to draw with no session behind it. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RandomScreen(
    onBack: () -> Unit,
    onSaved: (Int) -> Unit,
    viewModel: RandomViewModel = viewModel(factory = RandomViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val references by viewModel.references.state.collectAsStateWithLifecycle()
    val mine by viewModel.mine.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    state.savedDay?.let { day -> LaunchedEffect(day) { onSaved(day) } }
    state.error?.let { messageId ->
        val message = stringResource(messageId)
        LaunchedEffect(messageId) {
            snackbar.showSnackbar(message)
            viewModel.dismissError()
        }
    }

    val captureFailed = stringResource(R.string.capture_failed)
    val noBrowser = stringResource(R.string.no_browser_found)
    val addPhoto = rememberSketchCaptureSheet(
        onCaptured = viewModel::onSketchCaptured,
        onFailed = { scope.launch { snackbar.showSnackbar(captureFailed) } },
    )

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.random_title)) },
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(32.dp))
            val prompt = state.prompt
            if (prompt == null) {
                CircularProgressIndicator()
                return@Column
            }

            Text(
                text = prompt.text,
                style = MaterialTheme.typography.displaySmall,
                textAlign = TextAlign.Center,
            )
            ShuffleButton(state.skipsLeft, viewModel::another, label = R.string.random_another)
            Spacer(Modifier.height(16.dp))
            ReferencesSection(
                prompt = prompt,
                state = references,
                onLoad = viewModel.references::load,
                onRefetch = viewModel.references::refetch,
                onOpenPage = { url ->
                    if (!ReferenceSearch.open(context, url.toUri())) {
                        scope.launch { snackbar.showSnackbar(noBrowser) }
                    }
                },
            )
            Spacer(Modifier.height(20.dp))
            PhotoButton(state.savingPhoto, R.string.random_photo, addPhoto)
            Text(
                text = stringResource(R.string.random_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp),
            )

            Spacer(Modifier.height(40.dp))
            Column(Modifier.fillMaxWidth()) {
                SectionHeader(stringResource(R.string.subjects_header))
                Text(
                    text = stringResource(R.string.subjects_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                RemovableChips(mine, viewModel::removeSubject)
                AddSubjects(viewModel::addSubjects)
            }
            Spacer(Modifier.height(40.dp))
        }
    }
}
