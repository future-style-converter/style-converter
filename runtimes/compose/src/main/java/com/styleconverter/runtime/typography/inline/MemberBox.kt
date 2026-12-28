// typography/inline — wave 59 (lane L3): the box an inline member paints around
// its glyphs. Before, a member's border was two bars beside its word, without a
// top and a bottom side (css-overflow/line-clamp/block-ellipsis-005), and a
// painted member with top or bottom padding broke its line into blocks: an
// ordinary `<code style="padding: 2px 6px; border: 1px solid">` in a sentence.
package com.styleconverter.runtime.typography.inline

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.styleconverter.runtime.borders.radius.BorderRadiusConfig
import com.styleconverter.runtime.borders.radius.BorderRadiusExtractor
import com.styleconverter.runtime.borders.sides.AllBordersConfig
import com.styleconverter.runtime.borders.sides.BorderSideConfig
import com.styleconverter.runtime.borders.sides.BorderSideExtractor
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.effects.backdrop.BackdropChain

/**
 * One member's box over [start] until [end] of the merged text (its glyphs).
 *
 * CSS 2.1 §10.6.1 and §10.8.1: the box is as high as the content area of the
 * member's own font plus its vertical padding and border, and none of that makes
 * the line higher. §9.4.2 / css-break-3 §5.4: over several lines it is one long
 * box cut at the line ends. The room of its left and right side is held by the
 * strips of [MemberSideSpace]; this box is painted over them.
 * Twin: MemberBox.swift. Read by [InlineRunFold], painted by [MemberBoxPaint].
 */
data class MemberBox(
    val start: Int,
    val end: Int,
    /** Border and padding of the left and of the right side, CSS px. */
    val leadPx: Float,
    val trailPx: Float,
    val padTopPx: Float,
    val padBottomPx: Float,
    /** A side without a colour of its own has null: `currentColor`. */
    val borders: AllBordersConfig,
    val background: Color?,
    val radius: BorderRadiusConfig,
    /** The member's size, shift and ink. */
    val style: InlineSpanRing.Style,
    /** `box-decoration-break: clone`: every piece has all four sides. Not drawn yet, and said so. */
    val clones: Boolean = false,
    /** `backdrop-filter`, see [InlineBackdrop]. */
    val backdrop: BackdropChain? = null,
    /** Wave 60: the line height of an inline-block member (WordBox): its box holds a
     *  whole line, not only the content area (CSS 2.1 §10.6.6). */
    val linePx: Float? = null,
) {
    /** The box with the space its own line has above and below the content area. */
    fun withOwnLine(ascent: Float, descent: Float): MemberBox {
        val line = linePx ?: return this
        val rest = line - ascent - descent
        return if (rest <= 0f) this else copy(padTopPx = padTopPx + rest / 2f, padBottomPx = padBottomPx + rest / 2f)
    }

    /** The part of the box on one line, before it is placed: glyph edges and baseline. */
    data class Fragment(val left: Float, val right: Float, val baseline: Float, val isFirst: Boolean, val isLast: Boolean)

    /** A painted piece; [cut] is where it starts in the uncut box. */
    data class Piece(val left: Float, val top: Float, val width: Float, val cut: Float)

    private fun topPx() = padTopPx + sidePx(borders.top)
    private fun bottomPx() = padBottomPx + sidePx(borders.bottom)

    /** Height of the box around a content area of [ascent] + [descent]. */
    fun heightPx(ascent: Float, descent: Float): Float = ascent + descent + topPx() + bottomPx()

    /** One piece per line, on whole px as Blink snaps a box; [ascent] is whole. */
    fun pieces(fragments: List<Fragment>, ascent: Float): List<Piece> {
        fun whole(x: Float) = kotlin.math.floor(x + 0.5f)
        var cut = 0f
        return fragments.map { f ->
            // Only the ends of the box have its side edges (box-decoration-break: slice).
            val left = whole(f.left - if (f.isFirst) leadPx else 0f)
            val width = whole(f.right + if (f.isLast) trailPx else 0f) - left
            val top = whole(f.baseline - ascent - topPx())
            Piece(left, top, width, cut).also { cut += width }
        }
    }

    companion object {
        /** Corner types; the span ring lets them pass when the fold asked here. */
        val RADIUS_TYPES: Set<String> = setOf(
            "BorderTopLeftRadius", "BorderTopRightRadius", "BorderBottomRightRadius", "BorderBottomLeftRadius")

        private fun sidePx(side: BorderSideConfig): Float = if (side.hasBorder) side.width!!.value else 0f

        /**
         * The box of a member with [properties] and folded [style], or null when it
         * paints nothing a text range cannot show: a background alone stays the
         * range's own (SpanFills), so only space, a border or a corner makes a box.
         * [fontPx] is the member's size, for lengths in `em`.
         */
        fun of(properties: List<IRProperty>, style: InlineSpanRing.Style, fontPx: Float): MemberBox? {
            // Wave 60: a width of 0 stays, or a `solid` side without it would be `medium`, 3px
            // (`* { border: 0 solid }` stands in many page sheets).
            val read = properties.filterNot { InertInitialValue.holds(it) && !it.type.startsWith("Border") }
            val pairs = read.map { it.type to it.data }
            val borders = BorderSideExtractor.extractBorderConfig(pairs)
            val radius = BorderRadiusExtractor.extractRadiusConfig(pairs)
            fun pad(side: String) = read.firstOrNull { it.type == "Padding$side" }?.let { MemberSideSpace.px(it, fontPx) } ?: 0f
            // `currentColor` where the side names none: the extractor would guess the page's.
            fun own(side: BorderSideConfig, name: String): BorderSideConfig {
                val declared = read.firstOrNull { it.type == "Border${name}Color" }?.let { ValueExtractors.extractColor(it.data) }
                // css-backgrounds-3 §3.3: a styled side without a width is `medium`.
                return side.copy(color = declared, width = side.width ?: 3.dp)
            }
            val sides = AllBordersConfig(own(borders.top, "Top"), own(borders.end, "Right"), own(borders.bottom, "Bottom"), own(borders.start, "Left"))
            val visible = listOf(sides.top, sides.end, sides.bottom, sides.start).any { it.hasBorder && (it.color?.alpha ?: 1f) > 0f }
            val background = style.background?.takeIf { it.a > 0f }?.let { Color(it.r, it.g, it.b, it.a) }
            val pads = listOf("Top", "Right", "Bottom", "Left").map(::pad)
            val spaced = pads.any { it > 0f } || sides.hasBorders || radius.hasRadius
            val backdrop = InlineBackdrop.chain(read)
            if (!visible && backdrop == null && (background == null || !spaced)) return null
            return MemberBox(
                start = 0, end = 0,
                leadPx = sidePx(sides.start) + pads[3], trailPx = sidePx(sides.end) + pads[1],
                padTopPx = pads[0], padBottomPx = pads[2],
                borders = sides, background = background, radius = radius, style = style,
                clones = ClampReads.keywordOf(read, "BoxDecorationBreak") == "clone",
                backdrop = backdrop,
            )
        }
    }
}
