package com.styleconverter.runtime.typography

// Wave 60, round 6. `text-emphasis: "★"` and the shapes that are no circle (css-text-decor-3 §3.1):
// the mark is a letter of half the size, in the middle over or under every letter of the text.
// Round 8: a dot, a circle and a triangle are drawn, not written: every font draws those letters in another size.

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.sp
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlin.math.max

internal object EmphasisMark {

    private val LETTERS = mapOf(
        TextEmphasisStyle.FILLED_SESAME to "\uFE45", TextEmphasisStyle.OPEN_SESAME to "\uFE46",
        TextEmphasisStyle.FILLED_DOUBLE_CIRCLE to "\u25C9", TextEmphasisStyle.OPEN_DOUBLE_CIRCLE to "\u25CE",
    )

    /** The letter that `text-emphasis` or `text-emphasis-style` on [properties] draws, or null for none and for the discs. */
    fun letter(properties: List<Pair<String, JsonElement?>>, style: TextEmphasisStyle): String? {
        val said = properties.lastOrNull { it.first == "TextEmphasis" || it.first == "TextEmphasisStyle" } ?: return null
        val data = said.second as? JsonObject
        val shape = (if (said.first == "TextEmphasis") data?.get("style") else data) as? JsonObject
        if (ValueExtractors.extractKeywordFromObject(shape)?.lowercase() != "custom") return LETTERS[style]
        // Only the first letter of a longer string counts (§3.1).
        return (shape?.get("character") as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
            ?.let { it.substring(0, it.offsetByCodePoints(0, 1)) }
    }

    /** Characters without a mark: white space and controls (§3.4). */
    fun takesMark(letter: Char): Boolean = !letter.isWhitespace() && !letter.isISOControl() && letter != '\u200B'

    /** [mark] over (or under) each letter of [layout], whose text is [size] px high. */
    fun DrawScope.marks(layout: TextLayoutResult, measurer: TextMeasurer, mark: String, color: Color, size: Float, over: Boolean,
        /** The letters that have it: all of them, or a member's (MemberEmphasis). */
        letters: IntRange? = null) {
        val drawn = measurer.measure(mark, TextStyle(fontSize = (size / 2).sp, color = color))
        val text = layout.layoutInput.text.text
        val end = layout.getLineEnd(layout.lineCount - 1, true)
        for (i in 0 until minOf(text.length, end)) {
            if (!takesMark(text[i]) || letters != null && i !in letters) continue
            val box = layout.getBoundingBox(i)
            val base = layout.getLineBaseline(layout.getLineForOffset(i))
            // On the top of the letters, or below their feet; not on the edge of a high line.
            val y = if (over) base - ASCENT * size * density - drawn.size.height else base + DESCENT * size * density
            drawText(drawn, topLeft = Offset((box.left + box.right - drawn.size.width) / 2f, y))
        }
    }

    private val DISCS = mapOf(TextEmphasisStyle.FILLED_DOT to DOT, TextEmphasisStyle.OPEN_DOT to DOT,
        TextEmphasisStyle.FILLED_CIRCLE to CIRCLE, TextEmphasisStyle.OPEN_CIRCLE to CIRCLE)
    private val OPEN = setOf(TextEmphasisStyle.OPEN_DOT, TextEmphasisStyle.OPEN_CIRCLE, TextEmphasisStyle.OPEN_TRIANGLE)

    /** Is [style] one of the drawn shapes? */
    fun isShape(style: TextEmphasisStyle): Boolean =
        style in DISCS || style == TextEmphasisStyle.FILLED_TRIANGLE || style == TextEmphasisStyle.OPEN_TRIANGLE

    /** The shape of [style] over (or under) each letter of [layout], whose text is [size] css px high. */
    fun DrawScope.shapes(layout: TextLayoutResult, style: TextEmphasisStyle, color: Color, size: Float, over: Boolean, letters: IntRange? = null) {
        val em = size * density
        val how = if (style in OPEN) Stroke(width = max(density * 0.75f, em * 0.03f)) else Fill
        val text = layout.layoutInput.text.text
        for (i in 0 until minOf(text.length, layout.getLineEnd(layout.lineCount - 1, true))) {
            if (!takesMark(text[i]) || letters != null && i !in letters) continue
            val box = layout.getBoundingBox(i)
            val x = (box.left + box.right) / 2f
            val y = layout.getLineBaseline(layout.getLineForOffset(i)) + (if (over) -OVER else UNDER) * em
            val disc = DISCS[style]
            if (disc != null) drawCircle(color, disc * em / 2f, Offset(x, y), style = how)
            else drawPath(Path().apply {
                moveTo(x, y - TRIANGLE_TOP * em)
                lineTo(x + em / 4f, y + TRIANGLE_FOOT * em)
                lineTo(x - em / 4f, y + TRIANGLE_FOOT * em)
                close()
            }, color, style = how)
        }
    }

    // Shares of the font size, as Chrome shows them: the middle of a mark from the baseline, and the size of its shape.
    private const val OVER = 1.11f
    private const val UNDER = 0.435f
    private const val DOT = 0.12f
    private const val CIRCLE = 0.195f
    private const val TRIANGLE_TOP = 0.24f
    private const val TRIANGLE_FOOT = 0.185f

    private const val ASCENT = 0.86f
    private const val DESCENT = 0.24f
}
