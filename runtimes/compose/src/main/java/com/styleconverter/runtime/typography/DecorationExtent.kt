// DecorationExtent.kt — what ONE decorating box says about its own line
// (wave 57, lane L3): which part of the run it covers, its
// `text-decoration-inset`, and its own offset, thickness and style.
//
// TWIN of runtimes/swiftui/…/typography/decoration/DecorationExtent.swift —
// same fields, same units, same parse table. Change one, change both.
//
// A paragraph used to know only "underline, blue": every line ran under the
// whole text and used the paragraph's own thickness, offset and size
// (css-text-decor/text-decoration-inset-001 underlined the sentence instead of
// one word).
package com.styleconverter.runtime.typography

/** A length of css-text-decor-4 §2.4 / §2.5 / §2.6, kept as the sum of its
 *  units because only the painter knows the box's font size. */
data class DecorationLength(
    val px: Float = 0f,
    /** Factor of the DECORATING BOX's font size (css-values-4 §6.1.1). */
    val em: Float = 0f,
    /** Factor of the advance of "0". */
    val ch: Float = 0f,
    /** `auto` / `from-font`: the runtime's own font-derived value. */
    val isAuto: Boolean = false,
) {
    fun resolve(fontSizePx: Float, chPx: Float): Float = px + em * fontSizePx + ch * chPx

    companion object {
        val ZERO = DecorationLength()
        val AUTO = DecorationLength(isAuto = true)

        // One number and one unit; exponents never occur in authored lengths.
        private val TOKEN = Regex("""([-+]?(?:\d+\.?\d*|\.\d+))([a-z%]*)""")

        /** One authored token; null when this table cannot read it (the caller
         *  reports it and keeps the initial value). */
        fun parse(token: String): DecorationLength? {
            val t = token.trim().lowercase()
            // `from-font` needs the face's own underline metrics, which neither
            // native text API hands out; `auto` is the closest value.
            if (t == "auto" || t == "from-font") return AUTO
            val m = TOKEN.matchEntire(t) ?: return null
            val v = m.groupValues[1].toFloat()
            return when (m.groupValues[2]) {
                "px" -> DecorationLength(px = v)
                "em" -> DecorationLength(em = v)
                // A percentage thickness or offset is of 1em (§2.4, §2.5).
                "%" -> DecorationLength(em = v / 100f)
                // 16 px: the root size every other extractor assumes.
                "rem" -> DecorationLength(px = v * 16f)
                "ch" -> DecorationLength(ch = v)
                "pt" -> DecorationLength(px = v * 96f / 72f)
                // Only zero may go without a unit (css-values-4 §6).
                "" -> if (v == 0f) ZERO else null
                else -> null
            }
        }
    }
}

/** See the file header. The defaults describe a box around the whole run that
 *  declares nothing. */
data class DecorationExtent(
    /** UTF-16 offsets into the run's text; null = the whole run. */
    val start: Int? = null,
    val end: Int? = null,
    /** §2.6: how far the first / last end of the line moves inwards. */
    val insetStart: DecorationLength = DecorationLength.ZERO,
    val insetEnd: DecorationLength = DecorationLength.ZERO,
    /** Null = the paragraph's own declaration holds for these three. */
    val style: DecorationOps.LineStyle? = null,
    val thickness: DecorationLength? = null,
    val underlineOffset: DecorationLength? = null,
    /** The box's font size, as px or as a factor of the paragraph's; the
     *  automatic thickness and the em lengths follow it, not the paragraph. */
    val fontSizePx: Float? = null,
    val fontSizeEm: Float = 1f,
    /** The box's own `super` / `sub` shift. A line follows ITS box, never the
     *  shifted words inside it (css-text-decor-3 §2.1). */
    val shift: com.styleconverter.runtime.typography.inline.InlineSpanRing.VerticalShift? = null,
    /** `box-decoration-break: clone`: the inset applies to every fragment. */
    val clone: Boolean = false,
) {
    fun boxFontSizePx(paragraphPx: Float): Float = fontSizePx ?: (fontSizeEm * paragraphPx)
}
