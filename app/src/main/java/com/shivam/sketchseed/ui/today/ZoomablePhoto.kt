package com.shivam.sketchseed.ui.today

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.toSize
import coil3.compose.AsyncImage
import com.shivam.sketchseed.references.ReferencePhoto

/** How far a photo is zoomed in, and how far it is moved from the middle of the [screen]. */
data class Zoom(
    val screen: Size = Size.Zero,
    /** The photo's own size, which only matters for its shape. */
    val photo: Size = Size.Zero,
    val scale: Float = 1f,
    val offset: Offset = Offset.Zero,
) {
    val zoomedIn: Boolean get() = scale > 1f

    fun by(change: Float, pan: Offset): Zoom {
        val next = (scale * change).coerceIn(1f, MAX)
        // Grows with the scale, so what is in the middle of the screen stays there.
        return copy(scale = next, offset = offset * (next / scale) + pan).kept()
    }

    /** In on the spot tapped, or back out. */
    fun toggledAt(tap: Offset): Zoom =
        if (zoomedIn) {
            copy(scale = 1f, offset = Offset.Zero)
        } else {
            copy(scale = DOUBLE_TAP, offset = (screen.center - tap) * (DOUBLE_TAP - 1f)).kept()
        }

    /** Stops at the photo's edges, so it cannot be dragged off the screen. */
    private fun kept(): Zoom {
        if (screen.isEmpty() || photo.isEmpty()) return copy(offset = Offset.Zero)
        val fit = minOf(screen.width / photo.width, screen.height / photo.height) * scale
        val x = ((photo.width * fit - screen.width) / 2).coerceAtLeast(0f)
        val y = ((photo.height * fit - screen.height) / 2).coerceAtLeast(0f)
        return copy(offset = Offset(offset.x.coerceIn(-x, x), offset.y.coerceIn(-y, y)))
    }

    private companion object {
        const val MAX = 5f
        const val DOUBLE_TAP = 2.5f
    }
}

/** A photo to pinch, drag and double tap. [onZoomed] says when dragging is for looking around it. */
@Composable
fun ZoomablePhoto(photo: ReferencePhoto, description: String, onZoomed: (Boolean) -> Unit) {
    var zoom by remember { mutableStateOf(Zoom()) }
    val update: (Zoom) -> Unit = {
        zoom = it
        onZoomed(it.zoomedIn)
    }
    val gesture = rememberTransformableState { change, pan, _ -> update(zoom.by(change, pan)) }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { update(Zoom(screen = it.toSize(), photo = zoom.photo)) }
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { update(zoom.toggledAt(it)) }) }
            // Until it is zoomed in, a drag belongs to the pager.
            .transformable(gesture, canPan = { zoom.zoomedIn }),
    ) {
        // The small one is already here, and stays if the sharp one never comes.
        listOf(photo.imageUrl, photo.fullUrl).forEachIndexed { index, url ->
            AsyncImage(
                model = url,
                contentDescription = description.takeIf { index == 0 },
                contentScale = ContentScale.Fit,
                onSuccess = { zoom = zoom.copy(photo = it.painter.intrinsicSize) },
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = zoom.scale
                        scaleY = zoom.scale
                        translationX = zoom.offset.x
                        translationY = zoom.offset.y
                    },
            )
        }
    }
}
