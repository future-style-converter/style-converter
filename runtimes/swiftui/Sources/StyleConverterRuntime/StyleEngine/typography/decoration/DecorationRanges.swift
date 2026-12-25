//
//  DecorationRanges.swift
//  StyleEngine/typography/decoration — wave 57, lane L3.
//
//  Places the lines of decorating boxes that cover only part of a paragraph.
//
//  TWIN of runtimes/compose/…/typography/DecorationRanges.kt: `fragments` and
//  the inset rule are the same there. The rows differ as they always have:
//  Compose counts from the baseline, iOS from the line-box top.
//

import CoreGraphics

enum DecorationRanges {

    /// One hard-broken line of the drawn string. `from`..<`to` leaves out the
    /// white space at its two ends (css-text-decor-4 §2.7,
    /// DecorationSkipSpaces); equal values = nothing to decorate.
    struct VisualLine: Equatable {
        let start: Int
        let from: Int
        let to: Int
    }

    /// The part of a box that lies on one visual line. `isFirst` / `isLast`
    /// mark the fragments that hold the box's own start and end.
    struct Fragment: Equatable {
        let line: Int
        let from: Int
        let to: Int
        var isFirst = false
        var isLast = false
    }

    /// Values of the paragraph that a box without its own declaration uses.
    struct Paragraph {
        let fontSizePx: CGFloat
        /// The render face's ascent: the baseline below the line-box top.
        let ascentPx: CGFloat
        let chPx: CGFloat
        let style: DecorationOps.LineStyle
        /// Declared `text-decoration-thickness`; nil = automatic.
        let thicknessPx: CGFloat?
        /// Declared `text-underline-offset`; nil = automatic.
        let underlineOffsetPx: CGFloat?
    }

    /// One line to draw; `top` counts from the top of its line box and `left`
    /// from the left edge of the line's text.
    struct Band: Equatable {
        let line: Int
        let left: CGFloat
        let top: CGFloat
        let width: CGFloat
        let thickness: CGFloat
        let style: DecorationOps.LineStyle
    }

    /// The hard-broken lines of the drawn string, in CHARACTER offsets.
    static func visualLines(_ drawn: String) -> [VisualLine] {
        var out: [VisualLine] = []
        var start = 0
        for line in drawn.components(separatedBy: "\n") {
            let parts = DecorationSkipSpaces.split(line)
            let from = start + parts.lead.count
            out.append(VisualLine(start: start, from: from, to: from + parts.core.count))
            start += line.count + 1 // past the break itself
        }
        return out
    }

    /// Offsets of the run's own text → offsets of the drawn string. When the
    /// two cannot be matched (a text-transform changed the letters) equal
    /// lengths still mean equal positions; otherwise nil. Same rule as the
    /// Compose `DecorationRangePaint.offsetMap`.
    static func offsetMap(original: String, drawn: String) -> ((Int) -> Int)? {
        if let map = InlineSpanRing.alignment(original: original, transformed: drawn) {
            return { map[min(max($0, 0), map.count - 1)] }
        }
        let length = drawn.count
        guard original.count == length else { return nil }
        return { min(max($0, 0), length) }
    }

    /// `requests` for a drawn text whose letters cannot be matched to the
    /// run's: every box covers the whole text, because a line too long is
    /// closer to the page than no line or one under other letters.
    static func wholeText(_ requests: [DecorationColorOps.DecorationLine]) -> [DecorationColorOps.DecorationLine] {
        requests.map { request in
            // Nil stays nil: the paragraph's own line covers everything anyway.
            var extent = request.extent
            extent?.start = nil
            extent?.end = nil
            return .init(kind: request.kind, color: request.color, extent: extent)
        }
    }

    /// Cut start..<end into the parts that lie on each visual line.
    static func fragments(start: Int, end: Int, lines: [VisualLine]) -> [Fragment] {
        var parts: [Fragment] = []
        for (i, l) in lines.enumerated() {
            let from = max(start, l.from)
            let to = min(end, l.to)
            // A box that is not on this line, or only in its trimmed spaces.
            if from < to { parts.append(Fragment(line: i, from: from, to: to)) }
        }
        if !parts.isEmpty {
            parts[0].isFirst = true
            parts[parts.count - 1].isLast = true
        }
        return parts
    }

    /// Every band of one requested line.
    ///
    /// `mapOffset` takes an offset of the run's text to the drawn string;
    /// `spanX` gives the left and right edge of from..<to on a line. `rtl`
    /// says that the text starts at the right, which is where the inset of the
    /// START then applies (§2.6 is flow-relative). `lowered` are the words an
    /// underline leaves free (DecorationInkSkip).
    static func bands(request: DecorationColorOps.DecorationLine,
                      lines: [VisualLine],
                      paragraph: Paragraph,
                      rtl: Bool,
                      lowered: [DecorationInkSkip.Word] = [],
                      mapOffset: (Int) -> Int,
                      spanX: (_ line: Int, _ from: Int, _ to: Int) -> (left: CGFloat, right: CGFloat)) -> [Band] {
        // A paragraph's own line has no extent: it covers everything.
        let x = request.extent ?? DecorationExtent()
        let size = x.boxFontSizePx(paragraph: paragraph.fontSizePx)
        func px(_ l: DecorationLength) -> CGFloat { l.resolve(fontSizePx: size, chPx: paragraph.chPx) }
        // §2.4: `auto` follows the box's font; an absent value is the
        // paragraph's declaration.
        let explicit = x.thickness.map { $0.isAuto ? nil : px($0) } ?? paragraph.thicknessPx
        let thickness = explicit ?? DecorationMetrics.autoThickness(fontSizePx: size)
        let offset = x.underlineOffset.map { $0.isAuto ? nil : px($0) } ?? paragraph.underlineOffsetPx
        // The box's own line box starts where its ascent fits above its
        // baseline. Zero for a box that is neither shifted nor resized.
        let boxAscent = paragraph.ascentPx * size / paragraph.fontSizePx
        let rise = x.shift.map { InlineSpanRing.shiftPx($0, paragraphFontSizePx: paragraph.fontSizePx) } ?? 0
        let drop = paragraph.ascentPx - rise - boxAscent
        let own = DecorationMetrics.top(kind: request.kind, ascentPx: boxAscent, fontSizePx: size,
                                        explicitThicknessPx: explicit, underlineOffsetPx: offset)
        // Whole rows, as Chrome snaps them.
        let top = drop == 0 ? own : (own + drop).rounded()
        let startPx = px(x.insetStart)
        let endPx = px(x.insetEnd)
        let from = x.start.map(mapOffset) ?? 0
        let to = x.end.map(mapOffset) ?? (lines.last?.to ?? 0)
        // A line-through is drawn over the letters, never around them.
        let free = request.kind != .underline ? [] : DecorationInkSkip.crossed(
            lowered, topPx: top - paragraph.ascentPx, thickness: thickness)
        return fragments(start: from, end: to, lines: lines).flatMap { f -> [Band] in
            let edge = spanX(f.line, f.from, f.to)
            // §2.6: `slice` insets the box's two ends only; `clone` every part.
            let atStart = f.isFirst || x.clone ? startPx : 0
            let atEnd = f.isLast || x.clone ? endPx : 0
            let left = edge.left + (rtl ? atEnd : atStart)
            let right = edge.right - (rtl ? atStart : atEnd)
            // An inset larger than the text leaves no line (inset-015).
            guard right > left else { return [] }
            // Without another line's word, or one outside this box.
            let gaps = free.map { $0.range.clamped(to: f.from..<f.to) }.filter { !$0.isEmpty }
                .map { spanX(f.line, $0.lowerBound, $0.upperBound) }
            return DecorationInkSkip.parts(left: left, right: right, gaps: gaps).map { part in
                Band(line: f.line, left: part.left, top: top, width: part.right - part.left,
                     thickness: thickness, style: x.style ?? paragraph.style)
            }
        }
    }
}
