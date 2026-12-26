// DecorationRangePaint.kt — feeds DecorationRanges from Compose's laid-out
// text (wave 57, lane L3). The iOS runtime has no such object and measures
// the pieces instead (DecorationRangeOverlay.swift).
package com.styleconverter.runtime.typography

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.ResolvedTextDirection
import com.styleconverter.runtime.PropertyTracker
import com.styleconverter.runtime.typography.inline.InlineSpanRing

object DecorationRangePaint {

    /**
     * Offsets of the run's own text → offsets of the drawn string, which
     * differs by a list marker in front, removed soft hyphens and added line
     * breaks. When the two cannot be matched (a text-transform changed the
     * letters) equal lengths still mean equal positions; otherwise the
     * proportion is unknown and null is returned.
     */
    fun offsetMap(runText: String, drawn: String, leadingMarker: String): ((Int) -> Int)? {
        val original = leadingMarker + runText
        val map = InlineSpanRing.alignment(original, drawn)
        val shift = leadingMarker.length
        return when {
            map != null -> { offset -> map[(offset + shift).coerceIn(0, original.length)] }
            original.length == drawn.length -> { offset -> (offset + shift).coerceIn(0, drawn.length) }
            else -> null
        }
    }

    /** All bands of [requests] over [layout]. [mapOffset] null = the ranges
     *  cannot be placed, see [DecorationRanges.wholeText] (reported by the
     *  caller). */
    fun bands(
        layout: TextLayoutResult,
        requests: List<DecorationColorOps.DecorationLine>,
        paragraph: DecorationRanges.Paragraph,
        mapOffset: ((Int) -> Int)?,
        lowered: List<DecorationInkSkip.Word>,
    ): List<DecorationRanges.StyledBand> {
        val text = layout.layoutInput.text.text
        val lines = (0 until layout.lineCount).map { visualLine(layout, text, it) }
        val placed = if (mapOffset != null) requests else DecorationRanges.wholeText(requests)
        return DecorationRanges.bands(
            requests = placed,
            lines = lines,
            paragraph = paragraph,
            textLength = text.length,
            mapOffset = mapOffset ?: { it },
            spanX = { line, from, to -> spanX(layout, lines[line], line, from, to) },
            isRtl = { layout.getParagraphDirection(layout.getLineStart(it)) == ResolvedTextDirection.Rtl },
            lowered = lowered,
        )
    }

    /**
     * Draw the lines. A box without a colour of its own draws in the text's
     * colour ([textColor]); only the paragraph's own line falls back to the
     * paragraph's `text-decoration-color` ([paragraphColor]).
     */
    fun DrawScope.drawRanges(
        layout: TextLayoutResult,
        requests: List<DecorationColorOps.DecorationLine>,
        paragraph: DecorationRanges.Paragraph,
        mapOffset: ((Int) -> Int)?,
        textColor: Color,
        paragraphColor: Color,
        lowered: List<DecorationInkSkip.Word>,
    ) {
        if (mapOffset == null) PropertyTracker.markUnhandled("meta.decorations range (text rewritten)")
        // One request at a time: the band does not know which box it is from.
        for (request in requests) {
            val color = request.color?.let { Color(it.r, it.g, it.b, it.a) }
                ?: if (request.extent == null) paragraphColor else textColor
            for ((band, style) in bands(layout, listOf(request), paragraph, mapOffset, lowered)) {
                // DOUBLE and WAVY have no emitter yet and draw solid.
                if (DecorationOps.isLossyFallback(style)) PropertyTracker.markUnhandled("TextDecorationStyle($style)")
                DecorationOps.styleOps(band.left, band.top, band.width, band.thickness, style).forEach { op ->
                    when (op) {
                        is DecorationOps.Op.Band -> drawRect(color, Offset(op.left, op.top), Size(op.width, op.height))
                        is DecorationOps.Op.Dot -> drawCircle(color, op.radius, Offset(op.centerX, op.centerY))
                    }
                }
            }
        }
    }

    private fun visualLine(layout: TextLayoutResult, text: String, line: Int): DecorationRanges.VisualLine {
        val start = layout.getLineStart(line)
        // The hard break belongs to the line and is not drawn.
        val content = text.substring(start, layout.getLineEnd(line, visibleEnd = false)).trimEnd('\n')
        val core = DecorationSkipSpaces.coreRange(content)
        val from = start + (core?.first ?: 0)
        val to = if (core == null) from else start + core.last + 1
        return DecorationRanges.VisualLine(from, to, layout.getLineBaseline(line))
    }

    /**
     * Where the text of [line] starts. `getLineLeft` answers 0 for a
     * left-aligned line even when `text-indent` moved its first glyph
     * (android.text.Layout looks at the alignment only; its getLineRight does
     * count the indent), so the line ran through the indent (wave 57 probe,
     * css-text-decor/text-decoration-inset-orthogonal-block-001).
     */
    fun inkLeft(layout: TextLayoutResult, line: Int): Float {
        val start = layout.getLineStart(line)
        return indentedLeft(
            indent = layout.layoutInput.style.textIndent?.firstLine?.value ?: 0f,
            moved = takesIndent(layout.layoutInput.text.text, start),
            rtl = layout.getParagraphDirection(start) == ResolvedTextDirection.Rtl,
            lineLeft = layout.getLineLeft(line),
            caret = { layout.getHorizontalPosition(start, usePrimaryDirection = true) },
        )
    }

    /** Whether the line starting at [lineStart] is one Android moves by the
     *  first-line indent: the first, and also every line after a hard break
     *  (android.text.Layout.getParagraphLeadingMargin tests the same two). */
    fun takesIndent(text: String, lineStart: Int): Boolean = lineStart == 0 || text[lineStart - 1] == '\n'

    /** The rule of [inkLeft]: on a line the indent [moved], the caret before
     *  its first glyph. Right-to-left text starts at the other edge, so its
     *  left edge has no indent; every other line keeps the layout's answer. */
    fun indentedLeft(indent: Float, moved: Boolean, rtl: Boolean, lineLeft: Float, caret: () -> Float): Float =
        if (!moved || indent == 0f || indent.isNaN() || rtl) lineLeft else caret()

    /** Left and right edge of from..to on [line]. */
    private fun spanX(
        layout: TextLayoutResult,
        visual: DecorationRanges.VisualLine,
        line: Int,
        from: Int,
        to: Int,
    ): Pair<Float, Float> {
        // The whole inked line, without spaces at its ends: the layout's own
        // edges, as the whole-paragraph painter uses them.
        val wholeLine = from == visual.from && to == visual.to &&
            from == layout.getLineStart(line) && to == layout.getLineEnd(line, visibleEnd = false)
        if (wholeLine) return inkLeft(layout, line) to layout.getLineRight(line)
        // Glyph boxes rather than carets: the caret after a line's last glyph
        // is reported on the NEXT line, and in mixed-direction text the first
        // character need not be the leftmost one.
        val boxes = (from until to).map { layout.getBoundingBox(it) }
        return boxes.minOf { it.left } to boxes.maxOf { it.right }
    }
}
