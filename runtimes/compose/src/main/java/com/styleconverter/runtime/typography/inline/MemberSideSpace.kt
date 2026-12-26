// typography/inline — wave 58 (lane L10): the space an inline member's own
// box adds on its two sides. Before, any margin or padding made the fold
// refuse the whole line, so "of<span style=padding-left:10px>f</span>ice"
// stood on three lines (css-text/boundary-shaping/boundary-shaping-003).
package com.styleconverter.runtime.typography.inline

// The typed property the fold hands over (pure data).
import com.styleconverter.runtime.core.ir.IRProperty
// Keyword and length readers shared with the other inline gates.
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
 *     background or border paints, so it is admitted on a box that paints
 *     neither and refused (named) on one that does.
 * Twin: MemberSideSpace.swift. Pure Kotlin, pinned by MemberBoxFoldTest.
 */
object MemberSideSpace {

    /** One strip beside the glyphs: [widthPx] wide, painted [ink] or, when
     *  null, transparent (margins; padding without a background). */
    data class Spacer(val widthPx: Float, val ink: InlineSpanRing.Ink?)

    /** The strips in line order: [lead] before the glyphs, [trail] after. */
    data class Space(val lead: List<Spacer>, val trail: List<Spacer>) {
        /** True when the member adds no space at all. */
        val isEmpty: Boolean get() = lead.isEmpty() && trail.isEmpty()
    }

    /** The verdict: the strips, or a named refusal for the fold's log. */
    sealed interface Result {
        data class Admitted(val space: Space) : Result
        data class Refused(val reason: String) : Result
    }

    /** No strips — every member without margin, border or padding. */
    val NONE = Space(emptyList(), emptyList())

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

    /** An exact, non-negative px length, or null (%, em, calc, negative:
     *  a strip cannot be drawn for those, so the fold refuses). */
    private fun px(prop: IRProperty): Float? =
        (extractLength(prop.data) as? LengthValue.Exact)?.px?.toFloat()?.takeIf { it >= 0f }

    /** The first non-inert declaration of [type], or null. */
    private fun declared(props: List<IRProperty>, type: String): IRProperty? =
        props.firstOrNull { it.type == type && !InertInitialValue.holds(it) }

    /** One side's border strip, or null when the side has no painting
     *  style. The fold already let a bordered member through with the ring
     *  as a stated loss, so nothing here refuses: a width this file cannot
     *  read gives no strip, a colour it cannot read a transparent one. */
    private fun border(props: List<IRProperty>, side: String): Spacer? {
        // css-backgrounds-3 §3.2: without a style the side has no width.
        val style = declared(props, "Border${side}Style") ?: return null
        val keyword = ValueExtractors.extractKeyword(style.data)?.uppercase()
        if (keyword == null || keyword == "HIDDEN") return null
        // §3.3: the initial width is `medium`, 3px in every browser.
        val widthProp = props.firstOrNull { it.type == "Border${side}Width" }
        val width = if (widthProp == null) 3f else px(widthProp) ?: return null
        // §3.1: the colour, else the member's own text colour.
        val color = props.firstOrNull { it.type == "Border${side}Color" } ?: props.firstOrNull { it.type == "Color" }
        val ink = color?.let { InlineSpanRing.inkOf(it.data) }
        return Spacer(width, ink?.takeIf { it.a > 0f })
    }

    /** Join neighbouring transparent strips into one. */
    private fun joined(strips: List<Spacer>): List<Spacer> {
        val out = mutableListOf<Spacer>()
        for (strip in strips) {
            if (strip.widthPx <= 0f) continue
            val last = out.lastOrNull()
            if (last != null && last.ink == null && strip.ink == null) {
                out[out.size - 1] = Spacer(last.widthPx + strip.widthPx, null)
            } else {
                out += strip
            }
        }
        return out
    }

    /**
     * The strips of one member. [properties] is the member's list (a chain
     * of wrappers already merged), [hostProperties] the line's own.
     */
    fun of(properties: List<IRProperty>, hostProperties: List<IRProperty>, borders: Boolean = true): Result {
        val read = properties.filterNot { InertInitialValue.holds(it) }
        // Sum each kind per side; a wrapper chain may repeat a type.
        var marginLeft = 0f; var marginRight = 0f
        var paddingLeft = 0f; var paddingRight = 0f
        var paintOnly: String? = null
        for (prop in read) {
            if (prop.type in INERT_TYPES) continue
            if (prop.type !in SIDE_TYPES && prop.type !in PAINT_ONLY_TYPES) continue
            val value = px(prop) ?: return Result.Refused("member-prop:${prop.type}-unresolved")
            when (prop.type) {
                "MarginLeft" -> marginLeft += value
                "MarginRight" -> marginRight += value
                "PaddingLeft" -> paddingLeft += value
                "PaddingRight" -> paddingRight += value
                else -> if (value > 0f) paintOnly = prop.type
            }
        }
        // What the box paints behind its glyphs, if anything.
        val background = read.firstOrNull { it.type == "BackgroundColor" }?.let { InlineSpanRing.inkOf(it.data) }
        val paintsBox = read.any {
            it.type == "BackgroundColor" || it.type == "BackgroundImage" ||
                (it.type.startsWith("Border") && it.type.endsWith("Style"))
        }
        // Top/bottom padding on a painting box grows the painted area, which
        // no strip beside the glyphs can show.
        if (paintOnly != null && paintsBox) return Result.Refused("member-prop:$paintOnly-painted")
        // [borders] false: the caller keeps the border a stated loss. So does
        // a right-to-left line, where strips are refused below: a bordered
        // member folded there before wave 58 and must not start refusing.
        val strips = borders && !isRightToLeft(hostProperties)
        val borderLeft = if (strips) border(read, "Left") else null
        val borderRight = if (strips) border(read, "Right") else null
        // Outside in on the left, inside out on the right (CSS 2.1 §8.1).
        val lead = joined(listOfNotNull(
            Spacer(marginLeft, null), borderLeft, Spacer(paddingLeft, background?.takeIf { it.a > 0f })))
        val trail = joined(listOfNotNull(
            Spacer(paddingRight, background?.takeIf { it.a > 0f }), borderRight, Spacer(marginRight, null)))
        val space = Space(lead, trail)
        // In a right-to-left line the left side follows the glyphs; the fold
        // writes strips in string order and does not model that. Only margin
        // and padding get here (the border strips were left out above).
        if (!space.isEmpty && isRightToLeft(hostProperties)) return Result.Refused("member-spacing-rtl")
        return Result.Admitted(space)
    }

    /** The line's own `direction: rtl` (css-writing-modes-4 §2.1). */
    fun isRightToLeft(hostProperties: List<IRProperty>): Boolean = hostProperties.any {
        it.type == "Direction" && ValueExtractors.extractKeyword(it.data)?.uppercase() == "RTL"
    }

    /** The strip as an inline atom: one left band of the strip's width
     *  (InlineAtomContent draws it over the content area, css-inline-3 §4). */
    fun atom(strip: Spacer): InlineAtomRing.Spec {
        val none = InlineAtomRing.Side(0f, "NONE", InlineAtomRing.Paint.Concrete(0f, 0f, 0f, 0f))
        val ink = strip.ink
        val paint = if (ink == null) InlineAtomRing.Paint.Concrete(0f, 0f, 0f, 0f)
            else InlineAtomRing.Paint.Concrete(ink.r, ink.g, ink.b, ink.a)
        return InlineAtomRing.Spec(top = none, right = none, bottom = none, left = InlineAtomRing.Side(strip.widthPx, "SOLID", paint))
    }
}
