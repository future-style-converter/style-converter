// typography/inline — wave 58 (lane L10): `unicode-bidi` on a line member
// (css-text/boundary-shaping/boundary-shaping-008 isolates one letter of
// "office"; the fold refused the property and the word stood on three lines).
package com.styleconverter.runtime.typography.inline

import kotlinx.serialization.json.JsonElement
import com.styleconverter.runtime.core.types.ValueExtractors

/**
 * MemberBidi — what a member's `unicode-bidi` does on a line.
 *
 * `normal`, `embed` and `isolate` open no new direction by themselves
 * (css-writing-modes-4 §2.2): the member keeps the line's direction, and in
 * a left-to-right line without right-to-left characters or bidi controls
 * every embedding level stays even, so UAX 9 REORDERS nothing. The fold
 * checks the merged line with [hasRightToLeft]; `bidi-override`,
 * `isolate-override` and `plaintext` stay refused.
 * `isolate` still changes the glyphs: text is not shaped across a bidi
 * isolation boundary (css-text-3 §7.3), so "of<span isolate>f</span>ice" has
 * no ffi ligature. The fold writes [BREAK] on both edges of such a member.
 * Twin: MemberBidi.swift.
 */
object MemberBidi {

    /** True for the keywords that cannot reorder an all-left-to-right line. */
    fun isOrderNeutral(data: JsonElement): Boolean =
        when (ValueExtractors.extractKeyword(data)?.uppercase()) {
            "NORMAL", "EMBED", "ISOLATE" -> true
            else -> false
        }

    /** True for the keywords that open an embedding or an isolate; `normal`
     *  is the initial value and does nothing in any line. */
    fun opensLevel(data: JsonElement): Boolean =
        when (ValueExtractors.extractKeyword(data)?.uppercase()) {
            "EMBED", "ISOLATE" -> true
            else -> false
        }

    /** True for `isolate`: both edges of the member are bidi isolation
     *  boundaries, where shaping stops (css-text-3 §7.3). */
    fun isolates(data: JsonElement): Boolean =
        ValueExtractors.extractKeyword(data)?.uppercase() == "ISOLATE"

    /** U+200C ZERO WIDTH NON-JOINER: no advance, no break opportunity
     *  (UAX 14 class CM), and the shaper forms no ligature across it. */
    const val BREAK = '\u200C'

    /** True when [text] holds a right-to-left character or a bidi control
     *  (UAX 9 table 4: R, AL and the explicit formatting characters). */
    fun hasRightToLeft(text: CharSequence): Boolean = text.any { ch ->
        val c = ch.code
        // Hebrew, Arabic, Syriac, Thaana, NKo and the Arabic extensions.
        c in 0x0590..0x08FF ||
            // Presentation forms and the surrogates of the RTL planes.
            c in 0xFB1D..0xFDFF || c in 0xFE70..0xFEFF || c in 0xD800..0xDFFF ||
            // LRM/RLM, embeddings, overrides and isolates.
            c == 0x200E || c == 0x200F || c in 0x202A..0x202E || c in 0x2066..0x2069
    }
}
