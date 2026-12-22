package com.shivam.sketchseed.ui.tutorials

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.shivam.sketchseed.R
import com.shivam.sketchseed.tutorials.Tutorial
import com.shivam.sketchseed.ui.components.SectionHeader
import com.shivam.sketchseed.ui.search.ReferenceSearch
import kotlinx.coroutines.launch

/** Saved videos and playlists, then a few to start with. Tapping one opens YouTube. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TutorialsScreen(
    onBack: () -> Unit,
    viewModel: TutorialsViewModel = viewModel(factory = TutorialsViewModel.Factory),
) {
    val tutorials by viewModel.tutorials.collectAsStateWithLifecycle()
    val starters by viewModel.starters.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var adding by rememberSaveable { mutableStateOf(false) }

    val cannotOpen = stringResource(R.string.tutorial_cannot_open)
    val removed = stringResource(R.string.tutorial_removed)
    val undo = stringResource(R.string.undo)

    fun open(tutorial: Tutorial) {
        if (!ReferenceSearch.open(context, tutorial.url.toUri())) {
            scope.launch { snackbar.showSnackbar(cannotOpen) }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tutorials_title)) },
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
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                // Named here because the button hides its text from TalkBack.
                icon = {
                    Icon(
                        Icons.Outlined.Add,
                        contentDescription = stringResource(R.string.tutorial_add),
                    )
                },
                text = { Text(stringResource(R.string.tutorial_add)) },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            // Room for the last row to scroll clear of the button.
            contentPadding = PaddingValues(bottom = 96.dp),
        ) {
            if (tutorials?.isEmpty() == true) {
                item {
                    Text(
                        text = stringResource(R.string.tutorials_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            items(tutorials.orEmpty(), key = { it.id }) { tutorial ->
                TutorialRow(
                    tutorial = tutorial,
                    onOpen = { open(tutorial) },
                    onRemove = {
                        viewModel.remove(tutorial)
                        scope.launch {
                            val result = snackbar.showSnackbar(
                                message = removed,
                                actionLabel = undo,
                                duration = SnackbarDuration.Short,
                            )
                            if (result == SnackbarResult.ActionPerformed) viewModel.undoRemove(tutorial)
                        }
                    },
                )
            }

            // Only what is not already saved above, so nothing is listed twice.
            val suggestions = starters.filter { it.id !in tutorials.orEmpty().map(Tutorial::id) }
            if (suggestions.isNotEmpty()) {
                item {
                    SectionHeader(
                        stringResource(R.string.tutorials_starters),
                        Modifier.padding(start = 16.dp, top = 24.dp),
                    )
                }
            }
            items(suggestions, key = { "starter-${it.id}" }) { tutorial ->
                TutorialRow(tutorial = tutorial, onOpen = { open(tutorial) })
            }
        }
    }

    if (adding) {
        AddLinkDialog(
            onAdd = { text ->
                adding = false
                context.startActivity(ShareActivity.intentFor(context, text))
            },
            onDismiss = { adding = false },
        )
    }
}

@Composable
private fun AddLinkDialog(onAdd: (String) -> Unit, onDismiss: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tutorial_add)) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(stringResource(R.string.tutorial_link_label)) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { onAdd(text) }, enabled = text.isNotBlank()) {
                Text(stringResource(R.string.extras_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
