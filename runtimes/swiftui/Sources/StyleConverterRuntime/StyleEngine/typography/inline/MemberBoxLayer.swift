// typography/inline — wave 59 (lane L3): paints the boxes of a paragraph's
// inline members (MemberBox) behind its glyphs, one piece per line.
// Twin: MemberBoxPaint.kt.
import SwiftUI

/// Sits in the background of the text and so has the text's own space.
struct MemberBoxLayer: View {
    let boxes: [MemberBox]
    let lines: [DecorationRanges.VisualLine]
    let measurer: DecorationRunMeasurer
    /// Offsets of the run's text → offsets of the drawn string.
    let mapOffset: (Int) -> Int
    /// Baseline of a line in the text's own space.
    let baseline: (Int) -> CGFloat
    /// The face a member is drawn in, and how far it is raised.
    let font: (InlineSpanRing.Style) -> UIFont
    let raise: (InlineSpanRing.Style) -> CGFloat
    /// Where `text-align` puts a line that is shorter than the box.
    let alignment: Alignment
    let textColor: Color
    @Environment(\.layoutDirection) private var direction

    var body: some View {
        GeometryReader { geo in
            ZStack(alignment: .topLeading) {
                ForEach(Array(boxes.enumerated()), id: \.offset) { _, box in
                    pieces(of: box, width: geo.size.width)
                    if let mark = box.mark { marks(mark, over: box, width: geo.size.width) }
                }
            }
        }
    }

    @ViewBuilder
    private func pieces(of glyphBox: MemberBox, width: CGFloat) -> some View {
        let face = font(glyphBox.style)
        let ascent = face.ascender.rounded()
        let descent = (-face.descender).rounded()
        let box = glyphBox.withOwnLine(ascent: ascent, descent: descent)
        let pieces = box.pieces(fragments(of: box, width: width), ascent: ascent)
        let uncut = pieces.last.map { $0.cut + $0.width } ?? 0
        let height = box.heightPx(ascent: ascent, descent: descent)
        // The filtered backdrop is the lowest of what a box paints.
        if let plan = box.backdrop,
           let around = InlineBackdrop.around(pieces.map { ($0.left, $0.top, $0.width) }, height: height) {
            InlineBackdrop(plan: plan, radius: box.radius, around: around)
        }
        ForEach(Array(pieces.enumerated()), id: \.offset) { _, piece in
            // A clone is a whole box on every line, a sliced one is cut from one long box.
            painted(box)
                .frame(width: box.clones ? piece.width : uncut, height: height)
                .offset(x: box.clones ? 0 : -piece.cut)
                .frame(width: piece.width, height: height, alignment: .topLeading)
                .clipped()
                .offset(x: piece.left, y: piece.top)
        }
    }

    /// `text-emphasis`: on the top of the letters or below their feet (css-text-decor-3 §3.4).
    private func marks(_ mark: EmphasisMark, over box: MemberBox, width: CGFloat) -> some View {
        let face = font(box.style)
        let small = face.withSize(face.pointSize / 2)
        let high = small.lineHeight.rounded(.up)
        let ink = box.style.ink.map { Color(.sRGB, red: $0.r, green: $0.g, blue: $0.b, opacity: $0.a) }
        let places = cells(of: box, width: width).map { cell -> (x: CGFloat, y: CGFloat) in
            let y = mark.isUnder ? cell.baseline - face.descender.rounded() : cell.baseline - face.ascender.rounded() - high
            return ((cell.left + cell.right) / 2, y)
        }
        return ForEach(Array(places.enumerated()), id: \.offset) { _, place in
            Text(mark.letter).font(Font(small)).foregroundColor(mark.color ?? ink ?? textColor).fixedSize()
                .frame(width: 0, height: high)
                .offset(x: place.x, y: place.y)
        }
    }

    /// One fragment per letter that takes a mark.
    private func cells(of box: MemberBox, width: CGFloat) -> [MemberBox.Fragment] {
        let start = mapOffset(box.start), end = mapOffset(box.end)
        guard start < end else { return [] }
        let letters = measurer.text(start, end)
        return lines.indices.flatMap { i -> [MemberBox.Fragment] in
            let line = lines[i], stop = i + 1 < lines.count ? lines[i + 1].start - 1 : measurer.count
            let free = width - measurer.lineWidth(line.start, stop)
            let shift = alignment == .center ? free / 2 : (alignment == .trailing ? free : 0)
            let y = baseline(i) - raise(box.style)
            return (max(start, line.start)..<max(start, line.start, min(end, stop))).compactMap { at in
                guard EmphasisMark.takesMark(letters[at - start]) else { return nil }
                let left = measurer.x(line.start, at)
                let band = direction == .rightToLeft ? BidiCells.band(at, at + 1, start: line.start, stop: stop, measurer)
                    : (near: left, far: left + measurer.advance(at, at + 1))
                return MemberBox.Fragment(left: shift + band.near, right: shift + band.far, baseline: y, isFirst: false, isLast: false)
            }
        }
    }

    /// The whole uncut box, as large as its frame.
    private func painted(_ box: MemberBox) -> some View {
        let ink = box.style.ink.map { Color(.sRGB, red: $0.r, green: $0.g, blue: $0.b, opacity: $0.a) }
        return BorderRadiusShape(radius: box.radius)
            .fill(box.background ?? .clear)
            .modifier(BorderSideApplier(config: box.borders, radius: box.radius, currentColor: ink ?? textColor))
    }

    /// The glyphs of `box`, line by line.
    private func fragments(of box: MemberBox, width: CGFloat) -> [MemberBox.Fragment] {
        let start = mapOffset(box.start)
        let end = mapOffset(box.end)
        var spans: [(line: Int, left: CGFloat, right: CGFloat)] = []
        for (i, line) in lines.enumerated() {
            let stop = i + 1 < lines.count ? lines[i + 1].start - 1 : measurer.count
            var from = max(start, line.start)
            var to = min(end, stop)
            // Spaces at a line's end hang outside the box (css-text-3 §4.1.2), a space inside it does not.
            let chars = from < to ? measurer.text(from, to) : []
            if to < end { to -= chars.reversed().prefix { $0 == " " }.count }
            if from > start { from += chars.prefix { $0 == " " }.count }
            guard from < to else { continue }
            let free = width - measurer.lineWidth(line.start, stop)
            let shift = alignment == .center ? free / 2 : (alignment == .trailing ? free : 0)
            // The layer is mirrored with a right-to-left box: there the places count from its right edge.
            let left = measurer.x(line.start, from)
            let band = direction == .rightToLeft ? BidiCells.band(from, to, start: line.start, stop: stop, measurer)
                : (near: left, far: left + measurer.advance(from, to))
            spans.append((i, shift + band.near, shift + band.far))
        }
        return spans.enumerated().map { i, span in
            MemberBox.Fragment(left: span.left, right: span.right, baseline: baseline(span.line) - raise(box.style),
                               isFirst: i == 0, isLast: i == spans.count - 1)
        }
    }
}
