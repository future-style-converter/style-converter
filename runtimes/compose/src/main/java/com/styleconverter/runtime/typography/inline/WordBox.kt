// typography/inline — wave 59 (lane L6): an inline-block, inline-flex or
// inline-grid box that holds one word and paints nothing. It stands on the line
// as one piece (CSS 2.1 §9.2.2), and its baseline is its text's
// (css-align-3 §9.1), so it looks exactly like the word itself. The fold refused
// it, and `P<div>AS</div>S` stood on three lines
// (css-display/display-contents-before-after-003).
package com.styleconverter.runtime.typography.inline

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.types.ValueExtractors

/** Twin: WordBox.swift, same rules. Pinned by WordBoxTest. */
object WordBox {

    private val DISPLAYS = setOf("INLINE_BLOCK", "INLINE_FLEX", "INLINE_GRID")

    /** What the box may declare besides its `display`: how it places several
     *  items. One word is one item, and the box is as large as the word. */
    private val PLACING = setOf(
        "FlexDirection", "FlexWrap", "JustifyContent", "AlignItems", "AlignContent", "RowGap", "ColumnGap")

    /** [member] as a plain `<span>` with the same word, or null when it is not such a box. */
    fun asSpan(member: IRComponent): IRComponent? {
        val display = member.properties.lastOrNull { it.type == "Display" } ?: return null
        if (ValueExtractors.extractKeyword(display.data)?.uppercase() !in DISPLAYS) return null
        // A line may break inside a longer text, but not inside the box.
        if (!isWord(member._text ?: return null)) return null
        if (!member.children.isNullOrEmpty() || member.pseudos != null) return null
        if (!member.runs.isNullOrEmpty() || !member.decorations.isNullOrEmpty() || member.markerText != null) return null
        if (member.properties.any { it.type != "Display" && it.type !in PLACING }) return null
        return member.copy(properties = emptyList(), _tag = "span")
    }

    /** Letters and digits of an alphabet: no line can break inside. */
    fun isWord(text: String): Boolean = text.isNotEmpty() && text.all {
        it in '0'..'9' || it in 'A'..'Z' || it in 'a'..'z' || it in '\u00C0'..'\u024F'
    }
}
