package com.mtgscanner

import com.mtgscanner.scan.CardBox
import com.mtgscanner.scan.NRect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The floating box must land where the preview shows the card, under FILL_CENTER crop. */
class CardBoxTest {

    private fun assertClose(a: Float, b: Float, m: String = "") =
        assertTrue("$m expected $b got $a", kotlin.math.abs(a - b) < 0.01f)

    @Test
    fun centerBoxMapsToCenterUnderPortraitCrop() {
        val box = NRect(0.3f, 0.3f, 0.7f, 0.7f)
        val v = CardBox.mapToView(box, frameAspect = 0.56f, viewAspect = 0.45f)
        assertClose((v.left + v.right) / 2f, 0.5f, "x center drifts")
        assertClose((v.top + v.bottom) / 2f, 0.5f, "y center drifts")
        // frame slightly wider than view: sides crop, so the box tightens toward center
        assertTrue(v.left > 0.2f && v.right < 0.8f)
    }

    @Test
    fun landscapeFrameInPortraitViewCropsSidesAndKeepsHeight() {
        val full = NRect(0f, 0f, 1f, 1f)
        val v = CardBox.mapToView(full, frameAspect = 1.33f, viewAspect = 0.5f)
        assertClose(v.left, 0f, "left clipped")
        assertClose(v.right, 1f, "right clipped")
        assertClose(v.top, 0f, "top kept")
        assertClose(v.bottom, 1f, "bottom kept")
        assertClose((v.left + v.right) / 2f, 0.5f, "center kept")
    }

    @Test
    fun fromLinesIsThePaddedUnionAndNullOnEmpty() {
        val lines = listOf(
            com.mtgscanner.match.OcrLine("A", top = 0.1f, bottom = 0.2f, height = 0.1f, left = 0.1f, right = 0.9f),
            com.mtgscanner.match.OcrLine("B", top = 0.8f, bottom = 0.95f, height = 0.15f, left = 0.2f, right = 0.6f),
        )
        val box = CardBox.fromLines(lines)!!
        assertClose(box.left, 0.088f)
        assertClose(box.top, 0.088f)
        assertClose(box.right, 0.912f)
        assertClose(box.bottom, 0.962f)
        assertEquals(null, CardBox.fromLines(emptyList()))
    }
}
