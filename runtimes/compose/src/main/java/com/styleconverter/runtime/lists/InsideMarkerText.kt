package com.styleconverter.runtime.lists

import androidx.compose.runtime.Composable
import androidx.compose.ui.layout.Layout
import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.ir.IRRun
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.spacing.InlineLevel
import com.styleconverter.runtime.typography.inline.LineStrut
import com.styleconverter.runtime.typography.inline.TextRanges
import kotlin.math.abs
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive

/**
 * Wave 58 (lane L15, U11) — an `inside` marker in front of plain text is part of that
 * text. TWIN of InsideMarkerText.swift; the web runtime's `inlineMarkerText`
 * (ListStyleTypeApplier.ts) is the same rule.
 *
 * css-lists-3 §3.5: the marker is the item's first inline box, so it shares the line,
 * the line breaks and the word spaces of the text. The marker row gave the text a box of
 * its own: a second line started after the marker instead of at the item's edge, and the
 * space after `Ժ.` was a fixed 4px where a 25px font has 7
 * (WPT css-counter-styles/armenian/css3-counter-styles-007 and its family).
 */
object InsideMarkerText {

    /**
     * [item] with [IRComponent.markerText] written in front of its text, or null when the
     * marker row must stay: generated content or a child box needs it.
     *
     * @param config the item's resolved marker state, as the row would draw it.
     * @param listProperties the list's merged properties, for the inherited `list-style-type`.
     * @param sticks the item sticks (wave 63): also `1.`, in the digits of the text, and also in front of phrases, boxes on the line and `<br>`. The row
     *   draws the number beside the item's ground, and the numbers it passes over would be seen there.
     */
    fun join(
        config: ListStyleConfig?, item: IRComponent, listProperties: List<Pair<String, JsonElement?>>, sticks: Boolean = false,
    ): IRComponent? {
        val marker = item.markerText?.takeIf { it.isNotBlank() } ?: return null
        val phrases = sticks && !item.runs.isNullOrEmpty() && item.children.orEmpty().let { it.isNotEmpty() && it.all(InlineLevel::holds) }
        val text = item._text?.takeIf { it.isNotBlank() } ?: if (phrases) item._text.orEmpty() else return null
        if (config?.listStylePosition != ListStylePosition.INSIDE) return null
        // The row paints a disc, circle or square as a shape in a box of its own width;
        // InsideMarkerFirstLine hands its bullet on as a baked marker.
        if (ListMarkerSymbol.shapeFor(config.listStyleType, marker) != null) return null
        // A `<string>` marker carries its own spaces: the one added below would be extra.
        if (config.listStyleType == ListStyleType.CUSTOM) return null
        // Wave 59: empty boxes that only make the line taller stay behind the text.
        val struts = LineStrut.followsOneText(item)
        if (!struts && !phrases && (!item.children.isNullOrEmpty() || !item.runs.isNullOrEmpty()) ||
            !item.pseudos.isNullOrEmpty() || !item.decorations.isNullOrEmpty()) return null
        // The marker is a box that isolates its direction (css-lists-3 §3.1.1); one string
        // cannot, and `١. ١` would change places.
        if ((marker + text).codePoints().anyMatch(::isRightToLeft)) return null
        // `::marker` digits have equal width (§2.2, ListMarkerTextStyle); text digits do not.
        val type = item.properties.lastOrNull { it.type == TYPE }?.data
            ?: listProperties.lastOrNull { it.first == TYPE }?.second
        if (!sticks && marker.any { it in '0'..'9' } &&
            type?.let { ValueExtractors.extractKeyword(it) }?.lowercase()?.replace('_', '-') in DECIMAL) return null
        val prefix = marker + separatorAfter(marker)
        // The bold and slanted words stand behind the marker now.
        return TextRanges.moved(item, prefix.length).copy(
            _text = prefix + text, _tag = null, markerText = null,
            runs = if (phrases && item.runs!!.first().child != null) listOf(IRRun(text = prefix)) + item.runs
            else if (struts || phrases) item.runs.orEmpty().mapIndexed { i, run ->
                if (i == 0) run.copy(text = prefix + run.text.orEmpty()) else run
            } else item.runs,
            // The marker is spent: `display: list-item` may not make another.
            properties = item.properties.map {
                if (it.type == "Display") IRProperty("Display", JsonPrimitive("BLOCK")) else it
            })
    }

    /**
     * What stands between the marker and the text. The bake cut the space of the suffix off;
     * `、` (the suffix of the cjk-decimal family, css-counter-styles-3 §6.2) never had one.
     * Wave 58 (L37): such a marker is joined too; in its own box it left the text a column
     * one or two characters wide (cjk-earthly-branch/css3-counter-styles-202).
     */
    internal fun separatorAfter(marker: String): String =
        if (ListMarkerSuffixGap.gapDp(marker) == ListMarkerRow.gapDp) " " else ""

    /** The styles whose markers are `::marker` digits; null is the `<ol>` default. */
    private val DECIMAL = setOf(null, "decimal", "decimal-leading-zero")
    private const val TYPE = "ListStyleType"

    /**
     * Hebrew, Arabic and their neighbours, by block like the Swift twin. The bidi class would
     * let the persian digits `۱` through: they are EN, but stand in right-to-left text.
     */
    private fun isRightToLeft(codePoint: Int): Boolean = when (codePoint) {
        in 0x0590..0x08FF, in 0xFB1D..0xFDFF, in 0xFE70..0xFEFF,
        in 0x10800..0x10FFF, in 0x1E800..0x1EFFF -> true
        else -> false
    }

    /**
     * [content] on the row grid of the marker rows around it: 24 lines of 31.25 px are
     * 750 px high, not 24 × 31 (RowPitchAccumulator). Without a grid the height stays.
     */
    @Composable
    fun OnRowGrid(key: Any, lineBoxPx: Float, grid: RowPitchAccumulator?, content: @Composable () -> Unit) {
        if (grid == null || lineBoxPx <= 0f) return content()
        Layout(content) { measurables, constraints ->
            val boxes = measurables.map { it.measure(constraints) }
            val height = boxes.maxOfOrNull { it.height } ?: 0
            val snapped = gridHeightPx(height, lineBoxPx) { grid.prefixFor(key, it) }
            layout(boxes.maxOfOrNull { it.width } ?: 0, snapped) { boxes.forEach { it.place(0, 0) } }
        }
    }

    /** [height] rounded against the exact height above it; a box that is not whole lines stays. */
    internal fun gridHeightPx(height: Int, lineBoxPx: Float, prefixFor: (Float) -> Float): Int {
        val lines = Math.round(height / lineBoxPx)
        // Each line may have been rounded by itself, so up to half a pixel a line.
        val isLines = lines > 0 && abs(height - lines * lineBoxPx) <= maxOf(1f, lines / 2f)
        val prefix = prefixFor(if (isLines) lines * lineBoxPx else height.toFloat())
        return if (isLines) ListMarkerLineBox.snappedHeightPx(prefix, lines, lineBoxPx) ?: height else height
    }
}
