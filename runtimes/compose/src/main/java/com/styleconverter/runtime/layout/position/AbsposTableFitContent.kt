package com.styleconverter.runtime.layout.position

// Wave 56 (lane L11, U3-table-insets) — an absolutely positioned TABLE with
// zero insets and auto margins keeps its content size and is centred.
//
// AbsposInsetStretch sizes any box with an auto size and two opposing insets
// to the space between them. That is right for a block, but the automatic size
// of a table box is its content size, stretch or not (css-position-3 §4.1,
// css-tables-3 abspos). Measured on css-position/position-absolute-center-007
// (`display:table; top:0; bottom:0; margin:auto; width:100px` in a 100×200
// block, one 100×100 child): both natives painted 100×200 over the text where
// the reference has a centred 100×100. position-absolute-center-006 is the
// same rule on the inline axis (200 painted, 100 in the reference).
//
// The fix writes the content size as a definite size BEFORE the stretch runs.
// The stretch then leaves the axis alone and AbsposAutoMargin, which needs a
// definite size, centres the box: the last two of the three steps are the
// existing rules, untouched.
//
// Scope: only an axis that is auto-sized, has both insets in px and BOTH
// margins auto. A table without auto margins keeps rule S5 (css-tables
// absolute-tables-008…016 all pass on it). Corpus carriers: center-006 and
// center-007. Twin: AbsposTableFitContent.swift, same rules.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.extractLength
import com.styleconverter.runtime.table.OwnCell
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

object AbsposTableFitContent {

    /**
     * The property list of an OUT-OF-FLOW box, with the content size written
     * on every axis the rule covers. Same list instance when it covers none.
     */
    fun inject(properties: List<IRProperty>, component: IRComponent): List<IRProperty> {
        if (!AbsposInsetStretch.isTableBox(properties, component._tag)) return properties
        // A `<table>` element carries UA border-spacing and cell padding the
        // wire does not serialize, and declared spacing or bands add to the
        // content size: none of that is measured here, so S5 keeps those.
        if (component._tag != null && component._tag.lowercase() != "div") return properties
        if (properties.any { it.type.startsWith("BorderSpacing") || isBand(it) }) return properties
        val size = contentSize(component) ?: return properties
        fun px(type: String, v: Double) =
            IRProperty(type, buildJsonObject { put("type", "length"); put("px", v) })
        val width = size.first.takeIf { covers(properties, INLINE) }
        val height = size.second.takeIf { covers(properties, BLOCK) }
        if (width == null && height == null) return properties
        // A covered axis can still carry a declared `auto`. The stretch reads
        // the FIRST entry of a size, so that `auto` would hide the px size
        // appended here and the table would stretch again: drop it (the
        // Swift twin overwrites the field, which has the same effect).
        val replaced = (if (width != null) INLINE.sizes else emptyList()) +
            (if (height != null) BLOCK.sizes else emptyList())
        return properties.filterNot { it.type in replaced } +
            listOfNotNull(width?.let { px("Width", it) }, height?.let { px("Height", it) })
    }

    /**
     * (width, height) of the table's single anonymous cell: the in-flow
     * children are plain blocks, so they stack inside one cell — widest child
     * by summed heights. Null as soon as one child is not a definite-px block.
     */
    internal fun contentSize(component: IRComponent): Pair<Double, Double>? {
        // The table's own text or generated boxes need text layout.
        if (!component._text.isNullOrEmpty() || !component.runs.isNullOrEmpty() ||
            component.pseudos != null) return null
        var w = 0.0; var h = 0.0; var n = 0
        for (c in OwnCell.written(component)) {
            val p = c.properties
            // Out-of-flow children do not size the table (CSS 2.1 §9.3.1).
            if (keyword(p, "Position") in setOf("ABSOLUTE", "FIXED")) continue
            // Rows, cells and other table parts are the table algorithm's job.
            if (c._tag != null && c._tag.lowercase() != "div") return null
            if (keyword(p, "Display") !in setOf(null, "BLOCK")) return null
            if (keyword(p, "Float") !in setOf(null, "NONE")) return null
            if (p.any { isBand(it) || it.type.startsWith("Min") || it.type.startsWith("Max") }) return null
            w = maxOf(w, exact(p, "Width") ?: return null)
            h += exact(p, "Height") ?: return null
            n++
        }
        return if (n == 0) null else w to h
    }

    // ── readers ──────────────────────────────────────────────────────────

    /** The wire names of one axis: sizes, then (physical, logical) pairs. */
    private class Axis(val sizes: List<String>, val insets: List<List<String>>, val margins: List<List<String>>)
    private val INLINE = Axis(listOf("Width", "InlineSize"),
        listOf(listOf("Left", "InsetInlineStart"), listOf("Right", "InsetInlineEnd")),
        listOf(listOf("MarginLeft", "MarginInlineStart"), listOf("MarginRight", "MarginInlineEnd")))
    private val BLOCK = Axis(listOf("Height", "BlockSize"),
        listOf(listOf("Top", "InsetBlockStart"), listOf("Bottom", "InsetBlockEnd")),
        listOf(listOf("MarginTop", "MarginBlockStart"), listOf("MarginBottom", "MarginBlockEnd")))

    /** Auto size + both insets in px + both margins auto on this axis? */
    private fun covers(p: List<IRProperty>, a: Axis): Boolean =
        a.sizes.all { last(p, it) == null || keyword(p, it) == "AUTO" } &&
            // Typed {"px":N} only: a percent inset is a bare number (S1's rule).
            a.insets.all { side -> side.any { (last(p, it) as? JsonObject)?.containsKey("px") == true } } &&
            a.margins.all { side -> side.any { keyword(p, it) == "AUTO" } }

    private val PADDING_OR_BORDER = Regex("Padding.*|Border.*Width")
    private val MARGIN = Regex("Margin.*")

    /** A band that separates content from margin box. `auto` margins are the
     *  rule's own trigger, not a band; a zero is no band. */
    private fun isBand(p: IRProperty): Boolean = when {
        p.type.matches(PADDING_OR_BORDER) -> !isZero(p)
        p.type.matches(MARGIN) -> !isZero(p) &&
            !((p.data as? JsonPrimitive)?.contentOrNull).equals("auto", ignoreCase = true)
        else -> false
    }
    private fun isZero(p: IRProperty) = (extractLength(p.data) as? LengthValue.Exact)?.px == 0.0
    private fun last(p: List<IRProperty>, type: String) = p.lastOrNull { it.type == type }?.data
    private fun exact(p: List<IRProperty>, type: String) =
        (last(p, type)?.let { extractLength(it) } as? LengthValue.Exact)?.px
    private fun keyword(p: List<IRProperty>, type: String): String? =
        (last(p, type) as? JsonPrimitive)?.takeIf { it.isString }?.content?.uppercase()?.replace('-', '_')
}
