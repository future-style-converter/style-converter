package com.styleconverter.runtime.layout.flexbox

// ── Wave 60 — a flex item for the line that is solved while measuring ────
//
// What FlexFlowLayout has to know of an item before it can measure it: its sizes
// in the main and in the cross axis (css-flexbox-1 §9.2), its flex factors, its own
// alignment and its `auto` margins. All sizes are OUTER sizes: margin, border and
// padding are part of what the item's modifiers take from the constraints.
//
// Pure over the wire. Pinned by FlexFlowItemTest on documents of the corpus.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.placement.ItemPlacementExtractor
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.types.LengthUnit
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.variables.LengthShare
import com.styleconverter.runtime.core.types.extractLength
import com.styleconverter.runtime.images.ReplacedImageContent

/**
 * A size that is px, a share of the container's content box, or both added.
 * @param math what is no such sum, `max(70px, 30%)`: it comes on top, and only the container's size tells its px.
 * @param scale pixels of the screen in one css px of [math]; [px] has them already.
 */
internal data class FlexFlowSize(val px: Float, val share: Float = 0f, val math: String? = null, private val scale: Float = 1f) {
    /** In px; null for a share of an unknown container. `calc(100% - 500px)` is never less than 0. */
    fun used(container: Float?): Float? = when {
        math != null -> container?.let { c -> LengthShare.px(math, c / scale)?.let { it.coerceAtLeast(0f) * scale + px } }
        share == 0f -> px
        else -> container?.let { (it * share + px).coerceAtLeast(0f) }
    }

    fun scaled(density: Float) = copy(px = px * density, scale = scale * density)
}

internal data class FlexFlowItem(
    /** `flex-basis`, else the main size; null is the content's. */
    val basis: FlexFlowSize?,
    val grow: Float,
    val shrink: Float,
    /** The declared main size, for the box's own widest and least width. */
    val main: FlexFlowSize?,
    /** null is `auto`: the content's least size (§4.5). */
    val minMain: FlexFlowSize?,
    val maxMain: FlexFlowSize?,
    val align: Align,
    /** The cross size comes from the content, so `stretch` may set it. */
    val crossAuto: Boolean,
    val maxCross: FlexFlowSize?,
    val mainAuto: FlexAutoMargins.Ends,
    val crossAutoMargins: FlexAutoMargins.Ends,
    /** The layout sets the main size: the child is drawn without its own. */
    val component: IRComponent,
    /** `white-space: nowrap`: the least width of its content is the whole line (§4.5). */
    val unbroken: Boolean = false,
    /** Its basis is not the content's, which may be larger. */
    val declaresBasis: Boolean = false,
    /** `height: 55%` in a row: a part of the container's height, not of the line's (CSS 2.1 §10.5). */
    val crossShare: Boolean = false,
    /** The least width of a content that is known without asking: a picture's own width (css-flexbox-1 §4.5). */
    val content: Float? = null,
    /** Its negative side margins: the view does not take them off when it is asked how wide it wants to be (NegativeSideMargin). */
    val pulled: Float = 0f,
) {
    /** The sizes as pixels of a screen with [density] of them in a css px, the unit of the layout. */
    fun scaled(density: Float): FlexFlowItem = if (density == 1f) this else copy(
        basis = basis?.scaled(density), main = main?.scaled(density), minMain = minMain?.scaled(density),
        maxMain = maxMain?.scaled(density), maxCross = maxCross?.scaled(density), content = content?.times(density), pulled = pulled * density)

    enum class Align { STRETCH, START, END, CENTER, BASELINE }

    companion object {
        private val WIDTHS = Axis("Width", "InlineSize", "MinWidth", "MinInlineSize", "MaxWidth", "MaxInlineSize",
            listOf("Left", "Right"), "OverflowX")
        private val HEIGHTS = Axis("Height", "BlockSize", "MinHeight", "MinBlockSize", "MaxHeight", "MaxBlockSize",
            listOf("Top", "Bottom"), "OverflowY")

        private data class Axis(val size: String, val logical: String, val min: String, val minLogical: String,
                                val max: String, val maxLogical: String, val sides: List<String>, val overflow: String) {
            val sizes get() = setOf(size, logical, min, minLogical, max, maxLogical)
        }

        /** [child] as an item of a [row] (or column) whose items align as [alignItems]. */
        fun of(child: IRComponent, row: Boolean, alignItems: Align, inheritedWhiteSpace: String? = null, rtl: Boolean = false,
               ratio: Float? = null, natural: Float? = null): FlexFlowItem {
            val p = child.properties
            val main = if (row) WIDTHS else HEIGHTS
            val cross = if (row) HEIGHTS else WIDTHS
            val flex = ItemPlacementExtractor.extract(p).flex
            val declared = size(p, main, main.size, main.logical)
            val basis = flex.basisPx?.let { outer(p, main, it.toFloat(), 0f) }
                ?: flex.basisPercent?.let { outer(p, main, 0f, it.toFloat() / 100f) }
                // `flex: 0 0 calc(100% - 500px)`: a sum, as a width may be one.
                ?: size(p, main, "FlexBasis").takeIf { extractLength(p.lastOrNull { q -> q.type == "FlexBasis" }?.data) is LengthValue.Calc }
                ?: declared
            val scrolls = ValueExtractors.extractKeyword(p.lastOrNull { it.type == main.overflow }?.data)
                ?.uppercase().let { it != null && it != "VISIBLE" && it != "CLIP" }
            val replaced = ReplacedImageContent.isCandidate(child)
            // Wave 60, round 5: a picture with a width in px shrinks and grows like any item. Its least width is the
            // one its height gives it by its ratio, no more than the declared one (css-flexbox-1 §4.5).
            val height = p.lastOrNull { it.type == "Height" }?.let { extractLength(it.data) as? LengthValue.Exact }?.px?.toFloat()
            // Without a width but with a basis (`flex: 1`) it takes its width from the line too.
            // Round 7: a share of the row too (`width: 40%`); drawn inside a box of its own width it counted the share from that.
            val shared = row && replaced && declared != null && declared.share > 0f && natural != null
            val pictured = row && replaced && (declared?.share == 0f || shared || declared == null && basis != null)
            val byHeight = if (ratio != null && height != null) height * ratio + outsidePx(p, main) else null
            val least = if (!pictured || shared) null else declared?.px?.let { minOf(it, byHeight ?: it) } ?: byHeight
            // Any other picture keeps its own size and ratio: only its place is the line's.
            val sized = row && !replaced
            val own = FlexAutoMargins.ends(child, horizontal = row, rtl = rtl)
            val across = FlexAutoMargins.ends(child, horizontal = !row, rtl = rtl)
            val drawn = p.filterNot {
                (sized && it.type in main.sizes) || (isAutoMargin(it) && (own.count + across.count) > 0)
            }
            // The line gives the picture its width; the declared one would stand in the way.
            val shown = if (!pictured) child else child.copy(properties = filled(drawn, height))
            return FlexFlowItem(
                basis = if (replaced && !pictured) null else basis,
                grow = if (replaced && !pictured) 0f else flex.grow,
                shrink = if (replaced && !pictured) 0f else flex.shrink,
                main = if (replaced && !pictured) null else declared,
                minMain = size(p, main, main.min, main.minLogical) ?: least?.let { FlexFlowSize(it) } ?: if (scrolls) FlexFlowSize(outsidePx(p, main)) else null,
                maxMain = size(p, main, main.max, main.maxLogical),
                align = when (ItemPlacementExtractor.alignSelf(p)) {
                    ComponentRenderer.AlignSelf.AUTO -> alignItems
                    ComponentRenderer.AlignSelf.STRETCH -> Align.STRETCH
                    ComponentRenderer.AlignSelf.FLEX_START -> Align.START
                    ComponentRenderer.AlignSelf.FLEX_END -> Align.END
                    ComponentRenderer.AlignSelf.CENTER -> Align.CENTER
                    ComponentRenderer.AlignSelf.BASELINE -> Align.BASELINE
                },
                crossAuto = across.count == 0 && !replaced && p.none {
                    (it.type == cross.size || it.type == cross.logical) && extractLength(it.data) !is LengthValue.Auto
                } && p.none { it.type == "AspectRatio" },
                maxCross = size(p, cross, cross.max, cross.maxLogical),
                mainAuto = own,
                crossAutoMargins = across,
                component = if (pictured) shown else if (drawn.size == p.size) child else child.copy(properties = drawn),
                declaresBasis = basis != null && !replaced,
                content = if (shared) byHeight ?: (natural!! + outsidePx(p, main)) else null,
                crossShare = (size(p, cross, cross.size, cross.logical)?.share ?: 0f) != 0f,
                pulled = if (row) WIDTHS.sides.sumOf { minOf(0f, px(p, "Margin$it", "Margin${LOGICAL[it]}")).toDouble() }.toFloat() else 0f,
                unbroken = (whiteSpace(child) ?: inheritedWhiteSpace) in setOf("NOWRAP", "PRE") &&
                    child.children.orEmpty().none(::wrapsAgain),
            )
        }

        /** [p] of a picture as wide as its item; its frame is part of that, so also of its [height]. */
        private fun filled(p: List<IRProperty>, height: Float?): List<IRProperty> {
            // The line's width holds the margins already: they are not given back (ContainerShare.marginBand).
            val kept = p.filterNot { it.type in WIDTHS.sizes } + IRProperty("Width", kotlinx.serialization.json.JsonObject(
                com.styleconverter.runtime.table.TableCellContent.FULL + (OF_ITEM to kotlinx.serialization.json.JsonPrimitive(true))))
            val frame = outer(p, HEIGHTS, 0f, 0f).px - margins(p, HEIGHTS)
            val across = outer(p, WIDTHS, 0f, 0f).px - margins(p, WIDTHS)
            if (frame == 0f && across == 0f || isBorderBox(p)) return kept
            return kept.filterNot { it.type == "Height" && height != null || it.type == "BoxSizing" } + listOfNotNull(
                IRProperty("BoxSizing", kotlinx.serialization.json.JsonPrimitive("BORDER_BOX")),
                height?.let { IRProperty("Height", com.styleconverter.runtime.widgets.DevolvedSelect.length((it + frame).toDouble())) })
        }

        private const val OF_ITEM = "ofItem"

        /** Is this width all that the item's margins leave? Only this runtime writes it, no document has it. */
        fun fillsItem(width: kotlinx.serialization.json.JsonElement?): Boolean = (width as? kotlinx.serialization.json.JsonObject)?.containsKey(OF_ITEM) == true

        private fun isBorderBox(p: List<IRProperty>) = ValueExtractors.extractKeyword(p.lastOrNull { it.type == "BoxSizing" }?.data)
            ?.uppercase()?.replace('-', '_') == "BORDER_BOX"

        private fun whiteSpace(c: IRComponent) =
            ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == "WhiteSpace" }?.data)?.uppercase()

        private fun wrapsAgain(c: IRComponent): Boolean = whiteSpace(c) != null || c.children.orEmpty().any(::wrapsAgain)

        private fun size(p: List<IRProperty>, axis: Axis, vararg names: String): FlexFlowSize? {
            val data = p.lastOrNull { it.type in names }?.data ?: return null
            val value = extractLength(data)
            return when {
                value is LengthValue.Exact -> outer(p, axis, value.px.toFloat(), 0f)
                value is LengthValue.Relative && value.unit == LengthUnit.PERCENT -> outer(p, axis, 0f, value.value.toFloat() / 100f)
                value is LengthValue.Calc -> LengthShare.split(value.expression)?.let { outer(p, axis, it.px, it.share) }
                    // `max(70px, 30%)`: what stands around it is known, the size itself when the line is.
                    ?: value.expression.takeIf { LengthShare.px(it, 100f) != null }?.let { outer(p, axis, 0f, 1f).copy(share = 0f, math = it) }
                value is LengthValue.Relative -> value.pxFallback?.let { outer(p, axis, it.toFloat(), 0f) }
                else -> null
            }
        }

        /** The margin box of a declared size (css-sizing-3 §3.3). */
        private fun outer(p: List<IRProperty>, axis: Axis, px: Float, share: Float): FlexFlowSize {
            val borderBox = isBorderBox(p)
            val frame = axis.sides.sumOf { side ->
                (px(p, "Padding$side", "Padding${LOGICAL[side]}").coerceAtLeast(0f) + border(p, side)).toDouble()
            }.toFloat()
            // A border box is never smaller than its frame.
            val box = if (borderBox) { if (share == 0f) maxOf(px, frame) else px } else px + frame
            return FlexFlowSize(box + margins(p, axis), share)
        }

        /** Everything around the content: the least an item with `overflow: hidden` can be. */
        private fun outsidePx(p: List<IRProperty>, axis: Axis): Float = outer(p, axis, 0f, 0f).px

        private fun margins(p: List<IRProperty>, axis: Axis) = axis.sides.sumOf { px(p, "Margin$it", "Margin${LOGICAL[it]}").toDouble() }.toFloat()

        /** The flow-relative names of the sides, for text from left to right (css-logical-1 §4). */
        private val LOGICAL = mapOf("Left" to "InlineStart", "Right" to "InlineEnd", "Top" to "BlockStart", "Bottom" to "BlockEnd")

        private fun px(p: List<IRProperty>, vararg types: String): Float =
            p.lastOrNull { it.type in types }?.let { ValueExtractors.extractDp(it.data)?.value } ?: 0f

        private fun border(p: List<IRProperty>, side: String): Float {
            val style = ValueExtractors.extractKeyword(p.lastOrNull { it.type == "Border${side}Style" }?.data)?.uppercase()
            if (style == null || style == "NONE" || style == "HIDDEN") return 0f
            val width = p.lastOrNull { it.type == "Border${side}Width" } ?: return 3f
            return ValueExtractors.extractBorderWidth(width.data)?.value ?: 0f
        }

        private val MARGINS = setOf("MarginLeft", "MarginRight", "MarginTop", "MarginBottom",
            "MarginInlineStart", "MarginInlineEnd", "MarginBlockStart", "MarginBlockEnd")

        private fun isAutoMargin(p: IRProperty) =
            p.type in MARGINS && ValueExtractors.extractKeyword(p.data)?.equals("auto", ignoreCase = true) == true
    }
}
