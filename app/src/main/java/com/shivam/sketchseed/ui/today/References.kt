package com.shivam.sketchseed.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.shivam.sketchseed.R
import com.shivam.sketchseed.domain.model.Prompt
import com.shivam.sketchseed.references.ReferencePhoto
import com.shivam.sketchseed.ui.search.ReferenceSearch

private const val PHOTO_SHAPE = 4f / 3f

/**
 * Something to look at when the object is not to hand.
 *
 * Fetched on sight when [openByDefault], and otherwise once asked for. The photos can be
 * put away again: drawing from memory after a good look is an exercise of its own.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReferencesSection(
    prompt: Prompt,
    state: ReferenceState?,
    onLoad: (String) -> Unit,
    onRefetch: () -> Unit,
    onOpenPage: (String) -> Unit,
    openByDefault: Boolean = false,
) {
    // "Something with a lid" finds nothing worth seeing. What it turned out to be does.
    var found by rememberSaveable(prompt.text) { mutableStateOf<String?>(null) }
    val subject = if (prompt.examples.isEmpty()) prompt.searchTerm else found
    val photos = state?.takeIf { it.subject == subject }
    var hidden by rememberSaveable(subject) { mutableStateOf(false) }

    LaunchedEffect(subject) {
        if (openByDefault && subject != null && photos == null) onLoad(subject)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (prompt.examples.isNotEmpty()) {
            Text(
                text = stringResource(R.string.references_examples),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                prompt.examples.forEach { example ->
                    FilterChip(
                        selected = found == example,
                        onClick = { found = example },
                        label = { Text(example) },
                    )
                }
            }
        }
        if (subject == null) return@Column

        Photos(subject, photos.takeUnless { hidden }, onHide = { hidden = true }, onOpenPage)

        val query = stringResource(R.string.search_query_suffix, subject)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                when {
                    photos == null -> R.string.references_show to { onLoad(subject) }
                    hidden -> R.string.references_show to { hidden = false }
                    else -> R.string.references_refetch to onRefetch
                },
                R.string.search_pinterest to { onOpenPage(ReferenceSearch.pinterest(query).toString()) },
                R.string.search_google to { onOpenPage(ReferenceSearch.googleImages(query).toString()) },
            ).forEach { (label, onClick) ->
                OutlinedButton(
                    onClick = onClick,
                    contentPadding = PaddingValues(horizontal = 4.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(stringResource(label), textAlign = TextAlign.Center, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.Photos(
    subject: String,
    state: ReferenceState?,
    onHide: () -> Unit,
    onOpenPage: (String) -> Unit,
) {
    when {
        state == null -> Unit

        // As tall as the photo to come, so the buttons below do not move under a finger.
        state.loading -> Box(Modifier.fillMaxWidth().aspectRatio(PHOTO_SHAPE), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(Modifier.size(28.dp))
        }

        state.photos.isNullOrEmpty() -> Text(
            text = stringResource(
                if (state.photos == null) R.string.references_failed else R.string.references_none,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(bottom = 8.dp),
        )

        else -> {
            PhotoPager(subject, state.photos, onOpenPage)
            TextButton(onClick = onHide) {
                Text(stringResource(R.string.references_hide))
            }
        }
    }
}

@Composable
private fun PhotoPager(
    subject: String,
    photos: List<ReferencePhoto>,
    onOpenPage: (String) -> Unit,
) {
    val pager = rememberPagerState { photos.size }

    HorizontalPager(state = pager, pageSpacing = 12.dp) { page ->
        val photo = photos[page]
        Column {
            AsyncImage(
                model = photo.imageUrl,
                contentDescription = stringResource(R.string.references_photo, page + 1, photos.size, subject),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(PHOTO_SHAPE)
                    .clip(RoundedCornerShape(18.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
            // The credit is a condition of the licence, not decoration.
            Text(
                text = stringResource(
                    R.string.references_credit,
                    photo.title,
                    photo.creator,
                    photo.license,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = photo.pageUrl != null) { photo.pageUrl?.let(onOpenPage) }
                    .padding(vertical = 8.dp),
            )
        }
    }

    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(photos.size) { index ->
            Box(
                Modifier
                    .size(7.dp)
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (index == pager.currentPage) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        },
                    ),
            )
        }
    }
}
