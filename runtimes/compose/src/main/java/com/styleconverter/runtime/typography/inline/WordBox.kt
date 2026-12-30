// typography/inline — wave 59 (lane L6): an inline-block, inline-flex or
// inline-grid box that holds one word and paints nothing. It stands on the line
// as one piece (CSS 2.1 §9.2.2), and its baseline is its text's
// (css-align-3 §9.1), so it looks exactly like the word itself. The fold refused
// it, and `P<div>AS</div>S` stood on three lines
// (css-display/display-contents-before-after-003).
package com.styleconverter.runtime.typography.inline

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull

/** Twin: WordBox.swift, same rules. Pinned by WordBoxTest. */
object WordBox {

    private val DISPLAYS = setOf("INLINE_BLOCK", "INLINE_FLEX", "INLINE_GRID")

    /** What the box may declare besides its `display`: how it places several
     *  items. One word is one item, and the box is as large as the word. */
    private val PLACING = setOf(
        "FlexDirection", "FlexWrap", "JustifyContent", "AlignItems", "AlignContent", "RowGap", "ColumnGap")

    /** [member] as a plain `<span>` with the same word, or null when it is not such a box. */
    fun asSpan(member: IRComponent): IRComponent? {
        badge(member)?.let { return it }
        val display = member.properties.lastOrNull { it.type == "Display" } ?: return null
        if (ValueExtractors.extractKeyword(display.data)?.uppercase() !in DISPLAYS) return null
        // A line may break inside a longer text, but not inside the box.
        if (!isWord(member._text ?: return null)) return null
        if (!member.children.isNullOrEmpty() || member.pseudos != null) return null
        if (!member.runs.isNullOrEmpty() || !member.decorations.isNullOrEmpty() || member.markerText != null) return null
        if (member.properties.any { it.type != "Display" && !InertInitialValue.isBoxSizing(it) && it.type !in PLACING }) return null
        return member.copy(properties = emptyList(), _tag = "span")
    }

    /**
     * Wave 60: a `display: inline-block` member of one word, with a box of its own (a
     * badge, a counter). It cannot break, so it stands in the line like an inline box
     * with the same padding and border (CSS 2.1 §10.8.1); only its vertical padding
     * would make the line higher, and MemberBox paints that over it.
     * A size, a position or a vertical margin of its own needs a real box: refused.
     */
    private fun badge(member: IRComponent): IRComponent? {
        if (LineBoxChildMetrics.keyword(member.properties, "Display") != "inline_block") return null
        if (!isWord(member._text ?: return null)) return null
        if (!member.children.isNullOrEmpty() || member.pseudos != null) return null
        if (!member.runs.isNullOrEmpty() || member.markerText != null) return null
        if (member.properties.none { it.type.startsWith("Padding") || it.type == "BackgroundColor" }) return null
        if (member.properties.any { it.type in OWN_SIZE && !InertInitialValue.holds(it) }) return null
        if (raisesLine(member)) return null
        // The box is the member's own; the word is not underlined by a line around it.
        // `vertical-align: middle` puts the middle of the badge half an `x` over the baseline
        // (CSS 2.1 §10.8.1). For a badge in smaller type that is its own baseline within half
        // a pixel: 0.27 em of the line against 0.36 em of the badge.
        val smaller = member.properties.any { it.type == "FontSize" }
        return member.copy(properties = member.properties.filterNot {
            it.type == "Display" || it.type in OWN_SIZE || (smaller && isMiddle(it))
        })
    }

    /**
     * Is [member] with its padding and border clearly higher than the line it stands in? Then the line grows
     * (CSS 2.1 §10.8.1), which a paragraph cannot: the box is one (LinePieces). Type as large as the text around it has
     * the line's own height already; smaller type leaves the difference of the two line heights, taken as 1.5 of a size
     * of 16px, for the wire does not say here what the line has.
     */
    private fun raisesLine(member: IRComponent): Boolean {
        fun px(type: String) = member.properties.lastOrNull { it.type == type }?.let { ValueExtractors.extractDp(it.data)?.value } ?: 0f
        val around = px("PaddingTop") + px("PaddingBottom") + px("BorderTopWidth") + px("BorderBottomWidth")
        // Wave 61: `font-size: 150%` too; a badge with it stood in the line with its padding over the text above.
        val size = InlineSpanRing.fontSize(member.properties).let { (px, share) -> px ?: ((share ?: 1f) * 16f) }
        return around > (16f - size).coerceAtLeast(0f) * 1.5f + 1f && member.properties.none { it.type == "LineHeight" }
    }

    /** The line height inside [member] when it is a badge, in px; null for `normal`. */
    fun linePx(member: IRComponent, style: InlineSpanRing.Style, host: List<IRProperty>): Float? {
        if (badge(member) == null) return null
        val size = style.fontSizePx ?: ((style.fontSizeEm ?: 1f) * (ClampReads.fontPx(host, 16f) ?: 16f))
        style.own.line?.let { return it.usedPx(size) }
        val line = host.lastOrNull { it.type == "LineHeight" }?.data ?: return null
        return ValueExtractors.extractDp(line)?.value
            ?: ((line as? JsonObject)?.get("multiplier") as? JsonPrimitive)?.floatOrNull?.let { it * size }
    }

    private fun isMiddle(p: IRProperty): Boolean = p.type == "VerticalAlign" &&
        ((p.data as? JsonObject)?.get("value") as? JsonPrimitive)?.contentOrNull?.lowercase() == "middle"

    private val OWN_SIZE = setOf(
        "Width", "Height", "MinWidth", "MinHeight", "MaxWidth", "MaxHeight", "InlineSize", "BlockSize",
        "Position", "OverflowX", "OverflowY", "MarginTop", "MarginBottom", "Transform", "WritingMode")

    /** Letters and digits of an alphabet: no line can break inside. */
    fun isWord(text: String): Boolean = text.isNotEmpty() && text.all {
        it in '0'..'9' || it in 'A'..'Z' || it in 'a'..'z' || it in '\u00C0'..'\u024F'
    }
}
