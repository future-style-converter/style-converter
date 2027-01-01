// MarginShares.kt
// Page — wave 63: block margins in per cent inside of the top-level blocks.
//
// A margin in per cent counts from the width of the containing block, the vertical ones too (CSS 2.1 §8.3). The plan that
// lets margins meet (BlockMarginRun) reads px only: a child whose margin it cannot read keeps it, and it was added to the
// one above it. The column of the top-level blocks is told its width (composedRootStackPlan); the blocks in
// it are not, and so neither is a page whose body holds its blocks itself (one with a `max-width` or a border) or whose
// blocks went into one block round a float (RootFloatFlow). The page knows its own width, so it
// says here what the shares come to, as far down as the widths are plain arithmetic (§10.3.3). Where they are not, the
// share stays as it is and the margin is drawn whole, as before.
//
// The iPhone does this for the top-level blocks alone.
package com.styleconverter.runtime.page

import com.styleconverter.runtime.borders.sides.BorderSideConfig
import com.styleconverter.runtime.borders.sides.BorderSideExtractor
import com.styleconverter.runtime.core.ir.AnonymousLine
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.types.LengthUnit
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.extractLength
import com.styleconverter.runtime.layout.FloatFlowItems
import com.styleconverter.runtime.sizing.BoxSizingKeyword
import com.styleconverter.runtime.sizing.SizingExtractor
import com.styleconverter.runtime.spacing.InlineLevel
import com.styleconverter.runtime.spacing.MarginExtractor
import com.styleconverter.runtime.spacing.MarginValue
import com.styleconverter.runtime.spacing.PaddingExtractor
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal object MarginShares {

    private val SIDES = setOf("MarginTop", "MarginBottom", "MarginBlockStart", "MarginBlockEnd")

    /** Without sides of their own in the browser's sheet. The others are not followed: a list has a padding nobody declares. */
    private val PLAIN = setOf(null, "body", "div", "section", "main", "article", "header", "footer", "nav", "aside", "form", "address", "hgroup", "search")
    private val BLOCKS = setOf(null, "BLOCK", "FLOW_ROOT")
    private val COLUMNS = setOf("ColumnCount", "ColumnWidth")

    /** [roots] with px for the shares inside of them; [width] is the one the top-level blocks have. The same list without any. */
    fun resolved(roots: List<IRComponent>, width: Float): List<IRComponent> {
        if (roots.none(::hasShare)) return roots
        return roots.map { inside(it, width) }
    }

    private fun hasShare(box: IRComponent): Boolean = box.children.orEmpty().any { it.properties.any(::isShare) || hasShare(it) }

    private fun isShare(p: IRProperty) = p.type in SIDES && (extractLength(p.data) as? LengthValue.Relative)?.unit == LengthUnit.PERCENT

    /** [box], which has [room] for its margin box, with px for the shares of its children. */
    private fun inside(box: IRComponent, room: Float): IRComponent {
        if (!hasShare(box)) return box
        val width = contentWidth(box, room) ?: return box
        val children = box.children.orEmpty().map { child ->
            // An out-of-flow box counts from another box, one on a line from this one, but its margins meet nobody's.
            if (ComponentRenderer.isOutOfFlowChild(child.properties) || InlineLevel.holds(child) || isVertical(child)) child
            else inside(inPx(child, width), width)
        }
        return box.copy(children = children)
    }

    private fun inPx(box: IRComponent, width: Float): IRComponent = if (box.properties.none(::isShare)) box
        else box.copy(properties = box.properties.map { p ->
            if (!isShare(p)) p else p.copy(data = JsonObject(mapOf("px" to JsonPrimitive(width * (extractLength(p.data) as LengthValue.Relative).value / 100)))) })

    private fun isVertical(box: IRComponent) = (FloatFlowItems.word(box.properties, "WritingMode") ?: "HORIZONTAL_TB") != "HORIZONTAL_TB"

    /**
     * The width of the content box of a block in the flow with [room] for its margin box (CSS 2.1 §10.3.3, §10.4; css-sizing-3 §3).
     * Null for any other box (items, cells and columns count from their own area), and when a length is not known here.
     */
    fun contentWidth(box: IRComponent, room: Float): Float? {
        if (box._tag?.lowercase() !in PLAIN || AnonymousLine.display(box) !in BLOCKS || FloatFlowItems.floats(box) || isVertical(box)) return null
        // A state or a media block may say another width than the one read here.
        if (box.media.isNotEmpty() || box.selectors.isNotEmpty() || box.properties.any { it.type in COLUMNS || it.type == "AspectRatio" }) return null
        val pairs = box.properties.map { it.type to it.data }
        fun px(value: LengthValue?): Float? = StaticEmMargin.edgePx(value?.let(MarginValue::Length), emBasePx = null, width = room)
        fun side(value: MarginValue?): Float? = if (value == MarginValue.Auto) 0f else StaticEmMargin.edgePx(value, emBasePx = null, width = room)
        fun band(side: BorderSideConfig) = if (side.hasBorder) side.width?.value ?: 0f else 0f
        val margin = MarginExtractor.extract(pairs).resolve(isRtl = false)
        val padding = PaddingExtractor.extract(pairs).resolve(isRtl = false)
        val border = BorderSideExtractor.extractBorderConfig(pairs)
        val outside = (side(margin.left) ?: return null) + (side(margin.right) ?: return null)
        val edges = (px(padding.left) ?: return null) + (px(padding.right) ?: return null) + band(border.start) + band(border.end)

        val sizing = SizingExtractor.extractSizingConfig(pairs, wptCaptureMode = true)
        if (sizing.widthCalc != null || sizing.minWidthCalc != null) return null
        // A declared size is that of the border box or of the content box.
        val more = if (sizing.boxSizing == BoxSizingKeyword.BORDER_BOX) 0f else edges
        var width = when (val own = sizing.width ?: sizing.inlineSize) {
            null, LengthValue.Auto -> room - outside
            else -> (px(own) ?: return null) + more
        }
        when (val most = sizing.maxWidth ?: sizing.maxInlineSize) {
            null, LengthValue.None -> Unit
            else -> width = minOf(width, (px(most) ?: return null) + more)
        }
        when (val least = sizing.minWidth ?: sizing.minInlineSize) {
            null, LengthValue.Auto -> Unit
            else -> width = maxOf(width, (px(least) ?: return null) + more)
        }
        return maxOf(0f, width - edges)
    }
}
