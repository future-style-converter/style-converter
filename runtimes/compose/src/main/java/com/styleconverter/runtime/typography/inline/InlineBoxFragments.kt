package com.styleconverter.runtime.typography.inline

import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.text.TextLayoutResult
import com.styleconverter.runtime.borders.radius.BorderRadiusApplier
import com.styleconverter.runtime.borders.radius.BorderRadiusConfig
import com.styleconverter.runtime.borders.radius.BorderRadiusExtractor
import com.styleconverter.runtime.borders.sides.BorderSideExtractor
import com.styleconverter.runtime.color.ColorExtractor
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.effects.backdrop.BackdropChain
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.spacing.PaddingExtractor
import com.styleconverter.runtime.transforms.InlineNotTransformable
import com.styleconverter.runtime.typography.HalfLeadingBaseline
import kotlin.math.floor

/**
 * The rounded background of an inline box, one piece per line.
 *
 * css-break-3 §5.4: with `box-decoration-break: slice` (the initial value) the
 * box is painted as if it stood on one long line and is then cut at the line
 * ends, so only the first and the last piece have round corners. A piece is as
 * tall as the font's ascent and descent, not as the line (CSS 2.1 §10.6.1). The
 * runtime painted one rounded block behind all lines (WPT filter-effects/
 * backdrop-filter-border-radius-change).
 *
 * Only a text-only box with a radius takes this path; a square one looks the
 * same as today but for the strips between its lines, which other tests judge.
 * SwiftUI twin: StyleEngine/typography/inline/InlineBoxFragments.swift.
 */
class InlineBoxFragments internal constructor(
    internal val color: Color,
    internal val radius: BorderRadiusConfig,
    /** Seen only beside the pieces, where [color] does not hide it ([InlineBackdrop]). */
    internal val backdrop: BackdropChain? = null,
) {
    /** One line's piece; [cut] is where it starts in the uncut box. */
    internal data class Piece(val left: Float, val top: Float, val width: Float, val cut: Float)

    /** Paints behind the glyphs, in the text's own space, once [layout] is known. */
    fun behind(layout: State<TextLayoutResult?>): Modifier = under(layout).drawBehind {
        val text = layout.value ?: return@drawBehind
        val fontPx = text.layoutInput.style.fontSize.toPx()
        val pieces = pieces(text, fontPx)
        val uncut = Size(pieces.last().run { cut + width }, contentHeight(fontPx))
        val shape = BorderRadiusApplier.shapeFor(radius).createOutline(uncut, layoutDirection, this)
        for (p in pieces) clipRect(p.left, p.top, p.left + p.width, p.top + uncut.height) {
            translate(p.left - p.cut, p.top) { drawOutline(shape, color) }
        }
    }

    private fun under(layout: State<TextLayoutResult?>): Modifier = if (backdrop == null) Modifier else InlineBackdrop.behind {
        val text = layout.value ?: return@behind emptyList()
        val fontPx = text.layoutInput.style.fontSize.toPx()
        val around = InlineBackdrop.around(pieces(text, fontPx).map { Triple(it.left, it.top, it.width) }, contentHeight(fontPx))
        listOfNotNull(around?.let { InlineBackdrop.Patch(backdrop, radius, it) })
    }

    private fun pieces(text: TextLayoutResult, fontPx: Float): List<Piece> {
        val lines = 0 until text.lineCount
        return pieces(
            lines.map { text.getLineLeft(it) }, lines.map { text.getLineRight(it) },
            lines.map { text.getLineBaseline(it) }, fontPx)
    }

    companion object {
        /** What [behind] paints instead of the box itself. */
        private val PAINTED = setOf("BackgroundColor", "BackdropFilter")

        /** Declarations whose paint this file does not cut into lines. */
        private val OTHER_PAINT = setOf("BackgroundImage", "BoxShadow", "BorderImageSource", "BoxDecorationBreak",
            "WritingMode", "FontFamily")

        /**
         * The pieces of [component], or null when it
         * is painted as one box: not a text-only inline box, no radius, or a
         * paint not covered here. [enabled]: WPT capture, where the text's face
         * is the bundled one whose ascent is known. [properties]: the list WITH
         * what is inherited. The box gives its paint away and the text takes it,
         * so both have to ask with the same list: with an inherited
         * `font-family` only the text refused, and the ground was lost.
         */
        fun of(component: IRComponent, enabled: Boolean, properties: List<IRProperty> = component.properties): InlineBoxFragments? {
            if (!enabled || component._text.isNullOrEmpty() || !component.children.isNullOrEmpty()) return null
            // An absolute or floating `<span>` is a block (CSS 2.1 §9.7); an item of a flex or grid box
            // says so itself by now (InlineNotTransformable.blockifiedItem).
            if (!InlineNotTransformable.isNonReplacedInline(component, properties)) return null
            if (properties.any { it.type in OTHER_PAINT }) return null
            val pairs = properties.map { it.type to it.data }
            val radius = BorderRadiusExtractor.extractRadiusConfig(pairs).takeIf { it.hasRadius } ?: return null
            val color = ColorExtractor.extractColorConfig(pairs).backgroundColor?.takeIf { it.alpha == 1f } ?: return null
            // A border or padding widens the first and the last piece.
            if (BorderSideExtractor.extractBorderConfig(pairs).hasBorders) return null
            val padding = PaddingExtractor.extract(pairs).resolve(isRtl = false)
            if (listOf(padding.top, padding.right, padding.bottom, padding.left)
                    .any { it != null && (it as? LengthValue.Exact)?.px != 0.0 }) return null
            return InlineBoxFragments(color, radius, InlineBackdrop.chain(properties))
        }

        /** [properties] without the paint [behind] takes over. */
        fun withoutOwnPaint(properties: List<IRProperty>): List<IRProperty> =
            properties.filterNot { it.type in PAINTED || it.type.endsWith("Radius") }

        /** One piece per line from its edges and baseline. Blink places a box by
         *  whole pixels of ascent (HalfLeadingBaseline). */
        internal fun pieces(
            lefts: List<Float>, rights: List<Float>, baselines: List<Float>, fontPx: Float,
        ): List<Piece> {
            var cut = 0f
            return lefts.indices.map { i ->
                val piece = Piece(lefts[i], floor(baselines[i] - rounded(HalfLeadingBaseline.ASCENT_EM * fontPx) + 0.5f),
                    rights[i] - lefts[i], cut)
                cut += piece.width
                piece
            }
        }

        /** Rounded ascent plus rounded descent, 121 px for a 100 px font. */
        internal fun contentHeight(fontPx: Float): Float = contentArea(fontPx).let { it.first + it.second }

        /** Ascent and descent of the bundled face, each in whole px. */
        internal fun contentArea(fontPx: Float): Pair<Float, Float> =
            rounded(HalfLeadingBaseline.ASCENT_EM * fontPx) to rounded(HalfLeadingBaseline.DESCENT_EM * fontPx)

        private fun rounded(v: Float): Float = floor(v + 0.5f)
    }
}
