package com.styleconverter.runtime.layout

// wave-56 lane L13 (U2 / U3) — FLOATED ROOTS of the composed canvas get the
// block container they lost. Twin of SwiftUI StyleEngine/layout/
// RootFloatForest.swift; the web harness lets Chrome's own body do this.
//
// WHY: the extractor emits html+body as one synthetic `body-root` whose element
// children are SIBLING ROOTS, and the canvas stacks roots one below the other.
// Every float rule this runtime has (FloatRowPacking, FloatClearance) works on
// the children of ONE block container, so floats that are children of <body>
// never reached them: css-grid/abspos/grid-abspos-staticpos-align-self-safe-001
// drew its four `float: left` grids as a column where CSS 2.1 §9.5.1 puts them
// in a row, and CSS2/floats-clear/clear-after-top-margin stacked its green box
// under a float that takes no block space at all.
//
// The rewrite gives such roots one synthetic, property-less block as parent and
// lets the existing machinery lay it out. The shapes, everything else returns
// the SAME list instance:
//   A. a maximal run of ≥2 consecutive `float: left` roots → one float row
//      (FloatRowPacking), wrapping at the real body width (§9.5.1 rule 7);
//   B. a single floated root + the root after it, only when FloatClearance
//      proves a §9.5.2 clearance plan for the pair;
//   C. a floated text root + a BFC root of known width, the last two roots of the
//      page → side by side (FloatAvoidTextPair, wave 57 L10 U2);
//   D. a member of shape A may also be a plain root that holds nothing but such
//      floats (wave 58 L30, 58.26): it is 0 high and no formatting context of its
//      own, so its floats stand in the body's row (CSS 2.1 §9.5). css-grid/abspos/
//      grid-abspos-staticpos-*-last-baseline-*: the small box, right of the big one;
//   E. a run of float-left roots and of roots that only CARRY one left float
//      → one float row (RootFloatCarrier, wave 58 L8 U2). It takes a run only
//      where shape D stops earlier: a list, or a root with inherited styles.
// NOT modelled: in-flow roots after a row still start BELOW the row (today's
// geometry for a lone float), and right-floated runs stay stacked.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.table.FloatedTableSize
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

object RootFloatForest {

    /** In-memory role of shape A's block: its float row wraps at the container (never on the wire). */
    const val FLOAT_ROW_ROLE = "anonymous-float-row"

    /** Is [c] the synthetic block whose float row must wrap at the width it is given? */
    fun isFloatRow(c: IRComponent): Boolean = c.role == FLOAT_ROW_ROLE

    /** [roots] with floated body children regrouped, or [roots] itself when nothing qualifies. */
    fun rewrite(roots: List<IRComponent>): List<IRComponent> =
        forest(RootFloatOverhang.rewrite(roots))    // wave 58 (L8 U3): a float hanging into the next box

    private fun forest(roots: List<IRComponent>): List<IRComponent> {
        // Cheap pre-gate: almost every document has no floated root at all.
        if (roots.none { sideOf(it) != null || isFloatsOnly(it) || RootFloatCarrier.carries(it) }) return roots
        // A vertical body floats along the other axis (css-writing-modes-4 §6): not this row.
        if (roots.any { it.role == "body-root" && (keyword(it, "WritingMode") ?: HORIZONTAL) != HORIZONTAL }) return roots
        val out = mutableListOf<IRComponent>()
        var i = 0
        while (i < roots.size) {
            val end = floatRunEnd(roots, i)                       // first index past the left-float run
            // E (wave 58, L8 U2) — boxes that only carry a float share the line with floated roots.
            val carried = RootFloatCarrier.runEnd(roots, i) { sideOf(it) == FloatValue.LEFT && hasOwnSize(it) }
            if (carried != null && carried > end) {
                out += block(roots.subList(i, carried).map(RootFloatCarrier::member), "#floats", FLOAT_ROW_ROLE)
                i = carried
                continue
            }
            val next = roots.getOrNull(i + 1)
            when {
                // A — a run counts only when EVERY member's size is provable without
                // the container; packing half of a run would misplace the other half.
                // Wave 58 (L7 U3): a floated table of empty cells gets its size in px.
                end - i >= 2 && members(roots, i, end).all { hasOwnSize(sized(it)) } -> {
                    out += block(members(roots, i, end).map(::sized), "#floats", FLOAT_ROW_ROLE)
                    i = end
                }
                // An unprovable run stays exactly as it was (stacked).
                end - i >= 2 -> { out += roots.subList(i, end); i = end }
                // B — one float and the root it shares the body's formatting context with.
                next != null && sideOf(roots[i]) != null && clears(roots[i], next) -> {
                    out += block(listOf(roots[i], next), "#clearance", null)
                    i += 2
                }
                // C — a text float and the BFC root beside it (§9.5). An earlier float would intrude.
                next != null && i + 2 == roots.size && (i == 0 || sideOf(roots[i - 1]) == null) &&
                    FloatAvoidTextPair.qualifies(roots[i], next) -> {
                    out += block(listOf(roots[i], next), "#avoid", FloatAvoidTextPair.ROLE)
                    i += 2
                }
                else -> { out += roots[i]; i += 1 }
            }
        }
        // Wave 59 (L5 U2): the root behind a float row, when it clears the row.
        for (n in 1 until out.size) if (isFloatRow(out[n - 1])) out[n] = FloatDrop.cleared(out[n], out[n - 1].children.orEmpty())
        // Same instance when no block was made, so callers can compare by identity.
        return if (out.size == roots.size) roots else out
    }

    /** [c], or the same table with the size of its empty cells (FloatedTableSize). */
    private fun sized(c: IRComponent): IRComponent = FloatedTableSize.measured(c) ?: c

    /** One past the last root of the `float: left` run that starts at [from] ([from] itself if none). */
    private fun floatRunEnd(roots: List<IRComponent>, from: Int): Int {
        var e = from
        while (e < roots.size && (sideOf(roots[e]) == FloatValue.LEFT || isFloatsOnly(roots[e]))) e++
        return e
    }

    /** The floats of a run: the roots themselves, and what shape D's roots hold. */
    private fun members(roots: List<IRComponent>, from: Int, to: Int): List<IRComponent> =
        roots.subList(from, to).flatMap { if (isFloatsOnly(it)) it.children.orEmpty() else listOf(it) }

    /** Shape D: a root that declares nothing and holds only left floats. */
    private fun isFloatsOnly(c: IRComponent): Boolean =
        c.properties.isEmpty() && c.role != "body-root" && (c._tag == null || c._tag.lowercase() == "div") &&
            c._text.isNullOrBlank() && c.pseudos == null &&
            !c.children.isNullOrEmpty() && c.children.all { sideOf(it) == FloatValue.LEFT }

    /** The physical side an IN-FLOW root floats to, or null (absolute/fixed and `none` boxes do not float, §9.7). */
    private fun sideOf(c: IRComponent): FloatValue? {
        if (c.role == "body-root") return null                    // the body bag is not a stacked box
        if (keyword(c, "Position") in setOf("ABSOLUTE", "FIXED") || keyword(c, "Display") == "NONE") return null
        return FloatExtractor.extractFloatConfig(c.properties.map { it.type to it.data }).float
            .takeIf { it == FloatValue.LEFT || it == FloatValue.RIGHT }
    }

    /** Shape A's member rule: a plain box that measures the same without its container. */
    private fun hasOwnSize(c: IRComponent): Boolean {
        if (FloatedTableSize.isMeasured(c)) return true                          // its size is in px now
        if (c._tag != null && c._tag.lowercase() != "div") return false          // UA margins / table sizing
        if (keyword(c, "Clear").let { it != null && it != "NONE" }) return false // clears earlier floats: new row
        if (SIZE_TYPES.any { t -> isPercent(c, t) }) return false                // % needs the containing block
        // Under a vertical mode an auto size is a line-length question: demand both sizes.
        val vertical = (keyword(c, "WritingMode") ?: HORIZONTAL) != HORIZONTAL
        // Wave 59 (L5 U2): lines of words, whose length is known (UprightSpans, VerticalBoxLine).
        if (vertical && com.styleconverter.runtime.core.renderer.UprightSpans.fillsBox(c, c.properties)) return true
        return !vertical || (isLength(c, "InlineSize") && isLength(c, "BlockSize")) ||
            (isLength(c, "Width") && isLength(c, "Height"))
    }

    /** Shape B: the pair forms a proven §9.5.2 scope and [next] brings no margin the stack must still collapse. */
    private fun clears(float: IRComponent, next: IRComponent): Boolean =
        sideOf(next) == null && next.role != "body-root" &&
            BLOCK_MARGINS.none { t -> next.properties.any { it.type == t && px(it.data as? JsonObject) != 0.0 } } &&
            FloatClearance.resolve(block(listOf(float, next), "#clearance", null)) != null

    /** The synthetic parent: no properties (an anonymous block box, CSS 2.1 §9.2.1.1) and no slot (a root). */
    private fun block(kids: List<IRComponent>, suffix: String, role: String?) = IRComponent(
        id = kids.first().id + suffix, name = kids.first().name + suffix,
        properties = emptyList(), children = kids, role = role)

    /** SHOUTY keyword of the LAST [type] wire (the cascade's winner), null when absent. */
    private fun keyword(c: IRComponent, type: String): String? =
        c.properties.lastOrNull { it.type == type }?.data
            ?.let { ValueExtractors.extractKeyword(it)?.uppercase()?.replace('-', '_') }

    /** Plain px of a length wire, null for keywords, percentages and relative units. */
    private fun px(o: JsonObject?): Double? = (o?.get("px") as? JsonPrimitive)?.doubleOrNull

    /** Is [type] declared as any length (px or a relative unit), i.e. neither keyword nor percentage? */
    private fun isLength(c: IRComponent, type: String): Boolean =
        c.properties.lastOrNull { it.type == type }?.data is JsonObject && !isPercent(c, type)

    /** `{"type":"percentage",…}` — resolves against the containing block. */
    private fun isPercent(c: IRComponent, type: String): Boolean =
        ((c.properties.lastOrNull { it.type == type }?.data as? JsonObject)?.get("type") as? JsonPrimitive)
            ?.contentOrNull == "percentage"

    private const val HORIZONTAL = "HORIZONTAL_TB"               // the initial writing mode
    private val SIZE_TYPES = listOf("Width", "MinWidth", "MaxWidth", "InlineSize", "MinInlineSize", "MaxInlineSize")
    private val BLOCK_MARGINS = listOf("MarginTop", "MarginBottom", "MarginBlockStart", "MarginBlockEnd")
}
