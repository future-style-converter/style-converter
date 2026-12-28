// typography/inline — wave 56 (lane L18, U1): the text label's side of
// ShiftedSpanLineGrowth. It reads the Compose layout and the declared style;
// the arithmetic stays in the pure module so a JVM test can run it.
package com.styleconverter.runtime.typography.inline

import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.typography.InterFontFamily
import com.styleconverter.runtime.typography.LineHeightNormal

object ShiftedSpanLabel {

    /**
     * The fold's raised / lowered members in the final string, or an empty list
     * when the label cannot grow a line for them.
     */
    fun members(
        style: TextStyle,
        original: String?,
        final: String,
        spans: List<InlineRunFold.Span>?,
    ): List<ShiftedSpanLineGrowth.Range> {
        // No fold, no members: the label paints one plain string.
        if (spans.isNullOrEmpty() || original.isNullOrEmpty()) return emptyList()
        // Bundled Inter only (also the default face): its ascent and descent
        // are the ones ShiftedSpanLineGrowth knows.
        if ((style.fontFamily ?: InterFontFamily) != InterFontFamily) return emptyList()
        return ShiftedSpanLineGrowth.ranges(original, final, spans)
    }

    /**
     * Whether a member inherits the host's line-height as a FACTOR (CSS 2.1
     * §10.8.1). True for a declared number, and for no declaration at all: the
     * reference then supplies the unitless 1.25. A length or a percentage is
     * inherited as the computed length.
     */
    fun lineHeightScales(style: TextStyle, properties: List<IRProperty>): Boolean =
        style.lineHeight == TextUnit.Unspecified || LineHeightNormal.isDeclaredNumber(properties)

    /** The grown line boxes of the [settled] layout; null when nothing grows. */
    fun grow(
        members: List<ShiftedSpanLineGrowth.Range>,
        settled: TextLayoutResult,
        fontSizePx: Float,
        lineHeightPx: Float,
        lineHeightScales: Boolean,
        naturalHeightPx: Int,
        /** The members count in css px, the laid out text in pixels: the rule works in css px, whatever the screen. */
        density: Float = 1f,
    ): ShiftedSpanLineGrowth.Layout? {
        // Almost every label: leave before reading the layout line by line.
        if (members.isEmpty()) return null
        val n = settled.lineCount
        return ShiftedSpanLineGrowth.layout(
            members, fontSizePx / density, lineHeightPx / density, lineHeightScales,
            // Which characters sit on which line decides which line grows.
            lineStarts = IntArray(n) { settled.getLineStart(it) },
            lineEnds = IntArray(n) { settled.getLineEnd(it) },
            // The bands the draw pass clips to are Compose's own line edges.
            lineTopsPx = FloatArray(n) { settled.getLineTop(it) / density },
            lineBottomsPx = FloatArray(n) { settled.getLineBottom(it) / density },
            // Measured, not modelled: see ShiftedSpanLineGrowth.layout.
            baselinesPx = FloatArray(n) { settled.getLineBaseline(it) / density },
            naturalHeightPx = Math.round(naturalHeightPx / density),
            lineDescends = settled.layoutInput.text.text.let { text ->
                BooleanArray(n) { ShiftedSpanLineGrowth.descends(text.subSequence(settled.getLineStart(it), minOf(settled.getLineEnd(it), text.length))) }
            },
        )?.scaled(density)
    }
}
