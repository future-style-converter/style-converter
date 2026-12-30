package com.styleconverter.runtime.layout.position

// Wave 60 (U13) — one absolute child as AbsoluteLayer places it: its insets, and which of
// its sizes the insets decide (CSS 2.1 §10.3.7 and §10.6.4). Null for a child whose place
// or size needs more than that; its whole host then stays with the older branch:
//   - a flow-relative inset, `fixed`, a negative z-index that no stacking context of the host holds;
//   - no inset on an axis (the static position), unless nothing of the host stands before it;
//   - auto margins, which centre the box between two insets;
//   - a size keyword, a ratio, and a minimum or maximum of a box that two insets stretch;
//   - a cut piece of right-to-left text (`white-space: pre`) in a box as wide as itself;
//   - a control that two insets stretch (css-position-3 §4.3 sizes it as its kind says).

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRLog
import com.styleconverter.runtime.core.placement.ItemPlacementExtractor
import com.styleconverter.runtime.core.types.LengthUnit
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.types.extractLength
import com.styleconverter.runtime.core.variables.LengthShare
import kotlin.math.round

internal class AbsoluteMount private constructor(
    val child: IRComponent, val left: Side?, val top: Side?, val right: Side?, val bottom: Side?,
) {
    /** Painted under the flow content of the host (AbsoluteLayer.standsUnder). */
    var under = false

    /** Its `z-index` among the other boxes of the host: the layer's node carries it, not the box inside the node. */
    val level: Float get() {
        val z = ItemPlacementExtractor.zIndex(child.properties) ?: 0
        return if (z < 0) z - 1f else if (under) -0.5f else z.toFloat()
    }

    /** One inset: px and a share of the padding box (css-position-3 §3.1), or [math] of them, `max(18px, 15%)`. */
    class Side(private val px: Float, private val share: Float, private val math: String? = null) {
        fun of(room: Int, density: Density): Int = with(density) {
            // Read once with another size in [of] below, so it is readable.
            if (math != null) (LengthShare.px(math, room.toDp().value) ?: 0f).dp.roundToPx()
            else px.dp.roundToPx() + round(room * share).toInt()
        }
    }

    /** What the child says about one of its sizes. */
    enum class Extent { AUTO, PX, SHARE }

    val width = extent("Width", "InlineSize")
    val height = extent("Height", "BlockSize")
    /** `max-width: P%`. */
    val shareOfMost = extent("MaxWidth", "MaxInlineSize") == Extent.SHARE
    private val stretched = width == Extent.AUTO && left != null && right != null ||
        height == Extent.AUTO && top != null && bottom != null

    private fun extent(vararg names: String): Extent = when (
        child.properties.lastOrNull { it.type in names }?.let { extractLength(it.data) }) {
        null, LengthValue.Auto -> Extent.AUTO
        is LengthValue.Exact -> Extent.PX
        else -> Extent.SHARE
    }

    companion object {
        private val SIDES = setOf("Top", "Right", "Bottom", "Left", "InsetBlockStart", "InsetBlockEnd")
        /** The sides of these depend on `direction`, which the child may inherit. */
        private val INLINE = setOf("InsetInlineStart", "InsetInlineEnd")
        private val FONT_UNITS = setOf(LengthUnit.EM, LengthUnit.EX, LengthUnit.CH, LengthUnit.IC, LengthUnit.CAP, LengthUnit.LH)
        private val CONTROLS = setOf("button", "input", "select", "textarea", "progress", "meter", "img", "video", "canvas", "iframe")
        private val SIZES = setOf("Width", "Height", "InlineSize", "BlockSize")

        /** @param isolated the host is a stacking context.
         *  @param first nothing of the host stands before the child: its static position is the content's start. */
        fun of(child: IRComponent, first: Boolean, isolated: Boolean = false): AbsoluteMount? {
            fun word(type: String) = ValueExtractors.extractKeyword(child.properties.lastOrNull { it.type == type }?.data)?.lowercase()
            if (word("Position") != "absolute" || child.properties.any { it.type in INLINE }) return null
            // The host is horizontal (AbsoluteLayer.split): its block axis runs down, unless the child has a mode of its own.
            if (child.properties.any { it.type.startsWith("InsetBlock") } && (word("WritingMode") ?: "horizontal_tb").replace('-', '_') != "horizontal_tb") return null
            // In a stacking context it stays over the ground of the host (StackingContext); else it goes under an ancestor.
            // A generated box stays here in any case: under the words of its host, which has seldom a ground of its own.
            if (!isolated && !child.id.endsWith("::before") && !child.id.endsWith("::after") && (ItemPlacementExtractor.zIndex(child.properties) ?: 0) < 0) return null
            if (child.properties.any { p ->
                    p.type == "AspectRatio" ||
                        // An inset in em counts from the font size, which is not known here (text-decoration-subelements-002).
                        p.type in SIDES && (extractLength(p.data) as? LengthValue.Relative)?.unit in FONT_UNITS ||
                        p.type.startsWith("Margin") && word(p.type) == "auto" ||
                        p.type in SIZES && extractLength(p.data).let {
                            it !is LengthValue.Auto && it !is LengthValue.Exact && it !is LengthValue.Relative } }) return null
            // Its box is rounded to whole pixels and its text hangs out at the left, the end of the line.
            if (word("Direction") == "rtl" && word("WhiteSpace") == "pre" && !child._text.isNullOrEmpty()) return null
            val config = PositionExtractor.extractPositionConfig(child.properties.map { it.type to it.data })
            val shares = config.percent
            fun side(px: Dp?, percent: Float?, type: String) =
                percent?.let { Side(shares?.offsets?.get(type) ?: 0f, it / 100f) } ?: px?.let { Side(it.value, 0f) } ?: math(child, type)
            // Placed by the layer and nowhere else: the box itself keeps no inset.
            val mount = AbsoluteMount(child.copy(properties = child.properties.filterNot { it.type in SIDES }),
                side(config.start, shares?.left, "Left"),
                side(config.top, shares?.top, "Top") ?: side(config.insetBlockStart, shares?.insetBlockStart, "InsetBlockStart"),
                side(config.end, shares?.right, "Right"),
                side(config.bottom, shares?.bottom, "Bottom") ?: side(config.insetBlockEnd, shares?.insetBlockEnd, "InsetBlockEnd"))
            if (!first && (mount.left ?: mount.right) == null || !first && (mount.top ?: mount.bottom) == null) return null
            if (mount.stretched && (child._tag?.lowercase() in CONTROLS || child.properties.any {
                    (it.type.startsWith("Min") || it.type.startsWith("Max")) &&
                        word(it.type) !in setOf("none", "auto") && (extractLength(it.data) as? LengthValue.Exact)?.px != 0.0 })) return null
            return mount
        }

        /** The inset [type] when it holds an expression that is no sum of a share and px. */
        private fun math(child: IRComponent, type: String): Side? {
            val text = (extractLength(child.properties.lastOrNull { it.type == type }?.data ?: return null) as? LengthValue.Calc)?.expression ?: return null
            if (LengthShare.px(text, 100f) != null) return Side(0f, 0f, text)
            PropertyTracker.markUnhandled("$type[math]")
            IRLog.warn("AbsoluteMount", "$type: $text is not read, auto")
            return null
        }
    }
}
