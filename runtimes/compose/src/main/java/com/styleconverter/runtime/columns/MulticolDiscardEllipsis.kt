package com.styleconverter.runtime.columns

// Wave 58 (lane L25, U9 and U10) — the ellipsis of a multicol container with
// `continue: discard`.
//
// css-overflow-4 §4.2: `block-ellipsis` marks the last line before a region
// break, and §5.3: `discard` makes the end of the last column that break. WPT
// css-overflow/line-clamp/discard/discard-multicol-002 keeps 3 columns of 2
// lines and paints "Line 6…". The column slices drop the lines after it
// already; this gives the text its last line. Compose's own ellipsis cannot:
// it cuts by characters and paints "Line 6 …".

import com.styleconverter.runtime.core.renderer.FontUnits
import com.styleconverter.runtime.typography.MonospaceUAFontSize
import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.LengthValue
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.core.types.extractLength
import com.styleconverter.runtime.typography.wrapping.GreedyLineBreaker
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlin.math.floor

object MulticolDiscardEllipsis {

    /** css-multicol-1 §2: a non-auto column count or width makes the container. */
    fun isMulticol(properties: List<IRProperty>): Boolean =
        columnCount(properties) != null || when (length(properties, "ColumnWidth")) {
            is LengthValue.Exact, is LengthValue.Relative, is LengthValue.Calc -> true
            // `auto`, or not declared.
            else -> false
        }

    /**
     * The drawn lines of [text] with the marker on the last one kept, or null
     * when nothing is discarded or the box does not ask for a marker. The lines
     * after it are gone, as `discard` says.
     *
     * @param width the column width in px, as the text was measured with
     */
    fun lines(properties: List<IRProperty>, text: String, width: Float, measure: (String) -> Float): List<String>? {
        val clamp = clamp(properties) ?: return null
        if (width <= 0f || text.isBlank()) return null
        val folded = GreedyLineBreaker.lines(text, width, measure)
        // The same list back means that everything fits, or that the marker has
        // no place the breaker can model (it logs that).
        return GreedyLineBreaker.clampLines(folded, clamp, width, measure, text).takeIf { it !== folded }
    }

    /** Kept lines and marker of a discarding container, or null. */
    internal fun clamp(properties: List<IRProperty>): GreedyLineBreaker.Clamp? {
        if (keyword(properties, "Continue") != "DISCARD") return null
        val marker = marker(properties) ?: return null
        val columns = columnCount(properties) ?: return null
        val perColumn = linesPerColumn(properties)
        if (perColumn == null || perColumn < 1) {
            // A height this file cannot count in lines: the marker is missing.
            PropertyTracker.markUnhandled("MulticolDiscardEllipsis:height-without-a-line-count")
            return null
        }
        return GreedyLineBreaker.Clamp(columns * perColumn, marker)
    }

    /** Whole lines in the declared height (LateLengths has made pixels of `2lh`): the line is what `lh` is on a page. */
    private fun linesPerColumn(properties: List<IRProperty>): Int? {
        val height = length(properties, "Height") as? LengthValue.Exact ?: return null
        val font = (length(properties, "FontSize") as? LengthValue.Exact)?.px ?: MonospaceUAFontSize.resolveSp(properties)?.toDouble() ?: 16.0
        val line = FontUnits(font, properties, FontUnits.Host(isPage = true, fontFiles = null)).pixelsPer("lh")?.takeIf { it > 0 } ?: return null
        return floor(height.px / line + EPSILON).toInt()
    }

    /** `auto` is the ellipsis, a string is itself, `none` (initial) is no marker. */
    private fun marker(properties: List<IRProperty>): String? {
        val data = properties.lastOrNull { it.type == "BlockEllipsis" }?.data as? JsonObject ?: return null
        return when (data["type"]?.jsonPrimitive?.contentOrNull) {
            "auto" -> GreedyLineBreaker.BLOCK_ELLIPSIS_MARKER
            "custom" -> data["value"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotEmpty() }
            else -> null
        }
    }

    private fun columnCount(properties: List<IRProperty>): Int? =
        MultiColumnExtractor.extractMultiColumnConfig(
            properties.filter { it.type == "ColumnCount" }.map { it.type to it.data }).columnCount

    private fun length(properties: List<IRProperty>, type: String): LengthValue =
        extractLength(properties.lastOrNull { it.type == type }?.data)

    private fun keyword(properties: List<IRProperty>, type: String): String? =
        properties.lastOrNull { it.type == type }?.let { ValueExtractors.extractKeyword(it.data) }?.uppercase()

    /** Float noise of a declared line count such as 1.9999. */
    private const val EPSILON = 1e-3
}
