//
//  FloatTextLabel.swift
//  StyleEngine/typography/inline — wave 60 (floats, step S4).
//
//  A paragraph beside floats: its text is cut into pieces of equally long lines
//  (FloatTextPieces) and every piece is drawn by the ordinary label, with its own
//  width and its part of the links, boxes and lines. So a piece looks exactly like
//  a paragraph that happens to be that wide.
//

import SwiftUI

extension PlaceholderLabel {

    /// This paragraph around `band`. One that cannot be cut starts below the floats and says why.
    @ViewBuilder
    func besideFloats(_ band: FloatBand?, columns: MulticolCaptureBox? = nil) -> some View {
        if let columns, let parts = columnParts(columns) {
            // Wave 60: a paragraph with members in columns (TightLines).
            HStack(alignment: .top, spacing: CGFloat(columns.gapPx)) {
                ForEach(Array(parts.enumerated()), id: \.offset) { _, part in
                    part.frame(width: CGFloat(columns.used.widthPx), alignment: .topLeading)
                }
            }
        } else if let band, band.shortensLines {
            if let (parts, height) = floatPieces(band) {
                ZStack(alignment: .topLeading) {
                    ForEach(Array(parts.enumerated()), id: \.offset) { _, part in
                        part.label
                            .frame(width: part.piece.width, height: part.piece.height, alignment: .topLeading)
                            // Room and no offset, so that the baselines of the pieces move with them.
                            .padding(EdgeInsets(top: part.piece.y, leading: part.piece.x, bottom: 0, trailing: 0))
                    }
                }
                .frame(width: band.width, height: height, alignment: .topLeading)
            } else {
                let _ = PropertyTracker.logOnce(key: "float-flow:text:\(name)",
                                                message: "a text beside a float could not be cut — it stands below the float")
                self.padding(.top, band.bottom ?? 0)
            }
        } else if let lines = tightLines() {
            VStack(alignment: .leading, spacing: 0) {
                ForEach(Array(lines.enumerated()), id: \.offset) { _, line in
                    line.label.frame(width: fillWidth ? line.width : nil, height: line.height, alignment: .topLeading)
                }
            }
        } else {
            self
        }
    }

    /// Writes down where the line of a float behind some of these words starts (CSS 2.1 §9.5.1 rule 8):
    /// at the line's own top when the float has room beside the words before it, else below that line.
    func answering(_ report: FloatReport?) -> PlaceholderLabel {
        guard let report, let question = report.question, report.lineTop == nil,
              let found = floatCut(question.band) else { return self }
        for piece in found.cut.pieces {
            var y = piece.y
            for (i, line) in piece.lines.enumerated() {
                let height = line.height ?? Double(found.whole.usedLine)
                let last = piece == found.cut.pieces.last && i == piece.lines.count - 1
                guard question.behind <= line.next || last else { y += height; continue }
                let to = min(max(question.behind, line.start), line.end)
                let used = to > line.start ? found.whole.sliced(line.start, to, of: found.chars).extents().line : 0
                let stays = used + question.need.width <= piece.width + FloatBand.slack && question.need.clear <= y + FloatBand.slack
                report.lineTop = stays ? y : y + height
                return self
            }
        }
        return self
    }

    /// The text cut into pieces, with everything that was needed for it.
    private struct FloatCut {
        var cut: FloatTextPieces.Cut
        var whole: PlaceholderLabel
        var chars: [Character]
        /// Ends of lines the breaker cut inside a word.
        var hyphenated: Set<Int>
    }

    private func floatPieces(_ band: FloatBand) -> (parts: [(label: PlaceholderLabel, piece: FloatTextPieces.Piece)], height: Double)? {
        guard let found = floatCut(band) else { return nil }
        let (cut, whole, chars, hyphenated) = (found.cut, found.whole, found.chars, found.hyphenated)
        let parts = cut.pieces.enumerated().map { i, piece -> (label: PlaceholderLabel, piece: FloatTextPieces.Piece) in
            var label = whole.sliced(piece.start, piece.end, of: chars)
            if hyphenated.contains(piece.end) {
                label.rawText = (label.rawText ?? "") + (textConfig.hyphenateCharacter ?? AutoHyphenation.defaultHyphenCharacter)
            }
            label.wrapWidth = CGFloat(piece.width)
            label.fillWidth = true
            // The paragraph goes on behind this piece: its last line is stretched like the others (css-text-3 §6.4).
            let next = i + 1 < cut.pieces.count ? cut.pieces[i + 1].start : chars.count
            if i + 1 < cut.pieces.count, !chars[piece.end..<next].contains("\n") { label.textConfig.justified?.lastLines = true }
            return (label, piece)
        }
        return (parts, cut.height)
    }

    private func floatCut(_ band: FloatBand) -> FloatCut? {
        // `white-space: pre` has its lines already; the other values that keep spaces, and `nowrap`, are not cut.
        let kept = textConfig.preservesSpaces
        // Wave 60 (round 7): `pre-wrap` keeps its spaces and breaks between them (KeptSpaceLines).
        guard wptCaptureMode, horizontalWritingMode, kept || !textConfig.noWrap, blockEllipsisClamp == nil,
              textConfig.lineClampLimit == nil, (textConfig.textIndentPx ?? 0) == 0, textConfig.hanging == nil,
              textConfig.hyphenationLimits == nil, leadingMarker.isEmpty, verticalUprightStack == nil else { return nil }
        // Letters in their drawn case, so that offsets mean the same before and after.
        let written = rawText ?? name
        let cased = TextTransformApplier.renderString(written, textCase: textConfig.textCase, capitalize: textConfig.capitalizeWords)
        guard cased.count == written.count else { return nil }
        var whole = self
        whole.rawText = cased
        whole.textConfig.textCase = nil
        whole.textConfig.capitalizeWords = false
        let chars = Array(cased)
        let lineHeight = whole.usedLine
        var failed = false
        var hyphenated = Set<Int>()
        let cut = FloatTextPieces.cut(lineHeight: Double(lineHeight), band: band) { from, width in
            var start = from
            while !kept, start < chars.count, chars[start].isWhitespace, chars[start] != "\n" { start += 1 }
            guard start < chars.count, !failed else { return [] }
            let rest = whole.sliced(start, chars.count, of: chars)
            guard let lines = rest.floatLines(width: CGFloat(width), lineHeight: lineHeight) else { failed = true; return [] }
            for line in lines where line.hyphen { hyphenated.insert(line.line.end + start) }
            return lines.map {
                .init(start: $0.line.start + start, end: $0.line.end + start, next: $0.line.next + start,
                      width: $0.line.width, height: $0.line.height)
            }
        }
        guard !failed, !cut.pieces.isEmpty else { return nil }
        return FloatCut(cut: cut, whole: whole, chars: chars, hyphenated: hyphenated)
    }

    /// The height of a line without anything special in it.
    var usedLine: CGFloat {
        let size = textConfig.fontSize ?? 16
        let effective = ComponentRenderer.effectiveLineHeight(declared: textConfig.lineHeight, declaredNormal: textConfig.lineHeightIsNormal,
                                                              fontSizePx: size, wptCaptureMode: wptCaptureMode)
        return NormalLineBox.usedLineHeight(effective: effective, declaredNormal: textConfig.lineHeightIsNormal, lineCountIsExact: true,
                                            wptCapture: wptCaptureMode, horizontalWritingMode: true, fontSizePx: size,
                                            design: textConfig.fontDesign, faceName: textConfig.fontFaceName)
            ?? LineBoxMetrics.contentHeight(fontSizePx: size, design: textConfig.fontDesign, faceName: textConfig.fontFaceName)
    }

    /// The lines of this label at a width, as the label itself would break them; nil when they
    /// cannot be matched to its letters.
    func floatLines(width: CGFloat, lineHeight: CGFloat) -> [(line: FloatTextPieces.Line, hyphen: Bool)]? {
        let own = rawText ?? ""
        let shown = SoftHyphenPolicy.displayString(own, mode: textConfig.hyphensMode)
        let locale = AutoHyphenation.localeTag(textConfig.hyphensMode, lang).flatMap { AutoHyphenation.locale(for: $0) }
        let faces = FaceMarks(text: shown, original: rawText, spans: inlineSpans)
        let measure = lineMeasurer(faces)
        let kept = textConfig.preservesSpaces
        let marked = kept ? KeptSpaceLines.lines(faces?.text ?? shown, maxWidth: textConfig.noWrap ? nil : width + 1.0 / 64, measure: measure) : GreedyLineBreaker.lines(
            text: faces?.text ?? shown, maxWidth: width + 1.0 / 64,
            measure: SystemUiLine.fitting(measure, face: textConfig.fontFaceName, size: textConfig.fontSize),
            hyphenate: locale.map { loc in { FaceMarks.breakOffsets(in: $0, locale: loc) } },
            hyphenChar: textConfig.hyphenateCharacter ?? AutoHyphenation.defaultHyphenCharacter, keepAll: textConfig.keepAll,
            anywhere: textConfig.anyBreak)
        let lines = faces == nil ? marked : marked.map(FaceMarks.unmark)
        let drawn = lines.joined(separator: "\n")
        guard let map = InlineSpanRing.alignment(original: own, transformed: drawn) else { return nil }
        let heights = floatLineHeights(drawn, lineHeight: lineHeight, count: lines.count)
        let letters = Array(own)
        var out: [(line: FloatTextPieces.Line, hyphen: Bool)] = []
        var from = 0, first = 0                            // of this line: in the drawn text, in the letters
        for (i, line) in lines.enumerated() {
            let to = from + line.count
            var end = first
            while end < letters.count, map[end] < to { end += 1 }
            var next = end
            while !kept, next < letters.count, letters[next].isWhitespace, letters[next] != "\n" { next += 1 }
            // A kept line that was broken has lost the space it was broken at.
            if next < letters.count, letters[next] == "\n" || kept && i + 1 < lines.count && letters[next] == " " { next += 1 }
            var last = end
            while !kept, last > first, letters[last - 1].isWhitespace { last -= 1 }
            let added = !kept && last > first && line.last.map { !$0.isWhitespace && $0 != letters[last - 1] } == true
            out.append((.init(start: first, end: last, next: next, width: Double(measure(marked[i])), height: heights?[i]), added))
            (from, first) = (to + 1, next)
        }
        return out
    }

    /// Lines with a box, or a raised word, have a height of their own (LineRows).
    private func floatLineHeights(_ drawn: String, lineHeight: CGFloat, count: Int) -> [Double]? {
        guard inlineSpans != nil else { return nil }
        let size = textConfig.fontSize ?? 16
        let face = ShiftedSpanLineGrowth.Face.of(name: textConfig.fontFaceName, design: textConfig.fontDesign)
        let scales = textConfig.lineHeight == nil || textConfig.lineHeightIsNumber || textConfig.lineHeightIsNormal
        let growth = ShiftedSpanLineGrowth.perLine(displayText: drawn, original: rawText, spans: inlineSpans, fontSizePx: size,
                                                   lineHeightPx: lineHeight, lineHeightScales: scales, face: face)
        if let rows = LineRows.of(spans: inlineSpans, edges: growth, lineCount: count, strut: lineStrut(lineHeight)) {
            return (0..<count).map { Double(rows.up[$0] + rows.down[$0]) }
        }
        guard !growth.isEmpty else { return nil }
        return (0..<count).map { i in Double(lineHeight + (growth.indices.contains(i) ? growth[i].top + growth[i].bottom : 0)) }
    }

    /// The letters `from`..<`to` with their part of every range.
    func sliced(_ from: Int, _ to: Int, of chars: [Character]) -> PlaceholderLabel {
        func clip(_ start: Int, _ end: Int) -> (start: Int, end: Int)? {
            let a = max(start, from), b = min(end, to)
            return a < b ? (a - from, b - from) : nil
        }
        func cut(_ lines: [DecorationColorOps.DecorationLine]) -> [DecorationColorOps.DecorationLine] {
            lines.compactMap { line in
                guard var extent = line.extent, extent.start != nil || extent.end != nil else { return line }
                guard let part = clip(extent.start ?? 0, extent.end ?? chars.count) else { return nil }
                (extent.start, extent.end) = (part.start, part.end)
                return .init(kind: line.kind, color: line.color, extent: extent)
            }
        }
        var out = self
        out.rawText = String(chars[from..<to])
        out.inlineSpans = inlineSpans?.compactMap { span in
            guard let part = clip(span.start, span.end) else { return nil }
            var style = span.style
            // css-break-3 §5.4: no side where the box is cut.
            if span.start < from { style.leadPx = 0 }
            if span.end > to { style.trailPx = 0 }
            return .init(start: part.start, end: part.end, style: style, statedLossTypes: span.statedLossTypes)
        }
        if out.inlineSpans?.isEmpty == true { out.inlineSpans = nil }
        out.memberDecorations = cut(memberDecorations)
        out.receivedDecorations = cut(receivedDecorations)
        out.decorations = decorations.map(cut)
        out.memberBoxes = memberBoxes.compactMap { box in
            guard let part = clip(box.start, box.end) else { return nil }
            var piece = box
            (piece.start, piece.end) = (part.start, part.end)
            if box.start < from { (piece.leadPx, piece.borders.start) = (0, BorderSideConfig()) }
            if box.end > to { (piece.trailPx, piece.borders.end) = (0, BorderSideConfig()) }
            return piece
        }
        out.lineAtoms = lineAtoms.compactMap { atom in
            guard atom.at >= from, atom.at < to else { return nil }
            var moved = atom
            moved.at -= from
            return moved
        }
        return out
    }
}
