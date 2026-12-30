package com.styleconverter.runtime.core.renderer

// Wave 61 — the font of a generated box (`::before`, `::marker`), read from the CSS text of its declarations: `font-size`,
// `font-family`, `line-height`, or all three in `font` (css-fonts-4 §2.7). It says what the em and the ch of that box come to.
//
// Twin: Renderer/GeneratedFont.swift on SwiftUI.

import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive

internal object GeneratedFont {

    /** The bases of a generated box with these declarations in a box with [bases]. */
    fun bases(declared: Map<String, String>, bases: LengthText.Bases): LengthText.Bases {
        // A size below 0 is no size (css-fonts-4 §2.5): the declaration is dropped.
        var size = declared["font-size"]?.takeUnless { it.trim().startsWith("-") }
        var family = declared["font-family"]
        var line = declared["line-height"]
        declared["font"]?.let { font ->
            val parts = WrittenTokens.split(font)
            // The first part that is a size. A weight is a bare number.
            val at = parts.indexOfFirst { (WrittenTokens.number(head(it)) ?: 0.0) == 0.0 && LengthText.fontSize(head(it), bases.em, bases) != null }
            // `font: caption` is the system's: its size is not known.
            if (at < 0) return bases.copy(em = null, font = bases.font?.below(null, emptyList()))
            size = head(parts[at])
            line = if ('/' in parts[at]) WrittenTokens.split(parts[at]) { it == '/' }.last() else "normal"
            family = parts.drop(at + 1).joinToString(" ")
        }
        val em = size?.let { LengthText.fontSize(it, bases.em, bases) } ?: if (size == null) bases.em else null
        val face = listOfNotNull(
            family?.let { list -> IRProperty("FontFamily", JsonArray(WrittenTokens.split(list, comma = true).map { JsonPrimitive(it.trim(' ', '"', '\'')) })) },
            declared["font-weight"]?.let { mapOf("bold" to 700, "normal" to 400)[it] ?: it.toIntOrNull() }?.let { IRProperty("FontWeight", JsonPrimitive(it)) })
        val own = bases.copy(em = em, font = bases.font?.below(em, face))
        val height = line?.let { ComputedLine.read(it, own.copy(font = own.font?.onLineHeight(bases.font))) } ?: return own
        return own.copy(font = own.font?.below(em, listOf(IRProperty("LineHeight", height))))
    }

    private fun head(part: String) = WrittenTokens.split(part) { it == '/' }.firstOrNull().orEmpty()

    /** Math, or a unit that counts from the glyphs or the line of a font. */
    fun isBeyondReaders(text: String): Boolean = BEYOND.containsMatchIn(text)

    private val BEYOND = Regex("\\(|[0-9.]r?(ch|ex|cap|ic|lh)\\s*$", RegexOption.IGNORE_CASE)
}
