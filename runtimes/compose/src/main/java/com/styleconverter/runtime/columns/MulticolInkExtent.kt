// Wave 57 lane L7 (U2-strip-per-column) — how tall a multicol child is, and
// how far down it paints, read from the IR alone. Compose measures its
// children, but a measured height never says that something inside overflows
// it, and css-break-3 §4 breaks the overflow too.
package com.styleconverter.runtime.columns

import com.styleconverter.runtime.borders.sides.BorderSideExtractor
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

/**
 * Proves the extents of plain normal-flow boxes with px sizes, borders and px
 * padding. Everything else answers null and keeps the old render: the
 * admitted properties are an ALLOW-list, so a property nobody thought about
 * can never slip through into a wrong height.
 *
 * Twin of the SwiftUI MulticolInkExtent.swift, which also admits one short
 * line of text; no caller here needs text, so text is refused.
 */
object MulticolInkExtent {

    /** The block-axis extents of one box in CSS px, from its border-box top. */
    data class Extent(
        /** The space the box takes in its parent's flow (its border box). */
        val flowPx: Double,
        /** How far down it paints: [flowPx], or more when a child overflows. */
        val inkPx: Double,
        /**
         * Where its paint starts: below 0 for a child placed above the box top,
         * above 0 for a box moved down by `top`.
         */
        val topPx: Double = 0.0,
        /**
         * A `position: relative` box in it is moved: it breaks at its flow
         * place and paints at another, which one strip cannot show.
         */
        val shifted: Boolean = false
    ) {
        /** In device px, for a layout that is not at 1px per dp. */
        fun scaledBy(density: Float) = copy(flowPx * density, inkPx * density, topPx * density)
    }

    /** Properties that cannot change a box's block-axis geometry. */
    private val INERT = setOf(
        "BackgroundColor", "BackgroundImage", "Color", "Orphans", "Widows",
        "VerticalAlign", "PrintColorAdjust", "BoxDecorationBreak",
        // The spanner flag itself: the caller sequences spanners.
        "ColumnSpan"
    )

    /** Properties the proof reads (side paddings only matter for text). */
    private val MEASURED = setOf("Width", "Height", "BoxSizing", "Display") +
        listOf("Top", "Right", "Bottom", "Left").flatMap {
            listOf("Border${it}Width", "Border${it}Style", "Border${it}Color", "Padding$it")
        }

    /** The units whose px value needs no font and no layout (css-values-4 §6.2). */
    private val ABSOLUTE_UNITS = setOf("PX", "PT", "CM", "MM", "IN", "PC", "Q")

    /**
     * The provable extent of [box], or null when any part is not provable.
     *
     * @param positioned also admit relative boxes and the absolute boxes inside
     *   them ([MulticolPositioned] has the rules).
     * @param outOfFlow [box] is such an absolute box, placed by its parent.
     */
    fun extentOf(box: IRComponent, positioned: Boolean = false, outOfFlow: Boolean = false): Extent? {
        // Any other property (position, float, transform, margin, overflow,
        // min/max sizes, contain, breaks …) ends the proof.
        if (box.properties.any {
                it.type !in INERT && it.type !in MEASURED &&
                    !(positioned && it.type in MulticolPositioned.PROPERTIES)
            }) return null
        // How far a relative box paints from its flow place.
        val shift = MulticolPositioned.shiftPx(box, outOfFlow) ?: return null
        // Text needs a text layout; generated content and `<br>` add boxes
        // the property list does not show.
        if (!box._text.isNullOrEmpty() || box.pseudos != null || box.role == "line-break") return null
        // Only block-level boxes stack.
        if (!stacksAsBlock(box)) return null
        val bands = bandsPx(box.properties) ?: return null
        // The content height the box DECLARES, or null when it is auto.
        val declared = box.properties.lastOrNull { it.type == "Height" }?.let {
            // em, %, calc() and keywords need a layout pass: refuse.
            val px = absolutePx(it) ?: return null
            // css-sizing-3 §3: a border-box height already holds the bands.
            // Under WPT capture an unset box-sizing is content-box.
            val borderBox = keyword(box.properties, "BoxSizing") == "BORDER_BOX"
            maxOf(0.0, px - if (borderBox) bands.first + bands.second else 0.0)
        }
        // CSS 2.1 §9.4.1: children stack flush (margins were refused above).
        var stack = 0.0
        var childInk = 0.0
        var childTop = 0.0
        var shifted = shift != 0.0
        for (child in box.children.orEmpty()) {
            val absolute = positioned && MulticolPositioned.isAbsolute(child)
            val c = extentOf(child, positioned, outOfFlow = absolute) ?: return null
            // An absolute box has its own place, and no room in the flow.
            val start = if (absolute) MulticolPositioned.startPx(child, box) ?: return null else stack
            // Paint reach first: it starts where this child starts.
            childInk = maxOf(childInk, start + c.inkPx)
            childTop = minOf(childTop, bands.first + start + c.topPx)
            shifted = shifted || c.shifted
            if (!absolute) stack += c.flowPx
        }
        // The border box: declared content height, else the children's sum.
        val flow = bands.first + (declared ?: stack) + bands.second
        return Extent(flow, shift + maxOf(flow, bands.first + childInk), shift + childTop, shifted)
    }

    /**
     * The CONTENT height of [box]: its extent without its own border and
     * padding. [MulticolRunStrip] clamps it by `min-height` / `max-height`.
     */
    fun contentHeightPx(box: IRComponent): Double? {
        val extent = extentOf(box) ?: return null
        val bands = bandsPx(box.properties) ?: return null
        return extent.flowPx - bands.first - bands.second
    }

    /** The px of a length that needs no font and no layout, or null. */
    fun absolutePx(property: IRProperty): Double? {
        val data = property.data as? JsonObject ?: return null
        // The authored unit rides beside the px (`3in` is 288px, `u` IN).
        val unit = ((data["original"] as? JsonObject)?.get("u") as? JsonPrimitive)?.contentOrNull
        if (unit != null && unit.uppercase() !in ABSOLUTE_UNITS) return null
        return (data["px"] as? JsonPrimitive)?.doubleOrNull
    }

    /** True for a block-level box, or an inline-block that fills its line. */
    private fun stacksAsBlock(box: IRComponent): Boolean =
        when (keyword(box.properties, "Display")) {
            // No `display` on the wire is the block default of this runtime.
            null, "BLOCK" -> true
            // CSS 2.1 §10.3.9: narrower inline-blocks share a line.
            "INLINE_BLOCK" -> (box.properties.lastOrNull { it.type == "Width" }?.data as? JsonObject)?.let {
                (it["type"] as? JsonPrimitive)?.contentOrNull == "percentage" &&
                    (it["value"] as? JsonPrimitive)?.doubleOrNull == 100.0
            } ?: false
            // flex / grid / table / none / contents: other layout rules.
            else -> false
        }

    /** Border + padding above and below the content; null for a non-px padding. */
    private fun bandsPx(properties: List<IRProperty>): Pair<Double, Double>? {
        // USED border widths: a side without a style is 0 (CSS 2.1 §8.5.3),
        // the same rule the border painter draws with.
        val border = BorderSideExtractor.extractBorderConfig(properties.map { it.type to it.data })
        val top = paddingPx(properties, "PaddingTop") ?: return null
        val bottom = paddingPx(properties, "PaddingBottom") ?: return null
        val borderTop = if (border.top.hasBorder) border.top.width!!.value.toDouble() else 0.0
        val borderBottom = if (border.bottom.hasBorder) border.bottom.width!!.value.toDouble() else 0.0
        return (top + borderTop) to (bottom + borderBottom)
    }

    /** One padding side: 0 when absent, null when it is not a px value. */
    private fun paddingPx(properties: List<IRProperty>, type: String): Double? {
        val property = properties.lastOrNull { it.type == type } ?: return 0.0
        return absolutePx(property)?.let { maxOf(0.0, it) }
    }

    /** The upper-case keyword of the last declaration, or null. */
    private fun keyword(properties: List<IRProperty>, type: String): String? =
        (properties.lastOrNull { it.type == type }?.data as? JsonPrimitive)
            ?.contentOrNull?.uppercase()?.replace('-', '_')
}
