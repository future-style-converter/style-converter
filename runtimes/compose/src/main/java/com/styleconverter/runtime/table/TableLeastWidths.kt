package com.styleconverter.runtime.table

// Wave 58 — the least width of a table cell, CSS 2.1 §17.5.2.2's "minimum content width".
//
// The intrinsic query cannot answer it: under this renderer's break-word shim the least
// width of any text is about one em, and text that cannot wrap is drawn at its full width
// whatever its column is, so it lay over the next cell. So the least width is a share of the
// measured one-line width: the longest piece without a break opportunity, counted in
// characters of their font size (a heading beside smaller text, wave 59). Exact for a text that is one piece, near enough for the others: a longer word
// than that breaks inside its column.
//
// Compose only: iOS measures the pieces themselves (TableCellExtents).

import com.styleconverter.runtime.core.ir.IRComponent
import com.styleconverter.runtime.core.ir.IRProperty
import com.styleconverter.runtime.core.types.ValueExtractors
import com.styleconverter.runtime.layout.position.InlineTagShrinkToFit
import com.styleconverter.runtime.typography.DecorationOps

internal object TableLeastWidths {

    /** `white-space` and `text-wrap` inherit (css-text-3 §3): the nearest box that declares one decides. */
    fun noWrap(properties: List<IRProperty>, inherited: Boolean): Boolean =
        properties.lastOrNull { it.type == "WhiteSpace" || it.type == "TextWrap" }
            ?.let { ValueExtractors.extractKeyword(it.data)?.uppercase() in setOf("NOWRAP", "PRE") } ?: inherited

    /** `word-break: break-all` and `overflow-wrap: anywhere` count in the least width (css-text-3 §5.5; `break-word` of
     *  `overflow-wrap` does not); all three inherit: the nearest box that declares one decides. */
    fun anywhere(properties: List<IRProperty>, inherited: Boolean): Boolean {
        val said = properties.filter { it.type == "WordBreak" || it.type == "OverflowWrap" || it.type == "LineBreak" }
        if (said.isEmpty()) return inherited
        return said.any { ValueExtractors.extractKeyword(it.data)?.uppercase()?.replace('-', '_') in
            if (it.type == "WordBreak") setOf("BREAK_ALL", "BREAK_WORD") else setOf("ANYWHERE") }
    }

    /**
     * The least width of [cell], whose one-line width is [natural]. [measured] is the intrinsic
     * answer: right for a picture or a declared width, null when the cell has none.
     */
    fun of(grid: TableSpanGrid.Grid, cell: TableSpanGrid.Cell, natural: Double, measured: Double?): Double {
        ShrinkingPictures.widest(cell.component)?.let { return (natural - it).coerceAtLeast(0.0) }
        val row = grid.bands.rows.firstOrNull { cell.row in it.range }?.box
        val text = text(cell.component, row?.let { noWrap(it.properties, grid.noWrap) } ?: grid.noWrap,
            anywhere = row?.let { anywhere(it.properties, grid.anywhere) } ?: grid.anywhere)
        val share = if (text.line == 0.0) 0.0 else natural * text.piece / text.line
        return minOf(natural, maxOf(measured ?: natural, share))
    }

    /** In characters, each as wide as its font size: the longest [piece] that stays together, and the longest [line] of a box laid out without breaks. */
    private class Extent(val piece: Double, val line: Double)

    private fun text(c: IRComponent, inherited: Boolean, handed: Double = 16.0, anywhere: Boolean = false): Extent {
        val noWrap = noWrap(c.properties, inherited)
        val own = c._text.orEmpty()
        val size = ValueExtractors.extractDp(c.properties.lastOrNull { it.type == "FontSize" }?.data)?.value?.toDouble() ?: handed
        val breaks = anywhere(c.properties, anywhere)
        // One letter; an average one stands for the widest.
        var piece = (if (breaks) minOf(1, own.trim().length) else longestPiece(own)) * size
        var line = own.length * size
        var block = 0.0
        for (kid in c.children.orEmpty()) {
            val inside = text(kid, noWrap, size, breaks)
            piece = maxOf(piece, inside.piece)
            // Inline boxes share the line; every block has lines of its own.
            if (InlineTagShrinkToFit.isInlineLevel(kid)) line += inside.line else block = maxOf(block, inside.line)
        }
        return Extent(if (noWrap) maxOf(piece, line) else piece, maxOf(line, block))
    }

    /** Figure space and narrow no-break space, the one inside "12 345 €". */
    private const val FIXED_SPACES = "\u2007\u202F"

    private fun longestPiece(text: String): Int {
        var longest = 0
        var piece = 0
        for ((i, ch) in text.withIndex()) {
            // A line may break at this character, or behind a hyphen and an ideograph, which still take room.
            // UAX #14: not at the other fixed spaces (GL), and not inside "555-1234" (LB25).
            val breaks = DecorationOps.hasSoftWrapOpportunity(ch.toString()) && ch !in FIXED_SPACES &&
                !(ch == '-' && text.getOrNull(i + 1)?.isDigit() == true)
            if (!breaks || !ch.isWhitespace()) piece++
            longest = maxOf(longest, piece)
            if (breaks) piece = 0
        }
        return longest
    }
}
