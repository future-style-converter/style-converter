package com.styleconverter.runtime.layout.position

// Wave 60 (U13) — one absolute child as AbsoluteLayer places it: its insets, and which of
// its sizes the insets decide (CSS 2.1 §10.3.7 and §10.6.4). Null for a child whose place
// or size needs more than that; its whole host then stays with the older branch:
//   - a flow-relative inset, `fixed`, a negative z-index that no stacking context of the host holds;
//   - no inset on an axis (the static position), unless nothing of the host stands before it or a marker reports it (StaticPlace);
//   - auto margins of a table, which is as wide and high as its content between two insets, logical ones whose side
//     depends on a direction or a writing mode, and those that a media block sets or takes back;
//   - a size keyword other than fit-content, a ratio, and a minimum or maximum of a stretched box that is not known in px (AbsoluteLimits);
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
    /** `max-width: P%` of a box that shrinks to fit. The layer sets that limit: the box itself knows only the width it is given, and would take the share of that. */
    private val most: Side? = null, private val bands: Float = 0f,
) {
    /** Auto margins that share what is left between two insets and a size (CSS 2.1 §10.3.7, §10.6.4): at the start, at the end. */
    var autoX: Pair<Boolean, Boolean> = NONE
        private set
    var autoY: Pair<Boolean, Boolean> = NONE
        private set

    /** What is drawn: its static place is the layer's business. */
    val drawn: IRComponent = if (child.staticPlace == null) child else child.copy(staticPlace = null)

    /** The least and the largest size of a box that two insets stretch (CSS 2.1 §10.4, §10.7). */
    var limitsX: AbsoluteLimits = AbsoluteLimits.NONE
        private set
    var limitsY: AbsoluteLimits = AbsoluteLimits.NONE
        private set

    /** Its negative side margins in px, left and right (≤ 0), which the layer has taken over: the box stands further out by them
     *  and has more room (CSS 2.1 §10.3.7). Left on the box, NegativeSideMargin would make it wider, as a block in the flow. */
    var pullX: Pair<Float, Float> = 0f to 0f
        private set

    /** Painted under the flow content of the host (AbsoluteLayer.standsUnder). */
    var under = false

    /** No line in it may break (AbsoluteLayer.isUnbroken). */
    var unbroken = false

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

    /** What the child says about one of its sizes; [HUG]: `fit-content`, as wide or high as its content between two insets as well. */
    enum class Extent { AUTO, PX, SHARE, HUG }

    val width = extent("Width", "InlineSize")
    val height = extent("Height", "BlockSize")
    /** `max-width: P%`. */
    val shareOfMost = extent("MaxWidth", "MaxInlineSize") == Extent.SHARE
    /** The largest width of the box with its margins in a containing block of [room] px (CSS 2.1 §10.4), or null. */
    fun most(room: Int, density: Density): Int? =
        // A calc() below 0 is 0 (css-values-4 §10.12); a margin that stayed on the box (in %) may still take more than it has.
        most?.let { (it.of(room, density).coerceAtLeast(0) + with(density) { bands.dp.roundToPx() }).coerceAtLeast(0) }
    private val stretched = width == Extent.AUTO && left != null && right != null ||
        height == Extent.AUTO && top != null && bottom != null

    private fun extent(vararg names: String): Extent = when (
        child.properties.lastOrNull { it.type in names }?.let { extractLength(it.data) }) {
        null, LengthValue.Auto -> Extent.AUTO
        is LengthValue.Exact -> Extent.PX
        FIT -> Extent.HUG
        else -> Extent.SHARE
    }

    companion object {
        private val NONE = false to false
        private val FIT = LengthValue.Intrinsic(LengthValue.IntrinsicKind.FIT_CONTENT)

        /** The left or top margin of a box that leaves [free] px, which may be negative. Across, a box that is too wide keeps its start edge,
         *  the right one in a host that is [rtl]; down, it hangs out at both ends. */
        fun startMargin(auto: Pair<Boolean, Boolean>, free: Int, across: Boolean, rtl: Boolean = false): Int = when {
            !auto.first -> 0
            !auto.second -> free
            across && free < 0 -> if (rtl) free else 0
            else -> free / 2
        }

        private val MOST = setOf("MaxWidth", "MaxInlineSize")

        /** A `max-width` that is a share, as a side of the containing block. */
        private fun mostOf(child: IRComponent): Side? {
            val said = child.properties.lastOrNull { it.type in MOST } ?: return null
            return when (val length = extractLength(said.data)) {
                is LengthValue.Relative -> if (length.unit == LengthUnit.PERCENT) Side(0f, (length.value / 100).toFloat()) else null
                is LengthValue.Calc -> math(child, said.type)
                else -> null
            }
        }

        /** What stands around the content of [child] and is not in its `max-width`: margins, and in a content box padding and border too. */
        private fun bandsOf(child: IRComponent, isBorderBox: Boolean): Float = listOf("Left", "Right").flatMap { s ->
            listOf("Margin$s") + if (isBorderBox) emptyList() else listOf("Padding$s", "Border${s}Width") }.sumOf { type ->
            (child.properties.lastOrNull { it.type == type }?.let { extractLength(it.data) as? LengthValue.Exact }?.px ?: 0.0).toDouble() }.toFloat()

        private val SIDES = setOf("Top", "Right", "Bottom", "Left", "InsetBlockStart", "InsetBlockEnd")
        /** The sides of these depend on `direction`, which the child may inherit. */
        private val INLINE = setOf("InsetInlineStart", "InsetInlineEnd")
        private val FONT_UNITS = setOf(LengthUnit.EM, LengthUnit.EX, LengthUnit.CH, LengthUnit.IC, LengthUnit.CAP, LengthUnit.LH)
        private val CONTROLS = setOf("button", "input", "select", "textarea", "progress", "meter", "img", "video", "canvas", "iframe")
        private val SIDE_MARGINS = setOf("MarginLeft", "MarginRight")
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
                        p.type in SIZES && extractLength(p.data).let {
                            it !is LengthValue.Auto && it !is LengthValue.Exact && it !is LengthValue.Relative && it != FIT } }) return null
            // Its box is rounded to whole pixels and its text hangs out at the left, the end of the line.
            if (word("Direction") == "rtl" && word("WhiteSpace") == "pre" && !child._text.isNullOrEmpty()) return null
            val config = PositionExtractor.extractPositionConfig(child.properties.map { it.type to it.data })
            val shares = config.percent
            fun side(px: Dp?, percent: Float?, type: String) =
                percent?.let { Side(shares?.offsets?.get(type) ?: 0f, it / 100f) } ?: px?.let { Side(it.value, 0f) } ?: math(child, type)
            // Placed by the layer and nowhere else: the box itself keeps no inset.
            val left = side(config.start, shares?.left, "Left")
            val right = side(config.end, shares?.right, "Right")
            val top = side(config.top, shares?.top, "Top") ?: side(config.insetBlockStart, shares?.insetBlockStart, "InsetBlockStart")
            val bottom = side(config.bottom, shares?.bottom, "Bottom") ?: side(config.insetBlockEnd, shares?.insetBlockEnd, "InsetBlockEnd")
            val autos = child.properties.filter { it.type.startsWith("Margin") && word(it.type) == "auto" }.mapTo(HashSet()) { it.type }
            val isTable = word("Display")?.contains("table") == true || child._tag?.lowercase() == "table"
            // Which side a logical inline margin is on depends on `direction`, which the child may inherit.
            if (autos.isNotEmpty() && (isTable || autos.any { it.startsWith("MarginInline") } && !autos.containsAll(setOf("MarginInlineStart", "MarginInlineEnd")) ||
                    autos.any { it.startsWith("MarginInline") || it.startsWith("MarginBlock") } && (word("WritingMode") ?: "horizontal_tb").replace('-', '_') != "horizontal_tb")) return null
            // Read from the base only: a margin of a media block is not known here (a lifted box has its blocks merged already).
            if (child.media.any { m -> m.properties.any { it.type.startsWith("Margin") && (autos.isNotEmpty() || ValueExtractors.extractKeyword(it.data)?.lowercase() == "auto") } }) return null
            fun said(vararg types: String) = child.properties.lastOrNull { it.type in types }?.let { extractLength(it.data) } ?: LengthValue.Auto
            val wide = said("Width", "InlineSize")
            val hugs = wide == FIT || (left == null || right == null) && wide is LengthValue.Auto
            // Read from the base only, as the auto margins above; one in a media block leaves them all to the box.
            val pulled = if (child.media.any { m -> m.properties.any { it.type in SIDE_MARGINS || it.type.startsWith("MarginInline") } }) emptyMap()
                else SIDE_MARGINS.associateWith { ((said(it) as? LengthValue.Exact)?.px ?: 0.0).toFloat() }.filterValues { it < 0f }
            val rest = if (pulled.isEmpty()) child else child.copy(properties = child.properties.filterNot { it.type in pulled })
            val isBorderBox = word("BoxSizing")?.replace('-', '_') == "border_box"
            // The limits of a stretched axis are the layer's: it hands the box the size it stretches to.
            val limitsX = (if (wide is LengthValue.Auto && left != null && right != null) AbsoluteLimits.across(rest, isBorderBox) else AbsoluteLimits.NONE) ?: return null
            val limitsY = (if (said("Height", "BlockSize") is LengthValue.Auto && top != null && bottom != null) AbsoluteLimits.down(child, isBorderBox) else AbsoluteLimits.NONE) ?: return null
            val limited = limitsX.types + limitsY.types
            val most = if (hugs) mostOf(child) else null
            fun unplaced(list: List<com.styleconverter.runtime.core.ir.IRProperty>) = list.filterNot { it.type in SIDES || it.type in limited || it.type in pulled || most != null && it.type in MOST ||
                it.type.startsWith("Margin") && ValueExtractors.extractKeyword(it.data)?.lowercase() == "auto" }
            // Nor does a block of its own bring one back: AncestorLift laid the media blocks in force over the base.
            val mount = AbsoluteMount(child.copy(properties = unplaced(child.properties),
                    media = child.media.map { it.copy(properties = unplaced(it.properties)) },
                    handedDown = child.handedDown?.let { it.copy(own = unplaced(it.own)) }),
                left, top, right, bottom, most, bandsOf(rest, isBorderBox))
            mount.pullX = (pulled["MarginLeft"] ?: 0f) to (pulled["MarginRight"] ?: 0f)
            mount.limitsX = limitsX
            mount.limitsY = limitsY
            // Without a size and a limit the insets stretch the box: nothing is left, and an auto margin is 0 as in a box with one inset.
            if (left != null && right != null)
                mount.autoX = ("MarginLeft" in autos || "MarginInlineStart" in autos) to ("MarginRight" in autos || "MarginInlineEnd" in autos)
            if (top != null && bottom != null)
                mount.autoY = ("MarginTop" in autos || "MarginBlockStart" in autos) to ("MarginBottom" in autos || "MarginBlockEnd" in autos)
            // Wave 62: a box that left its wrapper finds its static place by itself (StaticPlace).
            val place = child.staticPlace
            if (!first && place?.x != true && (mount.left ?: mount.right) == null ||
                !first && place?.y != true && (mount.top ?: mount.bottom) == null) return null
            if (mount.stretched && child._tag?.lowercase() in CONTROLS) return null
            return mount
        }

        /** The inset [type] when it holds an expression that is no sum of a share and px. */
        internal fun math(child: IRComponent, type: String): Side? {
            val text = (extractLength(child.properties.lastOrNull { it.type == type }?.data ?: return null) as? LengthValue.Calc)?.expression ?: return null
            if (LengthShare.px(text, 100f) != null) return Side(0f, 0f, text)
            PropertyTracker.markUnhandled("$type[math]")
            IRLog.warn("AbsoluteMount", "$type: $text is not read, auto")
            return null
        }
    }
}
