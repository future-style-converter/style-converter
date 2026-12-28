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
    /// How many parts the reading of each pair has (RubyPairs.letters).
    let parts: [Int]
    var start = false, under = false
    /// The bases' and the readings' font sizes in CSS px.
    let basePx: CGFloat
    let readingPx: CGFloat

    /// One pair's two measured texts, and the column they share.
    private struct Column {
        let base: ViewDimensions
        let readings: [ViewDimensions]
        var width: CGFloat { max(base.width, readings.reduce(0) { $0 + $1.width }) }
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
        var at = 0
        let columns = parts.map { count -> Column in
            defer { at += count + 1 }
            let readings = (at + 1..<at + 1 + count).map { subviews[$0].dimensions(in: .unspecified) }
            return Column(base: subviews[at].dimensions(in: .unspecified), readings: readings)
        }
        // The strut's baseline: every base shares the block's font and line height.
        let baseline = columns.map { $0.base[.firstTextBaseline] }.max() ?? 0
        let above = under ? baseline + RubyPairs.readingDrop(basePx: basePx, readingPx: readingPx)
            : baseline - RubyPairs.readingRise(basePx: basePx, readingPx: readingPx)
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
        var at = 0
        for (i, column) in line.columns.enumerated() {
            // Centred on whole pixels, like Blink's snapped inline boxes.
            let baseInset = start ? 0 : ((column.width - column.base.width) / 2).rounded(.down)
            let baseY = top + line.baseline - column.base[.firstTextBaseline]
            subviews[at].place(at: CGPoint(x: x + baseInset, y: baseY),
                                  anchor: .topLeading, proposal: .unspecified)
            let places = RubyPairs.places(column.readings.map(\.width), room: column.width, start: start)
            for (k, reading) in column.readings.enumerated() {
                let readingY = top + line.readingBaseline - reading[.firstTextBaseline]
                subviews[at + 1 + k].place(at: CGPoint(x: x + places[k], y: readingY), anchor: .topLeading, proposal: .unspecified)
            }
            at += parts[i] + 1
            x += column.width
        }
        // The underline is one bar under the whole line of bases, at the place
        // and thickness every other underline has.
        guard subviews.count > at else { return }
        let thickness = DecorationLineRules.autoThickness(fontSizePx: basePx)
        let barTop = DecorationMetrics.top(kind: .underline, ascentPx: line.baseline, thickness: thickness)
        subviews[at].place(
            at: CGPoint(x: bounds.minX, y: top + barTop), anchor: .topLeading,
            proposal: ProposedViewSize(width: line.width, height: thickness.rounded(.down)))
    }

    /// The line stands on the baseline of its bases, not on that of a reading.
    func explicitAlignment(of guide: VerticalAlignment, in bounds: CGRect, proposal: ProposedViewSize,
                           subviews: Subviews, cache: inout ()) -> CGFloat? {
        guard guide == .firstTextBaseline || guide == .lastTextBaseline else { return nil }
        let line = measure(subviews)
        return bounds.minY + line.grow + line.baseline
    }
}
