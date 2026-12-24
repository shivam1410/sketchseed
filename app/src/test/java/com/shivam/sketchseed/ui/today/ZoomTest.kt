package com.shivam.sketchseed.ui.today

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ZoomTest {

    /** A wide photo on a tall screen: 1000 by 500 when it fits. */
    private val start = Zoom(screen = Size(1000f, 2000f), photo = Size(600f, 300f))

    @Test
    fun `it zooms between fitting the screen and five times that`() {
        assertEquals(1f, start.by(0.2f, Offset.Zero).scale)
        assertEquals(5f, start.by(20f, Offset.Zero).scale)
    }

    @Test
    fun `it cannot be dragged past its edges`() {
        val dragged = start.by(2f, Offset(9_000f, 9_000f))

        // Twice as wide as the screen, and still not as tall.
        assertEquals(Offset(500f, 0f), dragged.offset)
        assertEquals(Offset(-500f, 0f), dragged.by(1f, Offset(-9_000f, 0f)).offset)
    }

    @Test
    fun `zooming out brings it back to the middle`() {
        val back = start.by(3f, Offset(400f, 0f)).by(0.1f, Offset.Zero)

        assertEquals(0f, back.offset.getDistance())
        assertFalse(back.zoomedIn)
    }

    @Test
    fun `a double tap goes to the spot tapped, and another comes back`() {
        val near = start.toggledAt(Offset(300f, 1000f))

        // What was tapped, 200 left of the middle, stays under the finger.
        assertEquals(300f, 500f + (300f - 500f) * near.scale + near.offset.x, 0.01f)
        assertEquals(start, near.toggledAt(Offset(10f, 10f)))
    }
}
