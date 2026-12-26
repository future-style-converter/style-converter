//  RubyLineLayout.swift
//  StyleEngine/typography/ruby — wave 57 (lane L4, unit U5-ruby).
//
//  Places one `RubyPairs.Line`. The subviews are the renderer's ordinary
//  labels (so font, colour and line box stay theirs) in the order base,
//  reading, base, reading …, then the underline bar when there is one. One
//  column per pair as wide as its wider text, both texts centred in it
//  (css-ruby-1 §4.2), bases on one baseline, readings above. Twin: RubyLine.kt.

import SwiftUI

struct RubyLineLayout: Layout {
    /// How many base / reading pairs lead the subviews.
    let pairCount: Int
    /// The bases' and the readings' font sizes in CSS px.
    let basePx: CGFloat
    let readingPx: CGFloat

    /// One pair's two measured texts, and the column they share.
    private struct Column {
        let base: ViewDimensions
        let reading: ViewDimensions
        var width: CGFloat { max(base.width, reading.width) }
    }

    /// The line's shared numbers, from one measuring pass.
    private struct Frame {
        let columns: [Column]
        /// The bases' baseline, from the top of the bases' line box.
        let baseline: CGFloat
        /// The readings' baseline, from the same edge.
        let readingBaseline: CGFloat
        /// How far a reading rises above the line box (css-ruby-1 §4.3: it
        /// makes the line taller).
        let grow: CGFloat
        var width: CGFloat { columns.reduce(0) { $0 + $1.width } }
        var height: CGFloat { (columns.map { $0.base.height }.max() ?? 0) + grow }
    }

    private func measure(_ subviews: Subviews) -> Frame {
        // Each text keeps its own width: a pair is an unbreakable box (css-ruby-1 §3.1).
        let columns = (0..<pairCount).map { i in
            Column(base: subviews[2 * i].dimensions(in: .unspecified),
                   reading: subviews[2 * i + 1].dimensions(in: .unspecified))
        }
        // The strut's baseline: every base shares the block's font and line height.
        let baseline = columns.map { $0.base[.firstTextBaseline] }.max() ?? 0
        let above = baseline - RubyPairs.readingRise(basePx: basePx, readingPx: readingPx)
        let grow = max(0, RubyPairs.readingAscent(readingPx) - above)
        return Frame(columns: columns, baseline: baseline, readingBaseline: above, grow: grow)
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let line = measure(subviews)
        return CGSize(width: line.width, height: line.height)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        let line = measure(subviews)
        let top = bounds.minY + line.grow
        var x = bounds.minX
        for (i, column) in line.columns.enumerated() {
            // Centred on whole pixels, like Blink's snapped inline boxes.
            let baseInset = ((column.width - column.base.width) / 2).rounded(.down)
            let readingInset = ((column.width - column.reading.width) / 2).rounded(.down)
            let baseY = top + line.baseline - column.base[.firstTextBaseline]
            let readingY = top + line.readingBaseline - column.reading[.firstTextBaseline]
            subviews[2 * i].place(at: CGPoint(x: x + baseInset, y: baseY),
                                  anchor: .topLeading, proposal: .unspecified)
            subviews[2 * i + 1].place(at: CGPoint(x: x + readingInset, y: readingY),
                                      anchor: .topLeading, proposal: .unspecified)
            x += column.width
        }
        // The underline is one bar under the whole line of bases, at the place
        // and thickness every other underline has.
        guard subviews.count > 2 * pairCount else { return }
        let thickness = DecorationLineRules.autoThickness(fontSizePx: basePx)
        let barTop = DecorationMetrics.top(kind: .underline, ascentPx: line.baseline, thickness: thickness)
        subviews[2 * pairCount].place(
            at: CGPoint(x: bounds.minX, y: top + barTop), anchor: .topLeading,
            proposal: ProposedViewSize(width: line.width, height: thickness.rounded(.down)))
    }
}
