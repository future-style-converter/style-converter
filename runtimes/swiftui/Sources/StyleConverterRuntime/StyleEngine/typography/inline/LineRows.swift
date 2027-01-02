//
//  LineRows.swift
//  StyleEngine/typography/inline — wave 60. The line boxes of a paragraph that holds
//  boxes, or a member with a higher line of its own (CSS 2.1 §10.8.1): every line has
//  its own height. SwiftUI knows one distance for all lines of a Text, so each line
//  gets two strips without ink, one raised to the top of its line box and one lowered
//  to its bottom; the lines then stand one under the other without extra spacing.
//
//  Twin: typography/inline/LineRows.kt on Compose.
//

import SwiftUI

struct LineRows: Equatable {
    /// Above and below the baseline, per line.
    let up: [CGFloat]
    let down: [CGFloat]

    var height: CGFloat { zip(up, down).reduce(0) { $0 + $1.0 + $1.1 } }

    func top(_ line: Int) -> CGFloat {
        (0..<min(line, up.count)).reduce(0) { $0 + up[$1] + down[$1] }
    }

    func baseline(_ line: Int) -> CGFloat { top(line) + (up.indices.contains(line) ? up[line] : 0) }

    /// Wave 61: is one of several lines made of small capitals alone (DrawnSmallCaps)? The text engine makes it lower
    /// than the others, whatever the distance of the lines.
    static func hasLowLine(_ drawn: String, original: String?, spans: [InlineRunFlow.Span]?) -> Bool {
        let low = (spans ?? []).filter { $0.style.own.line == .px(0) && $0.style.shift == nil }
        guard !low.isEmpty, drawn.contains("\n"), let original,
              let map = InlineSpanRing.alignment(original: original, transformed: drawn) else { return false }
        var isSmall = drawn.map(\.isWhitespace)
        for span in low where span.start >= 0 && span.end < map.count && span.start <= span.end {
            for i in map[span.start]..<map[span.end] where isSmall.indices.contains(i) { isSmall[i] = true }
        }
        var from = 0
        for line in drawn.split(separator: "\n", omittingEmptySubsequences: false) {
            let range = from..<(from + line.count)
            if line.contains(where: { !$0.isWhitespace }), isSmall[range].allSatisfy({ $0 }) { return true }
            from = range.upperBound + 1
        }
        return false
    }

    /// nil when the ordinary, evenly spaced lines are right. `phase`: UnevenLines.
    static func of(spans: [InlineRunFlow.Span]?, edges: [ShiftedSpanLineGrowth.Edge], lineCount: Int,
                   strut: (up: CGFloat, down: CGFloat), phase: CGFloat? = nil, hasLowLine: Bool = false) -> LineRows? {
        guard phase != nil || hasLowLine || spans?.contains(where: { $0.style.atom != nil || $0.style.own.tall }) == true
        else { return nil }
        let grown = (0..<lineCount).map { edges.indices.contains($0) ? edges[$0] : .init() }
        // A raised word gives thirds of a pixel; every baseline and every top stands on a whole one.
        var up: [CGFloat] = [], down: [CGFloat] = []
        var top = phase ?? 0
        for edge in grown {
            let baseline = top + strut.up + edge.top, next = baseline + strut.down + edge.bottom
            up.append(baseline.rounded() - top.rounded())
            down.append(next.rounded() - baseline.rounded())
            top = next
        }
        return LineRows(up: up, down: down)
    }

    /// `range` of the drawn letters, cut behind every line break.
    static func cut(_ range: Range<Int>, _ chars: [Character]) -> [Range<Int>] {
        var out: [Range<Int>] = []
        var from = range.lowerBound
        for i in range where chars[i] == "\n" && i + 1 < range.upperBound {
            out.append(from..<(i + 1))
            from = i + 1
        }
        out.append(from..<range.upperBound)
        return out
    }

    /// The strips of one line, for its start.
    func strips(_ line: Int, font: UIFont) -> Text {
        guard up.indices.contains(line) else { return Text(verbatim: "") }
        let low = Self.lowStrip(up: up[line], down: down[line], font: font)
        return MemberSideSpace.text(0).baselineOffset(up[line] - Self.hair)
            + MemberSideSpace.text(0).baselineOffset(-low)
    }

    /// The strips stay a hair inside, or the engine rounds the line up.
    private static let hair: CGFloat = 0.05
    private static let known = NSCache<NSString, NSNumber>()

    /// How far down the second strip stands so that the line is `up + down` high. The text engine rounds the parts
    /// of a line and adds the font's leading in its own way (LineBoxMetrics.drawnLineHeight): so it is asked, once
    /// for a height and a font.
    private static func lowStrip(up: CGFloat, down: CGFloat, font: UIFont) -> CGFloat {
        let key = "\(up) \(down) \(font.fontName) \(font.pointSize)" as NSString
        if let found = known.object(forKey: key) { return CGFloat(found.doubleValue) }
        var low = down - hair
        for step in 0...8 {
            low = down - hair - CGFloat(step) * 0.25
            if drawn(up: up - hair, low: low, font: font) <= up + down + 0.1 { break }
        }
        known.setObject(NSNumber(value: Double(low)), forKey: key)
        return low
    }

    private static func drawn(up: CGFloat, low: CGFloat, font: UIFont) -> CGFloat {
        let small = UIFont.systemFont(ofSize: 0.01)
        let line = NSMutableAttributedString()
        line.append(NSAttributedString(string: "\u{2011}", attributes: [.font: small, .baselineOffset: up]))
        line.append(NSAttributedString(string: "\u{2011}", attributes: [.font: small, .baselineOffset: -low]))
        line.append(NSAttributedString(string: "x", attributes: [.font: font]))
        let text = NSMutableAttributedString()
        for n in 0..<4 {
            if n > 0 { text.append(NSAttributedString(string: "\n", attributes: [.font: font])) }
            text.append(line)
        }
        let room = CGSize(width: 10_000, height: 10_000)
        return text.boundingRect(with: room, options: [.usesLineFragmentOrigin], context: nil).height / 4
    }
}

/// Puts the boxes of a paragraph on their lines, in the text's own space.
struct LineAtomLayer: View {
    let items: [LineAtom.Item]
    let lines: [DecorationRanges.VisualLine]
    let measurer: DecorationRunMeasurer
    let mapOffset: (Int) -> Int
    let rows: LineRows
    let alignment: Alignment
    let content: (LineAtom.Item) -> AnyView
    @Environment(\.layoutDirection) private var direction

    var body: some View {
        GeometryReader { geo in
            ZStack(alignment: .topLeading) {
                ForEach(Array(items.enumerated()), id: \.offset) { _, item in
                    if let place = place(item, width: geo.size.width) {
                        content(item)
                            .environment(\.layoutDirection, direction)
                            .frame(width: item.box.width + item.box.beyond, height: item.box.over + item.box.height + item.box.under, alignment: .topLeading)
                            .offset(x: place.x, y: place.y)
                    }
                }
            }
            .frame(width: geo.size.width, height: geo.size.height, alignment: .topLeading)
            // The places count from the left edge.
            .environment(\.layoutDirection, .leftToRight)
        }
    }

    private func place(_ item: LineAtom.Item, width: CGFloat) -> CGPoint? {
        let at = mapOffset(item.at)
        guard let line = lines.indices.last(where: { lines[$0].start <= at }), rows.up.indices.contains(line) else { return nil }
        let stop = line + 1 < lines.count ? lines[line + 1].start - 1 : measurer.count
        let free = width - measurer.lineWidth(lines[line].start, stop)
        let rtl = direction == .rightToLeft
        let shift = alignment == .center ? free / 2 : ((alignment == .trailing) != rtl ? free : 0)
        // `x` counts the room of the box itself, which stands before its mark.
        let left = shift + (rtl ? BidiCells.left(of: at, from: lines[line].start, to: stop, measurer)
                                : measurer.x(lines[line].start, at) - item.box.width)
        let y: CGFloat
        switch item.box.align {
        case .line: y = rows.baseline(line) - item.box.up - item.box.over
        case .top: y = rows.top(line)
        case .bottom: y = rows.top(line) + rows.up[line] + rows.down[line] - item.box.height
        }
        return CGPoint(x: left.rounded(), y: y.rounded())
    }
}
