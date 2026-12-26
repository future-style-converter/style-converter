// typography/inline — wave 58 (lane L10): the space an inline member's own
// box adds on its two sides. Before, any margin or padding made the fold
// refuse the whole line, so "of<span style=padding-left:10px>f</span>ice"
// stood on three lines (css-text/boundary-shaping/boundary-shaping-003).
package com.styleconverter.runtime.typography.inline

// The typed property the fold hands over (pure data).
import com.styleconverter.runtime.core.ir.IRProperty
// Keyword and length readers shared with the other inline gates.
import com.styleconverter.runtime.core.types.LengthUnit
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.types.extractLength

/**
 * MemberSideSpace — what a glyph member's margin, border and padding do on
 * a line (CSS 2.1 §8.3, §8.4, §8.5 and §10.6.1 for inline boxes):
 *   - left and right margin, border and padding push the neighbours away:
 *     each becomes a [Spacer] before or after the member's glyphs;
 *   - top and bottom margins do nothing on a non-replaced inline box;
 *   - top and bottom padding never moves a line; it only widens what a
 *     background or border paints, and MemberBox paints that.
 * Twin: MemberSideSpace.swift. Pure Kotlin, pinned by MemberBoxFoldTest.
 */
object MemberSideSpace {

    /** The strips: [leadPx] wide before the glyphs, [trailPx] after them.
     *  Transparent: what is seen there is painted by MemberBox. */
    data class Space(val leadPx: Float, val trailPx: Float) {
        /** True when the member adds no space at all. */
        val isEmpty: Boolean get() = leadPx <= 0f && trailPx <= 0f
    }

    /** The verdict: the strips, or a named refusal for the fold's log. */
    sealed interface Result {
        data class Admitted(val space: Space) : Result
        data class Refused(val reason: String) : Result
    }

    /** No strips — every member without margin, border or padding. */
    val NONE = Space(0f, 0f)

    // Margins and padding of the two line-direction sides.
    private val SIDE_TYPES = setOf("MarginLeft", "MarginRight", "PaddingLeft", "PaddingRight")

    // CSS 2.1 §8.3: "these properties have no effect on non-replaced inline
    // elements" — a top or bottom margin is inert here whatever its value.
    private val INERT_TYPES = setOf("MarginTop", "MarginBottom")

    // Paints only: see the class note.
    private val PAINT_ONLY_TYPES = setOf("PaddingTop", "PaddingBottom")

    /** The property types this file answers for; the span ring skips them
     *  when the fold says it asked here first. */
    val OWNED_TYPES: Set<String> = SIDE_TYPES + INERT_TYPES + PAINT_ONLY_TYPES

    /** True for the two-sided types a chain of wrappers may repeat: their
     *  widths add up (MemberChain). */
    fun adds(type: String): Boolean = type in SIDE_TYPES

    /** True when [properties] declare a margin or padding this file reads
     *  (zero and other restated initial values do not count). */
    fun declares(properties: List<IRProperty>): Boolean =
        properties.any { it.type in OWNED_TYPES && !InertInitialValue.holds(it) }

    /** A non-negative length in px, `em` of the member's own size [fontPx]
     *  included; null for anything else (%, calc, negative: a strip cannot be
     *  drawn for those, so the fold refuses). */
    fun px(prop: IRProperty, fontPx: Float): Float? = when (val v = extractLength(prop.data)) {
        is LengthValue.Exact -> v.px.toFloat()
        is LengthValue.Relative -> (v.value.toFloat() * fontPx).takeIf { v.unit == LengthUnit.EM }
        else -> null
    }?.takeIf { it >= 0f }

    /** The used width of one side's border (css-backgrounds-3 §3.2, §3.3): 0
     *  without a style, `medium` = 3px without a width. An unreadable width
     *  gives no strip; the ring let the border through as a stated loss. */
    private fun border(props: List<IRProperty>, side: String): Float {
        val keyword = props.firstOrNull { it.type == "Border${side}Style" }
            ?.let { ValueExtractors.extractKeyword(it.data)?.uppercase() }
        if (keyword == null || keyword == "HIDDEN" || keyword == "NONE") return 0f
        val width = props.firstOrNull { it.type == "Border${side}Width" } ?: return 3f
        return ValueExtractors.extractBorderWidth(width.data)?.value ?: 0f
    }

    /**
     * The strips of one member. [properties] is the member's list (a chain
     * of wrappers already merged), [hostProperties] the line's own, [fontPx]
     * the member's font size.
     */
    fun of(properties: List<IRProperty>, hostProperties: List<IRProperty>, fontPx: Float): Result {
        val declared = properties.filterNot { InertInitialValue.holds(it) }
        // Sum each side; a wrapper chain may repeat a type.
        var lead = 0f
        var trail = 0f
        var painted = false
        for (prop in declared) {
            if (prop.type !in SIDE_TYPES && prop.type !in PAINT_ONLY_TYPES) continue
            val value = px(prop, fontPx) ?: return Result.Refused("member-prop:${prop.type}-unresolved")
            when (prop.type) {
                "MarginLeft", "PaddingLeft" -> lead += value
                "MarginRight", "PaddingRight" -> trail += value
                else -> painted = painted || value > 0f
            }
        }
        // In a right-to-left line the left side follows the glyphs; the fold
        // writes strips in string order and does not model that. A border alone
        // folded there before wave 58 as a stated loss and still does.
        if (isRightToLeft(hostProperties)) {
            val paints = declared.any {
                it.type == "BackgroundColor" || it.type == "BackgroundImage" || (it.type.startsWith("Border") && it.type.endsWith("Style"))
            }
            if (lead > 0f || trail > 0f || (painted && paints)) return Result.Refused("member-spacing-rtl")
            return Result.Admitted(NONE)
        }
        return Result.Admitted(Space(lead + border(declared, "Left"), trail + border(declared, "Right")))
    }

    /** The line's own `direction: rtl` (css-writing-modes-4 §2.1). */
    fun isRightToLeft(hostProperties: List<IRProperty>): Boolean = hostProperties.any {
        it.type == "Direction" && ValueExtractors.extractKeyword(it.data)?.uppercase() == "RTL"
    }

    /** A strip as an inline atom: one transparent band (InlineAtomContent). */
    fun atom(widthPx: Float): InlineAtomRing.Spec {
        val clear = InlineAtomRing.Paint.Concrete(0f, 0f, 0f, 0f)
        val none = InlineAtomRing.Side(0f, "NONE", clear)
        return InlineAtomRing.Spec(top = none, right = none, bottom = none, left = InlineAtomRing.Side(widthPx, "SOLID", clear))
    }

    /** U+FEFF: no advance, and no line may break beside it (UAX 14 class WJ).
     *  The platform would break on both sides of an atom (LB20), and so between
     *  a box's edge and its first or last letter. */
    const val JOINER = '\uFEFF'

    /** Before a strip that follows [text]: a word that touches the box stays with
     *  it; after a space or an ideograph the line may break. */
    fun joinsBefore(text: CharSequence): Boolean = text.isNotEmpty() && !text.last().let { it.isWhitespace() || breaksAnywhere(it) }

    /** CJK ideographs, kana and Hangul: UAX 14 allows a break on both sides. */
    fun breaksAnywhere(c: Char): Boolean = c in '\u2E80'..'\u9FFF' && c !in "\u3001\u3002" || c in '\uAC00'..'\uD7A3' || c in '\uF900'..'\uFAFF'
}
