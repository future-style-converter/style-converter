package com.styleconverter.runtime.table

// Wave 58 (lane L7, U4) — an absolutely positioned table of automatic width is
// never laid out wider than its containing block.
//
// For a block, the available width is what the insets leave: `left: -100px` in a
// 100 px block gives 200 px. A table takes the smaller of that and the containing
// block's own width (css-tables/absolute-tables-008 to -011: "the given
// available-size can never exceed the available-size of the containing-block").
// -008 drew 137 px, the text on one line, for a 100 px square.
//
// The limit is written as `max-width` on the table. A table is never narrower than
// its min-content width, so a table whose longest word might be wider than the
// limit is left alone. Twin of the iOS AbsposTableLimit.swift.

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object AbsposTableLimit {

    private val POSITIONED = setOf("RELATIVE", "ABSOLUTE", "FIXED", "STICKY")
    private val OWN_WIDTH = setOf("Width", "MaxWidth", "MinWidth", "InlineSize")

    /**
     * [container] with the limit on every table it is the containing block of, or the
     * same instance. [em] is the font size it inherits.
     */
    fun resolve(container: IRComponent, em: Double): IRComponent {
        // The containing block is a positioned box of known width (CSS 2.1 §10.1).
        val kids = container.children ?: return container
        if (keyword(container, "Position") !in POSITIONED || hasFont(container)) return container
        val width = paddingBoxWidth(container) ?: return container
        return container.copy(children = limit(kids, width, em) ?: return container)
    }

    /** [boxes] with the limit applied, or null when nothing changed. Stops at the next positioned box. */
    private fun limit(boxes: List<IRComponent>, width: Double, em: Double): List<IRComponent>? {
        var changed = false
        val out = boxes.map { box ->
            if (isAutoAbsposTable(box) && fits(box, width, em)) {
                changed = true
                return@map box.copy(properties = box.properties +
                    IRProperty("MaxWidth", buildJsonObject { put("type", "length"); put("px", width) }))
            }
            if ((keyword(box, "Position") ?: "STATIC") != "STATIC" || hasFont(box)) return@map box
            val inner = box.children?.let { limit(it, width, em) } ?: return@map box
            changed = true
            box.copy(children = inner)
        }
        return if (changed) out else null
    }

    /** An absolute table that takes its width from its columns. */
    private fun isAutoAbsposTable(c: IRComponent) = keyword(c, "Position") == "ABSOLUTE" &&
        TableBoxTree.roleOf(c, useUaTagDefaults = true) == TableBoxTree.Role.TABLE &&
        c.properties.none { it.type in OWN_WIDTH }

    /**
     * Is the table's min-content width surely below [width]? Only cells of plain text
     * are judged, with 1 em for every character of the longest word.
     */
    private fun fits(table: IRComponent, width: Double, em: Double): Boolean {
        fun walk(box: IRComponent): Double? {
            if (hasFont(box) || box.properties.any { it.type == "Width" }) return null
            if (TableBoxTree.roleOf(box, useUaTagDefaults = true) == TableBoxTree.Role.CELL) {
                if (!box.children.isNullOrEmpty() || box.pseudos != null) return null
                return (box._text ?: "").split(Regex("\\s+")).maxOf { it.length } * em
            }
            // Rows add up here too: too much is the safe side.
            return box.children.orEmpty().sumOf { walk(it) ?: return null }
        }
        val least = walk(table) ?: return false
        return least > 0 && least <= width
    }

    /** A font of its own: [resolve]'s em is then not the size of the text below. */
    private fun hasFont(c: IRComponent) = c.properties.any { it.type.startsWith("Font") }

    /** Width plus padding, both in px; null for anything else. */
    private fun paddingBoxWidth(c: IRComponent): Double? {
        if (keyword(c, "BoxSizing") == "BORDER_BOX") return null
        var sum = px(c, "Width") ?: return null
        for (type in listOf("PaddingLeft", "PaddingRight"))
            if (c.properties.any { it.type == type }) sum += px(c, type) ?: return null
        return sum
    }

    private fun px(c: IRComponent, type: String): Double? =
        ValueExtractors.extractDp(c.properties.lastOrNull { it.type == type }?.data)?.value?.toDouble()

    private fun keyword(c: IRComponent, type: String): String? =
        ValueExtractors.extractKeyword(c.properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')
}
