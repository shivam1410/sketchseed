package com.shivam.sketchseed.ui.tutorials

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.shivam.sketchseed.R
import com.shivam.sketchseed.tutorials.Tutorial
import com.shivam.sketchseed.tutorials.TutorialKind

/** A saved or suggested tutorial. The bin only appears where removing makes sense. */
@Composable
fun TutorialRow(tutorial: Tutorial, onOpen: () -> Unit, onRemove: (() -> Unit)? = null) {
    val kind = stringResource(
        when (tutorial.kind) {
            TutorialKind.VIDEO -> R.string.tutorial_kind_video
            TutorialKind.PLAYLIST -> R.string.tutorial_kind_playlist
        },
    )

    ListItem(
        modifier = Modifier.clickable(onClick = onOpen),
        leadingContent = {
            AsyncImage(
                model = tutorial.thumbnailUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(120.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            )
        },
        headlineContent = {
            Text(
                text = tutorial.title ?: stringResource(R.string.tutorial_untitled),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        },
        supportingContent = {
            Text(
                text = tutorial.author
                    ?.let { stringResource(R.string.tutorial_kind_and_author, kind, it) }
                    ?: kind,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        trailingContent = onRemove?.let { remove ->
            {
                IconButton(onClick = remove) {
                    Icon(
                        Icons.Outlined.Delete,
                        contentDescription = stringResource(R.string.tutorial_remove),
                    )
                }
            }
        },
    )
}
