//
//  VerticalBoxLineLayout.swift
//  Renderer — wave 58 (lane L5, U1): the layout of a vertical line made of
//  boxes. Measures the atoms `VerticalBoxLine.rewrite` made and places them
//  with `VerticalBoxLine.place`. Compose twin: core/renderer/VerticalBoxLineLayout.kt.
//

import SwiftUI

/// The line as a layout: one subview per atom in order, then the two probes.
struct VerticalBoxLineLayout: Layout {
    let atoms: [VerticalBoxLine.Atom]
    /// The available inline size (a height), or nil for no limit.
    let limitPx: CGFloat?
    let rightToLeft: Bool

    private func placement(_ subviews: Subviews) -> VerticalBoxLine.Placement {
        let sizes = subviews.map { $0.sizeThatFits(.unspecified) }
        // One space = "n n" minus "nn", measured by the label machinery itself.
        let n = atoms.count
        let space = sizes.count >= n + 2 ? max(0, sizes[n].height - sizes[n + 1].height) : 0
        return VerticalBoxLine.place(atoms, sizes: Array(sizes.prefix(n)), space: space,
                                     limit: limitPx, rightToLeft: rightToLeft)
    }

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout Void) -> CGSize {
        placement(subviews).size
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout Void) {
        let at = placement(subviews).origins
        for i in subviews.indices {
            // The probes are hidden; they rest at the origin.
            let origin = i < at.count ? at[i] : .zero
            subviews[i].place(at: CGPoint(x: bounds.minX + origin.x, y: bounds.minY + origin.y),
                              anchor: .topLeading, proposal: .unspecified)
        }
    }
}
