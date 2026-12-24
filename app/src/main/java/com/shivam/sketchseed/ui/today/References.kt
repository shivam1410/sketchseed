package com.shivam.sketchseed.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
 * [onHome] they are fetched on sight and take the room that is left, so that the page
 * need not scroll. Elsewhere they are fetched once asked for.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReferencesSection(
    prompt: Prompt,
    state: ReferenceState?,
    onLoad: (String) -> Unit,
    onRefetch: () -> Unit,
    onOpenPage: (String) -> Unit,
    modifier: Modifier = Modifier,
    onHome: Boolean = false,
) {
    // "Something with a lid" finds nothing worth seeing. What it turned out to be does.
    var found by rememberSaveable(prompt.text) { mutableStateOf<String?>(null) }
    val subject = if (prompt.examples.isEmpty()) prompt.searchTerm else found
    val photos = state?.takeIf { it.subject == subject }

    LaunchedEffect(subject) {
        if (onHome && subject != null && photos == null) onLoad(subject)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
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

        Box(
            modifier = (if (onHome) Modifier.weight(1f).leftoverRoom() else Modifier).fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Photos(subject, photos, onHome, onOpenPage)
        }
        Spacer(Modifier.height(8.dp))

        val query = stringResource(R.string.search_query_suffix, subject)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                if (photos == null) {
                    R.string.references_show to { onLoad(subject) }
                } else {
                    R.string.references_refetch to onRefetch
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

/** The room a photo needs to be worth looking at. With less than this left, the page scrolls. */
private val MIN_ROOM = 180.dp

/** Fills the height it is given. Asked how much it wants, it says [MIN_ROOM] without measuring a pager, which cannot be asked. */
private fun Modifier.leftoverRoom() = layout { measurable, constraints ->
    if (constraints.hasFixedHeight) {
        val content = measurable.measure(constraints)
        layout(content.width, content.height) { content.place(0, 0) }
    } else {
        layout(constraints.minWidth, MIN_ROOM.roundToPx()) {}
    }
}

@Composable
private fun Photos(
    subject: String,
    state: ReferenceState?,
    onHome: Boolean,
    onOpenPage: (String) -> Unit,
) {
    when {
        state == null -> Unit

        // As tall as the photo to come, so the buttons below do not move under a finger.
        state.loading -> Box(
            modifier = if (onHome) Modifier else Modifier.fillMaxWidth().aspectRatio(PHOTO_SHAPE),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(Modifier.size(28.dp))
        }

        state.photos.isNullOrEmpty() -> Text(
            text = stringResource(
                if (state.photos == null) R.string.references_failed else R.string.references_none,
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )

        else -> PhotoPager(subject, state.photos, onHome, onOpenPage)
    }
}

@Composable
private fun PhotoPager(
    subject: String,
    photos: List<ReferencePhoto>,
    onHome: Boolean,
    onOpenPage: (String) -> Unit,
) {
    val pager = rememberPagerState { photos.size }
    var opened by rememberSaveable { mutableStateOf<Int?>(null) }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        HorizontalPager(
            state = pager,
            pageSpacing = 12.dp,
            modifier = if (onHome) Modifier.weight(1f) else Modifier,
        ) { page ->
            val photo = photos[page]
            Column {
                AsyncImage(
                    model = photo.imageUrl,
                    contentDescription = stringResource(R.string.references_photo, page + 1, photos.size, subject),
                    contentScale = ContentScale.Fit,
                    modifier = (if (onHome) Modifier.weight(1f) else Modifier.aspectRatio(PHOTO_SHAPE))
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .clickable(onClickLabel = stringResource(R.string.references_open)) { opened = page },
                )
                // One line whatever its length, so every page is as tall. Full screen has all of it.
                Text(
                    text = photo.credit(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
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

    opened?.let { PhotoViewer(subject, photos, start = it, onOpenPage, onClose = { opened = null }) }
}
