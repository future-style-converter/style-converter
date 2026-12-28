package com.styleconverter.runtime.lists

// Wave 60, round 7 — `li::marker { color; font-weight; font-style }` (css-lists-3 §3.1.1): the author's own
// letters for the number or the bullet. The item's style is the ground, the rule changes what it names.
// The other properties a marker may have (`content`, a size) are resolved elsewhere or left alone.
// Twin: StyleEngine/lists/MarkerInk.swift on SwiftUI.

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import com.styleconverter.runtime.content.PseudoDeclarations
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.typography.TextStyleApplier
import kotlinx.serialization.json.JsonObject

internal object ListMarkerOwnStyle {

    private val NAMES = setOf("color", "font-weight", "font-style")

    private val LETTERS = setOf("FontSize", "FontFamily", "FontWeight", "FontStyle", "LineHeight", "LetterSpacing", "Color")

    /**
     * css-lists-3 §3.1.1: the marker inherits from its list item, not from the list. [list] holds the letters of the
     * list; what [item] declares itself goes over them, so a `li { line-height: 22px }` has its number on its line.
     */
    private fun ofItem(list: TextStyle, item: IRComponent): TextStyle {
        val own = item.properties.filter { it.type in LETTERS }
        if (own.isEmpty()) return list
        val base = list.fontSize.takeIf { it.isSp }?.value
        val said = TextStyleApplier.extractTextStyle(own, base)
        // A line height that is a number counts from the item's own size, also where only the size is declared.
        val again = if (own.any { it.type == "FontSize" } && said.fontSize.isSp && !said.lineHeight.isSp && base != null &&
            list.lineHeight.isSp) list.lineHeight * (said.fontSize.value / base) else said.lineHeight
        return list.copy(
            fontSize = if (said.fontSize.isSp) said.fontSize else list.fontSize,
            fontFamily = said.fontFamily ?: list.fontFamily, fontWeight = said.fontWeight ?: list.fontWeight,
            fontStyle = said.fontStyle ?: list.fontStyle, lineHeight = if (again.isSp) again else list.lineHeight,
            letterSpacing = if (said.letterSpacing.isSp) said.letterSpacing else list.letterSpacing,
            color = TextStyleApplier.extractTextColor(own)?.takeIf { it != Color.Unspecified } ?: list.color)
    }

    /** [list] with what [item] and its `::marker` rule say. */
    fun applied(list: TextStyle, item: IRComponent): TextStyle {
        val style = ofItem(list, item)
        val declared = (item.pseudos?.get("marker") as? JsonObject)?.get("properties") as? JsonObject ?: return style
        val known = JsonObject(declared.filterKeys { it.trim().lowercase() in NAMES })
        if (known.isEmpty()) return style
        val typed = PseudoDeclarations.typed(known, "marker")
        val own = TextStyleApplier.extractTextStyle(typed)
        val ink = TextStyleApplier.extractTextColor(typed)?.takeIf { it != Color.Unspecified }
        return style.copy(color = ink ?: style.color, fontWeight = own.fontWeight ?: style.fontWeight, fontStyle = own.fontStyle ?: style.fontStyle)
    }
}
