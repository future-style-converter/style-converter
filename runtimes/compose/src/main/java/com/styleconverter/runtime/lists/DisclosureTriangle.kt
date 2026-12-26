package com.styleconverter.runtime.lists

// Wave 59 (L6) — the triangle of a `<summary>`.
// BYTE-PARALLEL TWIN of DisclosureTriangle.swift — same rules, same pins.
//
// A browser paints `disclosure-closed` / `disclosure-open` as a filled shape and
// not as a letter, so that it looks the same in every font. Measured in Chrome at
// 160px, line-height 1.25 and 2: 105.6px high (.66em), 91px wide (its height
// times .866), standing on the baseline, and the text starts .4em behind it. The
// glyph U+25B8 is half as wide and its room is 4px short at 16px.
//
// The room is white space in front of the text (ListMarkerLinePlacement), so the
// first line breaks where it should; the shape is laid over it.

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.AlignmentLine
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import com.styleconverter.runtime.core.types.ValueExtractors
import kotlin.math.roundToInt
import kotlinx.serialization.json.JsonElement

object DisclosureTriangle {

    /** The two shapes, by the marker text ListMarkerString gives them. */
    const val CLOSED = "\u25B8\u00A0"
    const val OPEN = "\u25BE\u00A0"

    /** 1.0625em of white space: an en space and two no-break spaces in Inter. */
    const val ROOM = "\u2002\u00A0\u00A0"

    /** Side of the shape's box and its depth, in em. */
    const val SIDE = 0.66f
    const val DEPTH = 0.866f

    /**
     * Is [marker] painted as a shape on this line? A right-to-left or a vertical
     * line turns the shape; those keep the glyph.
     */
    fun isPainted(marker: String, properties: List<Pair<String, JsonElement?>>): Boolean {
        if (marker != CLOSED && marker != OPEN) return false
        fun last(type: String): String? = properties.lastOrNull { it.first == type }
            ?.let { ValueExtractors.extractKeyword(it.second)?.uppercase() }
        // An author's own string marker "▸ " is text and stays a glyph.
        if (last("ListStyleType")?.startsWith("DISCLOSURE") != true) return false
        return last("Direction") != "RTL" && (last("WritingMode") ?: "HORIZONTAL_TB").startsWith("HORIZONTAL")
    }

    /**
     * [text] with the shape over the room at the start of its first line, or [text]
     * alone when it does not start with that room ([prefix]).
     */
    @Composable
    fun Line(marker: String, prefix: String, fontSizePx: Float, color: Color, text: @Composable () -> Unit) {
        if (prefix != ROOM) { text(); return }
        val isOpen = marker == OPEN
        Layout(content = {
            text()
            Canvas(androidx.compose.ui.Modifier) {
                drawPath(Path().apply {
                    moveTo(0f, 0f)
                    if (isOpen) { lineTo(size.width, 0f); lineTo(size.width / 2, size.height) }
                    else { lineTo(size.width, size.height / 2); lineTo(0f, size.height) }
                    close()
                }, color)
            }
        }) { measurables, constraints ->
            val line = measurables[0].measure(constraints)
            val side = SIDE * fontSizePx * density
            val depth = DEPTH * side
            val shape = measurables[1].measure(Constraints.fixed(
                (if (isOpen) side else depth).roundToInt(), (if (isOpen) depth else side).roundToInt()))
            val baseline = line[FirstBaseline].takeIf { it != AlignmentLine.Unspecified } ?: line.height
            layout(line.width, line.height, mapOf(FirstBaseline to baseline)) {
                line.place(0, 0)
                shape.place(0, baseline - shape.height)
            }
        }
    }
}
