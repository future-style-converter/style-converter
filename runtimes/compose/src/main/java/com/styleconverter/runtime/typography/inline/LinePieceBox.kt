package com.styleconverter.runtime.typography.inline

// Wave 60, round 3: the box around one word of an inline member (LinePieces), and what of the
// member's style goes where. Twin: typography/inline/LinePieces.swift.

import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.AnonymousLine
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRLog
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRRun
import kotlinx.serialization.json.JsonPrimitive

internal object LinePieceBox {

    /** Declarations of an inline member that the paragraph cannot draw and the box around the piece can. */
    private val ON_THE_BOX = setOf("Opacity", "TextTransform", "Position", "Top", "Right", "Bottom", "Left", "Visibility",
        "Translate", "Filter", "MixBlendMode", "ZIndex", "LineHeight", "VerticalAlign")

    private val FOR_WRAPPING = setOf("WhiteSpace", "OverflowWrap", "WordBreak", "TextWrap", "Hyphens", "Quotes")

    private val NO_INDENT = IRProperty("TextIndent", kotlinx.serialization.json.JsonObject(
        mapOf("type" to JsonPrimitive("length"), "px" to JsonPrimitive(0))))

    /**
     * The box that draws [piece], a member's word: an anonymous inline-block with the member as its line. What the
     * paragraph cannot draw goes to that box; a declaration neither knows is lost alone, and logged.
     */
    fun boxed(piece: IRComponent, host: List<IRProperty>, lang: String?): IRComponent {
        val lifted = mutableListOf<IRProperty>()
        fun line(member: IRComponent) = AnonymousLine.line(member, listOf(member), null, listOf(IRRun(child = member.name)), lang)
        // The host as this word's line sees it: with the direction of the word.
        val around = piece.properties.lastOrNull { it.type == "Direction" }?.let { d -> host.filter { it.type != "Direction" } + d } ?: host
        fun holds(member: IRComponent) = AnonymousLine.folds(listOf(member), listOf(IRRun(child = member.name)), around, lang)
        fun lenient(member: IRComponent): IRComponent {
            val inner = member.children?.singleOrNull()?.let(::lenient)
            var out = if (inner == null) member else member.copy(children = listOf(inner), runs = listOf(IRRun(child = inner.name)))
            val tag = out._tag?.lowercase()
            // Any other inline tag looks like a `<span>`.
            if (tag !in InlineSpanRing.STYLED_MEMBER_TAGS) out = out.copy(_tag = "span")
            // Its line does not wrap: the piece is one word (or a `nowrap` member).
            out = out.copy(properties = out.properties.filter { it.type !in FOR_WRAPPING }.let(LinePieces::shifted))
            if (out.properties.none { it.type == "Translate" } && holds(out)) return out
            // Not the declarations but the shape of it: the ordinary renderer draws it.
            if (!holds(out.copy(properties = emptyList()))) return out
            val kept = out.properties.filter { p ->
                // Alone: the same member with this one declaration.
                // The paragraph takes a shift and does not draw it.
                if (p.type != "Translate" && holds(out.copy(properties = listOf(p)))) true
                else {
                    if (p.type in ON_THE_BOX) lifted += p
                    else {
                        PropertyTracker.markUnhandled("inline-member:dropped:${p.type}")
                        IRLog.warn("LinePieces", "inline member: ${p.type} is not drawn, the text stays")
                    }
                    false
                }
            }
            return out.copy(properties = kept)
        }
        fun moves(c: IRComponent): Boolean = c.properties.any { it.type == "Position" || it.type == "Translate" } || c.children.orEmpty().any(::moves)
        val member = if (!moves(piece) && holds(piece)) piece else lenient(piece)
        // The line around a word has the direction of the word, not the one it would inherit.
        piece.properties.lastOrNull { it.type == "Direction" }?.let { lifted += it }
        val box = line(member)
        // The line is indented, not each of its words.
        return box.copy(properties = listOf(IRProperty("Display", JsonPrimitive("INLINE_BLOCK")), NO_INDENT) + lifted)
    }
}
