package com.styleconverter.runtime.lists

// Wave 56 (lane L4, U4) — a `<string>` list marker: `list-style-type: "2. "`
// (css-lists-3 §3.3: "the element's marker string is the specified <string>").
// BYTE-PARALLEL TWIN of ListMarkerString.swift — same rules, same pins.
//
// The converter writes the value as ONE double-quoted CSS string token (its case and
// spaces kept), which is what tells `"disc"` the string from `disc` the keyword.
// A `::marker { content: "x" }` arrives in the same form (tools/titan/
// marker-string-bake.mjs), so this is the one string-marker slot on the wire.
//
// Measured (css-pseudo/first-letter-skip-marker): the reference paints
// "::marker item" on all four rows; both natives painted "1." and "•", the
// container's counter, because the quotes were lost and the text named no style.

/** Decoding and painting rules of a `<string>` marker. */
object ListMarkerString {

    /**
     * Wave 59 (L6) — the triangle of a `<summary>` (css-counter-styles-3 §6.1): a
     * symbol of its own with an empty suffix, so it is a string marker here.
     * [DisclosureTriangle] paints it where it can; other flows are not told apart.
     */
    private val DISCLOSURE = mapOf("disclosure-closed" to DisclosureTriangle.CLOSED, "disclosure-open" to DisclosureTriangle.OPEN)

    /**
     * The marker text of [keyword], or null when it is not a quoted string token —
     * the caller then reads it as a counter-style keyword.
     */
    fun decode(keyword: String?): String? {
        DISCLOSURE[keyword?.lowercase()?.replace('_', '-')]?.let { return it }
        // The converter always writes double quotes; anything else is an identifier.
        if (keyword == null || keyword.length < 2) return null
        if (!keyword.startsWith("\"") || !keyword.endsWith("\"")) return null
        // The text between the quotes, still carrying the converter's escapes.
        val body = keyword.substring(1, keyword.length - 1)
        // Decoded code units accumulate here.
        val out = StringBuilder()
        // Cursor over the body.
        var i = 0
        while (i < body.length) {
            // A plain character, or a trailing lone backslash, stands for itself.
            if (body[i] != '\\' || i + 1 >= body.length) { out.append(body[i]); i++; continue }
            // `\A ` is the converter's spelling of a line feed; `\\` and `\"` are the
            // character after the backslash (css-syntax-3 §4.3.7).
            if (body.startsWith("\\A ", i)) { out.append('\n'); i += 3 } else { out.append(body[i + 1]); i += 2 }
        }
        return out.toString()
    }

    /**
     * [text] as the marker run paints it. The UA sheet gives `::marker`
     * `white-space: pre` (css-lists-3 Appendix A), so its spaces take room even at the
     * end of the run, where a text layout may drop a plain U+0020 from the measured
     * width. U+00A0 has the same advance and is never dropped.
     */
    fun painted(text: String): String = text.replace(' ', '\u00A0')
}
