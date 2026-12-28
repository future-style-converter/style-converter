// typography/inline — wave 60: `background-clip: text` on a few words of a line (css-backgrounds-4): the background shows
// in the letters only, which are transparent themselves. The box of the words is as wide as they are.
//
// A span knows neither its place nor its width, so along the line every letter takes the colour the gradient has at its
// middle. A gradient from top to bottom needs no place on the line and is drawn whole.
// Linear gradients only, as in the Swift twin (LetterGradient.swift).
package com.styleconverter.runtime.typography.inline

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import com.styleconverter.runtime.color.BackgroundImageConfig
import com.styleconverter.runtime.color.ColorApplier
import com.styleconverter.runtime.color.ColorExtractor
import com.styleconverter.runtime.color.GradientStopResolver
import com.styleconverter.runtime.core.ir.IRProperty
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlin.math.abs
import kotlin.math.sin

data class LetterGradient(val gradient: BackgroundImageConfig.LinearGradient) {

    /** What a member's background puts into its letters. */
    sealed interface Fill {
        data class Gradient(val letters: LetterGradient) : Fill
        data object BackgroundColor : Fill
        /** A radial gradient or a picture: not drawn, the caller says so. */
        data object Other : Fill
    }

    /** How far the gradient line runs along the words: 1 for `to right`, 0 for `to bottom`. */
    private val along: Float get() = sin(Math.toRadians(gradient.angle.toDouble())).toFloat()

    /** The colour [x] px into a box of [width] by [height], half way down (css-images-3 §3.1.1). */
    fun ink(x: Float, width: Float, height: Float): Color {
        val length = maxOf(ColorApplier.lineLengthPx(gradient.angle, Size(width, height)), 0.001f)
        val ramp = GradientStopResolver.resolvedRamp(gradient.colorStops, length, gradient.repeating, gradient.interp)
        if (ramp.isEmpty()) return Color.Unspecified
        val at = 0.5f + (x - width / 2) * along / length
        val next = ramp.indexOfFirst { it.loc >= at }
        if (next < 0) return ramp.last().toColor()
        if (next == 0) return ramp.first().toColor()
        val below = ramp[next - 1]
        val above = ramp[next]
        val t = if (above.loc > below.loc) ((at - below.loc) / (above.loc - below.loc)).toDouble() else 1.0
        fun mix(a: Double, b: Double) = (a + (b - a) * t).toFloat()
        return Color(mix(below.r, above.r), mix(below.g, above.g), mix(below.b, above.b), mix(below.a, above.a))
    }

    /** A part of the words in one face; [inked]: it shows the gradient, and has no ink of its own. */
    class Piece(val start: Int, val end: Int, val inked: Boolean, val widthOf: (String) -> Float)

    /** Inks the letters of [pieces], which are one box together: the gradient runs over all of them. */
    fun paint(to: AnnotatedString.Builder, text: String, pieces: List<Piece>, heightPx: Float) {
        if (abs(along) < 0.05f) {
            ColorApplier.brushFor(gradient)?.let { for (p in pieces) if (p.inked) to.addStyle(SpanStyle(brush = it), p.start, p.end) }
            return
        }
        class Letter(val start: Int, val end: Int, val width: Float, val inked: Boolean)
        val letters = pieces.flatMap { p -> buildList {
            var i = p.start
            while (i < p.end) {
                val end = minOf(i + Character.charCount(text.codePointAt(i)), p.end) // a surrogate pair is one letter
                add(Letter(i, end, if (text[i] == '\n') 0f else p.widthOf(text.substring(i, end)), p.inked))
                i = end
            }
        } }
        val whole = letters.sumOf { it.width.toDouble() }.toFloat()
        var x = 0f
        for (l in letters) {
            if (l.inked) to.addStyle(SpanStyle(color = ink(x + l.width / 2, whole, heightPx)), l.start, l.end)
            x += l.width
        }
    }

    companion object {
        /** Every member with such words, a nested one (`<b>`) as a part of the box round it: it carries the same instance. */
        fun overlay(to: AnnotatedString.Builder, text: String, spans: List<InlineRunFold.Span>, paragraphPx: Float, at: (Int) -> Int) {
            val boxes = spans.mapNotNull { it.style.letters }.distinctBy { System.identityHashCode(it) }
            for (box in boxes) {
                val first = spans.indexOfFirst { it.style.letters === box }
                val last = spans.indexOfLast { it.style.letters === box }
                fun sizeOf(style: InlineSpanRing.Style) = style.fontSizePx ?: ((style.fontSizeEm ?: 1f) * paragraphPx)
                val pieces = spans.subList(first, last + 1).filter { it.start < it.end && it.start < text.length }
                    .map { Piece(at(it.start), at(it.end), it.style.letters === box, measure(it.style, sizeOf(it.style))) }
                box.paint(to, text, pieces, sizeOf(spans[first].style) * 1.2f)
            }
        }

        fun isText(clip: IRProperty): Boolean =
            ((clip.data as? JsonArray)?.firstOrNull() as? JsonPrimitive)?.contentOrNull.equals("text", ignoreCase = true)

        /** null without `background-clip: text`. */
        fun fill(properties: List<IRProperty>): Fill? {
            if (properties.lastOrNull { it.type == "BackgroundClip" }?.let(::isText) != true) return null
            val images = properties.lastOrNull { it.type == "BackgroundImage" }?.let { ColorExtractor.extractBackgroundImages(it.data) }
            val first = images?.firstOrNull() ?: return Fill.BackgroundColor
            return if (first is BackgroundImageConfig.LinearGradient && first.colorStops.size > 1) Fill.Gradient(LetterGradient(first)) else Fill.Other
        }

        /** Widths of the platform's own face: only their share of the whole matters here. */
        fun measure(style: InlineSpanRing.Style, sizePx: Float): (String) -> Float {
            val paint = Paint().apply { textSize = sizePx; typeface = if ((style.fontWeight ?: 400) >= 600) Typeface.DEFAULT_BOLD else Typeface.DEFAULT }
            return { paint.measureText(it) }
        }
    }
}
