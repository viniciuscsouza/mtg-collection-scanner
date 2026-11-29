package com.mtgscanner.scan

/** Normalized rectangle (0..1 space) without Android types, so it is unit-testable. */
data class NRect(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width get() = right - left
    val height get() = bottom - top
}

/**
 * Where the OCR says the card content is, in frame space, plus the frame's aspect.
 * The scan screen converts this to view space with [mapToView] for the floating box.
 */
object CardBox {

    /** Union of readable text lines, padded a little; null when the frame had no text. */
    fun fromLines(lines: List<com.mtgscanner.match.OcrLine>): NRect? {
        if (lines.isEmpty()) return null
        var l = 1f; var t = 1f; var r = 0f; var b = 0f
        for (line in lines) {
            l = minOf(l, line.left); t = minOf(t, line.top)
            r = maxOf(r, line.right); b = maxOf(b, line.bottom)
        }
        val pad = 0.012f
        return NRect(
            left = (l - pad).coerceAtLeast(0f),
            top = (t - pad).coerceAtLeast(0f),
            right = (r + pad).coerceAtMost(1f),
            bottom = (b + pad).coerceAtMost(1f),
        )
    }

    fun union(a: NRect?, b: NRect?): NRect? = when {
        a == null -> b
        b == null -> a
        else -> NRect(
            minOf(a.left, b.left), minOf(a.top, b.top),
            maxOf(a.right, b.right), maxOf(a.bottom, b.bottom),
        )
    }

    /**
     * Map a rect from FULL-frame normalized space to the visible view space under the
     * FILL_CENTER crop of a frameAspect (w/h) image inside a viewAspect (w/h) view.
     * Same math the preview surface uses; kept pure so a JVM test pins the corners.
     */
    fun mapToView(rect: NRect, frameAspect: Float, viewAspect: Float): NRect {
        val scale = maxOf(viewAspect / frameAspect, 1f)     // uniform fill scale, frame height=1
        // x: view width units = aspect; frame drawn width = frameAspect*scale
        val aX = frameAspect * scale / viewAspect            // fraction of frame width shown (>=1)
        val oX = (1f - aX) / 2f                              // left crop in view space
        // y: frame drawn height = scale
        val aY = scale
        val oY = (1f - aY) / 2f
        fun nx(f: Float) = (oX + f * aX).coerceIn(0f, 1f)
        fun ny(v: Float) = (oY + v * aY).coerceIn(0f, 1f)
        return NRect(nx(rect.left), ny(rect.top), nx(rect.right), ny(rect.bottom))
    }
}
