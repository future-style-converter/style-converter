package com.styleconverter.runtime.page

// Wave 59: where the page goes on below a heading that is a root of the canvas.
//
// Chromium keeps the fractions of a heading's margins and lines and rounds the
// place where something is painted. The canvas rounds every part: the <h3> of
// css-text-decor/text-decoration-color has 18.72 px, two lines of 23.4 and
// 18.72 again, 84.24 px in all; 19 + 47 + 19 put the page below one row low.
// The number of lines is known when the heading is measured, so its box takes
// up the difference there. The text itself does not move.
//
// Only for a heading in the style of the browser's own sheet, whose line is
// known here. A SwiftUI stack keeps fractions and needs no twin.

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.renderer.REF_DEFAULT_FONT_LINE_HEIGHT_RATIO
import com.styleconverter.runtime.spacing.UaBlockMarginFontBasis
import com.styleconverter.runtime.typography.UAElementFontRule
import kotlin.math.abs
import kotlin.math.roundToInt

/** A heading's line, and the gaps the canvas puts above and below it, in px. */
internal data class HeadingRootEnd(val lineHeightPx: Float, val gapAbovePx: Float, val gapBelowPx: Float) {

    /** What to add to the measured [height] so that the page goes on at Chromium's row. */
    /** The same lengths in the pixels of a screen with [density] of them in a css px. */
    fun scaled(density: Float) = if (density == 1f) this else
        HeadingRootEnd(lineHeightPx * density, gapAbovePx * density, gapBelowPx * density)

    fun correction(height: Int): Int {
        val lines = (height / lineHeightPx).roundToInt()
        // Not a stack of such lines: something else gives it its height.
        if (lines < 1 || abs(height - lines * lineHeightPx) >= 1f) return 0
        val exact = gapAbovePx + lines * lineHeightPx + gapBelowPx
        return exact.roundToInt() - (gapAbovePx.roundToInt() + height + gapBelowPx.roundToInt())
    }

    companion object {
        private val HEADINGS = setOf("h1", "h2", "h3", "h4", "h5", "h6")

        /** Types that change neither the line nor the height of a heading. */
        private val PAINT = setOf("Color", "BackgroundColor", "TextAlign", "TextDecorationLine", "TextDecorationColor",
            "TextDecorationStyle", "MarginTop", "MarginRight", "MarginBottom", "MarginLeft")

        /** For root [i] of [roots] between [gapsPx] (one more than roots); null for any root but such a heading. */
        fun of(roots: List<IRComponent>, gapsPx: List<Float>, i: Int): HeadingRootEnd? {
            val root = roots[i]
            if (root._tag?.lowercase() !in HEADINGS || root._text.isNullOrEmpty() || !root.children.isNullOrEmpty()) return null
            if (root.properties.any { it.type !in PAINT }) return null
            val size = UaBlockMarginFontBasis.UA_DEFAULT_FONT_SIZE_PX * (UAElementFontRule.sizeMultiplier(root._tag) ?: return null)
            return HeadingRootEnd(size.toFloat() * REF_DEFAULT_FONT_LINE_HEIGHT_RATIO, gapsPx[i], gapsPx[i + 1])
        }
    }
}

/** The box of a root; reports the height that ends where [end] says. */
internal fun Modifier.endsLike(end: HeadingRootEnd): Modifier = layout { measurable, constraints ->
    val placeable = measurable.measure(constraints)
    val height = (placeable.height + end.scaled(density).correction(placeable.height)).coerceAtLeast(0)
    layout(placeable.width, height) { placeable.place(0, 0) }
}
