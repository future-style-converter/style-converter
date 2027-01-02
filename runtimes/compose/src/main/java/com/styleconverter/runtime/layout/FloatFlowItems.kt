package com.styleconverter.runtime.layout

// Wave 60 (floats, step S4). What one child of a float host is for the calculator
// (FloatItem.Kind), read off its declarations. The renderer draws a `Block` with the band it
// is given, so a child is one only when every line in it can be shortened.
//
// Twin: layout/FloatFlowItems.swift on SwiftUI.

import com.styleconverter.runtime.borders.sides.BorderSideConfig
import com.styleconverter.runtime.borders.sides.BorderSideExtractor
import com.styleconverter.runtime.core.ir.AnonymousLine
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRRun
import com.styleconverter.runtime.core.renderer.ComponentRenderer
import com.styleconverter.runtime.core.renderer.InlineRunPlan
import com.styleconverter.runtime.core.types.LengthUnit
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.images.ReplacedImageContent
import com.styleconverter.runtime.lists.ListItemMarkerGate
import com.styleconverter.runtime.lists.ListStyleExtractor
import com.styleconverter.runtime.lists.ListStyleUaRule
import com.styleconverter.runtime.sizing.SizingExtractor
import com.styleconverter.runtime.spacing.MarginExtractor
import com.styleconverter.runtime.spacing.MarginValue
import com.styleconverter.runtime.spacing.PaddingExtractor
import com.styleconverter.runtime.spacing.SpacingContext
import com.styleconverter.runtime.spacing.resolveToDp
import com.styleconverter.runtime.typography.inline.LinePieces
import com.styleconverter.runtime.typography.inline.StackedRunText
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal object FloatFlowItems {

    /** A keyword as declared, upper case with underscores; null when it is not declared. */
    fun word(properties: List<IRProperty>, type: String): String? =
        ValueExtractors.extractKeyword(properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')

    /** Is [child] a float? An absolute box is none, whatever it says (CSS 2.1 §9.7). */
    fun floats(child: IRComponent): Boolean = (word(child.properties, "Float") ?: "NONE") != "NONE" &&
        !ComponentRenderer.isOutOfFlowChild(child.properties) && AnonymousLine.display(child) != "NONE"

    /** The side [child] floats to, counted from the start of the line of a block with this direction (FloatMirror), or null. */
    fun edge(child: IRComponent, rtl: Boolean = false): FloatEdge? = if (!floats(child)) null
        else if (FloatMirror.isAtEnd(word(child.properties, "Float").orEmpty(), rtl)) FloatEdge.RIGHT else FloatEdge.LEFT

    fun isRtl(properties: List<IRProperty>): Boolean = word(properties, "Direction") == "RTL"

    /** Does [child] hold floats that may reach past its end (CSS 2.1 §9.5)? Only a plain block does, or a line with a float in it. */
    fun handsOut(child: IRComponent): Boolean {
        fun within(c: IRComponent): Boolean = c.children.orEmpty().any { floats(it) || LinePieces.isInline(it) && !LinePieces.isAtom(it) && within(it) }
        if (FloatFlowHost.isLine(child)) return within(child)
        return child.flowsAroundFloats && !child.holdsFloats && !floats(child) && !isBox(child) && !ComponentRenderer.isOutOfFlowChild(child.properties) &&
            AnonymousLine.display(child) in setOf(null, "BLOCK", "LIST_ITEM")
    }

    /** Why a host with this child keeps its old layout; null when the child can be placed. */
    fun refusal(child: IRComponent): String? {
        if (child.selectors.isNotEmpty() || child.media.isNotEmpty()) return "selectors"
        if (floats(child) && child.properties.any { it.type == "ShapeOutside" } &&
            word(child.properties, "ShapeOutside") !in setOf("NONE", "MARGIN_BOX") && shape(child, 100.0, 1f, false) == null) return "shape-outside"
        val margin = MarginExtractor.extract(pairs(child)).resolve(isRtl = false)
        fun negative(side: MarginValue?) = ((side as? MarginValue.Length)?.value as? LengthValue.Exact)?.let { v -> v.px < 0 } == true
        if (negative(margin.top) || negative(margin.bottom) || (negative(margin.left) || negative(margin.right)) && pulled(child) == null && !isWidened(child))
            return "negative-margin"
        if (LinePieces.isInline(child)) return "inline-child"
        return null
    }

    /** Wave 60, round 8: how much less room a float takes for its negative side margins (CSS 2.1 §9.5.1 counts with the
     *  margin box), in css px; null for any other box, and for a float that they take away as a whole. */
    fun pulled(child: IRComponent): Double? {
        val own = com.styleconverter.runtime.widgets.StyledControl.px(child.properties, "Width")?.takeIf { floats(child) } ?: return null
        val sides = edges(child, 0.0).first
        return (minOf(0.0, sides.left) + minOf(0.0, sides.right)).takeIf { own + it > 0 }
    }

    /** Round 10: a block without a width that negative side margins make wider than its line, the figure that runs to the edges of
     *  a padded article (CSS 2.1 §10.3.3). Its view takes the wider line (NegativeSideMargin); a box beside floats would not. */
    private fun isWidened(child: IRComponent): Boolean = !floats(child) && !isBox(child) && !hugs(child) && !LinePieces.isInline(child)

    fun kind(child: IRComponent, list: IRComponent, inherited: List<IRProperty>): FloatItem.Kind {
        edge(child, isRtl(inherited))?.let { return FloatItem.Kind.Float(it) }
        // A marker in the first line is the list code's; one outside hangs in front of it (ListMarkerOutsideHang).
        if (showsMarker(child, list, inherited) && !hangsMarker(child, list, inherited)) return FloatItem.Kind.Below("marker")
        if (isBox(child)) return FloatItem.Kind.Box
        return tooStiff(child, inherited)?.let { FloatItem.Kind.Below(it) } ?: FloatItem.Kind.Block
    }

    /** Has a width of its own, or one that shrinks to its content: it says so itself. */
    fun hugs(child: IRComponent): Boolean = KnownWidth.declares(child.properties) || com.styleconverter.runtime.widgets.ButtonContent.hugs(child.properties) || ReplacedImageContent.isCandidate(child) ||
        child._tag?.lowercase().let { it == "table" && AnonymousLine.display(child) == null || it in CONTROLS } ||
        AnonymousLine.display(child) == "TABLE"

    private fun pairs(c: IRComponent) = c.properties.map { it.type to it.data }

    /** The side margins, and border plus padding, in px; percentages are of the host's width (CSS 2.1 §8.3, §8.4).
     *  An `auto` side margin is the view's own business: the block gets the whole line. */
    fun edges(child: IRComponent, width: Double, rtl: Boolean = false): Pair<FloatFlowEdges, FloatFlowEdges> {
        val context = SpacingContext(parentWidthPx = width.toFloat())
        fun px(value: LengthValue?) = resolveToDp(value, context).value.toDouble()
        fun band(side: BorderSideConfig) = if (side.hasBorder) side.width?.value?.toDouble() ?: 0.0 else 0.0
        val margin = MarginExtractor.extract(pairs(child)).resolve(isRtl = rtl)
        // Wave 64: the 40px of a list are the browser's. Without them its items went round a float that they stand clear of.
        val turned = if (rtl) listOf(IRProperty("Direction", JsonPrimitive("RTL"))) else emptyList()
        val padding = PaddingExtractor.extract(ListStyleUaRule.apply(child._tag, child.properties, turned + child.properties).map { it.type to it.data }).resolve(isRtl = rtl)
        val border = BorderSideExtractor.extractBorderConfig(pairs(child))
        return FloatFlowEdges(right = px((margin.right as? MarginValue.Length)?.value), left = px((margin.left as? MarginValue.Length)?.value)) to
            FloatFlowEdges(px(padding.top) + band(border.top), px(padding.right) + band(border.end),
                px(padding.bottom) + band(border.bottom), px(padding.left) + band(border.start))
    }

    /** The declared `shape-outside` of a float, or null for none and for one FloatShape does not read. */
    fun shape(child: IRComponent, width: Double, density: Float, rtl: Boolean): FloatShape.Source? {
        val data = child.properties.lastOrNull { it.type == "ShapeOutside" }?.data as? JsonObject ?: return null
        val text = (listOf("shape", "value").firstNotNullOfOrNull { data[it] } as? JsonPrimitive)?.contentOrNull ?: return null
        if (!FloatShape.reads(text)) return null
        fun number(type: String) = child.properties.lastOrNull { it.type == type }?.data
        val (margins, insets) = edges(child, width, rtl)
        return FloatShape.Source(text, margin = number("ShapeMargin")?.let { ValueExtractors.extractDp(it)?.value }?.toDouble() ?: 0.0,
            threshold = number("ShapeImageThreshold")?.let { ValueExtractors.extractFloat(it) }?.toDouble() ?: 0.0, unit = density.toDouble(),
            left = margins.left + insets.left, top = margins.top + insets.top, right = margins.right + insets.right, bottom = margins.bottom + insets.bottom, mirrored = rtl)
    }

    /** `max-width` in per cent of a float, as the width of its margin box; null when it has none. Its view would count
     *  it from the page: this layout knows the block it floats in (CSS 2.1 §10.4). */
    fun limit(child: IRComponent, width: Double): Double? {
        val most = SizingExtractor.extractSizingConfig(pairs(child)).let { it.maxWidth ?: it.maxInlineSize } as? LengthValue.Relative
        if (most?.unit != LengthUnit.PERCENT) return null
        val (margins, insets) = edges(child, width)
        return resolveToDp(most, SpacingContext(parentWidthPx = width.toFloat())).value + margins.across +
            if (isBorderBox(child)) 0.0 else insets.across
    }

    /** How wide the margin box of a float is when only sizes are asked for: [widest] is its content's. */
    fun askedWidth(child: IRComponent, widest: Int, room: Int, density: Float): Int {
        val own = share(child)?.let { part ->
            val (margins, insets) = edges(child, room.toDouble() / density)
            (part * room + (margins.across + if (isBorderBox(child)) 0.0 else insets.across) * density).toInt()
        } ?: widest
        val most = limit(child, room.toDouble() / density)?.let { (it * density).toInt() } ?: room
        return minOf(own, most, room)
    }

    fun isBorderBox(child: IRComponent): Boolean = word(child.properties, "BoxSizing") == "BORDER_BOX"

    /** `width` in per cent as a share of the host's, or null. The widest line of such a box says nothing about it. */
    fun share(child: IRComponent): Double? =
        (SizingExtractor.extractSizingConfig(pairs(child)).let { it.width ?: it.inlineSize } as? LengthValue.Relative)
            ?.takeIf { it.unit == LengthUnit.PERCENT }?.let { it.value / 100 }

    private val CONTROLS = setOf("button", "input", "select", "textarea", "meter", "progress")
    private val CONTEXTS = setOf("FLOW_ROOT", "FLOW_ROOT_LIST_ITEM", "FLEX", "GRID", "TABLE")
    private val CUTS = setOf("TextOverflow", "LineClamp", "MaxLines")
    private val KEPT = setOf("PRE", "PRE_WRAP", "PRE_LINE")

    private fun hasTab(box: IRComponent): Boolean = '\t' in box._text.orEmpty() || box.runs.orEmpty().any { '\t' in it.text.orEmpty() } || box.children.orEmpty().any(::hasTab)

    /** §9.5: a table, a replaced element or a formatting context does not overlap a float. */
    fun isBox(child: IRComponent): Boolean {
        val tag = child._tag?.lowercase()
        val display = AnonymousLine.display(child)
        if (ReplacedImageContent.isCandidate(child) || tag in CONTROLS || tag in setOf("hr", "fieldset") || tag == "table" && display == null) return true
        if (display in CONTEXTS) return true
        return listOf("Overflow", "OverflowX", "OverflowY").any { word(child.properties, it) !in setOf(null, "VISIBLE", "CLIP") } ||
            listOf("ColumnCount", "ColumnWidth").any { t -> child.properties.any { it.type == t } && word(child.properties, t) != "AUTO" } ||
            child.properties.any { it.type == "Contain" } && word(child.properties, "Contain") != "NONE"
    }

    /** Why the lines in this block cannot be shortened, or null when they can. */
    private fun tooStiff(child: IRComponent, inherited: List<IRProperty>): String? {
        // Wave 64: words that all have their place (the reader's right-to-left lines) make no line beside a float.
        val own = child.children.orEmpty()
        if (own.isNotEmpty() && child.pseudos == null && child._text.isNullOrBlank() && own.all { ComponentRenderer.isOutOfFlowChild(it.properties) && hasInset(it) }) return null
        val merged = ComponentRenderer.mergeInherited(child.properties, inherited)
        // Lines of pieces know the line feeds and the spaces of `pre`, `pre-wrap` and `pre-line` (LinePieces), not a tab.
        if (word(merged, "WhiteSpace") in KEPT) { if (hasTab(child)) return "tab" }
        else if (StackedRunText.preservesSpaces(merged) || word(merged, "WhiteSpace") !in setOf(null, "NORMAL", "NOWRAP")) return "white-space"
        // The floats count from the start of the host's lines.
        if (isRtl(merged) != isRtl(inherited)) return "rtl"
        if (word(merged, "WritingMode") !in setOf(null, "HORIZONTAL_TB")) return "vertical"
        child.properties.firstOrNull { it.type in CUTS }?.let { return it.type }
        if (merged.any { it.type == "HangingPunctuation" }) return "hanging-punctuation"
        if (child.pseudos != null) return "pseudo-content"
        val kids = child.children.orEmpty()
        if (kids.isEmpty()) return null
        if (kids.any { ComponentRenderer.isOutOfFlowChild(it.properties) }) return "absolute-child"
        val down = FloatFlowHost.inheritable(merged)
        // A line of text and inline elements, cut into words (LinePieces).
        lineRuns(child)?.let { return if (makesLines(it, kids, merged)) null else "line" }
        if (!child._text.isNullOrBlank()) return "line"
        // Blocks in a block: each of them is asked again when it is laid out.
        return if (kids.any { refusal(it) != null || showsMarker(it, child, down) && !hangsMarker(it, child, down) }) "nested" else null
    }

    /** Placed from above or below: it does not stand where the flow would put it. */
    private fun hasInset(c: IRComponent): Boolean = listOf("Top", "Bottom", "InsetBlockStart", "InsetBlockEnd").any { t ->
        c.properties.any { it.type == t } && word(c.properties, t) != "AUTO" }

    /** The runs of a block that is lines only: its own, or those of its inline children; null for blocks in it. */
    fun lineRuns(box: IRComponent): List<IRRun>? = box.runs?.takeIf { it.isNotEmpty() }
        ?: box.children?.takeIf { kids -> kids.isNotEmpty() && box._text.isNullOrBlank() && kids.all(LinePieces::isInline) }?.let(AnonymousLine::runs)

    /** Can these runs be drawn piece by piece, so that each line has its own room? */
    fun makesLines(runs: List<IRRun>, members: List<IRComponent>, properties: List<IRProperty>): Boolean {
        val plan = InlineRunPlan.resolve(runs, members) ?: return false
        return plan.unreferenced.isEmpty() && LinePieces.of(plan, members, properties, rtl = false, always = true) != null
    }

    /** A list item with a visible marker: its first line belongs to the list code. */
    fun showsMarker(child: IRComponent, list: IRComponent, inherited: List<IRProperty>): Boolean {
        if (!child.markerText.isNullOrEmpty()) return true
        if (child._tag?.lowercase() != "li" || ListStyleExtractor.uaMarkerDefault(list._tag?.lowercase()) == null ||
            ListItemMarkerGate.displayTakesMarkerAway(pairs(child))) return false
        val merged = ComponentRenderer.mergeInherited(child.properties, inherited)
        return word(merged, "ListStyleType") != "NONE" || (word(merged, "ListStyleImage") ?: "NONE") != "NONE"
    }

    /** A list whose boxes paint nothing. */
    fun isBareList(list: IRComponent): Boolean = ListStyleExtractor.uaMarkerDefault(list._tag?.lowercase()) != null &&
        (listOf(list) + list.children.orEmpty()).none { box -> box.properties.any { it.type.startsWith("Background") } }

    /** Does [box] show letters and nothing under them? */
    fun isWordsOnly(box: IRComponent): Boolean = box.pseudos == null && box.attrs?.src == null && box._tag?.lowercase() !in PICTURES &&
        box.properties.none { p -> GROUNDS.any(p.type::startsWith) } && box.children.orEmpty().all(::isWordsOnly)

    private val GROUNDS = listOf("Background", "Border", "BoxShadow", "Outline", "Position", "ZIndex", "Float", "Filter", "Transform", "Opacity")
    private val PICTURES = setOf("img", "svg", "canvas", "video", "button", "input", "select", "textarea", "meter", "progress", "iframe", "hr")

    /** Is that marker outside the item (css-lists-3 §3.5)? Then the item's lines are its own. */
    fun hangsMarker(child: IRComponent, list: IRComponent, inherited: List<IRProperty>): Boolean =
        child._tag?.lowercase() == "li" && ListStyleExtractor.uaMarkerDefault(list._tag?.lowercase()) != null &&
            (word(ComponentRenderer.mergeInherited(child.properties, inherited), "ListStylePosition") ?: "OUTSIDE") == "OUTSIDE"
}
