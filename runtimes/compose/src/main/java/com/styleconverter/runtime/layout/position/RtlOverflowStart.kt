package com.styleconverter.runtime.layout.position

// The layout modifier that shifts the finished box.
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.layout.flexbox.FlexNowrapLine

/**
 * A right-to-left box that is wider than its left-to-right container.
 *
 * CSS 2.1 §10.3.3: when the widths are over-constrained, the direction of the
 * CONTAINING BLOCK decides which margin gives way. In a left-to-right
 * container the right margin does, so the box keeps its left edge and
 * overflows to the right, whatever its own direction is. The width modifier
 * places the wide box with `placeRelative` INSIDE the box's own direction,
 * which overflows to the left (anchor-position-005: a 200px box in 100px
 * stood at -100). SwiftUI already keeps the left edge.
 */
internal object RtlOverflowStart {
    /** Any of these with a value moves or widens the box; none is modelled. */
    private val BANDS = listOf(
        "MarginLeft", "MarginRight", "PaddingLeft", "PaddingRight",
        "BorderLeftWidth", "BorderRightWidth",
    )

    /** The declared width to compare with the container, or null to keep the frozen placement. */
    fun widthPx(properties: List<IRProperty>, containerRtl: Boolean): Float? {
        // Same direction on both sides: the width modifier is already right.
        if (containerRtl || direction(properties) != "RTL") return null
        // Out-of-flow boxes are placed by their insets, not by §10.3.3.
        if (keyword(properties, "Position") in setOf("ABSOLUTE", "FIXED")) return null
        // A float follows its own side.
        if ((keyword(properties, "Float") ?: "NONE") != "NONE") return null
        // Bands would shift the edge; only the plain box is proven.
        val plain = BANDS.all { band ->
            properties.none { it.type == band } || FlexNowrapLine.px(properties, band) == 0f
        }
        return if (plain) FlexNowrapLine.px(properties, "Width") else null
    }

    /** How far the box must move right: what the width modifier took off the left. */
    fun shiftPx(widthPx: Int, containerPx: Int): Int = (widthPx - containerPx).coerceAtLeast(0)

    /** The shift as the outermost modifier; [widthPx] null adds nothing. */
    fun modifier(widthPx: Float?): Modifier =
        if (widthPx == null) Modifier else Modifier.layout { measurable, constraints ->
            val box = measurable.measure(constraints)
            // An unbounded container cannot be overflowed.
            val shift = if (constraints.hasBoundedWidth)
                shiftPx(widthPx.dp.roundToPx(), constraints.maxWidth) else 0
            // `place`, not placeRelative: the shift is a physical distance.
            layout(box.width, box.height) { box.place(shift, 0) }
        }

    /** The box's own direction keyword. */
    private fun direction(properties: List<IRProperty>) = keyword(properties, "Direction")

    /** The last declared keyword of [type], upper-cased. */
    private fun keyword(properties: List<IRProperty>, type: String): String? =
        properties.lastOrNull { it.type == type }?.data
            ?.let { com.styleconverter.runtime.core.types.ValueExtractors.extractKeyword(it) }?.uppercase()
}
