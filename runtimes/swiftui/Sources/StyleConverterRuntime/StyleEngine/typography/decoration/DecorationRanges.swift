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
        /// The words an overline and a line-through follow.
        var members: [DecorationMembers.Member] = []
        /// The line stands on its side: DecorationLineRules.isUnderEmBox.
        var underEmBox = false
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
        let kind: DecorationColorOps.LineKind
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
        let thickness = DecorationMetrics.thickness(fontSizePx: size, explicitPx: explicit)
        let declaredOffset = x.underlineOffset.map { $0.isAuto ? nil : px($0) } ?? paragraph.underlineOffsetPx
        // The browser's marker is no `auto` line: it stays 1 px away.
        let turned = paragraph.underEmBox && x.style != .errorMarker
        let offset = declaredOffset ?? (turned ? DecorationLineRules.verticalUnderlineGap(fontSizePx: size) : nil)
        // The box's own baseline, and its own ascent above it.
        let boxAscent = (paragraph.ascentPx * size / paragraph.fontSizePx).rounded()
        let rise = x.shift.map { InlineSpanRing.shiftPx($0, paragraphFontSizePx: paragraph.fontSizePx) } ?? 0
        let baseline = (paragraph.ascentPx - rise).rounded()
        let top = baseline + DecorationLineRules.top(kind: request.kind, ascentPx: boxAscent, thickness: thickness,
                                                     underlineOffsetPx: offset)
        let startPx = px(x.insetStart)
        let endPx = px(x.insetEnd)
        let from = x.start.map(mapOffset) ?? 0
        let to = x.end.map(mapOffset) ?? (lines.last?.to ?? 0)
        let free = DecorationInkSkip.crossed(lowered, topPx: top - paragraph.ascentPx, thickness: thickness)
        return fragments(start: from, end: to, lines: lines).flatMap { f -> [Band] in
            let edge = spanX(f.line, f.from, f.to)
            // §2.6: `slice` insets the box's two ends only; `clone` every part.
            let atStart = f.isFirst || x.clone ? startPx : 0
            let atEnd = f.isLast || x.clone ? endPx : 0
            let left = edge.left + (rtl ? atEnd : atStart)
            let right = edge.right - (rtl ? atStart : atEnd)
            // An inset larger than the text leaves no line (inset-015).
            guard right > left else { return [] }
            if request.kind != .underline {
                return onLetters(kind: request.kind, fragment: f, left: left, right: right, boxAscent: boxAscent,
                                 thickness: thickness, style: x.style ?? paragraph.style, paragraph: paragraph,
                                 spanX: spanX)
            }
            // Without another line's word, or one outside this box.
            let gaps = free.map { $0.range.clamped(to: f.from..<f.to) }.filter { !$0.isEmpty }
                .map { spanX(f.line, $0.lowerBound, $0.upperBound) }
            return DecorationInkSkip.parts(left: left, right: right, gaps: gaps).map { part in
                Band(line: f.line, left: part.left, top: top, width: part.right - part.left,
                     thickness: thickness, style: x.style ?? paragraph.style, kind: request.kind)
            }
        }
    }

    /// An overline or a line-through from `left` to `right`: one band per word
    /// that has a baseline or a size of its own (DecorationMembers), without
    /// gaps for ink.
    private static func onLetters(kind: DecorationColorOps.LineKind, fragment f: Fragment, left: CGFloat, right: CGFloat,
                                  boxAscent: CGFloat, thickness: CGFloat, style: DecorationOps.LineStyle,
                                  paragraph: Paragraph,
                                  spanX: (_ line: Int, _ from: Int, _ to: Int) -> (left: CGFloat, right: CGFloat)) -> [Band] {
        // Left to right, whichever way the text runs; the outer two keep the
        // box's inset.
        let parts = DecorationMembers.pieces(from: f.from, to: f.to, members: paragraph.members)
            .map { (edge: spanX(f.line, $0.range.lowerBound, $0.range.upperBound), member: $0.member) }
            .sorted { $0.edge.left < $1.edge.left }
        return parts.enumerated().compactMap { k, part in
            let from = k == 0 ? left : max(left, part.edge.left)
            let to = k == parts.count - 1 ? right : min(right, part.edge.right)
            guard to > from else { return nil }
            let size = part.member?.sizePx ?? paragraph.fontSizePx
            let ascent = (paragraph.ascentPx * size / paragraph.fontSizePx).rounded()
            let baseline = (paragraph.ascentPx - (part.member?.risePx ?? 0)).rounded()
            let top = DecorationMembers.top(kind: kind, baseline: baseline, ascentPx: ascent,
                                            boxAscentPx: boxAscent, thickness: thickness)
            return Band(line: f.line, left: from, top: top, width: to - from, thickness: thickness,
                        style: style, kind: kind)
        }
    }
}
