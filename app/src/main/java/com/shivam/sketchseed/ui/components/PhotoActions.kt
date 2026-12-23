package com.shivam.sketchseed.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.shivam.sketchseed.R

/** The two buttons under a sketch: add or replace its photo, and take something away. */
@Composable
fun PhotoActions(
    hasPhoto: Boolean,
    saving: Boolean,
    onAddPhoto: () -> Unit,
    /** Null when there is nothing to remove. */
    onRemove: (() -> Unit)?,
    @StringRes addLabel: Int = R.string.add_sketch_photo,
    @StringRes removeLabel: Int = R.string.delete_photo,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        FilledTonalButton(
            onClick = onAddPhoto,
            enabled = !saving,
            modifier = Modifier.weight(1f),
        ) {
            if (saving) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Icon(
                    Icons.Outlined.PhotoCamera,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(stringResource(if (hasPhoto) R.string.retake_sketch_photo else addLabel))
        }

        if (onRemove != null) {
            TextButton(onClick = onRemove, enabled = !saving) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(stringResource(removeLabel))
            }
        }
    }
}
