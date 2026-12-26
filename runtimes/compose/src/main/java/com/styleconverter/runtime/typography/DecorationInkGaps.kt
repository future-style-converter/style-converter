// DecorationInkGaps.kt — the gaps an underline leaves around descenders (wave 58, lane L12).
//
// TWIN of runtimes/swiftui/…/typography/decoration/DecorationInkGaps.swift.
package com.styleconverter.runtime.typography

import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.os.Build
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnitType
import com.styleconverter.runtime.typography.DecorationOps.LineStyle
import kotlin.math.floor

/**
 * css-text-decor-4 §2.8 `text-decoration-skip-ink: auto`, the letters that stand on the baseline: the line stops one
 * thickness before a "g" or a comma and starts again one thickness after it. (Words lowered under the line are
 * [DecorationInkSkip]'s.)
 *
 * ORACLE: Chrome 155's gaps at "g y p q j , ; ( Q" of the bundled Inter at 14 sizes and five styles. What fits them
 * (46 px of difference over 252 edges, all of them rounding): ink counts from half a pixel inside the line, the gap
 * is the ink's width plus one thickness (13 px at most) on both sides, and its edges are whole pixels.
 *
 * NOT covered, the line runs through as before: scripts whose letters change shape with their neighbours (a letter's
 * outline alone would be the wrong one), and Android below 8, which has no `Path.approximate`. East Asian characters
 * are never skipped, in Chrome either.
 *
 * ONE DIFFERENCE from the twin: here the layout says where every letter stands, so a line with right-to-left letters
 * gets its gaps too, as in Chrome. SwiftUI does not say, and draws the line through (it logs that).
 */
object DecorationInkGaps {

    /** The clearance does not grow past this (Blink: kDecorationClipMaxDilation). */
    private const val MAX_CLEARANCE_PX = 13f

    /** The rows a line takes, for the question which ink it meets; [top] is its first row. */
    fun rows(top: Float, thickness: Float, style: LineStyle, kind: DecorationColorOps.LineKind): Pair<Float, Float> =
        when (style) {
            LineStyle.DOUBLE -> top to top + 2 * thickness + 1
            LineStyle.WAVY -> {
                val wave = DecorationLineRules.wavy(0f, top, 0f, thickness, kind) as DecorationOps.Op.Wave
                // A cubic with both control points at ±reach swings to reach / (2·√3).
                val swing = wave.reach * 0.2887f + thickness / 2
                wave.centerY - swing to wave.centerY + swing
            }
            else -> top to top + thickness
        }

    /** False for a character the line runs through whatever its shape. */
    fun mayLeaveGap(codePoint: Int): Boolean = !Character.isWhitespace(codePoint) &&
        when (Character.UnicodeScript.of(codePoint)) {
            Character.UnicodeScript.LATIN, Character.UnicodeScript.GREEK, Character.UnicodeScript.CYRILLIC,
            Character.UnicodeScript.ARMENIAN, Character.UnicodeScript.GEORGIAN, Character.UnicodeScript.HEBREW,
            Character.UnicodeScript.COMMON -> codePoint < 0x2E80 // above: East Asian punctuation
            else -> false
        }

    /**
     * Left and right end of the ink of one letter between two rows, or null. [outline] is the letter's edge as straight
     * pieces, four numbers each (x, y, x, y), with y downwards from the baseline.
     */
    fun inkBetween(outline: FloatArray, top: Float, bottom: Float): Pair<Float, Float>? {
        var left = Float.POSITIVE_INFINITY
        var right = Float.NEGATIVE_INFINITY
        for (i in outline.indices step 4) {
            val down = outline[i + 1] <= outline[i + 3]
            val (x0, y0) = if (down) outline[i] to outline[i + 1] else outline[i + 2] to outline[i + 3]
            val (x1, y1) = if (down) outline[i + 2] to outline[i + 3] else outline[i] to outline[i + 1]
            if (y1 < top || y0 > bottom) continue
            // The piece cut to the rows; a level piece lies in them whole.
            val from = if (y0 >= top || y1 == y0) x0 else x0 + (x1 - x0) * (top - y0) / (y1 - y0)
            val to = if (y1 <= bottom || y1 == y0) x1 else x0 + (x1 - x0) * (bottom - y0) / (y1 - y0)
            left = minOf(left, from, to)
            right = maxOf(right, from, to)
        }
        return if (left <= right) left to right else null
    }

    /** The gap for ink from [ink] of a letter that starts at [x]. */
    fun gap(x: Float, ink: Pair<Float, Float>, thickness: Float): Pair<Float, Float> {
        val clearance = minOf(thickness, MAX_CLEARANCE_PX)
        return floor(x + ink.first - clearance + 0.5f) to floor(x + ink.second + clearance + 0.5f)
    }

    /** [draw] with the [gaps] of [band] cut away, so that dashes and waves keep their beat across a gap. */
    fun DrawScope.cutOut(gaps: List<Pair<Float, Float>>, band: DecorationColorOps.ColoredBand, draw: DrawScope.() -> Unit) {
        if (gaps.isEmpty()) return draw()
        // Taller than any style of this thickness: only the columns matter.
        val tall = band.thickness * 8 + 8
        // One save for all of them: a long line has as many gaps as descenders.
        withTransform({ for ((left, right) in gaps) clipRect(left, band.top - tall, right, band.top + tall, ClipOp.Difference) }) { draw() }
    }

    /** The gaps of one label: found once for a layout, drawn many times. Not a state: nothing waits for it. */
    class Cache {
        private var layout: Any? = null
        private val found = HashMap<Pair<DecorationColorOps.ColoredBand, LineStyle>, List<Pair<Float, Float>>>()

        fun gaps(
            layout: Any, band: DecorationColorOps.ColoredBand, style: LineStyle, find: () -> List<Pair<Float, Float>>,
        ): List<Pair<Float, Float>> {
            // The size keeps a line whose thickness is animated from growing it without end.
            if (layout !== this.layout || found.size > 512) found.clear()
            this.layout = layout
            return found.getOrPut(band.copy(color = null) to style, find)
        }
    }

    /** The gaps in an underline [band]; the other two kinds have none. */
    fun gaps(layout: TextLayoutResult, band: DecorationColorOps.ColoredBand, style: LineStyle): List<Pair<Float, Float>> {
        // Chrome draws its error markers through a "q".
        if (band.kind != DecorationColorOps.LineKind.UNDERLINE || style == LineStyle.ERROR_MARKER) return emptyList()
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return emptyList()
        val text = layout.layoutInput.text.text
        val baseline = floor(layout.getLineBaseline(band.line) + 0.5f)
        val (first, last) = rows(floor(band.top + 0.5f) - baseline, band.thickness, style, band.kind)
        // Half a pixel inside the line; a hairline still has its middle.
        val top = minOf(first + 0.5f, (first + last) / 2)
        val bottom = maxOf(last - 0.5f, top)
        return (layout.getLineStart(band.line) until layout.getLineEnd(band.line, visibleEnd = true)).mapNotNull { at ->
            if (!mayLeaveGap(text[at].code)) return@mapNotNull null
            val box: Rect = layout.getBoundingBox(at)
            if (box.right < band.left || box.left > band.left + band.width) return@mapNotNull null
            val ink = outline(layout, at)?.let { inkBetween(it, top, bottom) } ?: return@mapNotNull null
            gap(box.left, ink, band.thickness)
        }
    }

    /** The letter at [at] as the layout draws it: the paragraph's style with the spans over it. Null for a letter of a
     *  raised or lowered word, which does not stand on this baseline. */
    private fun outline(layout: TextLayoutResult, at: Int): FloatArray? {
        val input = layout.layoutInput
        val own = input.text.spanStyles.filter { at >= it.start && at < it.end }
            .fold(SpanStyle(fontSize = input.style.fontSize)) { sum, span -> sum.merge(span.item) }
        if ((own.baselineShift?.multiplier ?: 0f) != 0f || own.fontSize.type != TextUnitType.Sp) return null
        val family = own.fontFamily ?: input.style.fontFamily
        val weight = own.fontWeight ?: input.style.fontWeight ?: FontWeight.Normal
        val slant = own.fontStyle ?: input.style.fontStyle ?: FontStyle.Normal
        val face = input.fontFamilyResolver.resolve(family, weight, slant).value as? Typeface ?: return null
        val size = with(input.density) { own.fontSize.toPx() }
        return synchronized(outlines) { outlines.getOrPut(Letter(input.text.text[at], face, size)) { trace(input.text.text[at].toString(), face, size) } }
    }

    private data class Letter(val char: Char, val face: Typeface, val size: Float)

    /** Letters already traced; a page has few faces and sizes, and the size keeps it from growing without end. */
    private val outlines = object : LinkedHashMap<Letter, FloatArray>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Letter, FloatArray>?) = size > 512
    }

    private fun trace(letter: String, face: Typeface, size: Float): FloatArray {
        val path = Path()
        Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = face; textSize = size }.getTextPath(letter, 0, letter.length, 0f, 0f, path)
        if (path.isEmpty || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return FloatArray(0)
        // Triples of (share of the length, x, y); two points with one share are a jump to the next contour.
        val points = path.approximate(0.1f)
        val pieces = ArrayList<Float>()
        for (i in 3 until points.size step 3) {
            if (points[i] == points[i - 3]) continue
            pieces += listOf(points[i - 2], points[i - 1], points[i + 1], points[i + 2])
        }
        return pieces.toFloatArray()
    }
}
