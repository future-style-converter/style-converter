package com.styleconverter.runtime.layout.flexbox

// Wave 57 (lane L6, U3) — a flex container in a VERTICAL writing mode, said in
// the words of the horizontal flex layouts this runtime has.
//
// css-flexbox-1 §2: `row` is the INLINE axis and `column` the BLOCK axis of the
// container's writing mode. In a vertical mode those are the vertical and the
// horizontal axis, so every reader of `flex-direction` had the two swapped
// (css-gaps/flex/flex-gap-decorations-006 painted its lines as rows). Instead
// of teaching each reader, the property list is translated ONCE: direction,
// wrap, alignment, and the `row-*`/`column-*` gap names (css-gaps-1 §2: gutters
// follow the flow axes too). `writing-mode` leaves the list, because what is
// left describes a horizontal container.
//
// SwiftUI twin: StyleEngine/layout/flexbox/VerticalFlexAxes.swift.

import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.color.CurrentColorLayers
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.typography.text.VerticalFlowSides
import kotlinx.serialization.json.JsonPrimitive

object VerticalFlexAxes {

    /** `align-self` values that say nothing about a side, so need no turn. */
    private val SIDELESS_SELF = setOf(null, "AUTO", "NORMAL", "STRETCH", "CENTER")

    /** Cross alignments that stretch an auto-sized item. */
    private val STRETCHING = setOf(null, "NORMAL", "STRETCH")

    /**
     * What a component's layouts AND its own text read: the [declared] list,
     * turned. The text shadow is painted from this list, so `currentcolor` is
     * the element's colour here too (WPT css-color/currentcolor-003: grey words).
     */
    fun flowList(component: IRComponent, declared: List<IRProperty>): List<IRProperty> =
        turned(component, CurrentColorLayers.resolve(declared))

    /**
     * [properties] (the used list of [component]) with its flex axes turned, or
     * the same instance when it is not a vertical flex container this table
     * covers. A covered-looking container that is refused is recorded.
     */
    fun turned(component: IRComponent, properties: List<IRProperty>): List<IRProperty> {
        if (keyword(properties, "Display") !in setOf("FLEX", "INLINE_FLEX")) return properties
        val sides = VerticalFlowSides.of(properties) ?: return properties
        val items = component.children.orEmpty().filter {
            keyword(it.properties, "Position") !in setOf("ABSOLUTE", "FIXED")
        }
        // Own text is an anonymous item with no size to read; no item, no axis.
        if (items.isEmpty() || !component._text.isNullOrEmpty()) return properties
        // This runtime's flex Row gives a positioned child room in the line and
        // knows no bottom edge for it, so the turned css-flexbox/alignment/
        // flex-align-baseline-column-vert-* would lose a box: they keep their old
        // picture. The SwiftUI twin overlays such children and turns them too.
        if (items.size != component.children!!.size) {
            PropertyTracker.markUnhandled("FlexDirection:vertical flex with a positioned child")
            return properties
        }
        return turn(sides, properties, items.map { it.properties }) ?: properties.also {
            PropertyTracker.markUnhandled("FlexDirection:vertical alignment without a turn rule")
        }
    }

    /** The turned list, or null for an alignment this table has no rule for. */
    private fun turn(
        sides: VerticalFlowSides, properties: List<IRProperty>, items: List<List<IRProperty>>,
    ): List<IRProperty>? {
        val direction = keyword(properties, "FlexDirection") ?: "ROW"
        val wrap = keyword(properties, "FlexWrap") ?: "NOWRAP"
        val isRow = direction.startsWith("ROW")
        val reverse = direction.endsWith("REVERSE")
        val wrapReverse = wrap == "WRAP_REVERSE"
        // A side named on an item would need its own turn.
        if (items.any { keyword(it, "AlignSelf") !in SIDELESS_SELF }) return null

        // Main axis. A row runs down or up; a column runs left or right, and a
        // horizontal `row` starts right under rtl.
        val newDirection = if (isRow) {
            if (sides.inlineStartBottom != reverse) "COLUMN_REVERSE" else "COLUMN"
        } else {
            val startsLeft = sides.blockStartRight == reverse
            if (startsLeft != sides.rtl) "ROW" else "ROW_REVERSE"
        }
        // Cross axis: does it start on the other side than the horizontal
        // layout's (left for a column, right under rtl; top for a row)?
        val flip = if (isRow) sides.blockStartRight != sides.rtl else sides.inlineStartBottom

        // §9.4 step 8/15: one item on a stretched line fills the container, so
        // the single-line layout, which knows its cross size, gives the answer.
        val oneLine = wrap == "NOWRAP" ||
            (items.size == 1 && keyword(properties, "AlignContent") in STRETCHING)
        val newWrap = when {
            oneLine -> "NOWRAP"
            flip != wrapReverse -> "WRAP_REVERSE"
            else -> "WRAP"
        }
        val align = keyword(properties, "AlignItems")
        // The cross side the items go to, as "is it CSS's cross-start side".
        val toStart: Boolean? = when (align) {
            "START" -> true
            "END" -> false
            // §9.6: flex-start/-end swap under wrap-reverse.
            "FLEX_START" -> !wrapReverse
            "FLEX_END" -> wrapReverse
            // No shared baseline across a column: the start fallback.
            "BASELINE" -> if (isRow) return null else true
            "CENTER" -> null
            in STRETCHING -> {
                val sized = items.count { definite(it, if (isRow) "Width" else "Height") }
                when (sized) {
                    0 -> null                               // all stretch: no side
                    items.size -> !wrapReverse              // nothing stretches: flex-start
                    // Mixed: the default side must already be flex-start.
                    else -> if (!oneLine || flip == wrapReverse) null else return null
                }
            }
            else -> return null
        }
        // `flex-start` of the turned container: its start, swapped by its wrap.
        val newAlign = toStart?.let {
            if ((it != flip) != (newWrap == "WRAP_REVERSE")) "FLEX_START" else "FLEX_END"
        }
        val out = properties.filter { it.type !in REPLACED }.map(::renamed).toMutableList()
        fun put(type: String, value: String) { out += IRProperty(type, JsonPrimitive(value)) }
        put("FlexDirection", newDirection)
        put("FlexWrap", newWrap)
        (newAlign ?: align)?.let { put("AlignItems", it) }
        // start/end name the flow's side; flex-* follow the reversed axis.
        relative(keyword(properties, "JustifyContent"), reverse)?.let { put("JustifyContent", it) }
        relative(keyword(properties, "AlignContent"), wrapReverse)?.let { put("AlignContent", it) }
        // css-gaps-1 §4.4: the default draws row rules over column rules; the
        // names swapped, so the default must be written out the other way.
        if (properties.any { it.type.contains("Rule") }) {
            val columnsFirst = keyword(properties, "RuleOverlap") == "COLUMN_OVER_ROW"
            put("RuleOverlap", if (columnsFirst) "ROW_OVER_COLUMN" else "COLUMN_OVER_ROW")
        }
        return out
    }

    /** Written anew by [turn]; `writing-mode` is spent by it. */
    private val REPLACED = setOf("WritingMode", "FlexDirection", "FlexWrap", "AlignItems",
        "JustifyContent", "AlignContent", "RuleOverlap")

    /** `column-gap` / `column-rule-*` under the other axis's name, and back. */
    private fun renamed(p: IRProperty): IRProperty = when {
        p.type == "ColumnGap" || p.type.startsWith("ColumnRule") ->
            p.copy(type = "Row" + p.type.removePrefix("Column"))
        p.type == "RowGap" || p.type.startsWith("RowRule") ->
            p.copy(type = "Column" + p.type.removePrefix("Row"))
        else -> p
    }

    /** `start`/`end` as `flex-start`/`flex-end` on an axis that may be reversed. */
    private fun relative(value: String?, reversed: Boolean): String? = when (value) {
        "START" -> if (reversed) "FLEX_END" else "FLEX_START"
        "END" -> if (reversed) "FLEX_START" else "FLEX_END"
        else -> value
    }

    /** A declared px size on the physical axis [type]. */
    private fun definite(item: List<IRProperty>, type: String): Boolean =
        ValueExtractors.extractDp(item.lastOrNull { it.type == type }?.data) != null

    /** The last [type] keyword, in the wire's upper-case underscore spelling. */
    private fun keyword(properties: List<IRProperty>, type: String): String? =
        ValueExtractors.extractKeyword(properties.lastOrNull { it.type == type }?.data)
            ?.uppercase()?.replace('-', '_')
}
