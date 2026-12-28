package com.styleconverter.runtime.typography.wrapping

// Wave 60, round 8 — `text-box-trim` and `text-box-edge` (css-inline-3 §6.1, §6.2): the box of a text loses the room
// over its first line and under its last one, down to the named edges of the letters. The letters stay where they are
// drawn; only the box around them is smaller. Only for a box that holds the text itself.
// Twin: TextBoxTrim.swift on SwiftUI.

import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.LayoutModifier
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.typography.FontSizeAdjust
import com.styleconverter.runtime.typography.inline.InlineBoxFragments
import kotlin.math.roundToInt
import kotlinx.serialization.json.JsonObject

/** @property over px cut off above the first line, @property under below the last one (css px). */
internal data class TextBoxTrim(val over: Float, val under: Float) : LayoutModifier {

    override fun MeasureScope.measure(measurable: Measurable, constraints: Constraints): MeasureResult {
        val top = over.dpPx(density)
        val cut = top + under.dpPx(density)
        // The box may be asked to be high: the text is that much higher.
        fun more(px: Int) = if (px == Constraints.Infinity) px else (px + cut).coerceAtLeast(0)
        val placeable = measurable.measure(constraints.copy(minHeight = if (constraints.minHeight == 0) 0 else more(constraints.minHeight), maxHeight = more(constraints.maxHeight)))
        return layout(placeable.width, (placeable.height - cut).coerceAtLeast(0)) { placeable.place(0, -top) }
    }

    override fun IntrinsicMeasureScope.minIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int): Int =
        (measurable.minIntrinsicHeight(width) - over.dpPx(density) - under.dpPx(density)).coerceAtLeast(0)

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(measurable: IntrinsicMeasurable, width: Int): Int = minIntrinsicHeight(measurable, width)

    private fun Float.dpPx(density: Float) = (this * density).roundToInt()

    companion object {
        /** For a text of [fontPx] in lines of [linePx] (null: `normal`), or null when nothing is trimmed. */
        fun of(properties: List<IRProperty>, fontPx: Float, linePx: Float?): TextBoxTrim? {
            val trim = word(properties.lastOrNull { it.type == "TextBoxTrim" } ?: return null) ?: return null
            if (trim == "NONE") return null
            val edge = properties.lastOrNull { it.type == "TextBoxEdge" }?.data as? JsonObject
            val (ascent, descent) = InlineBoxFragments.contentArea(fontPx)
            val line = linePx ?: (ascent + descent)
            val base = (line - ascent - descent) / 2 + ascent
            val over = when (edge?.get("over")?.let(ValueExtractors::extractKeyword)?.uppercase()) {
                "CAP" -> (FontSizeAdjust.INTER_CAP_HEIGHT_EM * fontPx).roundToInt().toFloat()
                "EX" -> (FontSizeAdjust.INTER_X_HEIGHT_EM * fontPx).roundToInt().toFloat()
                else -> ascent // `text`, `auto`
            }
            val under = if (edge?.get("under")?.let(ValueExtractors::extractKeyword)?.uppercase() == "ALPHABETIC") 0f else descent
            return TextBoxTrim(if (trim != "TRIM_END") base - over else 0f, if (trim != "TRIM_START") line - base - under else 0f)
        }

        private fun word(p: IRProperty) = ValueExtractors.extractKeyword(p.data)?.uppercase()?.replace('-', '_')
    }
}
