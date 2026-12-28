package com.styleconverter.runtime.typography.inline

// ── Wave 60 — `text-transform` in a folded line ──────────────────────────
// The label applies the line's keyword to the whole merged string, and then a
// member's own `none` is lost, so the fold refused every such line. Upper and
// lower case look at one letter at a time (css-text-3 §2.1): the fold writes them
// into each piece, and the label is told that it is done (Folded.cased).
//
// Twin: typography/inline/MemberCase.swift on SwiftUI.

import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors

enum class MemberCase {
    AS_WRITTEN, UPPER, LOWER,

    /** `capitalize` (needs the word limits of the whole line) and the width keywords. */
    REFUSED;

    fun apply(text: String): String = when (this) {
        UPPER -> text.uppercase()
        LOWER -> text.lowercase()
        AS_WRITTEN, REFUSED -> text
    }

    companion object {
        /** What [properties] declare, else [outer]. */
        fun of(properties: List<IRProperty>, outer: MemberCase = AS_WRITTEN): MemberCase {
            val prop = properties.lastOrNull { it.type == "TextTransform" } ?: return outer
            if (InertInitialValue.holds(prop)) return AS_WRITTEN
            return when (ValueExtractors.extractKeyword(prop.data)?.uppercase()?.replace('-', '_')) {
                "UPPERCASE" -> UPPER
                "LOWERCASE" -> LOWER
                "NONE" -> AS_WRITTEN
                else -> REFUSED
            }
        }
    }
}
