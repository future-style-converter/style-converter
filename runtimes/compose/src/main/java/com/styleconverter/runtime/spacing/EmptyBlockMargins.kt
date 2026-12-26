package com.styleconverter.runtime.spacing

// EmptyBlockMargins — wave 56, lane L12 (U1): the margins of an EMPTY block.
//
// CSS 2.1 §8.3.1: the top and bottom margins of one box are adjoining when it
// has no padding, border, height, line box or in-flow content and does not
// start a new block formatting context. They then collapse with each other, so
// an empty `<div style="margin:30px 0">` moves what follows by 30px, not 60px.
//
// The collapse plan (BlockMarginCollapse) refuses containers holding such a box
// (bail B9): folding it into its NEIGHBOURS' margins needs one maximum over
// more than two margins. But a container without a plan then stacked the box's
// own two margins, the one answer that is never right. This file supplies the
// missing half: the box's margins collapse with each other, the neighbours keep
// today's stacking.
//
// Measured, WPT capture: css-contain/contain-content-002 (a 60px lime stripe
// where Chrome paints 30) and css-text-decor/text-decoration-propagation-04
// (an empty div between two lines of text, 16px too much).
//
// WPT capture only: outside it a childless component paints a placeholder
// label, so it is not empty (pin S12).
//
// Twin: runtimes/swiftui/.../StyleEngine/spacing/EmptyBlockMargins.swift.

import androidx.compose.runtime.compositionLocalOf
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.LengthUnit
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.types.extractLength

object EmptyBlockMargins {

    /** The margins the component being drawn was given, for its own children. */
    val LocalTaken = compositionLocalOf<CollapsedMargin?> { null }

    // `display` values whose content is block flow; null is the block default.
    private val BLOCK_CONTAINER_DISPLAYS =
        setOf(null, "BLOCK", "FLOW_ROOT", "LIST_ITEM", "TABLE_CELL")

    // Source tags that lay out table parts even with no `display` on the wire.
    private val TABLE_TAGS = setOf("table", "thead", "tbody", "tfoot", "tr", "colgroup")

    // Tags whose empty box really is empty. An allow-list, because everything
    // else (img, input, hr, br, svg, span, li …) paints something or is not a
    // block. The extractor omits the tag of a plain `<div>`, hence null.
    private val PLAIN_BLOCK_TAGS = setOf(
        null, "div", "p", "section", "article", "header", "footer", "main",
        "nav", "aside", "h1", "h2", "h3", "h4", "h5", "h6", "blockquote",
    )

    // Block-size properties: any value but an exact zero keeps the edges apart.
    private val HEIGHT_TYPES = setOf("Height", "BlockSize", "MinHeight", "MinBlockSize")

    /**
     * The margins to apply to [child] when the parent has no collapse plan for
     * it. A box is empty when everything in it is empty too (wave 58), and all
     * margins of empty boxes that follow each other collapse into one: the
     * first box of such a run carries the largest on its top, the others
     * nothing. Null when the box is not provably empty or a margin cannot be
     * resolved, which leaves the declared margins stacking as before.
     *
     * @param parent the container; its list is the resolved, inheritance-merged
     *   one the renderer walks, so its font size and writing mode are used ones.
     * @param enabled the ambient WPT-capture flag.
     * @param taken the margins [parent] itself was given, here or by its own
     *   parent's plan. When the parent is an empty box as well, they account
     *   for every margin inside it.
     */
    fun override(
        child: IRComponent, parent: IRComponent, enabled: Boolean, taken: CollapsedMargin? = null,
    ): CollapsedMargin? {
        if (!enabled || !flowsBlocks(parent)) return null
        val own = collapsed(child, parent) ?: return null
        if (taken != null && collapsed(parent, parent) != null) return CollapsedMargin(0f, 0f)
        val siblings = parent.children.orEmpty()
        val at = siblings.indexOfFirst { it.id == child.id }
        // Is there an empty box right before this one? Then that one, or one
        // before it, carries this box's margins.
        if (siblings.getOrNull(at - 1)?.let { collapsed(it, parent) } != null) return CollapsedMargin(0f, 0f)
        val run = maxOf(own, siblings.drop(at + 1).asSequence()
            .map { collapsed(it, parent) }.takeWhile { it != null }.maxOfOrNull { it!! } ?: 0f)
        // Nothing collapsed: keep the untouched path.
        if (run == 0f) return null
        // An empty box has no extent, so carrying the whole collapsed margin on
        // its top puts the following content where the browser puts it.
        return CollapsedMargin(topPx = run, bottomPx = 0f)
    }

    /**
     * The empty boxes among the block [children] of a container, for its
     * collapse plan: each one's largest margin, null for the other boxes. Only
     * nulls when all are empty, which [override] handles alone.
     */
    fun among(children: List<IRComponent>, parent: IRComponent, enabled: Boolean): List<Float?> {
        val margins = children.map { if (enabled) collapsed(it, parent) else null }
        return if (null in margins) margins else children.map { null }
    }

    /**
     * [edges] of the boxes that are not empty: the margins of the [empty] ones
     * join the box after them, or the last box's bottom margin.
     */
    fun merged(edges: List<CollapsedMargin>, empty: List<Float?>): List<CollapsedMargin> {
        val solid = mutableListOf<CollapsedMargin>()
        var waiting = 0f
        edges.forEachIndexed { i, edge ->
            val inner = empty[i]
            if (inner != null) waiting = maxOf(waiting, edge.topPx, maxOf(edge.bottomPx, inner))
            else {
                solid += edge.copy(topPx = maxOf(edge.topPx, waiting))
                waiting = 0f
            }
        }
        solid.lastOrNull()?.let { solid[solid.lastIndex] = it.copy(bottomPx = maxOf(it.bottomPx, waiting)) }
        return solid
    }

    /** [plan] with a place for each empty box again: their margins are counted. */
    fun around(plan: BlockCollapsePlan, empty: List<Float?>): BlockCollapsePlan {
        if (empty.all { it == null }) return plan
        val solid = plan.perChild.iterator()
        return plan.copy(perChild = empty.map { if (it == null) solid.next() else CollapsedMargin(0f, 0f) })
    }

    /**
     * The largest margin in and on [child] when every one of them is adjoining
     * (§8.3.1), null when the box is not empty or a margin cannot be resolved.
     */
    internal fun collapsed(child: IRComponent, parent: IRComponent): Float? {
        if (!isShell(child)) return null
        // Under a vertical writing mode top/bottom are inline-axis margins,
        // which never collapse (§8.3.1 speaks of the block axis).
        val pairs = child.properties.map { it.type to it.data }
        if (LogicalSides.verticalOrNull(parent.properties.map { it.type to it.data }) != null ||
            LogicalSides.verticalOrNull(pairs) != null
        ) return null
        val margin = MarginExtractor.extract(pairs).resolve(isRtl = false)
        // em is relative to the box's OWN font size (css-values-4 §6.1.1).
        val fontSizePx = fontSizePx(child, parent)
        val top = px(margin.top, fontSizePx) ?: return null
        val bottom = px(margin.bottom, fontSizePx) ?: return null
        // The boxes inside inherit what this one does not declare itself.
        val inherited = parent.properties.filter { p ->
            (p.type == "FontSize" || p.type == "FontFamily") && child.properties.none { it.type == p.type }
        }
        val asParent = child.copy(properties = child.properties + inherited)
        return child.children.orEmpty().fold(maxOf(top, bottom)) { max, inner ->
            maxOf(max, collapsed(inner, asParent) ?: return null)
        }
    }

    /** Is [parent] a block container (not flex, grid, or a table part)? */
    private fun flowsBlocks(parent: IRComponent): Boolean =
        keyword(parent, "Display") in BLOCK_CONTAINER_DISPLAYS &&
            parent._tag?.lowercase() !in TABLE_TAGS

    /** Is [c] a block box with nothing of its own between its two margins? */
    private fun isShell(c: IRComponent): Boolean {
        // Text, inline runs or generated content give it a line box.
        if (!c._text.isNullOrEmpty()) return false
        if (!c.runs.isNullOrEmpty() || c.pseudos != null || c.markerText != null) return false
        if (c._tag?.lowercase() !in PLAIN_BLOCK_TAGS) return false
        // Other displays are inline-level or start a formatting context.
        if (keyword(c, "Display").let { it != null && it != "BLOCK" }) return false
        // Floats and out-of-flow boxes never collapse; clearance (§9.5.2)
        // changes which margins adjoin, so a cleared box is left alone.
        if (keyword(c, "Float").let { it != null && it != "NONE" }) return false
        if (keyword(c, "Clear").let { it != null && it != "NONE" }) return false
        if (keyword(c, "Position") in setOf("ABSOLUTE", "FIXED")) return false
        // A declared height only counts as "no height" when it is exactly 0.
        val heights = c.properties.filter { it.type in HEIGHT_TYPES }
        if (heights.any { (extractLength(it.data) as? LengthValue.Exact)?.px != 0.0 }) return false
        // Padding, border, overflow, containment and aspect-ratio through the
        // one gate the plan itself uses; both edges must be open.
        val gates = BlockMarginCollapse.hoistGates(
            c.properties.filter { it.type !in HEIGHT_TYPES }.map { it.type to it.data }
        )
        return gates.top && gates.bottom
    }

    /**
     * The font size an em margin of [child] resolves against, or null when the
     * child declares one this static read cannot resolve. No declaration means
     * the inherited size; with none inherited either, the browser default (13px
     * for a monospace family, else the 16px root size of the capture page).
     */
    private fun fontSizePx(child: IRComponent, parent: IRComponent): Float? {
        val read = com.styleconverter.runtime.core.variables.DynamicValueResolver::fontSizePxOf
        if (child.properties.any { it.type == "FontSize" }) return read(child.properties)
        val familyOwner = if (child.properties.any { it.type == "FontFamily" }) child else parent
        return read(parent.properties)
            ?: com.styleconverter.runtime.typography.MonospaceUAFontSize
                .resolveSp(familyOwner.properties)
            ?: 16f
    }

    /** One margin side in px, or null for anything but px and em, or < 0. */
    private fun px(v: MarginValue?, fontSizePx: Float?): Float? = when (v) {
        // Undeclared: the initial value 0.
        null -> 0f
        // `auto` block margins are 0 in block flow, but they are drawn as
        // alignment today; leave that path alone.
        MarginValue.Auto -> null
        is MarginValue.Length -> when (val len = v.value) {
            is LengthValue.Exact -> len.px.toFloat()
            is LengthValue.Relative ->
                if (len.unit == LengthUnit.EM && fontSizePx != null)
                    (len.value * fontSizePx).toFloat() else null
            else -> null
        }
    }?.takeIf { it >= 0f } // Negative margins follow another rule (§8.3.1).

    /** A property's keyword, upper-cased with underscores, or null. */
    private fun keyword(c: IRComponent, type: String): String? =
        c.properties.firstOrNull { it.type == type }?.data
            ?.let { ValueExtractors.extractKeyword(it) }?.uppercase()?.replace('-', '_')
}
