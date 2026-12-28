package com.styleconverter.runtime.typography.inline

import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.TextUnit
import com.styleconverter.runtime.core.ir.IRProperty
import kotlin.math.ceil
import kotlin.math.floor

/**
 * Wave 58 (L40) — the backgrounds of a paragraph's inline boxes.
 *
 * CSS 2.1 §10.6.1: the background of an inline box covers the font's content
 * area. Blink starts it a whole ascent above the baseline: 16px for 16px Inter.
 * The platform fills the line box, which begins 15px above ITS baseline, and
 * HalfLeadingBaseline then moves the whole text down by the missing pixel,
 * background included, so it stood 1px too low (WPT css-cascade/scope-visited:
 * rows 17 to 37 for 16 to 36). Here the text keeps its glyphs, and the fills are
 * drawn behind them from the baseline, as InlineBoxFragments does for one box.
 */
internal object SpanFills {

    /** [color] behind the characters [start] until [end], [fontPx] high. */
    data class Fill(val start: Int, val end: Int, val color: Color, val fontPx: Float)

    /**
     * Is the text of [properties] one whose baseline HalfLeadingBaseline places?
     * [composed]: WPT capture of a whole page. A declared family has an ascent
     * that is not known here, and a text without a line height is not moved.
     */
    fun applies(composed: Boolean, lineBoxPx: Float, properties: List<IRProperty>): Boolean =
        composed && lineBoxPx > 0f && properties.none { it.type == "FontFamily" || it.type == "WritingMode" }

    /**
     * [text] without the backgrounds of its spans, and those as fills. A span
     * that is raised, or whose own size is not in px, keeps its background: its
     * baseline is not the line's.
     */
    fun take(text: AnnotatedString, fontPx: Float): Pair<AnnotatedString, List<Fill>> {
        val fills = mutableListOf<Fill>()
        val rest = text.mapAnnotations { range ->
            val style = range.item as? SpanStyle
            if (style == null || style.background == Color.Unspecified || style.baselineShift != null ||
                (style.fontSize != TextUnit.Unspecified && !style.fontSize.isSp)) return@mapAnnotations range
            fills += Fill(range.start, range.end, style.background, if (style.fontSize.isSp) style.fontSize.value else fontPx)
            AnnotatedString.Range(style.copy(background = Color.Unspecified), range.start, range.end, range.tag)
        }
        return if (fills.isEmpty()) text to fills else rest to fills
    }

    /** Paints [fills] in the text's own space, once [layout] is known. */
    fun behind(fills: List<Fill>, layout: State<TextLayoutResult?>): Modifier =
        if (fills.isEmpty()) Modifier else Modifier.drawBehind {
            val text = layout.value ?: return@drawBehind
            for (fill in fills) for (line in 0 until text.lineCount) {
                val from = maxOf(fill.start, text.getLineStart(line))
                val to = minOf(fill.end, text.getLineEnd(line), text.layoutInput.text.length)
                if (from >= to) continue
                // Rectangles as high as the line, several where the direction changes.
                val path = text.getPathForRange(from, to)
                val bounds = path.getBounds()
                if (bounds.width <= 0f || bounds.height <= 0f) continue
                val piece = InlineBoxFragments.pieces(listOf(0f), listOf(0f), listOf(text.getLineBaseline(line)), fill.fontPx * density).single()
                withTransform({
                    translate(0f, piece.top)
                    scale(1f, InlineBoxFragments.contentHeight(fill.fontPx * this@drawBehind.density) / bounds.height, Offset.Zero)
                    translate(0f, -bounds.top)
                }) { drawPath(path, fill.color) }
            }
        }

    /**
     * The last pixel of a ground that goes on behind the next word. In PieceLines each word begins on a whole
     * pixel; the ground of the word before ended inside one, and a light line stood between the two. A fill of
     * [behind] has its own height; the platform fills the line.
     */
    fun lastPixel(text: AnnotatedString, fills: List<Fill>, layout: State<TextLayoutResult?>): Modifier {
        val fill = fills.lastOrNull { it.end == text.length }
        val color = fill?.color ?: text.spanStyles.lastOrNull { it.end == text.length && it.item.background != Color.Unspecified }?.item?.background
        // Two layers of a translucent ground would be darker than one.
        if (color == null || color.alpha < 1f) return Modifier
        return Modifier.drawBehind {
            val known = layout.value?.takeIf { it.lineCount == 1 && it.layoutInput.text.length == text.length } ?: return@drawBehind
            val last = known.getPathForRange(text.length - 1, text.length).getBounds()
            val top = if (fill == null) last.top else
                InlineBoxFragments.pieces(listOf(0f), listOf(0f), listOf(known.getLineBaseline(0)), fill.fontPx * density).single().top
            val height = if (fill == null) last.height else InlineBoxFragments.contentHeight(fill.fontPx * density)
            drawRect(color, Offset(floor(last.right), top), Size(ceil(last.right) - floor(last.right), height))
        }
    }
}
