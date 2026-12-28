// DecorationRanges.kt — places the lines of decorating boxes that cover only
// part of a paragraph (wave 57, lane L3).
//
// TWIN of runtimes/swiftui/…/typography/decoration/DecorationRanges.swift:
// `fragments` and the inset rule are the same there. The rows differ as they
// always have: Compose counts from the baseline, iOS from the line-box top.
package com.styleconverter.runtime.typography

object DecorationRanges {

    /** One visual line of the laid-out text. [from]..[to] (exclusive) leaves
     *  out the white space at its two ends (css-text-decor-4 §2.7,
     *  DecorationSkipSpaces); equal values = nothing to decorate. */
    data class VisualLine(val from: Int, val to: Int, val baseline: Float)

    /** The part of a box that lies on one visual line. [isFirst] / [isLast]
     *  mark the fragments that hold the box's own start and end. */
    data class Fragment(val line: Int, val from: Int, val to: Int, val isFirst: Boolean, val isLast: Boolean)

    /** Values of the paragraph that a box without its own declaration uses. */
    data class Paragraph(
        val fontSizePx: Float,
        val chPx: Float,
        val style: DecorationOps.LineStyle,
        /** Declared `text-decoration-thickness`; null = automatic. */
        val thicknessPx: Float?,
        /** Declared `text-underline-offset`; null = automatic. */
        val underlineOffsetPx: Float?,
        /** The words an overline and a line-through follow. */
        val members: List<DecorationMembers.Member> = emptyList(),
        /** The line stands on its side: [UnderlineOffset.isUnderEmBox]. */
        val underEmBox: Boolean = false,
        /** Pixels of the drawn text in a css px: the lines come and go in pixels, every length above is css px. */
        val density: Float = 1f,
    )

    /** A band together with the style it is drawn in. */
    data class StyledBand(val band: DecorationColorOps.ColoredBand, val style: DecorationOps.LineStyle)

    /** [requests] for a drawn text whose letters cannot be matched to the run's:
     *  every box covers the whole text, because a line too long is closer to the
     *  page than no line or one under other letters. */
    fun wholeText(requests: List<DecorationColorOps.DecorationLine>): List<DecorationColorOps.DecorationLine> =
        requests.map { it.copy(extent = it.extent?.copy(start = null, end = null)) }

    /** Cut [start, end) into the parts that lie on each visual line. */
    fun fragments(start: Int, end: Int, lines: List<VisualLine>): List<Fragment> {
        val parts = lines.mapIndexedNotNull { i, l ->
            val from = maxOf(start, l.from)
            val to = minOf(end, l.to)
            // A box that is not on this line, or only in its trimmed spaces.
            if (from >= to) null else Fragment(i, from, to, isFirst = false, isLast = false)
        }
        return parts.mapIndexed { k, p -> p.copy(isFirst = k == 0, isLast = k == parts.lastIndex) }
    }

    /**
     * Every band of every requested line, in request order.
     *
     * [mapOffset] takes an offset of the run's text to the laid-out string.
     * [spanX] gives the left and right edge of `from..to` on a line, and
     * [isRtl] says whether that line's text starts at the right, which is
     * where the inset of the START then applies (§2.6 is flow-relative).
     * [lowered] are the words an underline leaves free ([DecorationInkSkip]).
     */
    fun bands(
        requests: List<DecorationColorOps.DecorationLine>,
        lines: List<VisualLine>,
        paragraph: Paragraph,
        textLength: Int,
        mapOffset: (Int) -> Int,
        spanX: (line: Int, from: Int, to: Int) -> Pair<Float, Float>,
        isRtl: (line: Int) -> Boolean,
        lowered: List<DecorationInkSkip.Word> = emptyList(),
    ): List<StyledBand> = requests.flatMap { req ->
        // A paragraph's own line has no extent: it covers everything.
        val x = req.extent ?: DecorationExtent()
        val size = x.boxFontSizePx(paragraph.fontSizePx)
        // §2.4: `auto` follows the box's font; an absent value is the
        // paragraph's declaration.
        val declared = if (x.thickness == null) paragraph.thicknessPx
            else x.thickness.takeUnless { it.isAuto }?.resolve(size, paragraph.chPx)
        val density = paragraph.density
        val thickness = (declared?.let(DecorationLineRules::declaredThickness) ?: DecorationLineRules.autoThickness(size)) * density
        val offset = (if (x.underlineOffset == null) paragraph.underlineOffsetPx
            else x.underlineOffset.takeUnless { it.isAuto }?.resolve(size, paragraph.chPx))
            // The browser's marker is no `auto` line: it stays 1 px away.
            ?: if (paragraph.underEmBox && x.style != DecorationOps.LineStyle.ERROR_MARKER)
                DecorationLineRules.verticalUnderlineGap(size) else null
        // Positive raises, and y grows downwards. The rows the word itself is
        // painted on, so that line and letters round the same way.
        val rise = x.shift?.let {
            com.styleconverter.runtime.typography.inline.InlineSpanRing.paintedShiftPx(it, paragraph.fontSizePx)
        } ?: 0
        val startPx = x.insetStart.resolve(size, paragraph.chPx) * density
        val endPx = x.insetEnd.resolve(size, paragraph.chPx) * density
        val from = x.start?.let(mapOffset) ?: 0
        val to = x.end?.let(mapOffset) ?: textLength
        fragments(from, to, lines).flatMap { f ->
            val (left, right) = spanX(f.line, f.from, f.to)
            // §2.6: `slice` insets the box's two ends only; `clone` every part.
            val atStart = if (f.isFirst || x.clone) startPx else 0f
            val atEnd = if (f.isLast || x.clone) endPx else 0f
            val l = left + if (isRtl(f.line)) atEnd else atStart
            val r = right - if (isRtl(f.line)) atStart else atEnd
            // An inset larger than the text leaves no line (inset-015).
            if (r <= l) return@flatMap emptyList()
            if (req.kind != DecorationColorOps.LineKind.UNDERLINE) {
                return@flatMap onLetters(req, f, l, r, size, thickness, x.style ?: paragraph.style, paragraph, lines, spanX)
            }
            // Whole rows, as Chrome snaps them.
            val baseline = Math.round(lines[f.line].baseline - rise * density).toFloat()
            val top = DecorationColorOps.bandTop(req.kind, baseline, size * density, thickness, offset?.times(density))
            val free = DecorationInkSkip.crossed(lowered, (top - lines[f.line].baseline) / density, thickness / density)
                .map { maxOf(it.from, f.from) to minOf(it.to, f.to) }
                // Another line's word, or one outside this box.
                .filter { it.first < it.second }
                .map { spanX(f.line, it.first, it.second) }
            DecorationInkSkip.parts(l, r, free).map { (partLeft, partRight) ->
                StyledBand(
                    DecorationColorOps.ColoredBand(partLeft, top, partRight - partLeft, thickness, req.color, req.kind, f.line),
                    x.style ?: paragraph.style,
                )
            }
        }
    }

    /** An overline or a line-through from [l] to [r]: one band per word that has a baseline or a size of its own
     *  ([DecorationMembers]), without gaps for ink. */
    private fun onLetters(
        req: DecorationColorOps.DecorationLine, f: Fragment, l: Float, r: Float, size: Float, thickness: Float,
        style: DecorationOps.LineStyle, paragraph: Paragraph, lines: List<VisualLine>,
        spanX: (line: Int, from: Int, to: Int) -> Pair<Float, Float>,
    ): List<StyledBand> {
        val pieces = DecorationMembers.pieces(f.from, f.to, paragraph.members)
        // Left to right, whichever way the text runs; the outer two keep the box's inset.
        val edges = pieces.map { (from, to, _) -> spanX(f.line, from, to) }
        return pieces.indices.sortedBy { edges[it].first }.let { order ->
            order.mapIndexedNotNull { k, i ->
                val left = if (k == 0) l else maxOf(l, edges[i].first)
                val right = if (k == order.lastIndex) r else minOf(r, edges[i].second)
                val member = pieces[i].third
                val baseline = Math.round(lines[f.line].baseline - (member?.risePx ?: 0) * paragraph.density).toFloat()
                val top = DecorationMembers.top(req.kind, baseline, (member?.sizePx ?: paragraph.fontSizePx) * paragraph.density,
                    size * paragraph.density, thickness)
                if (right <= left) null else StyledBand(
                    DecorationColorOps.ColoredBand(left, top, right - left, thickness, req.color, req.kind, f.line), style)
            }
        }
    }
}
