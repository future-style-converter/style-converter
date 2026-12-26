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

    var body: some View {
        GeometryReader { geo in
            ZStack(alignment: .topLeading) {
                ForEach(Array(boxes.enumerated()), id: \.offset) { _, box in
                    pieces(of: box, width: geo.size.width)
                }
            }
        }
    }

    @ViewBuilder
    private func pieces(of box: MemberBox, width: CGFloat) -> some View {
        let face = font(box.style)
        let ascent = face.ascender.rounded()
        let descent = (-face.descender).rounded()
        let pieces = box.pieces(fragments(of: box, width: width), ascent: ascent)
        let _ = box.clones && pieces.count > 1 && PropertyTracker.logOnce(
            key: "BoxDecorationBreak:clone", message: "box-decoration-break: clone over several lines is drawn as slice")
        let uncut = pieces.last.map { $0.cut + $0.width } ?? 0
        let height = box.heightPx(ascent: ascent, descent: descent)
        // The filtered backdrop is the lowest of what a box paints.
        if let plan = box.backdrop,
           let around = InlineBackdrop.around(pieces.map { ($0.left, $0.top, $0.width) }, height: height) {
            InlineBackdrop(plan: plan, radius: box.radius, around: around)
        }
        ForEach(Array(pieces.enumerated()), id: \.offset) { _, piece in
            painted(box)
                .frame(width: uncut, height: height)
                .offset(x: -piece.cut)
                .frame(width: piece.width, height: height, alignment: .topLeading)
                .clipped()
                .offset(x: piece.left, y: piece.top)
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
            let left = shift + measurer.x(line.start, from)
            spans.append((i, left, left + measurer.advance(from, to)))
        }
        return spans.enumerated().map { i, span in
            MemberBox.Fragment(left: span.left, right: span.right, baseline: baseline(span.line) - raise(box.style),
                               isFirst: i == 0, isLast: i == spans.count - 1)
        }
    }
}
