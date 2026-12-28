package com.styleconverter.runtime.typography

// Wave 58 (item 58.37) — the face the browser's own style sheet gives an element that marks
// a phrase (HTML §15.3.4): `strong, b { font-weight: bolder }` and
// `cite, dfn, em, i, var { font-style: italic }`.
//
// A phrase inside a sentence is drawn by the fold (InlineSpanRing) or by `meta.textStyles`. This
// is for the element that is a box of its own: css-transforms/backface-visibility-hidden-
// animated-001 floats an `<i>`, and its word came out upright. Called by [UAElementFontRule]
// at the same place in the cascade: the author's own declaration wins, an inherited one loses.
// Twin: UAPhraseFace.swift.

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.typography.inline.PhraseStyles
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

object UAPhraseFace {

    private val BOLDER = setOf("strong", "b")
    private val ITALIC = setOf("address", "cite", "dfn", "em", "i", "var")

    /** [merged] with the sheet's declaration for [tag], or null when the sheet or the author says nothing new. */
    fun apply(tag: String?, own: List<IRProperty>, merged: List<IRProperty>): List<IRProperty>? {
        val entry = when (tag?.lowercase()) {
            in BOLDER -> {
                // css-fonts-4 §2.2.1: relative to the inherited weight.
                val inherited = ValueExtractors.extractFontWeight(
                    merged.lastOrNull { it.type == "FontWeight" }?.data) ?: 400
                IRProperty("FontWeight", JsonObject(mapOf("weight" to JsonPrimitive(PhraseStyles.bolder(inherited)))))
            }
            in ITALIC -> IRProperty("FontStyle", JsonPrimitive("italic"))
            else -> return null
        }
        // `font` sets both longhands.
        if (own.any { it.type == entry.type || it.type == "Font" }) return null
        // One entry is left, so readers of the first and of the last one agree.
        return merged.filter { it.type != entry.type } + entry
    }
}
