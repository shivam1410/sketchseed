package com.shivam.sketchseed.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.shivam.sketchseed.references.ReferencePhoto

/**
 * Something to look at when the object is not to hand.
 *
 * Nothing is fetched until asked for, and the photos can be put away again: drawing
 * from memory after a good look is an exercise of its own.
 */
@Composable
fun ReferencesSection(
    subject: String,
    state: ReferenceState?,
    onLoad: () -> Unit,
    onSearchWeb: () -> Unit,
    onOpenPage: (String) -> Unit,
) {
    var hidden by rememberSaveable(subject) { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when {
            state == null -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                listOf(
                    R.string.references_show to onLoad,
                    R.string.references_web to onSearchWeb,
                ).forEach { (label, onClick) ->
                    OutlinedButton(
                        onClick = onClick,
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(label), textAlign = TextAlign.Center)
                    }
                }
            }

            state.loading -> CircularProgressIndicator(Modifier.padding(16.dp).size(28.dp))

            state.photos.isNullOrEmpty() -> {
                Text(
                    text = stringResource(
                        if (state.photos == null) R.string.references_failed else R.string.references_none,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                if (state.photos == null) {
                    TextButton(onClick = onLoad) { Text(stringResource(R.string.references_retry)) }
                }
            }

            hidden -> OutlinedButton(
                onClick = { hidden = false },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.references_unhide))
            }

            else -> {
                PhotoPager(subject, state.photos, onOpenPage)
                TextButton(onClick = { hidden = true }) {
                    Text(stringResource(R.string.references_hide))
                }
            }
        }

        if (state != null && !state.loading) {
            TextButton(onClick = onSearchWeb) { Text(stringResource(R.string.references_web)) }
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
                    .aspectRatio(4f / 3f)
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
