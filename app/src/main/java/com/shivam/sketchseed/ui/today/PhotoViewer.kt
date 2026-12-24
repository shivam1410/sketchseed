package com.shivam.sketchseed.ui.today

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.shivam.sketchseed.R
import com.shivam.sketchseed.references.ReferencePhoto

/** Keeps what is written over a photo legible, however bright the photo. */
private val SCRIM = Color.Black.copy(alpha = 0.5f)

/** The photos with the whole screen to themselves, opening at [start]. */
@Composable
fun PhotoViewer(
    subject: String,
    photos: List<ReferencePhoto>,
    start: Int,
    onOpenPage: (String) -> Unit,
    onClose: () -> Unit,
) {
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val pager = rememberPagerState(initialPage = start) { photos.size }
        var zoomed by remember { mutableStateOf(false) }

        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(
                state = pager,
                userScrollEnabled = !zoomed,
                modifier = Modifier.fillMaxSize(),
            ) { page ->
                ZoomablePhoto(
                    photo = photos[page],
                    description = stringResource(R.string.references_photo, page + 1, photos.size, subject),
                    onZoomed = { zoomed = it },
                )
            }

            IconButton(
                onClick = onClose,
                modifier = Modifier.align(Alignment.TopEnd).safeDrawingPadding().background(SCRIM, CircleShape),
            ) {
                Icon(
                    Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.references_close),
                    tint = Color.White,
                )
            }

            val photo = photos[pager.currentPage]
            Text(
                text = photo.credit(),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .safeDrawingPadding()
                    .fillMaxWidth()
                    .background(SCRIM)
                    .clickable(enabled = photo.pageUrl != null) { photo.pageUrl?.let(onOpenPage) }
                    .padding(horizontal = 24.dp, vertical = 16.dp),
            )
        }
    }
}

/** A condition of the licence, not decoration. */
@Composable
fun ReferencePhoto.credit(): String = stringResource(R.string.references_credit, title, creator, license)
