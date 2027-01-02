//
//  FloatFlowLayout.swift
//  StyleEngine/layout — wave 60 (floats, step S4).
//
//  Places the children of a float host where FloatFlowWalk says. The walk ran once
//  while the views were made, with probed sizes, because a paragraph has to know the
//  floats beside it before it breaks its lines; here it runs again with the sizes
//  the views really have, so nothing overlaps even when a probe was off.
//

import SwiftUI

/// The floats beside one block, by the block's id: a value that reaches another box means nothing there.
struct FloatBandHere: Equatable {
    var id: String
    var band: FloatBand
}

private struct FloatBandKey: EnvironmentKey { static let defaultValue: FloatBandHere? = nil }

extension EnvironmentValues {
    var floatBand: FloatBandHere? {
        get { self[FloatBandKey.self] }
        set { self[FloatBandKey.self] = newValue }
    }
}

/// A host's children with everything their views need.
struct FloatFlowSolved: Equatable {
    struct Child: Equatable {
        var component: IRComponent
        var item: FloatItem
        var margins: MarginCollapseOverride?
        /// The containing width an auto-width block fills, its side margins included; nil keeps its own width.
        var fill: Double?
        var band: FloatBand?
        var report: FloatReport?
        static func == (a: Child, b: Child) -> Bool {
            a.component.id == b.component.id && a.item == b.item && a.margins == b.margins && a.fill == b.fill && a.band == b.band
        }
    }
    var plan: FloatFlowPlan
    var children: [Child]
    var start: FloatBand
    var encloses = true
    /// Nobody asks for its floats, and it does not hold them (HungFloats).
    var hangs = false
}

struct FloatFlowLayout: Layout {
    let plan: FloatFlowPlan
    let start: FloatBand
    var encloses = true
    var hangs = false

    /// A subview is the margin box across and the border box down: its side margins are drawn by the view.
    private func walk(_ subviews: Subviews) -> FloatFlowWalk.Result {
        let at = Dictionary(plan.items.enumerated().map { ($1.id, $0) }, uniquingKeysWith: { a, _ in a })
        return FloatFlowWalk.walk(plan, band: start, encloses: encloses && !hangs) { item, offered, _ in
            guard let i = at[item.id], subviews.indices.contains(i) else { return .init(width: 0, height: 0) }
            let width = item.width ?? offered
            let proposal = ProposedViewSize(width: width.map { CGFloat($0 + item.margins.across) }, height: nil)
            return .init(width: width ?? 0, height: Double(subviews[i].sizeThatFits(proposal).height), hanging: item.hanging)
        }
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        CGSize(width: start.width, height: walk(subviews).height)
    }

    /// The first and the last line of the words, not the edge of a float: a marker outside of the box stands beside the
    /// one, and an inline-block stands on the other (CSS 2.1 §10.8.1).
    func explicitAlignment(of guide: VerticalAlignment, in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews,
                           cache: inout ()) -> CGFloat? {
        if hangs, guide == HungFloats.end {
            let floats = walk(subviews).band.rects.dropFirst(start.rects.count)
            return floats.map(\.y1).max().map { bounds.minY + CGFloat($0) }
        }
        guard guide == .firstTextBaseline || guide == .lastTextBaseline else { return nil }
        let placed = Array(walk(subviews).placed.enumerated())
        for (i, placed) in guide == .lastTextBaseline ? placed.reversed() : placed where subviews.indices.contains(i) && !plan.items[i].isFloat {
            let proposal = ProposedViewSize(width: placed.width + plan.items[i].margins.across, height: nil)
            return bounds.minY + placed.y + subviews[i].dimensions(in: proposal)[guide]
        }
        return nil
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        for (i, placed) in walk(subviews).placed.enumerated() where subviews.indices.contains(i) {
            let item = plan.items[i]
            let corner = CGPoint(x: bounds.minX + placed.x - item.margins.left, y: bounds.minY + placed.y)
            subviews[i].place(at: corner, proposal: ProposedViewSize(width: placed.width + item.margins.across, height: nil))
        }
    }
}
