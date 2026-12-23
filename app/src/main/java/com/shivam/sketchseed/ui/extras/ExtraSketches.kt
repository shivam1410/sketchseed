package com.shivam.sketchseed.ui.extras

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.shivam.sketchseed.R
import com.shivam.sketchseed.domain.model.ExtraSketch
import com.shivam.sketchseed.ui.capture.rememberSketchCaptureSheet
import com.shivam.sketchseed.ui.components.PhotoActions
import com.shivam.sketchseed.ui.components.SectionHeader
import java.io.File
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Date and time, since a photo's own timestamp is exact. */
val PHOTO_DATE: DateTimeFormatter =
    DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)

private val ADDED_DATE: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)

/**
 * Everything else drawn on this day.
 *
 * Shown only once the day's own prompt is done — the point is somewhere to put
 * spare appetite after the day is earned, not a way around it.
 */
@Composable
fun ExtraSketchesSection(
    extras: List<ExtraSketch>,
    resolvePhoto: (String) -> File?,
    /** Null on a day too long ago to add to. */
    onAdd: (() -> Unit)?,
    /** The ids of the extras whose photos are being saved. */
    savingPhotoOf: Set<String>,
    onPhoto: (ExtraSketch, Uri) -> Unit,
    onPhotoFailed: () -> Unit,
    onRemovePhoto: (ExtraSketch) -> Unit,
    onRemove: (ExtraSketch) -> Unit,
    modifier: Modifier = Modifier,
    isToday: Boolean = true,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        HorizontalDivider()
        Spacer(Modifier.height(24.dp))

        SectionHeader(
            stringResource(if (isToday) R.string.extras_header else R.string.extras_header_past),
        )

        Text(
            text = if (extras.isEmpty()) {
                stringResource(if (isToday) R.string.extras_empty else R.string.extras_empty_past)
            } else {
                pluralStringResource(R.plurals.extras_count, extras.size, extras.size)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(12.dp))

        extras.forEach { extra ->
            key(extra.id) {
                Spacer(Modifier.height(20.dp))
                ExtraItem(
                    extra = extra,
                    photo = extra.photoFileName?.let(resolvePhoto),
                    savingPhoto = extra.id in savingPhotoOf,
                    onPhoto = { onPhoto(extra, it) },
                    onPhotoFailed = onPhotoFailed,
                    onRemovePhoto = { onRemovePhoto(extra) },
                    onRemove = { onRemove(extra) },
                )
            }
        }

        if (onAdd != null) {
            Spacer(Modifier.height(24.dp))

            OutlinedButton(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.extras_add))
            }
        }
    }
}

/**
 * One bonus sketch, shown at the same size as the day's own.
 *
 * An extra is a drawing, not a list entry — it gets the full width and the same
 * corner radius and scaling as the main photo, so a day with four sketches reads
 * as four sketches rather than one drawing and three attachments.
 */
@Composable
private fun ExtraItem(
    extra: ExtraSketch,
    photo: File?,
    savingPhoto: Boolean,
    onPhoto: (Uri) -> Unit,
    onPhotoFailed: () -> Unit,
    onRemovePhoto: () -> Unit,
    onRemove: () -> Unit,
) {
    // Each has its own, so a photo always comes back to the extra it was taken for.
    val choosePhoto = rememberSketchCaptureSheet(onCaptured = onPhoto, onFailed = onPhotoFailed)

    Column(Modifier.fillMaxWidth()) {
        Text(
            text = extra.title.ifBlank { stringResource(R.string.extras_untitled) },
            style = MaterialTheme.typography.titleMedium,
            color = if (extra.title.isBlank()) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        Text(
            text = extra.photoTakenAt
                ?.let { stringResource(R.string.photo_taken, it.format(PHOTO_DATE)) }
                ?: stringResource(R.string.extras_added, extra.createdOn.format(ADDED_DATE)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        if (photo != null) {
            Spacer(Modifier.height(8.dp))
            AsyncImage(
                model = photo,
                contentDescription = extra.title.ifBlank { null },
                // Matches the day's own photo exactly.
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp)),
            )
        }

        Spacer(Modifier.height(12.dp))
        PhotoActions(
            hasPhoto = photo != null,
            saving = savingPhoto,
            onAddPhoto = choosePhoto,
            // With no photo to take away, the sketch itself is what is left to remove.
            onRemove = if (photo != null) onRemovePhoto else onRemove,
            addLabel = R.string.extras_add_photo,
            removeLabel = if (photo != null) R.string.delete_photo else R.string.extras_remove,
        )
    }
}

/** Title field plus an optional photo, before the extra is committed. */
@Composable
fun ExtraComposer(
    draft: ExtraDraft,
    photo: File?,
    onTitleChange: (String) -> Unit,
    onAddPhoto: () -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.extras_composer_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value = draft.title,
                    onValueChange = onTitleChange,
                    label = { Text(stringResource(R.string.extras_title_label)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Spacer(Modifier.height(16.dp))

                if (photo != null) {
                    AsyncImage(
                        model = photo,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(12.dp)),
                    )
                    Spacer(Modifier.height(12.dp))
                }

                OutlinedButton(
                    onClick = onAddPhoto,
                    enabled = !draft.saving,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (draft.saving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                        )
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
                            if (photo == null) {
                                R.string.extras_add_photo
                            } else {
                                R.string.retake_sketch_photo
                            },
                        ),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onSave, enabled = draft.canSave) {
                Text(stringResource(R.string.extras_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text(stringResource(R.string.cancel)) }
        },
    )
}
