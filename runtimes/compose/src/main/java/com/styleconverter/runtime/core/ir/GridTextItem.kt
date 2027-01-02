package com.styleconverter.runtime.core.ir

// Wave 64. css-flexbox-1 §4: the text of a flex container stands in an anonymous item, and `justify-content` moves that
// item along the line: the label of a link drawn as a button, the one word of an overlay. Android drew the text as the
// container's own label, as wide as the container, so there was no room to move it in and it stayed at the left.
//
// Only a container of one text that it moves: in every other one the item begins where the label does.
//
// Twin: Models/GridTextItem.swift, which makes an item of the text of a grid too; here the grid code places that label.

import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonPrimitive

internal object GridTextItem {

    private val MOVING = setOf("CENTER", "FLEX_END", "END", "RIGHT", "SPACE_AROUND", "SPACE_EVENLY")
    /** Controls place their own label. */
    private val CONTROLS = setOf("button", "summary")

    fun applied(box: IRComponent): IRComponent {
        if (!box.children.isNullOrEmpty()) {
            val arranges = word(box, "Display") in setOf("FLEX", "INLINE_FLEX", "GRID", "INLINE_GRID")
            return box.copy(children = box.children.map { applied(if (arranges) asItem(it) else it) })
        }
        if (box.pseudos != null || box._text.isNullOrBlank() || !movesItsText(box)) return box
        val item = IRComponent(id = box.id + "#text", name = box.name + "#text", _text = box._text, _tag = "div",
            decorations = box.decorations, textStyles = box.textStyles, lang = box.lang)
        return box.copy(_text = null, runs = null, textStyles = null, decorations = null, children = listOf(item))
    }

    private fun word(box: IRComponent, type: String) =
        ValueExtractors.extractKeyword(box.properties.lastOrNull { it.type == type }?.data)?.uppercase()?.replace('-', '_')

    /**
     * css-display-3 §2.7: an item of a flex box or a grid is a block. `inline-flex` on a tab is `flex` there: as wide as its
     * share of the line, not as its word.
     */
    private fun asItem(child: IRComponent): IRComponent {
        val block = mapOf("INLINE_FLEX" to "FLEX", "INLINE_GRID" to "GRID")[word(child, "Display")] ?: return child
        if (word(child, "Position") in setOf("ABSOLUTE", "FIXED")) return child
        return child.copy(properties = child.properties.filter { it.type != "Display" } + IRProperty("Display", JsonPrimitive(block)))
    }

    private fun movesItsText(box: IRComponent): Boolean {
        fun word(type: String) = word(box, type)
        val display = word("Display")
        if (display !in setOf("FLEX", "INLINE_FLEX") || box._tag?.lowercase() in CONTROLS) return false
        if (word("WritingMode") !in setOf(null, "HORIZONTAL_TB")) return false
        val along = word("JustifyContent") in MOVING
        val direction = word("FlexDirection")
        val moved = when (direction) {
            // The line of a turned row begins at the right (§5.1), so only its end is where the label stands.
            "ROW_REVERSE" -> word("JustifyContent") !in setOf("FLEX_END", "START", "LEFT")
            // And that of a turned column at the bottom.
            "COLUMN_REVERSE" -> word("JustifyContent") !in setOf("FLEX_END", "START") || word("AlignItems") in MOVING
            "COLUMN" -> along || word("AlignItems") in MOVING
            else -> along
        }
        // A box as wide as its text has no room to share out.
        val sizes = if (direction?.startsWith("COLUMN") == true) setOf("Width", "MinWidth", "Height", "MinHeight") else setOf("Width", "MinWidth")
        return moved && (display == "FLEX" || box.properties.any { it.type in sizes })
    }
}
