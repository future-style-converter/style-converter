package com.styleconverter.runtime.core.renderer

// Wave 57 (lane L6, U1) — an inline text box inside a VERTICAL line, as two
// pure decisions plus the modifier that applies the second.
//
// Measured on css-writing-modes/inline-box-border-vlr-001:
//   1. The line `a` made its container as wide as the page (316 px, not 27).
//      The horizontal block fill ran because the mode is inherited, not
//      declared, on the leaf, and no modelled vertical flow surrounds it.
//   2. `<span style="border-left: 20px …">` made its line 20 px too wide and
//      pushed the glyph 20 px right. CSS 2.1 §10.8.1: the borders and padding
//      of an inline box do not count towards the line box. In a vertical line
//      those are the LEFT and RIGHT ones (css-writing-modes-4 §6).
//
// SwiftUI twin: Renderer/VerticalInlineBox.swift.

import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.StyleApplier
import com.styleconverter.runtime.borders.sides.BorderSideExtractor
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.position.InlineTagShrinkToFit

internal object VerticalInlineBox {

    /** The band an inline box paints outside its line box, left and right. */
    data class Overhang(val left: Dp, val right: Dp)

    /**
     * True for a bare text leaf in a vertical mode: its width is its block
     * size, which hugs the line and never fills the page (css-writing-modes-4
     * §7.3). Boxes with children keep the caller's rule, because theirs is
     * resolved against the containing block.
     */
    fun hugsLine(component: IRComponent, verticalWritingMode: Boolean): Boolean =
        verticalWritingMode && VerticalInlineLeaf.isInline(component)

    /**
     * The left and right bands of [component] when it is an inline text leaf
     * in a vertical line, or null when it has none or is not one.
     *
     * Physical longhands only: `border-inline-*` lie on the line's own axis in
     * a vertical mode and do count there.
     */
    fun overhang(component: IRComponent, verticalWritingMode: Boolean): Overhang? {
        // Only a childless run: a box around boxes is a flow of its own.
        if (!verticalWritingMode || !component.children.isNullOrEmpty()) return null
        if (component._text.isNullOrEmpty()) return null
        // A block paragraph's borders do size its block axis.
        if (!InlineTagShrinkToFit.isInlineLevel(component)) return null
        // The shared side reader, fed the physical sides alone.
        val sides = BorderSideExtractor.extractBorderConfig(
            component.properties
                .filter { it.type.startsWith("BorderLeft") || it.type.startsWith("BorderRight") }
                .map { it.type to it.data })
        val (start, _, end, _) = StyleApplier.borderBandInsets(sides)
        val left = start.value + padding(component.properties, "PaddingLeft")
        val right = end.value + padding(component.properties, "PaddingRight")
        // Nothing to hang out: keep the modifier chain untouched.
        if (left <= 0f && right <= 0f) return null
        return Overhang(left.dp, right.dp)
    }

    /** A declared px padding, 0 when absent or relative (a `%` needs a
     *  containing block this pure rule does not see). */
    private fun padding(properties: List<IRProperty>, type: String): Float =
        ValueExtractors.extractDp(properties.lastOrNull { it.type == type }?.data)?.value ?: 0f
}

/**
 * Report the box without its [band] and let the band paint outside: the line
 * gets the width of the glyphs, the border the place Chrome gives it.
 */
internal fun Modifier.verticalInlineOverhang(band: VerticalInlineBox.Overhang?): Modifier =
    if (band == null) this
    else layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val left = band.left.roundToPx()
        // Never below zero: a box narrower than its band has no line width.
        val width = (placeable.width - left - band.right.roundToPx()).coerceAtLeast(0)
        // `place`, not `placeRelative`: left is a physical side.
        layout(width, placeable.height) { placeable.place(-left, 0) }
    }
